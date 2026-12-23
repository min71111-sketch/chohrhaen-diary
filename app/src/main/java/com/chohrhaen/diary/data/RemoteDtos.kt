package com.chohrhaen.diary.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val dtoJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

@Serializable
data class EventDto(
    val id: String,
    @SerialName("couple_code") val coupleCode: String,
    val title: String = "",
    @SerialName("event_date") val eventDate: String,
    @SerialName("event_time") val eventTime: String = "",
    @SerialName("color_tag") val colorTag: String = "일상",
    val memo: String = "",
    val author: String = "초르",
    @SerialName("updated_at") val updatedAt: Long = 0L,
    val deleted: Boolean = false
)

fun DiaryEvent.toDto(coupleCode: String): EventDto = EventDto(
    id = id,
    coupleCode = coupleCode,
    title = title,
    eventDate = date,
    eventTime = time,
    colorTag = colorTag,
    memo = memo,
    author = author,
    updatedAt = updatedAt,
    deleted = deleted
)

fun EventDto.toModel(): DiaryEvent = DiaryEvent(
    id = id,
    title = title,
    date = eventDate,
    time = eventTime,
    colorTag = colorTag,
    memo = memo,
    author = author,
    updatedAt = updatedAt,
    deleted = deleted
)

@Serializable
data class MemoDto(
    val id: String,
    @SerialName("couple_code") val coupleCode: String,
    val title: String = "",
    val body: String = "",
    @SerialName("items_json") val itemsJson: String = "[]",
    @SerialName("checklist_mode") val checklistMode: Boolean = false,
    val pinned: Boolean = false,
    val author: String = "초르",
    @SerialName("updated_at") val updatedAt: Long = 0L,
    val deleted: Boolean = false
)

fun MemoNote.toDto(coupleCode: String): MemoDto = MemoDto(
    id = id,
    coupleCode = coupleCode,
    title = title,
    body = body,
    itemsJson = dtoJson.encodeToString(items),
    checklistMode = checklistMode,
    pinned = pinned,
    author = author,
    updatedAt = updatedAt,
    deleted = deleted
)

fun MemoDto.toModel(): MemoNote {
    val parsedItems: List<CheckItem> = try {
        if (itemsJson.isBlank()) emptyList() else dtoJson.decodeFromString<List<CheckItem>>(itemsJson)
    } catch (e: Exception) {
        emptyList()
    }
    return MemoNote(
        id = id,
        title = title,
        body = body,
        items = parsedItems,
        checklistMode = checklistMode,
        pinned = pinned,
        author = author,
        updatedAt = updatedAt,
        deleted = deleted
    )
}

@Serializable
data class PhotoDto(
    val id: String,
    @SerialName("couple_code") val coupleCode: String,
    @SerialName("photo_date") val photoDate: String,
    val caption: String = "",
    val author: String = "초르",
    @SerialName("storage_path") val storagePath: String = "",
    val width: Int = 0,
    val height: Int = 0,
    @SerialName("updated_at") val updatedAt: Long = 0L,
    val deleted: Boolean = false
)

fun PhotoRecord.toDto(coupleCode: String): PhotoDto = PhotoDto(
    id = id,
    coupleCode = coupleCode,
    photoDate = date,
    caption = caption,
    author = author,
    storagePath = storagePath,
    width = width,
    height = height,
    updatedAt = updatedAt,
    deleted = deleted
)

fun PhotoDto.toModel(): PhotoRecord = PhotoRecord(
    id = id,
    date = photoDate,
    caption = caption,
    author = author,
    localPath = "",
    storagePath = storagePath,
    uploaded = storagePath.isNotBlank(),
    width = width,
    height = height,
    updatedAt = updatedAt,
    deleted = deleted
)
