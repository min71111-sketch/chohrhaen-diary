package com.chohrhaen.diary.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val CreamBg = Color(0xFFFFF9F5)

// v1.3.0: cards are slightly translucent so the optional in-app background photo
// (설정 → 앱 배경사진 ♥) peeks through dreamily behind every screen.
val CardWhite = Color(0xE9FFFCFA)
// Solid white for AlertDialogs (kept fully opaque for readability).
val DialogWhite = Color(0xFFFFFFFF)
val PinkPastel = Color(0xFFFF9EB5)
val RoseAccent = Color(0xFFF06292)
val PinkSoft = Color(0xFFFFE4EC)
val PeachSoft = Color(0xFFFFDCC8)
val LavenderSoft = Color(0xFFE9E0FF)
val MintSoft = Color(0xFFDDF3E9)
val SkySoft = Color(0xFFDFF2FA)
val TextDark = Color(0xFF4A3B42)
val TextSoft = Color(0xFF9A8A92)
val TextLight = Color(0xFFC4B5BB)
val LineColor = Color(0xFFF0E2E7)
val DangerRed = Color(0xFFD9534F)

private val ChohrhaenColorScheme = lightColorScheme(
    primary = RoseAccent,
    onPrimary = Color.White,
    primaryContainer = PinkSoft,
    onPrimaryContainer = TextDark,
    secondary = PinkPastel,
    onSecondary = Color.White,
    secondaryContainer = LavenderSoft,
    onSecondaryContainer = TextDark,
    tertiary = Color(0xFF8BB8E8),
    onTertiary = Color.White,
    background = CreamBg,
    onBackground = TextDark,
    surface = CardWhite,
    onSurface = TextDark,
    surfaceVariant = Color(0xFFFFF1F4),
    onSurfaceVariant = TextSoft,
    outline = LineColor,
    error = DangerRed
)

private val ChohrhaenTypography = Typography(
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp),
    labelSmall = TextStyle(fontSize = 11.sp)
)

@Composable
fun ChohrhaenTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ChohrhaenColorScheme,
        typography = ChohrhaenTypography,
        content = content
    )
}
