package com.chohrhaen.diary.data

object ColorPalette {
    fun tagColorHex(tag: String): String = when (tag) {
        "데이트" -> "#FF8FB1"
        "기념일" -> "#F06292"
        "여행" -> "#5FB7D4"
        "병원" -> "#5FAF7B"
        else -> "#9B7EDE"
    }

    fun tagBgHex(tag: String): String = when (tag) {
        "데이트" -> "#FFE4EC"
        "기념일" -> "#FFD6E2"
        "여행" -> "#E0F3FA"
        "병원" -> "#E3F4E8"
        else -> "#EFE8FF"
    }

    fun emojiFor(tag: String): String = when (tag) {
        "데이트" -> "💕"
        "기념일" -> "🎀"
        "여행" -> "✈️"
        "병원" -> "🏥"
        else -> "🌸"
    }
}
