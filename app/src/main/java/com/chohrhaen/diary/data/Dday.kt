package com.chohrhaen.diary.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

/**
 * D-Day records (v1.3.0) — zero SQL migration!
 *
 * Stored in the existing `memos` table as a normal memo row with
 *   title  = "__DDAY__"
 *   body   = {"label":"사귄 날","date":"2022-10-01","mode":"since","emoji":"♥"}
 *   checklist_mode = false
 * so Supabase Realtime syncs them between Android and iPhone in 1~2 seconds.
 * Every regular Notes view filters out memos whose title is "__DDAY__".
 */
const val DDAY_TITLE = "__DDAY__"

const val DDAY_MODE_SINCE = "since"
const val DDAY_MODE_UNTIL = "until"

val DDAY_EMOJIS = listOf("♥", "💍", "🎂", "✈️", "🎉", "🌸")

@Serializable
data class DdayRecord(
    val label: String = "",
    val date: String = "",
    val mode: String = DDAY_MODE_SINCE,
    val emoji: String = "♥"
)

object DdayCodec {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun encode(record: DdayRecord): String = json.encodeToString(record)

    fun decode(body: String): DdayRecord? = try {
        json.decodeFromString<DdayRecord>(body)
    } catch (_: Exception) {
        null
    }
}

fun MemoNote.isDday(): Boolean = title == DDAY_TITLE

fun MemoNote.toDdayOrNull(): DdayRecord? {
    if (!isDday()) return null
    val rec = DdayCodec.decode(body) ?: return null
    if (rec.label.isBlank() || rec.date.isBlank()) return null
    return rec
}

fun DdayRecord.toMemo(id: String, author: String, updatedAt: Long = 0L): MemoNote = MemoNote(
    id = id,
    title = DDAY_TITLE,
    body = DdayCodec.encode(this.copy(mode = normalizeDdayMode(mode))),
    checklistMode = false,
    pinned = false,
    author = author,
    updatedAt = updatedAt,
    deleted = false
)

fun normalizeDdayMode(mode: String?): String =
    if (mode == DDAY_MODE_UNTIL) DDAY_MODE_UNTIL else DDAY_MODE_SINCE

fun newDdayId(): String = "dday-" + UUID.randomUUID().toString()

fun parseDdayDate(value: String): LocalDate? = try {
    LocalDate.parse(value.trim())
} catch (_: Exception) {
    null
}

/**
 * since: 시작일을 1일째로 세어 "+N일" (예: 사귄 날 +1545일). 시작일이 미래면 D-N.
 * until: 다가오는 날 — D-DAY / D-N / 지났으면 D+N.
 */
fun DdayRecord.ddayBadge(today: LocalDate = LocalDate.now()): String {
    val target = parseDdayDate(date) ?: return ""
    val diff = ChronoUnit.DAYS.between(today, target)
    return if (normalizeDdayMode(mode) == DDAY_MODE_UNTIL) {
        when {
            diff == 0L -> "D-DAY"
            diff > 0L -> "D-$diff"
            else -> "D+${-diff}"
        }
    } else {
        if (diff > 0L) "D-$diff" else "+${-diff + 1}일"
    }
}

fun DdayRecord.ddayTargetDate(): LocalDate? = parseDdayDate(date)

/** 표시 순서: since(기념일) 먼저 날짜순 → until(다가오는 날) 날짜순 */
fun List<DdayRecord>.sortedForDisplay(): List<DdayRecord> {
    return sortedWith(
        compareBy<DdayRecord> { if (normalizeDdayMode(it.mode) == DDAY_MODE_SINCE) 0 else 1 }
            .thenBy { it.date }
    )
}
