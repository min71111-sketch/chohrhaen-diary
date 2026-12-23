package com.chohrhaen.diary.data

import android.content.Context
import com.chohrhaen.diary.reminder.ReminderScheduler
import com.chohrhaen.diary.widget.WidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.util.UUID

/**
 * Offline-first local storage backed by a single JSON file in filesDir.
 * Every mutation: updates StateFlow (UI refresh), writes disk, refreshes widgets,
 * and (when Supabase is configured) schedules an immediate debounced push.
 */
class DiaryRepository private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val dataFile = File(appContext.filesDir, DATA_FILE_NAME)
    private val lock = Any()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _data = MutableStateFlow(loadFromDisk())
    val data: StateFlow<DiaryData> = _data.asStateFlow()

    private fun loadFromDisk(): DiaryData {
        return try {
            if (dataFile.exists()) {
                val text = dataFile.readText()
                if (text.isBlank()) DiaryData() else json.decodeFromString<DiaryData>(text)
            } else {
                val seeded = createSampleData()
                writeToDiskLocked(seeded)
                seeded
            }
        } catch (e: Exception) {
            DiaryData()
        }
    }

    private fun writeToDiskLocked(data: DiaryData) {
        try {
            val text = json.encodeToString(data)
            val tmp = File(appContext.filesDir, "$DATA_FILE_NAME.tmp")
            tmp.writeText(text)
            if (!tmp.renameTo(dataFile)) {
                dataFile.writeText(text)
                tmp.delete()
            }
        } catch (_: Exception) {
        }
    }

    fun snapshot(): DiaryData = _data.value

    private fun commit(transform: (DiaryData) -> DiaryData): DiaryData {
        val newData: DiaryData
        synchronized(lock) {
            newData = transform(_data.value)
            writeToDiskLocked(newData)
            _data.value = newData
        }
        WidgetUpdater.updateAll(appContext)
        try {
            ReminderScheduler.rescheduleAll(appContext)
        } catch (_: Exception) {
        }
        if (SettingsStore(appContext).load().isSupabaseConfigured) {
            SyncEngine.syncAsync(appContext)
        }
        return newData
    }

    // ---------- events ----------
    fun saveEvent(originalId: String?, event: DiaryEvent): String {
        var finalId = event.id
        commit { d ->
            val now = System.currentTimeMillis()
            finalId = if (event.id.startsWith(SAMPLE_PREFIX)) UUID.randomUUID().toString() else event.id
            val saved = event.copy(id = finalId, updatedAt = now, deleted = false)
            val list = d.events.filterNot { it.id == originalId || it.id == finalId } + saved
            d.copy(events = list.sortedWith(compareBy({ it.date }, { it.time }, { it.title })))
        }
        return finalId
    }

    fun deleteEvent(id: String) {
        commit { d ->
            if (id.startsWith(SAMPLE_PREFIX)) {
                d.copy(events = d.events.filterNot { it.id == id })
            } else {
                val now = System.currentTimeMillis()
                d.copy(events = d.events.map { if (it.id == id) it.copy(deleted = true, updatedAt = now) else it })
            }
        }
        try {
            ReminderStore(appContext).remove(id)
            ReminderScheduler.cancel(appContext, id)
        } catch (_: Exception) {
        }
    }

    // ---------- memos ----------
    fun saveMemo(originalId: String?, memo: MemoNote) {
        commit { d ->
            val now = System.currentTimeMillis()
            val finalId = if (memo.id.startsWith(SAMPLE_PREFIX)) UUID.randomUUID().toString() else memo.id
            val saved = memo.copy(id = finalId, updatedAt = now, deleted = false)
            val list = d.memos.filterNot { it.id == originalId || it.id == finalId } + saved
            d.copy(memos = list)
        }
    }

    fun deleteMemo(id: String) {
        commit { d ->
            if (id.startsWith(SAMPLE_PREFIX)) {
                d.copy(memos = d.memos.filterNot { it.id == id })
            } else {
                val now = System.currentTimeMillis()
                d.copy(memos = d.memos.map { if (it.id == id) it.copy(deleted = true, updatedAt = now) else it })
            }
        }
    }

    fun toggleMemoPin(id: String) {
        commit { d ->
            val now = System.currentTimeMillis()
            d.copy(memos = d.memos.map { if (it.id == id) it.copy(pinned = !it.pinned, updatedAt = now) else it })
        }
    }

    fun toggleCheckItem(memoId: String, itemId: String) {
        commit { d ->
            val now = System.currentTimeMillis()
            d.copy(memos = d.memos.map { m ->
                if (m.id == memoId) {
                    m.copy(
                        items = m.items.map { item -> if (item.id == itemId) item.copy(checked = !item.checked) else item },
                        updatedAt = now
                    )
                } else {
                    m
                }
            })
        }
    }

    // ---------- photos ----------
    fun addPhoto(photo: PhotoRecord) {
        commit { d ->
            val saved = photo.copy(updatedAt = System.currentTimeMillis(), deleted = false)
            d.copy(photos = d.photos.filterNot { it.id == saved.id } + saved)
        }
    }

    fun updatePhotoCaption(photo: PhotoRecord, date: String, caption: String, author: String) {
        commit { d ->
            val now = System.currentTimeMillis()
            d.copy(photos = d.photos.map {
                if (it.id == photo.id) it.copy(date = date, caption = caption, author = author, updatedAt = now) else it
            })
        }
    }

    fun deletePhoto(id: String) {
        val target = _data.value.photos.find { it.id == id }
        commit { d ->
            val now = System.currentTimeMillis()
            d.copy(photos = d.photos.map { if (it.id == id) it.copy(deleted = true, updatedAt = now) else it })
        }
        if (target != null && target.localPath.isNotBlank()) {
            try {
                photoFile(appContext, target.localPath).delete()
            } catch (_: Exception) {
            }
        }
    }

    // ---------- data management ----------
    fun clearSamples() {
        commit { d ->
            d.copy(
                events = d.events.filterNot { it.isSample },
                memos = d.memos.filterNot { it.isSample },
                photos = d.photos.filterNot { it.isSample }
            )
        }
    }

    fun clearAllData() {
        val photos = _data.value.photos
        commit { d ->
            val now = System.currentTimeMillis()
            d.copy(
                events = d.events.filterNot { it.isSample }.map { it.copy(deleted = true, updatedAt = now) },
                memos = d.memos.filterNot { it.isSample }.map { it.copy(deleted = true, updatedAt = now) },
                photos = d.photos.filterNot { it.isSample }.map { it.copy(deleted = true, updatedAt = now) }
            )
        }
        photos.forEach { p ->
            if (!p.isSample && p.localPath.isNotBlank()) {
                try {
                    photoFile(appContext, p.localPath).delete()
                } catch (_: Exception) {
                }
            }
        }
        try {
            val reminderStore = ReminderStore(appContext)
            reminderStore.all().keys.forEach { eventId -> ReminderScheduler.cancel(appContext, eventId) }
            reminderStore.clear()
        } catch (_: Exception) {
        }
    }

    // ---------- called by SyncEngine after reconciliation ----------
    fun applySyncedData(events: List<DiaryEvent>, memos: List<MemoNote>, photos: List<PhotoRecord>) {
        synchronized(lock) {
            val current = _data.value
            val mergedEvents = (current.events.filter { it.isSample } + events.filterNot { it.deleted })
                .sortedWith(compareBy({ it.date }, { it.time }, { it.title }))
            val mergedMemos = current.memos.filter { it.isSample } + memos.filterNot { it.deleted }
            val mergedPhotos = current.photos.filter { it.isSample } + photos.filterNot { it.deleted }
            val newData = DiaryData(events = mergedEvents, memos = mergedMemos, photos = mergedPhotos)
            writeToDiskLocked(newData)
            _data.value = newData
        }
        WidgetUpdater.updateAll(appContext)
        try {
            ReminderScheduler.rescheduleAll(appContext)
        } catch (_: Exception) {
        }
    }

    private fun createSampleData(): DiaryData {
        val today = LocalDate.now()
        val now = System.currentTimeMillis()
        val events = listOf(
            DiaryEvent(
                id = "sample_event_1",
                title = "우리 일기장 시작 ♥",
                date = today.toString(),
                time = "",
                colorTag = "일상",
                memo = "초르핸일기장에 오신 걸 환영해요! 설정에서 샘플 데이터를 지울 수 있어요.",
                author = "초르",
                updatedAt = now
            ),
            DiaryEvent(
                id = "sample_event_2",
                title = "크리스마스 데이트",
                date = today.plusDays(2).toString(),
                time = "18:00",
                colorTag = "데이트",
                memo = "예약한 레스토랑 잊지 않기! (샘플 일정이에요)",
                author = "핸",
                updatedAt = now
            ),
            DiaryEvent(
                id = "sample_event_3",
                title = "우리끼리 여행 ✈️",
                date = today.plusDays(9).toString(),
                time = "09:00",
                colorTag = "여행",
                memo = "짐 싸기 체크리스트 확인하기 (샘플 일정이에요)",
                author = "초르",
                updatedAt = now
            ),
            DiaryEvent(
                id = "sample_event_4",
                title = "기념일 저녁 식사",
                date = today.plusDays(16).toString(),
                time = "19:00",
                colorTag = "기념일",
                memo = "조용한 파스타집 예약하기 (샘플 일정이에요)",
                author = "핸",
                updatedAt = now
            )
        )
        val memos = listOf(
            MemoNote(
                id = "sample_memo_1",
                title = "장보기 체크리스트 🛒",
                body = "주말 데이트 전에 장보기! (샘플 메모예요)",
                items = listOf(
                    CheckItem(text = "우유", checked = false),
                    CheckItem(text = "계란", checked = true),
                    CheckItem(text = "딸기", checked = false),
                    CheckItem(text = "초콜릿", checked = false)
                ),
                checklistMode = true,
                pinned = true,
                author = "초르",
                updatedAt = now
            ),
            MemoNote(
                id = "sample_memo_2",
                title = "여행 준비물 메모",
                body = "충전기, 보조배터리, 여권, 환전...\n샘플 메모예요. 자유롭게 수정하거나 삭제해도 돼요 ♥",
                checklistMode = false,
                pinned = false,
                author = "핸",
                updatedAt = now - 1000L
            )
        )
        return DiaryData(events = events, memos = memos, photos = emptyList())
    }

    companion object {
        const val DATA_FILE_NAME = "diary_data.json"
        const val PHOTOS_DIR = "photos"

        @Volatile
        private var instance: DiaryRepository? = null

        fun getInstance(context: Context): DiaryRepository {
            return instance ?: synchronized(this) {
                instance ?: DiaryRepository(context.applicationContext).also { instance = it }
            }
        }

        private val snapshotJson = Json { ignoreUnknownKeys = true }

        fun readSnapshot(context: Context): DiaryData {
            return try {
                val file = File(context.applicationContext.filesDir, DATA_FILE_NAME)
                if (!file.exists()) DiaryData() else snapshotJson.decodeFromString<DiaryData>(file.readText())
            } catch (e: Exception) {
                DiaryData()
            }
        }

        fun photoFile(context: Context, fileName: String): File {
            val dir = File(context.applicationContext.filesDir, PHOTOS_DIR)
            if (!dir.exists()) dir.mkdirs()
            return File(dir, fileName)
        }
    }
}
