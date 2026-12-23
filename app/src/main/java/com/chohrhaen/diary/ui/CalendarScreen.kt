package com.chohrhaen.diary.ui

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chohrhaen.diary.data.AUTHOR_NAMES
import com.chohrhaen.diary.data.COLOR_TAGS
import com.chohrhaen.diary.data.ColorPalette
import com.chohrhaen.diary.data.DiaryEvent
import com.chohrhaen.diary.data.DiaryRepository
import com.chohrhaen.diary.data.SettingsStore
import com.chohrhaen.diary.ui.theme.CardWhite
import com.chohrhaen.diary.ui.theme.DangerRed
import com.chohrhaen.diary.ui.theme.PinkPastel
import com.chohrhaen.diary.ui.theme.PinkSoft
import com.chohrhaen.diary.ui.theme.RoseAccent
import com.chohrhaen.diary.ui.theme.TextDark
import com.chohrhaen.diary.ui.theme.TextLight
import com.chohrhaen.diary.ui.theme.TextSoft
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.UUID

@Composable
fun CalendarScreen(
    repo: DiaryRepository,
    modifier: Modifier = Modifier,
    addEventTrigger: Long = 0L,
    onAddEventHandled: () -> Unit = {}
) {
    val data by repo.data.collectAsState()
    val context = LocalContext.current
    val myNickname = remember { SettingsStore(context).load().myNickname }
    val today = remember { LocalDate.now() }

    var displayedMonth by remember { mutableStateOf(YearMonth.from(today)) }
    var selectedDate by remember { mutableStateOf(today) }
    var showEditor by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<DiaryEvent?>(null) }
    var deleteTarget by remember { mutableStateOf<DiaryEvent?>(null) }

    // 위젯의 플로팅 "+" 버튼으로 들어오면 바로 일정 추가 다이얼로그 열기
    LaunchedEffect(addEventTrigger) {
        if (addEventTrigger > 0L) {
            editingEvent = null
            showEditor = true
            onAddEventHandled()
        }
    }

    val eventsByDate = remember(data.events) {
        data.events.filter { !it.deleted }.groupBy { it.date }
    }
    val selectedEvents = eventsByDate[selectedDate.toString()].orEmpty().sortedBy { it.time }
    val upcoming = remember(data.events, today) {
        data.events.filter { !it.deleted && it.date >= today.toString() }
            .sortedWith(compareBy({ it.date }, { it.time }))
            .take(5)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "초르핸일기장", fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, color = RoseAccent)
                    Text(
                        text = "♥",
                        fontSize = 19.sp,
                        color = PinkPastel,
                        modifier = Modifier.padding(start = 2.dp, top = 2.dp)
                    )
                }
                Text(text = "우리 둘만의 소소한 기록 ♡", fontSize = 12.sp, color = TextSoft)
            }
            AuthorBadge(author = myNickname)
        }

        // Upcoming D-Day strip
        if (upcoming.isNotEmpty()) {
            Text(
                text = "다가오는 일정 ♥",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = TextSoft,
                modifier = Modifier.padding(top = 14.dp, bottom = 6.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                upcoming.forEach { event ->
                    val eventDate = parseDateOrNull(event.date)
                    if (eventDate != null) {
                        val dDay = ChronoUnit.DAYS.between(today, eventDate)
                        val dLabel = when (dDay) {
                            0L -> "D-DAY"
                            1L -> "D-1"
                            else -> "D-$dDay"
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(tagBgColor(event.colorTag))
                                .clickable {
                                    selectedDate = eventDate
                                    displayedMonth = YearMonth.from(eventDate)
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = dLabel,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = tagColor(event.colorTag)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = event.title,
                                fontSize = 12.sp,
                                color = TextDark,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Month navigator
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { displayedMonth = displayedMonth.minusMonths(1) }) {
                Icon(imageVector = Icons.Filled.KeyboardArrowLeft, contentDescription = "이전 달", tint = RoseAccent)
            }
            Text(
                text = "${displayedMonth.year}년 ${displayedMonth.monthValue}월",
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        displayedMonth = YearMonth.from(today)
                        selectedDate = today
                    }
                    .padding(vertical = 4.dp),
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = TextDark
            )
            IconButton(onClick = { displayedMonth = displayedMonth.plusMonths(1) }) {
                Icon(imageVector = Icons.Filled.KeyboardArrowRight, contentDescription = "다음 달", tint = RoseAccent)
            }
        }

        // Calendar card — Samsung Calendar style: adjacent month days dimmed + colored title pills
        Card(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = CardWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    val weekdays = listOf("일", "월", "화", "수", "목", "금", "토")
                    weekdays.forEachIndexed { index, label ->
                        Text(
                            text = label,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = when (index) {
                                0 -> RoseAccent
                                6 -> Color(0xFF7E9BD6)
                                else -> TextSoft
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))

                val firstOfMonth = displayedMonth.atDay(1)
                val startOffset = firstOfMonth.dayOfWeek.value % 7
                val daysInMonth = displayedMonth.lengthOfMonth()
                val prevMonth = displayedMonth.minusMonths(1)
                val nextMonth = displayedMonth.plusMonths(1)
                val weekRows = if (startOffset + daysInMonth <= 35) 5 else 6

                for (week in 0 until weekRows) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        for (dow in 0 until 7) {
                            val cellIndex = week * 7 + dow
                            val dayNum = cellIndex - startOffset + 1
                            val date: LocalDate? = when {
                                dayNum in 1..daysInMonth -> displayedMonth.atDay(dayNum)
                                dayNum < 1 -> {
                                    val d = prevMonth.lengthOfMonth() + dayNum
                                    if (d >= 1) prevMonth.atDay(d) else null
                                }
                                else -> {
                                    val d = dayNum - daysInMonth
                                    if (d <= nextMonth.lengthOfMonth()) nextMonth.atDay(d) else null
                                }
                            }
                            Box(
                                modifier = Modifier.weight(1f).height(64.dp),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                if (date != null) {
                                    val dimmed = date.monthValue != displayedMonth.monthValue || date.year != displayedMonth.year
                                    DayCell(
                                        date = date,
                                        isToday = date == today,
                                        isSelected = date == selectedDate,
                                        dimmed = dimmed,
                                        events = eventsByDate[date.toString()].orEmpty(),
                                        onClick = {
                                            selectedDate = date
                                            if (dimmed) displayedMonth = YearMonth.from(date)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Selected date header
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${selectedDate.monthValue}월 ${selectedDate.dayOfMonth}일 ${weekdayKo(selectedDate)}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = TextDark
                )
                Text(
                    text = if (selectedDate == today) "오늘의 일정 ♥" else "이 날의 일정",
                    fontSize = 11.sp,
                    color = TextSoft
                )
            }
            Button(
                onClick = {
                    editingEvent = null
                    showEditor = true
                },
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = RoseAccent, contentColor = Color.White),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(imageVector = Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = "일정 추가", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (selectedEvents.isEmpty()) {
            EmptyCard(message = "이 날은 아직 일정이 없어요.\n소소한 약속도 좋아요 ♡")
        } else {
            selectedEvents.forEach { event ->
                EventCard(
                    event = event,
                    onEdit = {
                        editingEvent = event
                        showEditor = true
                    },
                    onDelete = { deleteTarget = event }
                )
            }
        }
        Spacer(modifier = Modifier.height(28.dp))
    }

    if (showEditor) {
        EventEditorDialog(
            initial = editingEvent,
            defaultDate = selectedDate,
            myNickname = myNickname,
            onDismiss = { showEditor = false },
            onSave = { event -> repo.saveEvent(originalId = editingEvent?.id, event = event) }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDialog(
            title = "일정을 지울까요?",
            message = "‘${target.title}’ 일정이 삭제되고, 연결된 두 분의 휴대폰에서도 곧 사라져요.",
            onConfirm = {
                repo.deleteEvent(target.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    isToday: Boolean,
    isSelected: Boolean,
    dimmed: Boolean,
    events: List<DiaryEvent>,
    onClick: () -> Unit
) {
    val dow = date.dayOfWeek.value % 7
    val dayTextColor = when {
        isToday -> Color.White
        dow == 0 -> RoseAccent
        dow == 6 -> Color(0xFF7E9BD6)
        else -> TextDark
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isSelected && !isToday) PinkSoft.copy(alpha = 0.5f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 1.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(if (isToday) RoseAccent else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = date.dayOfMonth.toString(),
                fontSize = 13.sp,
                fontWeight = if (isToday || isSelected) FontWeight.ExtraBold else FontWeight.Normal,
                color = if (dimmed) TextLight else dayTextColor
            )
        }

        val sorted = remember(events) { events.sortedBy { it.time } }
        if (sorted.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 1.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                EventPill(event = sorted[0], muted = dimmed)
                if (sorted.size == 2) {
                    EventPill(event = sorted[1], muted = dimmed)
                } else if (sorted.size > 2) {
                    MorePill(count = sorted.size - 1)
                }
            }
        }
    }
}

@Composable
private fun EventPill(event: DiaryEvent, muted: Boolean = false) {
    val bg = pillColor(event.colorTag)
    val textColor = pillTextColor(event.colorTag)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(if (muted) bg.copy(alpha = 0.62f) else bg)
            .padding(horizontal = 3.dp, vertical = 1.5.dp)
    ) {
        Text(
            text = event.title,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 11.sp
        )
    }
}

@Composable
private fun MorePill(count: Int) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF6E787F))
            .padding(horizontal = 3.dp, vertical = 1.5.dp)
    ) {
        Text(
            text = "+$count",
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            lineHeight = 11.sp
        )
    }
}

@Composable
private fun EventCard(event: DiaryEvent, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(pillColor(event.colorTag))
            )
            Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TagBadge(tag = event.colorTag)
                    if (event.time.isNotBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "🕒 ${event.time}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    if (event.isSample) {
                        SampleBadge()
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    AuthorBadge(author = event.author)
                }
                Text(
                    text = event.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = TextDark,
                    modifier = Modifier.padding(top = 6.dp)
                )
                if (event.memo.isNotBlank()) {
                    Text(
                        text = event.memo,
                        fontSize = 12.sp,
                        color = TextSoft,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onEdit, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                        Text(text = "수정", fontSize = 12.sp, color = RoseAccent, fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = onDelete, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                        Text(text = "삭제", fontSize = 12.sp, color = DangerRed, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun EventEditorDialog(
    initial: DiaryEvent?,
    defaultDate: LocalDate,
    myNickname: String,
    onDismiss: () -> Unit,
    onSave: (DiaryEvent) -> Unit
) {
    val initialParsed = remember(initial) { ColorPalette.parseColorTag(initial?.colorTag) }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var dateText by remember { mutableStateOf(initial?.date ?: defaultDate.toString()) }
    var timeText by remember { mutableStateOf(initial?.time ?: "") }
    var selectedTag by remember { mutableStateOf(if (initial == null) COLOR_TAGS.first() else initialParsed.tag) }
    var selectedHex by remember {
        mutableStateOf(if (initial == null) ColorPalette.defaultHexForTag(COLOR_TAGS.first()) else initialParsed.hex)
    }
    var colorTouched by remember { mutableStateOf(false) }
    var memo by remember { mutableStateOf(initial?.memo ?: "") }
    var author by remember { mutableStateOf(initial?.author ?: myNickname) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val saveAction: () -> Unit = {
        val trimmedTitle = title.trim()
        val parsedDate = parseDateOrNull(dateText)
        val trimmedTime = timeText.trim()
        val timeOk = trimmedTime.isEmpty() || Regex("^([01]?\\d|2[0-3]):[0-5]\\d$").matches(trimmedTime)
        when {
            trimmedTitle.isEmpty() -> errorMessage = "제목을 입력해 주세요 ♡"
            parsedDate == null -> errorMessage = "날짜를 YYYY-MM-DD 형식으로 입력해 주세요 (예: 2026-12-25)"
            !timeOk -> errorMessage = "시간은 HH:mm 형식으로 입력해 주세요 (예: 18:00)"
            else -> {
                val normalizedTime = if (trimmedTime.isEmpty()) {
                    ""
                } else {
                    val parts = trimmedTime.split(":")
                    "%02d:%s".format(parts[0].toInt(), parts[1])
                }
                val saved = DiaryEvent(
                    id = initial?.id ?: UUID.randomUUID().toString(),
                    title = trimmedTitle,
                    date = parsedDate!!.toString(),
                    time = normalizedTime,
                    colorTag = ColorPalette.encodeColorTag(selectedTag, selectedHex),
                    memo = memo.trim(),
                    author = author
                )
                onSave(saved)
                onDismiss()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardWhite,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = if (initial == null) "일정 추가 ♥" else "일정 수정 ♥",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = RoseAccent
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("제목") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it },
                    label = { Text("날짜 (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = timeText,
                    onValueChange = { timeText = it },
                    label = { Text("시간 (HH:mm, 비워도 돼요)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(text = "컬러 태그", fontSize = 12.sp, color = TextSoft)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    COLOR_TAGS.forEach { tag ->
                        ChoiceChip(
                            label = "${ColorPalette.emojiFor(tag)} $tag",
                            selected = selectedTag == tag,
                            onClick = {
                                selectedTag = tag
                                if (!colorTouched) selectedHex = ColorPalette.defaultHexForTag(tag)
                            },
                            selectedBg = tagBgColor(tag),
                            selectedText = tagColor(tag)
                        )
                    }
                }

                Text(text = "텍스트 배경색 (8가지)", fontSize = 12.sp, color = TextSoft)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ColorPalette.EVENT_COLORS.forEach { color ->
                        val selected = selectedHex.equals(color.hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(AndroidColor.parseColor(color.hex)))
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) TextDark else Color(0x33FFFFFF),
                                    shape = CircleShape
                                )
                                .clickable {
                                    selectedHex = color.hex
                                    colorTouched = true
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Text(
                                    text = "✓",
                                    color = Color(AndroidColor.parseColor(ColorPalette.textColorForHex(color.hex))),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFF8F2F4))
                        .padding(10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(AndroidColor.parseColor(selectedHex)))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = title.trim().ifBlank { "일정 제목 미리보기" },
                            color = Color(AndroidColor.parseColor(ColorPalette.textColorForHex(selectedHex))),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 13.sp
                        )
                    }
                }

                Text(text = "작성자", fontSize = 12.sp, color = TextSoft)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AUTHOR_NAMES.forEach { name ->
                        ChoiceChip(
                            label = "♥ $name",
                            selected = author == name,
                            onClick = { author = name }
                        )
                    }
                }
                OutlinedTextField(
                    value = memo,
                    onValueChange = { memo = it },
                    label = { Text("메모 (선택)") },
                    modifier = Modifier.fillMaxWidth().height(110.dp)
                )
                if (errorMessage != null) {
                    Text(
                        text = errorMessage ?: "",
                        fontSize = 11.sp,
                        color = DangerRed
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = saveAction) {
                Text(text = "저장", color = RoseAccent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "취소", color = TextSoft)
            }
        }
    )
}
