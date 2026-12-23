package com.chohrhaen.diary.ui

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.chohrhaen.diary.data.AUTHOR_NAMES
import com.chohrhaen.diary.data.COLOR_TAGS
import com.chohrhaen.diary.data.ColorPalette
import com.chohrhaen.diary.data.DayOccurrence
import com.chohrhaen.diary.data.DDAY_EMOJIS
import com.chohrhaen.diary.data.DDAY_MODE_SINCE
import com.chohrhaen.diary.data.DDAY_MODE_UNTIL
import com.chohrhaen.diary.data.DdayRecord
import com.chohrhaen.diary.data.DiaryEvent
import com.chohrhaen.diary.data.DiaryRepository
import com.chohrhaen.diary.data.KoreanHolidays
import com.chohrhaen.diary.data.MemoNote
import com.chohrhaen.diary.data.ReminderStore
import com.chohrhaen.diary.data.SettingsStore
import com.chohrhaen.diary.data.SpanPosition
import com.chohrhaen.diary.data.ddayBadge
import com.chohrhaen.diary.data.endDateOrStart
import com.chohrhaen.diary.data.expandEventsByDate
import com.chohrhaen.diary.data.isDday
import com.chohrhaen.diary.data.multiDaySummaryBadge
import com.chohrhaen.diary.data.newDdayId
import com.chohrhaen.diary.data.rangeBadge
import com.chohrhaen.diary.data.normalizeDdayMode
import com.chohrhaen.diary.data.parseDdayDate
import com.chohrhaen.diary.data.toDdayOrNull
import com.chohrhaen.diary.data.toMemo
import com.chohrhaen.diary.reminder.EventReminderReceiver
import com.chohrhaen.diary.reminder.ReminderScheduler
import com.chohrhaen.diary.ui.theme.CardWhite
import com.chohrhaen.diary.ui.theme.DangerRed
import com.chohrhaen.diary.ui.theme.DialogWhite
import com.chohrhaen.diary.ui.theme.PinkPastel
import com.chohrhaen.diary.ui.theme.PinkSoft
import com.chohrhaen.diary.ui.theme.RoseAccent
import com.chohrhaen.diary.ui.theme.TextDark
import com.chohrhaen.diary.ui.theme.TextLight
import com.chohrhaen.diary.ui.theme.TextSoft
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.UUID

private val HolidayRed = Color(0xFFD9405C)

@Composable
fun CalendarScreen(
    repo: DiaryRepository,
    modifier: Modifier = Modifier,
    addEventTrigger: Long = 0L,
    onAddEventHandled: () -> Unit = {},
    onOpenMiniPhotos: () -> Unit = {}
) {
    val data by repo.data.collectAsState()
    val context = LocalContext.current
    val myNickname = remember { SettingsStore(context).load().myNickname }
    val miniSlots = rememberMiniPhotoDisplay(context, data)
    val reminderStore = remember { ReminderStore(context) }
    val today = remember { LocalDate.now() }

    var displayedMonth by remember { mutableStateOf(YearMonth.from(today)) }
    var selectedDate by remember { mutableStateOf(today) }
    var showEditor by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<DiaryEvent?>(null) }
    var deleteTarget by remember { mutableStateOf<DiaryEvent?>(null) }

    // v1.3.0: D-Day editor state
    var showDdayEditor by remember { mutableStateOf(false) }
    var editingDdayId by remember { mutableStateOf<String?>(null) }
    var editingDdayRecord by remember { mutableStateOf<DdayRecord?>(null) }

    // v1.3.0: notification permission (Android 13+)
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                try {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } catch (_: Exception) {
                }
            }
        }
    }

    // 위젯의 플로팅 "+" 버튼으로 들어오면 바로 일정 추가 다이얼로그 열기
    LaunchedEffect(addEventTrigger) {
        if (addEventTrigger > 0L) {
            editingEvent = null
            showEditor = true
            onAddEventHandled()
        }
    }

    // v1.5.0: multi-day events are expanded onto every day from start through end.
    val eventsByDate = remember(data.events) { expandEventsByDate(data.events) }
    val selectedOccurrences = eventsByDate[selectedDate.toString()].orEmpty()
    val upcoming = remember(data.events, today) {
        data.events.filter { !it.deleted && it.endDateOrStart() >= today.toString() }
            .sortedWith(compareBy({ it.date }, { it.time }))
            .take(5)
    }

    // v1.3.0: D-Day records live in the memos table with title "__DDAY__"
    val ddays: List<Pair<String, DdayRecord>> = remember(data.memos) {
        data.memos.filter { !it.deleted && it.isDday() }
            .mapNotNull { memo -> memo.toDdayOrNull()?.let { memo.id to it } }
            .sortedWith(
                compareBy(
                    { if (normalizeDdayMode(it.second.mode) == DDAY_MODE_SINCE) 0 else 1 },
                    { it.second.date }
                )
            )
    }

    val selectedHoliday = KoreanHolidays.nameFor(selectedDate.toString())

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
            // v1.4.0: 미니 커플 사진 ♥ — 겹친 동그라미 두 장 (탭하면 설정 → 미니 커플 사진)
            MiniCoupleAvatars(
                slots = miniSlots,
                avatarSize = 34.dp,
                modifier = Modifier.padding(end = 10.dp),
                onClick = onOpenMiniPhotos
            )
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

        // v1.3.0: D-Day banner strip (♥ 사귄 날 +1545일 · 💍 결혼기념일 +425일 … + 디데이)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // v1.4.0: 디데이 줄 옆 미니 커플 사진 배지 ♥ (탭하면 설정 → 미니 커플 사진)
            // 설정에서 ‘표시 안 함’을 끄거나 자리가 비어 있으면 숨겨져요
            val ddayMini = miniSlots.getOrNull(2)
            if (ddayMini != null && ddayMini.visible) {
                MiniPhotoCircle(
                    file = ddayMini.file,
                    size = 30.dp,
                    seed = 2,
                    modifier = Modifier.clickable(onClick = onOpenMiniPhotos)
                )
            }
            ddays.forEach { (memoId, record) ->
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFFFFE4EC), Color(0xFFE9E0FF))
                            )
                        )
                        .border(1.dp, Color(0x33F06292), RoundedCornerShape(50))
                        .clickable {
                            editingDdayId = memoId
                            editingDdayRecord = record
                            showDdayEditor = true
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = record.emoji.ifBlank { "♥" }, fontSize = 12.sp)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = record.label,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = record.ddayBadge(today),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = RoseAccent
                    )
                }
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFFFFF7F9))
                    .border(1.dp, Color(0x66F06292), RoundedCornerShape(50))
                    .clickable {
                        editingDdayId = null
                        editingDdayRecord = null
                        showDdayEditor = true
                    }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "＋ 디데이", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = RoseAccent)
            }
        }

        // Upcoming events strip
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
                        val ongoing = event.date < today.toString() && event.endDateOrStart() >= today.toString()
                        val dLabel = when {
                            ongoing -> "진행 중"
                            dDay == 0L -> "D-DAY"
                            dDay == 1L -> "D-1"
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
                            val chipRange = event.rangeBadge()
                            if (chipRange != null) {
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = chipRange,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = tagColor(event.colorTag),
                                    maxLines = 1
                                )
                            }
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

        // Calendar card — Samsung Calendar style: adjacent month days dimmed + colored title pills + holidays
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
                                modifier = Modifier.weight(1f).height(74.dp),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                if (date != null) {
                                    val dimmed = date.monthValue != displayedMonth.monthValue || date.year != displayedMonth.year
                                    DayCell(
                                        date = date,
                                        isToday = date == today,
                                        isSelected = date == selectedDate,
                                        dimmed = dimmed,
                                        occurrences = eventsByDate[date.toString()].orEmpty(),
                                        holidayName = KoreanHolidays.nameFor(date.toString()),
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
                    text = if (selectedHoliday != null) {
                        "$selectedHoliday · " + if (selectedDate == today) "오늘의 일정 ♥" else "이 날의 일정"
                    } else {
                        if (selectedDate == today) "오늘의 일정 ♥" else "이 날의 일정"
                    },
                    fontSize = 11.sp,
                    color = if (selectedHoliday != null) HolidayRed else TextSoft,
                    fontWeight = if (selectedHoliday != null) FontWeight.Bold else FontWeight.Normal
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

        if (selectedOccurrences.isEmpty()) {
            EmptyCard(message = "이 날은 아직 일정이 없어요.\n소소한 약속도 좋아요 ♡")
        } else {
            selectedOccurrences.forEach { occurrence ->
                val event = occurrence.event
                EventCard(
                    event = event,
                    rangeText = event.rangeBadge(),
                    reminderLabel = reminderStore.get(event.id)?.let { ReminderStore.labelFor(it) },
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
            initialReminder = editingEvent?.let { reminderStore.get(it.id) },
            onDismiss = { showEditor = false },
            onSave = { event, reminderOffset ->
                val originalId = editingEvent?.id
                val savedId = repo.saveEvent(originalId = originalId, event = event)
                if (originalId != null && originalId != savedId) {
                    reminderStore.remove(originalId)
                    ReminderScheduler.cancel(context, originalId)
                }
                if (reminderOffset >= 0) {
                    reminderStore.set(savedId, reminderOffset)
                    val savedEvent = repo.snapshot().events.firstOrNull { it.id == savedId }
                    if (savedEvent != null) {
                        ReminderScheduler.schedule(context, savedEvent, reminderOffset)
                    }
                    EventReminderReceiver.ensureChannel(context)
                    requestNotificationPermissionIfNeeded()
                } else {
                    reminderStore.remove(savedId)
                    ReminderScheduler.cancel(context, savedId)
                }
            }
        )
    }

    if (showDdayEditor) {
        DdayEditorDialog(
            initial = editingDdayRecord,
            today = today,
            onDismiss = { showDdayEditor = false },
            onSave = { record ->
                val memoId = editingDdayId ?: newDdayId()
                val memo = record.toMemo(id = memoId, author = myNickname, updatedAt = System.currentTimeMillis())
                repo.saveMemo(originalId = editingDdayId, memo = memo)
            },
            onDelete = if (editingDdayId != null) {
                {
                    val id = editingDdayId
                    if (id != null) repo.deleteMemo(id)
                }
            } else {
                null
            }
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
    occurrences: List<DayOccurrence>,
    holidayName: String?,
    onClick: () -> Unit
) {
    val dow = date.dayOfWeek.value % 7
    val dayTextColor = when {
        isToday -> Color.White
        holidayName != null -> HolidayRed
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
            .padding(horizontal = 0.dp),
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
                fontWeight = if (isToday || isSelected || holidayName != null) FontWeight.ExtraBold else FontWeight.Normal,
                color = if (dimmed) TextLight else dayTextColor
            )
        }

        // v1.3.0: 공휴일·대체공휴일 짧은 이름 (red/rose)
        if (holidayName != null) {
            Text(
                text = holidayName,
                modifier = Modifier.fillMaxWidth().padding(top = 0.dp),
                fontSize = 7.5.sp,
                lineHeight = 9.sp,
                fontWeight = FontWeight.Bold,
                color = if (dimmed) TextLight else HolidayRed,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }

        // v1.5.0: multi-day events show a continuous connected bar across every covered day
        if (occurrences.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 1.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                EventPill(occurrence = occurrences[0], muted = dimmed)
                if (occurrences.size == 2) {
                    EventPill(occurrence = occurrences[1], muted = dimmed)
                } else if (occurrences.size > 2) {
                    MorePill(count = occurrences.size - 1)
                }
            }
        }
    }
}

@Composable
private fun EventPill(occurrence: DayOccurrence, muted: Boolean = false) {
    val event = occurrence.event
    val bg = pillColor(event.colorTag)
    val textColor = pillTextColor(event.colorTag)
    // Continuous bar: rounded left on start day, flat middle edges, rounded right on end day
    val shape = when (occurrence.position) {
        SpanPosition.SINGLE -> RoundedCornerShape(4.dp)
        SpanPosition.START -> RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp)
        SpanPosition.MIDDLE -> RoundedCornerShape(0.dp)
        SpanPosition.END -> RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)
    }
    val inset = if (occurrence.position == SpanPosition.SINGLE) Modifier.padding(horizontal = 1.dp) else Modifier
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(inset)
            .clip(shape)
            .background(if (muted) bg.copy(alpha = 0.62f) else bg)
            .padding(horizontal = 1.dp, vertical = 1.5.dp)
    ) {
        Text(
            text = event.title,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 11.sp,
            letterSpacing = (-0.2).sp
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
private fun EventCard(
    event: DiaryEvent,
    rangeText: String? = null,
    reminderLabel: String? = null,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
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
                    if (!reminderLabel.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "🔔 $reminderLabel",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = RoseAccent
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    if (event.isSample) {
                        SampleBadge()
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    AuthorBadge(author = event.author)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = event.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = TextDark,
                        modifier = Modifier.weight(1f)
                    )
                    // v1.5.0: multi-day badge next to the title — e.g. "1/21 ~ 1/24 (4일)"
                    if (!rangeText.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(tagBgColor(event.colorTag))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "🗓 $rangeText",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = tagColor(event.colorTag),
                                maxLines = 1
                            )
                        }
                    }
                }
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
private fun PickerField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    placeholderColor: Boolean = false,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .border(1.dp, Color(0xFFD9C8CE), RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(text = label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TextSoft)
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = if (placeholderColor) TextSoft else TextDark,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun datePickerLabel(date: LocalDate): String {
    val weekdays = listOf("일", "월", "화", "수", "목", "금", "토")
    return "%d.%02d.%02d (%s)".format(
        date.year, date.monthValue, date.dayOfMonth, weekdays[date.dayOfWeek.value % 7]
    )
}

private fun parseTimeOrNull(text: String?): LocalTime? {
    val value = text?.trim().orEmpty()
    if (value.isEmpty()) return null
    val match = Regex("^([01]?\\d|2[0-3]):([0-5]\\d)$").find(value) ?: return null
    val hour = match.groupValues[1].toIntOrNull() ?: return null
    val minute = match.groupValues[2].toIntOrNull() ?: return null
    return try {
        LocalTime.of(hour, minute)
    } catch (_: Exception) {
        null
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EventEditorDialog(
    initial: DiaryEvent?,
    defaultDate: LocalDate,
    myNickname: String,
    initialReminder: Int? = null,
    onDismiss: () -> Unit,
    onSave: (DiaryEvent, Int) -> Unit
) {
    val context = LocalContext.current
    val initialParsed = remember(initial) { ColorPalette.parseColorTag(initial?.colorTag) }
    val initialStart = remember(initial, defaultDate) {
        parseDateOrNull(initial?.date ?: defaultDate.toString()) ?: defaultDate
    }
    val initialEnd = remember(initial, initialStart) {
        val fromTag = initial?.let { parseDateOrNull(it.endDateOrStart()) } ?: initialStart
        if (fromTag.isBefore(initialStart)) initialStart else fromTag
    }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var startDate by remember { mutableStateOf(initialStart) }
    var endDate by remember { mutableStateOf(initialEnd) }
    var timeText by remember { mutableStateOf(initial?.time ?: "") }
    var selectedTag by remember { mutableStateOf(if (initial == null) COLOR_TAGS.first() else initialParsed.tag) }
    var selectedHex by remember {
        mutableStateOf(if (initial == null) ColorPalette.defaultHexForTag(COLOR_TAGS.first()) else initialParsed.hex)
    }
    var colorTouched by remember { mutableStateOf(false) }
    var memo by remember { mutableStateOf(initial?.memo ?: "") }
    var author by remember { mutableStateOf(initial?.author ?: myNickname) }
    var reminderOffset by remember { mutableStateOf(initialReminder ?: ReminderStore.OFFSET_NONE) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // v1.5.0: 시작일을 종료일보다 뒤로 옮기면 종료일이 자동으로 따라옵니다.
    fun applyStartDate(picked: LocalDate) {
        startDate = picked
        if (endDate.isBefore(picked)) endDate = picked
    }

    fun applyEndDate(picked: LocalDate) {
        endDate = if (picked.isBefore(startDate)) startDate else picked
    }

    val spanSummary = multiDaySummaryBadge(startDate, endDate)

    val saveAction: () -> Unit = {
        val trimmedTitle = title.trim()
        when {
            trimmedTitle.isEmpty() -> errorMessage = "제목을 입력해 주세요 ♡"
            else -> {
                // v1.5.0: multi-day end date goes into the 3rd color_tag segment (zero SQL change)
                val endForTag = if (endDate.isAfter(startDate)) endDate.toString() else null
                val saved = DiaryEvent(
                    id = initial?.id ?: UUID.randomUUID().toString(),
                    title = trimmedTitle,
                    date = startDate.toString(),
                    time = timeText.trim(),
                    colorTag = ColorPalette.encodeColorTag(selectedTag, selectedHex, endForTag),
                    memo = memo.trim(),
                    author = author
                )
                onSave(saved, reminderOffset)
                onDismiss()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DialogWhite,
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

                // v1.5.0: 시작일 · 종료일 — 탭하면 네이티브 DatePickerDialog
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PickerField(
                        label = "시작일",
                        value = datePickerLabel(startDate),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            DatePickerDialog(
                                context,
                                { _, year, month, dayOfMonth ->
                                    applyStartDate(LocalDate.of(year, month + 1, dayOfMonth))
                                },
                                startDate.year,
                                startDate.monthValue - 1,
                                startDate.dayOfMonth
                            ).show()
                        }
                    )
                    PickerField(
                        label = "종료일",
                        value = datePickerLabel(endDate),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            DatePickerDialog(
                                context,
                                { _, year, month, dayOfMonth ->
                                    applyEndDate(LocalDate.of(year, month + 1, dayOfMonth))
                                },
                                endDate.year,
                                endDate.monthValue - 1,
                                endDate.dayOfMonth
                            ).show()
                        }
                    )
                }

                // 빠른 기간 선택: 당일 / +1일 / +2일 / +3일
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0, 1, 2, 3).forEach { extra ->
                        val target = startDate.plusDays(extra.toLong())
                        ChoiceChip(
                            label = if (extra == 0) "당일" else "+${extra}일",
                            selected = endDate == target,
                            onClick = { endDate = target }
                        )
                    }
                }

                if (spanSummary != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(50))
                            .background(Brush.horizontalGradient(listOf(Color(0xFFFFE4EC), Color(0xFFE9E0FF))))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "💕 $spanSummary",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = RoseAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // v1.5.0: 시간 — 탭하면 네이티브 TimePickerDialog + 시간 지우기
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PickerField(
                        label = "시간 (선택)",
                        value = timeText.ifBlank { "시간 없음" },
                        placeholderColor = timeText.isBlank(),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val current = parseTimeOrNull(timeText)
                            TimePickerDialog(
                                context,
                                { _, hour, minute -> timeText = "%02d:%02d".format(hour, minute) },
                                current?.hour ?: 9,
                                current?.minute ?: 0,
                                true
                            ).show()
                        }
                    )
                    if (timeText.isNotBlank()) {
                        TextButton(
                            onClick = { timeText = "" },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Text(text = "시간 지우기", fontSize = 11.sp, color = TextSoft, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // v1.5.0: 알림 칩 — FlowRow 로 줄바꿈해서 잘리지 않게!
                Text(text = "🔔 알림", fontSize = 12.sp, color = TextSoft)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReminderStore.OPTIONS.forEach { (label, offset) ->
                        ChoiceChip(
                            label = label,
                            selected = reminderOffset == offset,
                            onClick = { reminderOffset = offset }
                        )
                    }
                }
                if (reminderOffset >= 0) {
                    Text(
                        text = if (reminderOffset == ReminderStore.OFFSET_1_DAY_9AM) {
                            "일정 시작일 하루 전날 오전 9시에 알려드려요 ♥"
                        } else if (timeText.trim().isEmpty()) {
                            "시간이 비어 있으면 시작일 오전 9시에 알려드려요 ♥"
                        } else {
                            "일정 시작일 시간에 맞춰 이 휴대폰으로 알려드려요 ♥"
                        },
                        fontSize = 10.5.sp,
                        color = RoseAccent
                    )
                }

                // v1.5.0: 컬러 태그 칩 — FlowRow 로 줄바꿈
                Text(text = "컬러 태그", fontSize = 12.sp, color = TextSoft)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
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

                // v1.5.0: 텍스트 배경색 8가지 — FlowRow 로 2줄에 걸쳐 모두 보이게
                Text(text = "텍스트 배경색 (8가지)", fontSize = 12.sp, color = TextSoft)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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

@Composable
fun DdayEditorDialog(
    initial: DdayRecord?,
    today: LocalDate,
    onDismiss: () -> Unit,
    onSave: (DdayRecord) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    var emoji by remember { mutableStateOf(initial?.emoji?.ifBlank { "♥" } ?: "♥") }
    var label by remember { mutableStateOf(initial?.label ?: "") }
    var dateText by remember { mutableStateOf(initial?.date ?: today.toString()) }
    var mode by remember { mutableStateOf(normalizeDdayMode(initial?.mode)) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val previewBadge = remember(label, dateText, mode) {
        DdayRecord(label = label.trim(), date = dateText.trim(), mode = mode, emoji = emoji).ddayBadge(today)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DialogWhite,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = if (initial == null) "디데이 추가 ♥" else "디데이 수정 ♥",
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
                Text(text = "아이콘", fontSize = 12.sp, color = TextSoft)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DDAY_EMOJIS.forEach { candidate ->
                        ChoiceChip(
                            label = candidate,
                            selected = emoji == candidate,
                            onClick = { emoji = candidate }
                        )
                    }
                }
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("이름 (예: 사귄 날, 결혼기념일)") },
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
                Text(text = "세는 방식", fontSize = 12.sp, color = TextSoft)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChoiceChip(
                        label = "기념일 (+N일)",
                        selected = mode == DDAY_MODE_SINCE,
                        onClick = { mode = DDAY_MODE_SINCE }
                    )
                    ChoiceChip(
                        label = "다가오는 날 (D-N)",
                        selected = mode == DDAY_MODE_UNTIL,
                        onClick = { mode = DDAY_MODE_UNTIL }
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0xFFFFE4EC), Color(0xFFE9E0FF))))
                        .padding(10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$emoji ${label.trim().ifBlank { "디데이 미리보기" }} ${previewBadge.ifBlank { "—" }}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "디데이는 두 휴대폰이 실시간으로 함께 보여요 ♥ (메모장에는 보이지 않아요)",
                    fontSize = 10.5.sp,
                    color = TextSoft,
                    lineHeight = 15.sp
                )
                if (errorMessage != null) {
                    Text(text = errorMessage ?: "", fontSize = 11.sp, color = DangerRed)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val trimmedLabel = label.trim()
                val parsed = parseDdayDate(dateText)
                when {
                    trimmedLabel.isEmpty() -> errorMessage = "이름을 입력해 주세요 ♡"
                    parsed == null -> errorMessage = "날짜를 YYYY-MM-DD 형식으로 입력해 주세요 (예: 2022-10-01)"
                    else -> {
                        onSave(
                            DdayRecord(
                                label = trimmedLabel,
                                date = parsed.toString(),
                                mode = normalizeDdayMode(mode),
                                emoji = emoji
                            )
                        )
                        onDismiss()
                    }
                }
            }) {
                Text(text = "저장", color = RoseAccent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onDelete != null) {
                    TextButton(onClick = {
                        onDelete()
                        onDismiss()
                    }) {
                        Text(text = "삭제", color = DangerRed, fontWeight = FontWeight.Bold)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(text = "취소", color = TextSoft)
                }
            }
        }
    )
}
