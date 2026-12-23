package com.chohrhaen.diary.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Two-way reconciliation engine (last-write-wins by updatedAt, with tombstones).
 * Runs serialized via Mutex; triggered by:
 *  - local mutations (debounced syncAsync)
 *  - Supabase Realtime postgres_changes events (debounced)
 *  - app start / resume (immediate)
 *  - WorkManager periodic worker (15 min min interval)
 */
object SyncEngine {
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val debounceLock = Any()
    private var syncJob: Job? = null

    private val _lastSyncAt = MutableStateFlow(0L)
    val lastSyncAt: StateFlow<Long> = _lastSyncAt.asStateFlow()

    private val _lastMessage = MutableStateFlow<String?>(null)
    val lastMessage: StateFlow<String?> = _lastMessage.asStateFlow()

    data class SyncOutcome(
        val configured: Boolean,
        val success: Boolean,
        val message: String,
        val pulledCount: Int = 0
    )

    fun syncAsync(context: Context, debounceMs: Long = 250L) {
        val appContext = context.applicationContext
        synchronized(debounceLock) {
            syncJob?.cancel()
            syncJob = scope.launch {
                delay(debounceMs)
                sync(appContext)
            }
        }
    }

    suspend fun sync(context: Context): SyncOutcome = mutex.withLock {
        syncInternal(context.applicationContext)
    }

    private suspend fun syncInternal(appContext: Context): SyncOutcome {
        val settingsStore = SettingsStore(appContext)
        val settings = settingsStore.load()
        if (!settings.isSupabaseConfigured) {
            val outcome = SyncOutcome(configured = false, success = false, message = "Supabase가 설정되지 않았어요 (로컬 모드)")
            _lastMessage.value = outcome.message
            return outcome
        }
        return try {
            withContext(Dispatchers.IO) {
                val repo = DiaryRepository.getInstance(appContext)
                val client = SupabaseClient(settings.supabaseUrl, settings.supabaseAnonKey)
                val local = repo.snapshot()

                // ----- events -----
                val localEvents = local.events.filterNot { it.isSample }
                val remoteEvents = client.fetchEvents(settings.coupleCode)
                val localEventMap = localEvents.associateBy { it.id }
                val mergedEvents = mergeEvents(localEvents, remoteEvents)
                val pulledEvents = mergedEvents.count { e ->
                    val l = localEventMap[e.id]
                    l == null || e.updatedAt > l.updatedAt
                }
                client.upsertEvents(settings.coupleCode, mergedEvents)

                // ----- memos -----
                val localMemos = local.memos.filterNot { it.isSample }
                val remoteMemos = client.fetchMemos(settings.coupleCode)
                val localMemoMap = localMemos.associateBy { it.id }
                val mergedMemos = mergeMemos(localMemos, remoteMemos)
                val pulledMemos = mergedMemos.count { m ->
                    val l = localMemoMap[m.id]
                    l == null || m.updatedAt > l.updatedAt
                }
                client.upsertMemos(settings.coupleCode, mergedMemos)

                // ----- photos -----
                val localPhotos = local.photos.filterNot { it.isSample }
                val remotePhotos = client.fetchPhotos(settings.coupleCode)
                val localPhotoMap = localPhotos.associateBy { it.id }
                val remotePhotoMap = remotePhotos.associateBy { it.id }
                val mergedPhotosRaw = mergePhotos(localPhotos, remotePhotos)
                val photosDir = File(appContext.filesDir, DiaryRepository.PHOTOS_DIR).apply { mkdirs() }
                val finalPhotos = ArrayList<PhotoRecord>(mergedPhotosRaw.size)
                for (base in mergedPhotosRaw) {
                    var photo = base
                    if (photo.storagePath.isBlank()) {
                        photo = photo.copy(storagePath = "${photo.id}.jpg")
                    }
                    val fileName = if (photo.localPath.isNotBlank()) photo.localPath else "${photo.id}.jpg"
                    val localFile = File(photosDir, fileName)
                    if (!photo.deleted) {
                        if (localFile.exists()) {
                            val remoteMeta = remotePhotoMap[photo.id]
                            val needsUpload = !photo.uploaded || remoteMeta == null
                            if (needsUpload) {
                                client.uploadPhoto(photo.storagePath, localFile.readBytes())
                                photo = photo.copy(uploaded = true, localPath = fileName)
                            } else if (photo.localPath.isBlank()) {
                                photo = photo.copy(localPath = fileName)
                            }
                        } else {
                            val bytes = client.downloadPhoto(photo.storagePath)
                            if (bytes != null) {
                                localFile.writeBytes(bytes)
                                photo = photo.copy(localPath = fileName, uploaded = true)
                            }
                        }
                    }
                    finalPhotos.add(photo)
                }
                val mergedPhotos = finalPhotos.toList()
                val pulledPhotos = mergedPhotos.count { p ->
                    val l = localPhotoMap[p.id]
                    l == null || p.updatedAt > l.updatedAt
                }
                client.upsertPhotos(settings.coupleCode, mergedPhotos)

                // ----- persist + notify -----
                repo.applySyncedData(mergedEvents, mergedMemos, mergedPhotos)
                val now = System.currentTimeMillis()
                settingsStore.setLastSyncAt(now)
                _lastSyncAt.value = now
                val pulledTotal = pulledEvents + pulledMemos + pulledPhotos
                val message = if (pulledTotal > 0) {
                    "동기화 완료 ♥ (새로 받은 항목 ${pulledTotal}개)"
                } else {
                    "동기화 완료 ♥ (최신 상태예요)"
                }
                _lastMessage.value = message
                SyncOutcome(configured = true, success = true, message = message, pulledCount = pulledTotal)
            }
        } catch (e: Exception) {
            val message = "동기화 실패: ${e.message ?: "네트워크를 확인해 주세요"}"
            _lastMessage.value = message
            SyncOutcome(configured = true, success = false, message = message)
        }
    }

    private fun mergeEvents(local: List<DiaryEvent>, remote: List<EventDto>): List<DiaryEvent> {
        val map = LinkedHashMap<String, DiaryEvent>()
        local.forEach { map[it.id] = it }
        remote.forEach { dto ->
            val r = dto.toModel()
            val current = map[r.id]
            if (current == null || r.updatedAt > current.updatedAt) map[r.id] = r
        }
        return map.values.sortedWith(compareBy({ it.date }, { it.time }, { it.title }))
    }

    private fun mergeMemos(local: List<MemoNote>, remote: List<MemoDto>): List<MemoNote> {
        val map = LinkedHashMap<String, MemoNote>()
        local.forEach { map[it.id] = it }
        remote.forEach { dto ->
            val r = dto.toModel()
            val current = map[r.id]
            if (current == null || r.updatedAt > current.updatedAt) map[r.id] = r
        }
        return map.values.toList()
    }

    private fun mergePhotos(local: List<PhotoRecord>, remote: List<PhotoDto>): List<PhotoRecord> {
        val map = LinkedHashMap<String, PhotoRecord>()
        local.forEach { map[it.id] = it }
        remote.forEach { dto ->
            val r = dto.toModel()
            val current = map[r.id]
            if (current == null || r.updatedAt > current.updatedAt) map[r.id] = r
        }
        return map.values.toList()
    }
}
