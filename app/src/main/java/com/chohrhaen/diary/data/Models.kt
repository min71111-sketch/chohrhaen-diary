package com.chohrhaen.diary.data

import kotlinx.serialization.Serializable
import java.util.UUID

const val SAMPLE_PREFIX = "sample_"

val AUTHOR_NAMES = listOf("초르", "핸")
val COLOR_TAGS = listOf("데이트", "기념일", "여행", "병원", "일상")

@Serializable
data class DiaryEvent(
    val id: String,
    var title: String,
    var date: String,
    var time: String = "",
    var colorTag: String = "일상",
    var memo: String = "",
    var author: String = "초르",
    var updatedAt: Long = 0L,
    var deleted: Boolean = false
) {
    val isSample: Boolean get() = id.startsWith(SAMPLE_PREFIX)
}

@Serializable
data class CheckItem(
    val id: String = UUID.randomUUID().toString(),
    var text: String = "",
    var checked: Boolean = false
)

@Serializable
data class MemoNote(
    val id: String,
    var title: String,
    var body: String = "",
    var items: List<CheckItem> = emptyList(),
    var checklistMode: Boolean = false,
    var pinned: Boolean = false,
    var author: String = "초르",
    var updatedAt: Long = 0L,
    var deleted: Boolean = false
) {
    val isSample: Boolean get() = id.startsWith(SAMPLE_PREFIX)
}

@Serializable
data class PhotoRecord(
    val id: String,
    var date: String,
    var caption: String = "",
    var author: String = "초르",
    var localPath: String = "",
    var storagePath: String = "",
    var uploaded: Boolean = false,
    var width: Int = 0,
    var height: Int = 0,
    var updatedAt: Long = 0L,
    var deleted: Boolean = false
) {
    val isSample: Boolean get() = id.startsWith(SAMPLE_PREFIX)
}

@Serializable
data class DiaryData(
    val events: List<DiaryEvent> = emptyList(),
    val memos: List<MemoNote> = emptyList(),
    val photos: List<PhotoRecord> = emptyList()
)
