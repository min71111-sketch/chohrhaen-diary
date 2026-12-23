package com.chohrhaen.diary.data

import android.net.Uri
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class SupabaseClient(baseUrl: String, private val anonKey: String) {
    private val root = baseUrl.trim().trimEnd('/')
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val jpegMediaType = "image/jpeg".toMediaType()

    private fun requestBuilder(url: String): Request.Builder {
        return Request.Builder()
            .url(url)
            .header("apikey", anonKey)
            .header("Authorization", "Bearer $anonKey")
    }

    private fun execute(request: Request): String {
        http.newCall(request).execute().use { response ->
            val body = response.body?.string() ?: ""
            if (!response.isSuccessful) {
                throw IOException("Supabase ${response.code}: ${body.take(300)}")
            }
            return body
        }
    }

    // ---------- events ----------
    fun fetchEvents(coupleCode: String): List<EventDto> {
        val url = "$root/rest/v1/events?select=*&couple_code=eq.${Uri.encode(coupleCode)}"
        val body = execute(requestBuilder(url).get().build())
        return if (body.isBlank()) emptyList() else json.decodeFromString<List<EventDto>>(body)
    }

    fun upsertEvents(coupleCode: String, events: List<DiaryEvent>) {
        if (events.isEmpty()) return
        val payload = json.encodeToString(events.map { it.toDto(coupleCode) })
        val request = requestBuilder("$root/rest/v1/events?on_conflict=id")
            .header("Content-Type", "application/json")
            .header("Prefer", "resolution=merge-duplicates")
            .post(payload.toRequestBody(jsonMediaType))
            .build()
        execute(request)
    }

    // ---------- memos ----------
    fun fetchMemos(coupleCode: String): List<MemoDto> {
        val url = "$root/rest/v1/memos?select=*&couple_code=eq.${Uri.encode(coupleCode)}"
        val body = execute(requestBuilder(url).get().build())
        return if (body.isBlank()) emptyList() else json.decodeFromString<List<MemoDto>>(body)
    }

    fun upsertMemos(coupleCode: String, memos: List<MemoNote>) {
        if (memos.isEmpty()) return
        val payload = json.encodeToString(memos.map { it.toDto(coupleCode) })
        val request = requestBuilder("$root/rest/v1/memos?on_conflict=id")
            .header("Content-Type", "application/json")
            .header("Prefer", "resolution=merge-duplicates")
            .post(payload.toRequestBody(jsonMediaType))
            .build()
        execute(request)
    }

    // ---------- photos ----------
    fun fetchPhotos(coupleCode: String): List<PhotoDto> {
        val url = "$root/rest/v1/photos?select=*&couple_code=eq.${Uri.encode(coupleCode)}"
        val body = execute(requestBuilder(url).get().build())
        return if (body.isBlank()) emptyList() else json.decodeFromString<List<PhotoDto>>(body)
    }

    fun upsertPhotos(coupleCode: String, photos: List<PhotoRecord>) {
        if (photos.isEmpty()) return
        val payload = json.encodeToString(photos.map { it.toDto(coupleCode) })
        val request = requestBuilder("$root/rest/v1/photos?on_conflict=id")
            .header("Content-Type", "application/json")
            .header("Prefer", "resolution=merge-duplicates")
            .post(payload.toRequestBody(jsonMediaType))
            .build()
        execute(request)
    }

    // ---------- storage ----------
    fun uploadPhoto(storagePath: String, bytes: ByteArray) {
        val url = "$root/storage/v1/object/diary-photos/${Uri.encode(storagePath)}"
        val request = requestBuilder(url)
            .header("x-upsert", "true")
            .header("Content-Type", "image/jpeg")
            .post(bytes.toRequestBody(jpegMediaType))
            .build()
        execute(request)
    }

    fun downloadPhoto(storagePath: String): ByteArray? {
        val encodedPath = Uri.encode(storagePath)
        val authenticatedUrl = "$root/storage/v1/object/diary-photos/$encodedPath"
        try {
            http.newCall(requestBuilder(authenticatedUrl).get().build()).execute().use { response ->
                if (response.isSuccessful) {
                    return response.body?.bytes()
                }
            }
        } catch (_: Exception) {
        }
        val publicUrl = "$root/storage/v1/object/public/diary-photos/$encodedPath"
        return try {
            http.newCall(Request.Builder().url(publicUrl).get().build()).execute().use { response ->
                if (response.isSuccessful) response.body?.bytes() else null
            }
        } catch (_: Exception) {
            null
        }
    }
}
