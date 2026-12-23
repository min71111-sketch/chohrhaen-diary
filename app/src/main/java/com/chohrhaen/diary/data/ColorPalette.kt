package com.chohrhaen.diary.data

import java.time.LocalDate

/** 8 selectable event pill colors (white text contrast >= 4.5 on every color). */
data class EventColor(
    val key: String,
    val label: String,
    val hex: String,
    val drawableName: String
)

/**
 * Result of parsing the single Supabase `color_tag` text column.
 * Format written by v1.2.0: "태그|#RRGGBB" (e.g. "데이트|#D8356C").
 * v1.5.0 multi-day extension: "태그|#RRGGBB|YYYY-MM-DD" (end date, only when it differs from start).
 * Also accepts a bare hex "#RRGGBB", a palette key ("pink"), and the legacy
 * Korean tags ("데이트"/"기념일"/"여행"/"병원"/"일상") — zero SQL migration!
 */
data class ParsedColorTag(
    val tag: String,
    val hex: String,
    val colorKey: String,
    val endDate: String? = null
)

object ColorPalette {
    const val DEFAULT_TAG = "일상"
    const val WHITE_HEX = "#FFFFFF"
    const val DARK_TEXT_HEX = "#1F1B22"

    val EVENT_COLORS: List<EventColor> = listOf(
        EventColor("green", "초록", "#208658", "widget_pill_green"),
        EventColor("pink", "핑크", "#D8356C", "widget_pill_pink"),
        EventColor("coral", "코랄", "#D04549", "widget_pill_coral"),
        EventColor("blue", "파랑", "#2C77CF", "widget_pill_blue"),
        EventColor("purple", "보라", "#815DE5", "widget_pill_purple"),
        EventColor("orange", "주황", "#B05D14", "widget_pill_orange"),
        EventColor("teal", "민트", "#298281", "widget_pill_teal"),
        EventColor("gray", "회색", "#6E787F", "widget_pill_gray")
    )

    val DEFAULT_HEX: String = EVENT_COLORS.first { it.key == "purple" }.hex

    private val TAG_DEFAULT_KEY: Map<String, String> = mapOf(
        "데이트" to "pink",
        "기념일" to "coral",
        "여행" to "blue",
        "병원" to "green",
        "일상" to "purple"
    )

    private val LEGACY_TAG_ACCENTS: Map<String, String> = mapOf(
        "데이트" to "#FF8FB1",
        "기념일" to "#F06292",
        "여행" to "#5FB7D4",
        "병원" to "#5FAF7B",
        "일상" to "#9B7EDE"
    )

    private val LEGACY_TAG_BGS: Map<String, String> = mapOf(
        "데이트" to "#FFE4EC",
        "기념일" to "#FFD6E2",
        "여행" to "#E0F3FA",
        "병원" to "#E3F4E8",
        "일상" to "#EFE8FF"
    )

    private val HEX_REGEX = Regex("^#?[0-9A-Fa-f]{6}$")
    private val ISO_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    fun colorByKey(key: String): EventColor =
        EVENT_COLORS.firstOrNull { it.key == key } ?: EVENT_COLORS.first { it.key == "purple" }

    fun colorByHex(hex: String): EventColor {
        val normalized = normalizeHex(hex) ?: return colorByKey("purple")
        EVENT_COLORS.firstOrNull { it.hex.equals(normalized, ignoreCase = true) }?.let { return it }
        // Closest palette color by RGB distance
        val (r, g, b) = rgbOf(normalized)
        return EVENT_COLORS.minByOrNull { c ->
            val (cr, cg, cb) = rgbOf(c.hex)
            val dr = r - cr
            val dg = g - cg
            val db = b - cb
            dr * dr + dg * dg + db * db
        } ?: colorByKey("purple")
    }

    fun defaultHexForTag(tag: String): String {
        val key = TAG_DEFAULT_KEY[tag] ?: return DEFAULT_HEX
        return colorByKey(key).hex
    }

    fun normalizeHex(value: String?): String? {
        val trimmed = value?.trim().orEmpty()
        if (!HEX_REGEX.matches(trimmed)) return null
        val digits = trimmed.removePrefix("#").uppercase()
        return "#$digits"
    }

    /** Normalizes an ISO `YYYY-MM-DD` string (returns null for invalid dates). */
    fun normalizeIsoDate(value: String?): String? {
        val trimmed = value?.trim().orEmpty()
        if (!ISO_DATE_REGEX.matches(trimmed)) return null
        return try {
            LocalDate.parse(trimmed).toString()
        } catch (_: Exception) {
            null
        }
    }

    /** Parses any stored `color_tag` value into (tag, hex, palette key, optional endDate). */
    fun parseColorTag(raw: String?): ParsedColorTag {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) {
            return ParsedColorTag(DEFAULT_TAG, DEFAULT_HEX, "purple", null)
        }
        if (value.contains("|")) {
            val pieces = value.split("|")
            val tag = pieces.getOrNull(0)?.trim().let { if (it in TAG_DEFAULT_KEY) it else DEFAULT_TAG }
            val hex = normalizeHex(pieces.getOrNull(1)) ?: defaultHexForTag(tag)
            val endDate = normalizeIsoDate(pieces.getOrNull(2))
            return ParsedColorTag(tag, hex, colorByHex(hex).key, endDate)
        }
        normalizeHex(value)?.let { hex ->
            return ParsedColorTag(DEFAULT_TAG, hex, colorByHex(hex).key, null)
        }
        val lower = value.lowercase()
        if (EVENT_COLORS.any { it.key == lower }) {
            val color = colorByKey(lower)
            return ParsedColorTag(DEFAULT_TAG, color.hex, color.key, null)
        }
        if (value in TAG_DEFAULT_KEY) {
            val hex = defaultHexForTag(value)
            return ParsedColorTag(value, hex, colorByHex(hex).key, null)
        }
        return ParsedColorTag(DEFAULT_TAG, DEFAULT_HEX, "purple", null)
    }

    /**
     * "태그|#RRGGBB" (single day) or "태그|#RRGGBB|YYYY-MM-DD" (multi-day end date) —
     * the only place the pill color + end date are stored (existing color_tag column, zero SQL change).
     */
    fun encodeColorTag(tag: String, hex: String, endDate: String? = null): String {
        val safeTag = tag.trim().ifBlank { DEFAULT_TAG }
        val safeHex = normalizeHex(hex) ?: DEFAULT_HEX
        val safeEnd = normalizeIsoDate(endDate)
        return if (safeEnd != null) "$safeTag|$safeHex|$safeEnd" else "$safeTag|$safeHex"
    }

    /** End date stored in the third color_tag segment, or null for single-day/legacy values. */
    fun endDateOf(raw: String?): String? = parseColorTag(raw).endDate

    fun pillHex(raw: String?): String = parseColorTag(raw).hex

    fun pillDrawableName(raw: String?): String {
        val hex = pillHex(raw)
        return "widget_pill_${colorByHex(hex).key}"
    }

    fun tagOf(raw: String?): String = parseColorTag(raw).tag

    /** White text on every palette color; falls back to dark ink when a stored hex is too light. */
    fun textColorForHex(hex: String?): String {
        val normalized = normalizeHex(hex) ?: return WHITE_HEX
        val luminance = relativeLuminance(normalized)
        val contrastWhite = 1.05f / (luminance + 0.05f)
        return if (contrastWhite >= 4.0f) WHITE_HEX else DARK_TEXT_HEX
    }

    private fun relativeLuminance(hex: String): Float {
        val (r, g, b) = rgbOf(hex)
        fun channel(c: Int): Float {
            val v = c / 255f
            return if (v <= 0.04045f) v / 12.92f else Math.pow(((v + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
        }
        return 0.2126f * channel(r) + 0.7152f * channel(g) + 0.0722f * channel(b)
    }

    private fun rgbOf(hex: String): Triple<Int, Int, Int> {
        val h = hex.removePrefix("#")
        val r = h.substring(0, 2).toInt(16)
        val g = h.substring(2, 4).toInt(16)
        val b = h.substring(4, 6).toInt(16)
        return Triple(r, g, b)
    }

    // ---- Legacy pastel helpers (event cards, chips, badges) — parse the tag part first ----

    fun tagColorHex(tag: String): String {
        val parsedTag = tagOf(tag)
        return LEGACY_TAG_ACCENTS[parsedTag] ?: "#9B7EDE"
    }

    fun tagBgHex(tag: String): String {
        val parsedTag = tagOf(tag)
        return LEGACY_TAG_BGS[parsedTag] ?: "#EFE8FF"
    }

    fun emojiFor(tag: String): String = when (tagOf(tag)) {
        "데이트" -> "💕"
        "기념일" -> "🎀"
        "여행" -> "✈️"
        "병원" -> "🏥"
        else -> "🌸"
    }
}
