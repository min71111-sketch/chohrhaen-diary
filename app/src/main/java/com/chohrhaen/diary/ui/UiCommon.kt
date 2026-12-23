package com.chohrhaen.diary.ui

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chohrhaen.diary.data.ColorPalette
import com.chohrhaen.diary.ui.theme.CardWhite
import com.chohrhaen.diary.ui.theme.DangerRed
import com.chohrhaen.diary.ui.theme.DialogWhite
import com.chohrhaen.diary.ui.theme.PinkSoft
import com.chohrhaen.diary.ui.theme.RoseAccent
import com.chohrhaen.diary.ui.theme.TextDark
import com.chohrhaen.diary.ui.theme.TextSoft
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

fun tagColor(tag: String): Color = Color(AndroidColor.parseColor(ColorPalette.tagColorHex(tag)))

fun tagBgColor(tag: String): Color = Color(AndroidColor.parseColor(ColorPalette.tagBgHex(tag)))

/** Saturated pill background color for an event (parsed from colorTag "태그|#RRGGBB" or legacy tag). */
fun pillColor(colorTag: String): Color = Color(AndroidColor.parseColor(ColorPalette.pillHex(colorTag)))

/** White/dark text color that keeps >= 4.5 contrast on the pill background. */
fun pillTextColor(colorTag: String): Color =
    Color(AndroidColor.parseColor(ColorPalette.textColorForHex(ColorPalette.pillHex(colorTag))))

fun parseDateOrNull(value: String): LocalDate? {
    return try {
        LocalDate.parse(value.trim())
    } catch (e: Exception) {
        null
    }
}

fun formatTimestamp(timestamp: Long): String {
    if (timestamp <= 0L) return ""
    return try {
        SimpleDateFormat("M월 d일 HH:mm", Locale.KOREA).format(Date(timestamp))
    } catch (e: Exception) {
        ""
    }
}

fun formatDateKo(dateStr: String): String {
    return try {
        val date = LocalDate.parse(dateStr)
        "${date.year}년 ${date.monthValue}월 ${date.dayOfMonth}일 (${weekdayKo(date)})"
    } catch (e: Exception) {
        dateStr
    }
}

fun weekdayKo(date: LocalDate): String {
    val names = listOf("일", "월", "화", "수", "목", "금", "토")
    return "${names[date.dayOfWeek.value % 7]}요일"
}

@Composable
fun TagBadge(tag: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(tagBgColor(tag))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = "${ColorPalette.emojiFor(tag)} ${ColorPalette.tagOf(tag)}",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = tagColor(tag)
        )
    }
}

@Composable
fun AuthorBadge(author: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(PinkSoft)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(text = "♥ $author", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = RoseAccent)
    }
}

@Composable
fun SampleBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xFFF3EEF0))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(text = "샘플", fontSize = 10.sp, color = TextSoft)
    }
}

@Composable
fun ChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectedBg: Color = PinkSoft,
    selectedText: Color = RoseAccent
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) selectedBg else Color(0xFFFFF7F9))
            .border(1.dp, if (selected) selectedText else Color(0xFFEADCE1), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = if (selected) selectedText else TextSoft,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
fun EmptyCard(message: String, emoji: String = "♡", modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth().padding(top = 12.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 26.dp, horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(text = emoji, fontSize = 26.sp)
            Text(text = message, fontSize = 13.sp, color = TextSoft, textAlign = TextAlign.Center, lineHeight = 19.sp)
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String = "삭제",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DialogWhite,
        shape = RoundedCornerShape(24.dp),
        title = { Text(text = title, fontWeight = FontWeight.Bold, color = TextDark, fontSize = 17.sp) },
        text = { Text(text = message, color = TextSoft, fontSize = 13.sp, lineHeight = 19.sp) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(text = confirmLabel, color = DangerRed, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "취소", color = TextSoft)
            }
        }
    )
}
