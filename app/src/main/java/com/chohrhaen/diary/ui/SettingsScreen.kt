package com.chohrhaen.diary.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.chohrhaen.diary.data.AUTHOR_NAMES
import com.chohrhaen.diary.data.AppSettings
import com.chohrhaen.diary.data.BackgroundStore
import com.chohrhaen.diary.data.DDAY_MODE_SINCE
import com.chohrhaen.diary.data.DdayRecord
import com.chohrhaen.diary.data.DiaryRepository
import com.chohrhaen.diary.data.MiniPhotosStore
import com.chohrhaen.diary.data.RealtimeStatus
import com.chohrhaen.diary.data.RealtimeSyncManager
import com.chohrhaen.diary.data.SettingsStore
import com.chohrhaen.diary.data.SplashStore
import com.chohrhaen.diary.data.SyncEngine
import com.chohrhaen.diary.data.SyncWorker
import com.chohrhaen.diary.data.ddayBadge
import com.chohrhaen.diary.data.isDday
import com.chohrhaen.diary.data.newDdayId
import com.chohrhaen.diary.data.normalizeDdayMode
import com.chohrhaen.diary.data.toDdayOrNull
import com.chohrhaen.diary.data.toMemo
import com.chohrhaen.diary.ui.theme.CardWhite
import com.chohrhaen.diary.ui.theme.CreamBg
import com.chohrhaen.diary.ui.theme.DangerRed
import com.chohrhaen.diary.ui.theme.LineColor
import com.chohrhaen.diary.ui.theme.PinkPastel
import com.chohrhaen.diary.ui.theme.PinkSoft
import com.chohrhaen.diary.ui.theme.RoseAccent
import com.chohrhaen.diary.ui.theme.TextDark
import com.chohrhaen.diary.ui.theme.TextLight
import com.chohrhaen.diary.ui.theme.TextSoft
import com.chohrhaen.diary.widget.WidgetUpdater
import kotlinx.coroutines.launch
import java.time.LocalDate

// v1.4.0: 설정 메뉴 → 하위 페이지 id
const val SETTINGS_PAGE_MAIN = "main"
const val SETTINGS_PAGE_NICKNAME = "nickname"
const val SETTINGS_PAGE_SUPABASE = "supabase"
const val SETTINGS_PAGE_DDAY = "dday"
const val SETTINGS_PAGE_WIDGET = "widget"
const val SETTINGS_PAGE_SPLASH = "splash"
const val SETTINGS_PAGE_BACKGROUND = "background"
const val SETTINGS_PAGE_MINI_PHOTO = "miniphoto"
const val SETTINGS_PAGE_ABOUT = "about"
const val APP_VERSION_NAME = "1.4.0"

@Composable
fun SettingsScreen(
    repo: DiaryRepository,
    modifier: Modifier = Modifier,
    onPreviewSplash: () -> Unit = {},
    openPageRequest: String? = null,
    onPageRequestHandled: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { SettingsStore(context) }
    val initialSettings = remember { store.load() }

    var settings by remember { mutableStateOf(initialSettings) }
    var url by remember { mutableStateOf(initialSettings.supabaseUrl) }
    var anonKey by remember { mutableStateOf(initialSettings.supabaseAnonKey) }
    var coupleCode by remember { mutableStateOf(initialSettings.coupleCode) }
    var myNickname by remember { mutableStateOf(initialSettings.myNickname) }
    var widgetFontScale by remember { mutableStateOf(initialSettings.widgetFontScale) }
    var widgetTheme by remember { mutableStateOf(initialSettings.widgetTheme) }
    var widgetBgAlpha by remember { mutableStateOf(initialSettings.widgetBgAlpha) }
    var splashEnabled by remember { mutableStateOf(initialSettings.splashEnabled) }
    var splashHasPhoto by remember { mutableStateOf(SplashStore.hasPhoto(context)) }
    var splashPhotoVersion by remember { mutableStateOf(0) }

    // v1.4.0: 설정 메뉴 ↔ 하위 페이지
    var page by rememberSaveable { mutableStateOf(openPageRequest ?: SETTINGS_PAGE_MAIN) }
    LaunchedEffect(openPageRequest) {
        if (!openPageRequest.isNullOrBlank()) {
            page = openPageRequest
            onPageRequestHandled()
        }
    }

    // v1.3.0: 앱 배경사진 (이 기기에만 비공개 저장)
    val initialBg = remember { BackgroundStore.load(context) }
    var bgHasPhoto by remember { mutableStateOf(initialBg.hasPhoto) }
    var bgMode by remember { mutableStateOf(initialBg.mode) }
    var bgPhotoVersion by remember { mutableStateOf(0) }

    // v1.4.0: 미니 커플 사진 (최대 3장 · 이 기기에만 비공개 저장)
    val data by repo.data.collectAsState()
    val miniRevision by MiniPhotosStore.revision.collectAsState()
    val miniSlots = rememberMiniPhotoDisplay(context, data)
    val miniCount = remember(miniRevision) { MiniPhotosStore.count(context) }
    val miniVisibleNow = remember(miniRevision) { MiniPhotosStore.isVisible(context) }
    val miniGalleryNow = remember(miniRevision) { MiniPhotosStore.useGalleryFallback(context) }
    var pendingMiniSlot by remember { mutableStateOf(0) }

    // v1.4.0: 설정 → 디데이(D-Day) 관리
    val today = remember { LocalDate.now() }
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
    var showDdayEditor by remember { mutableStateOf(false) }
    var editingDdayId by remember { mutableStateOf<String?>(null) }
    var editingDdayRecord by remember { mutableStateOf<DdayRecord?>(null) }
    var ddayDeleteTarget by remember { mutableStateOf<Pair<String, DdayRecord>?>(null) }

    val bgPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val saved = BackgroundStore.saveFromUri(context, uri)
            if (saved) {
                bgHasPhoto = true
                bgPhotoVersion += 1
                Toast.makeText(context, "앱 배경사진을 저장했어요 ♥ (이 휴대폰에만 보관)", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "사진을 불러오지 못했어요 ㅠㅠ", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val splashPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val saved = SplashStore.saveFromUri(context, uri)
            if (saved) {
                splashHasPhoto = true
                splashPhotoVersion += 1
                Toast.makeText(context, "오프닝 사진을 저장했어요 ♥ (이 휴대폰에만 보관)", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "사진을 불러오지 못했어요 ㅠㅠ", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val miniPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val slot = pendingMiniSlot
        pendingMiniSlot = 0
        if (uri != null && slot in 1..MiniPhotosStore.SLOT_COUNT) {
            if (MiniPhotosStore.saveFromUri(context, slot, uri)) {
                Toast.makeText(context, "${slot}번 미니 커플 사진을 저장했어요 ♥ (이 휴대폰에만 보관)", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "사진을 불러오지 못했어요 ㅠㅠ", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val realtimeStatus by RealtimeSyncManager.status.collectAsState()
    val liveLastSyncAt by SyncEngine.lastSyncAt.collectAsState()
    val syncMessage by SyncEngine.lastMessage.collectAsState()
    val lastSyncAt = if (liveLastSyncAt > 0L) liveLastSyncAt else settings.lastSyncAt

    var syncing by remember { mutableStateOf(false) }
    var showClearSamplesConfirm by remember { mutableStateOf(false) }
    var showClearAllConfirm by remember { mutableStateOf(false) }

    fun buildCurrentSettings(): AppSettings = settings.copy(
        supabaseUrl = url.trim().trimEnd('/'),
        supabaseAnonKey = anonKey.trim(),
        coupleCode = coupleCode.trim().ifBlank { AppSettings.DEFAULT_COUPLE_CODE },
        myNickname = myNickname
    )

    fun applyWidgetFontScale(scale: Float) {
        store.setWidgetFontScale(scale)
        widgetFontScale = scale
        settings = settings.copy(widgetFontScale = scale)
        WidgetUpdater.updateAll(context)
    }

    fun applyWidgetTheme(theme: String) {
        store.setWidgetTheme(theme)
        widgetTheme = theme
        settings = settings.copy(widgetTheme = theme)
        WidgetUpdater.updateAll(context)
    }

    fun applyWidgetBgAlpha(alpha: Int) {
        store.setWidgetBgAlpha(alpha)
        widgetBgAlpha = alpha
        settings = settings.copy(widgetBgAlpha = alpha)
        WidgetUpdater.updateAll(context)
    }

    fun applySplashEnabled(enabled: Boolean) {
        store.setSplashEnabled(enabled)
        splashEnabled = enabled
        settings = settings.copy(splashEnabled = enabled)
    }

    fun applyBgMode(mode: String) {
        BackgroundStore.setMode(context, mode)
        bgMode = BackgroundStore.normalizeMode(mode)
    }

    fun applySaved(saved: AppSettings, showToast: Boolean) {
        val previous = settings
        val connectionChanged = previous.supabaseUrl != saved.supabaseUrl ||
            previous.supabaseAnonKey != saved.supabaseAnonKey ||
            previous.coupleCode != saved.coupleCode ||
            previous.isSupabaseConfigured != saved.isSupabaseConfigured
        store.save(saved)
        settings = saved
        if (saved.isSupabaseConfigured) {
            SyncWorker.schedulePeriodic(context)
            if (connectionChanged) {
                RealtimeSyncManager.restart(context)
            } else {
                RealtimeSyncManager.start(context)
            }
            if (showToast) {
                Toast.makeText(context, "저장했어요 ♥ 실시간 연결을 시작할게요!", Toast.LENGTH_SHORT).show()
            }
        } else {
            SyncWorker.cancelPeriodic(context)
            RealtimeSyncManager.stop()
            if (showToast) {
                Toast.makeText(context, "저장했어요 ♥ (로컬 모드로 동작해요)", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // ---- 요약 문구 (메뉴 행 + 하위 페이지 공용) ----
    val fontLabel = when {
        widgetFontScale <= AppSettings.WIDGET_FONT_SMALL + 0.01f -> "작게"
        widgetFontScale < AppSettings.WIDGET_FONT_LARGE - 0.01f -> "보통"
        widgetFontScale < AppSettings.WIDGET_FONT_XLARGE - 0.01f -> "크게"
        else -> "아주 크게"
    }
    val themeShortLabel = when (widgetTheme) {
        AppSettings.WIDGET_THEME_DARK -> "다크"
        AppSettings.WIDGET_THEME_SYSTEM -> "시스템"
        else -> "라이트"
    }
    val themeLabel = when (widgetTheme) {
        AppSettings.WIDGET_THEME_DARK -> "다크(차콜)"
        AppSettings.WIDGET_THEME_SYSTEM -> "시스템 따라가기"
        else -> "라이트(크림)"
    }
    val alphaLabel = when {
        widgetBgAlpha <= AppSettings.WIDGET_ALPHA_CLEAR -> "투명하게"
        widgetBgAlpha <= AppSettings.WIDGET_ALPHA_SOFT -> "살짝 투명"
        else -> "불투명"
    }
    val supabaseStatusText = if (!settings.isSupabaseConfigured) {
        "로컬 모드 (이 기기에만 저장)"
    } else {
        when (realtimeStatus) {
            RealtimeStatus.CONNECTED -> "실시간 연결됨 ●"
            RealtimeStatus.CONNECTING -> "연결 중... ●"
            else -> "연결 끊김 ● (다시 연결 중...)"
        }
    }
    val supabaseStatusColor = if (!settings.isSupabaseConfigured) {
        TextSoft
    } else {
        when (realtimeStatus) {
            RealtimeStatus.CONNECTED -> Color(0xFF3E9B6B)
            RealtimeStatus.CONNECTING -> Color(0xFFD9982F)
            else -> DangerRed
        }
    }
    val supabaseMenuSummary = if (!settings.isSupabaseConfigured) {
        "로컬 모드"
    } else {
        when (realtimeStatus) {
            RealtimeStatus.CONNECTED -> "실시간 연결됨 ●"
            RealtimeStatus.CONNECTING -> "연결 중... ●"
            else -> "연결 끊김 ● · 다시 연결 중"
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        when (page) {
            // =========================================================
            // 설정 메인 — 미니 커플 프로필 카드 + 메뉴 목록 (v1.4.0)
            // =========================================================
            SETTINGS_PAGE_NICKNAME -> {
                SettingsSubHeader(title = "내 닉네임", onBack = { page = SETTINGS_PAGE_MAIN })
                SettingsCard(title = "내 닉네임 ♥", subtitle = "새 일정·메모·사진의 기본 작성자로 표시돼요") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AUTHOR_NAMES.forEach { name ->
                            ChoiceChip(
                                label = "♥ $name",
                                selected = myNickname == name,
                                onClick = {
                                    myNickname = name
                                    val updated = buildCurrentSettings().copy(myNickname = name)
                                    store.save(updated)
                                    settings = updated
                                }
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(text = "지금 내 닉네임", fontSize = 11.sp, color = TextSoft)
                        AuthorBadge(author = myNickname)
                    }
                }
            }

            SETTINGS_PAGE_SUPABASE -> {
                SettingsSubHeader(title = "Supabase 연결 · 실시간 동기화", onBack = { page = SETTINGS_PAGE_MAIN })
                SettingsCard(
                    title = "Supabase 연결 · 실시간 동기화 ♥",
                    subtitle = "두 분의 휴대폰을 1~2초 만에 똑같이 맞춰줘요"
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(50))
                            .background(PinkSoft.copy(alpha = 0.6f))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = supabaseStatusText, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = supabaseStatusColor)
                    }
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("Project URL") },
                        placeholder = { Text("https://xxxx.supabase.co") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = anonKey,
                        onValueChange = { anonKey = it },
                        label = { Text("Anon Key (anon public)") },
                        placeholder = { Text("eyJhbGciOi...") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = coupleCode,
                        onValueChange = { coupleCode = it },
                        label = { Text("우리 둘만의 방 코드 (couple_code)") },
                        placeholder = { Text("예: chohrhaen-777") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "초르와 핸, 두 휴대폰(안드로이드 앱 + 아이폰 PWA)에 같은 URL · Anon Key · 방 코드를 입력하면 서로의 일정이 실시간으로 보여요! 비밀스러운 방 코드로 바꾸는 걸 추천해요 ♥",
                        fontSize = 11.sp,
                        color = TextSoft,
                        lineHeight = 16.sp
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { applySaved(buildCurrentSettings(), showToast = true) },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = RoseAccent, contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(text = "저장하기", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                val current = buildCurrentSettings()
                                applySaved(current, showToast = false)
                                syncing = true
                                scope.launch {
                                    val outcome = SyncEngine.sync(context)
                                    syncing = false
                                    if (outcome.success) {
                                        Toast.makeText(context, outcome.message, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            enabled = !syncing && settings.isSupabaseConfigured,
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = if (syncing) "동기화 중..." else "지금 동기화",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (syncing) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), color = RoseAccent, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = "동기화 중...", fontSize = 11.sp, color = TextSoft)
                        }
                    }
                    if (!syncMessage.isNullOrBlank()) {
                        Text(text = syncMessage ?: "", fontSize = 11.sp, color = TextSoft, lineHeight = 16.sp)
                    }
                    Text(
                        text = if (lastSyncAt > 0L) "마지막 동기화: ${formatTimestamp(lastSyncAt)}" else "아직 동기화한 적이 없어요",
                        fontSize = 11.sp,
                        color = TextLight
                    )
                }
            }

            // =========================================================
            // 디데이(D-Day) 관리 — 추가 · 수정 · 삭제 (v1.4.0)
            // =========================================================
            SETTINGS_PAGE_DDAY -> {
                SettingsSubHeader(title = "디데이(D-Day) 관리", onBack = { page = SETTINGS_PAGE_MAIN })
                SettingsCard(
                    title = "디데이(D-Day) 관리 ♥",
                    subtitle = "기념일은 +N일, 다가오는 날은 D-N으로 세요. 두 휴대폰이 실시간으로 함께 봐요"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "등록된 디데이 ${ddays.size}개",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                editingDdayId = null
                                editingDdayRecord = null
                                showDdayEditor = true
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = RoseAccent, contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(text = "＋ 디데이 추가", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (ddays.isEmpty()) {
                        Text(
                            text = "아직 등록된 디데이가 없어요 ♡\n‘＋ 디데이 추가’로 첫 디데이를 넣어 보세요",
                            fontSize = 12.sp,
                            color = TextSoft,
                            lineHeight = 18.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                        )
                    }
                    ddays.forEach { (memoId, record) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Brush.horizontalGradient(listOf(Color(0xFFFFE4EC), Color(0xFFE9E0FF))))
                                .clickable {
                                    editingDdayId = memoId
                                    editingDdayRecord = record
                                    showDdayEditor = true
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = record.emoji.ifBlank { "♥" }, fontSize = 16.sp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = record.label,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(text = record.date, fontSize = 10.5.sp, color = TextSoft)
                            }
                            Text(
                                text = record.ddayBadge(today),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = RoseAccent
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "삭제",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = DangerRed,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { ddayDeleteTarget = memoId to record }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text(
                        text = "디데이를 탭하면 수정할 수 있어요. 여기서 바꾼 내용은 달력의 디데이 줄과 상대 휴대폰에도 곧 반영돼요 ♥",
                        fontSize = 11.sp,
                        color = TextSoft,
                        lineHeight = 16.sp
                    )
                }
            }

            // =========================================================
            // 위젯 꾸미기
            // =========================================================
            SETTINGS_PAGE_WIDGET -> {
                SettingsSubHeader(title = "위젯 꾸미기", onBack = { page = SETTINGS_PAGE_MAIN })
                SettingsCard(
                    title = "위젯 꾸미기 ♥",
                    subtitle = "탭하면 홈 화면 위젯에 바로 적용돼요 (저장 버튼 없이 즉시 반영!)"
                ) {
                    val systemDark = isSystemInDarkTheme()
                    val previewDark = when (widgetTheme) {
                        AppSettings.WIDGET_THEME_DARK -> true
                        AppSettings.WIDGET_THEME_LIGHT -> false
                        else -> systemDark
                    }
                    val previewAlpha = widgetBgAlpha / 100f
                    val previewBg = if (previewDark) {
                        Color(0xFF1F1B22).copy(alpha = previewAlpha)
                    } else {
                        Color(0xFFFFFDFB).copy(alpha = previewAlpha)
                    }
                    val previewAccent = if (previewDark) Color(0xFFFF8FB1) else Color(0xFFF06292)
                    val previewText = if (previewDark) Color(0xFFF6EDF2) else Color(0xFF4A3B42)

                    Text(text = "위젯 글자 크기", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextDark)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ChoiceChip(
                            label = "작게",
                            selected = widgetFontScale == AppSettings.WIDGET_FONT_SMALL,
                            onClick = { applyWidgetFontScale(AppSettings.WIDGET_FONT_SMALL) }
                        )
                        ChoiceChip(
                            label = "보통",
                            selected = widgetFontScale == AppSettings.WIDGET_FONT_NORMAL,
                            onClick = { applyWidgetFontScale(AppSettings.WIDGET_FONT_NORMAL) }
                        )
                        ChoiceChip(
                            label = "크게",
                            selected = widgetFontScale == AppSettings.WIDGET_FONT_LARGE,
                            onClick = { applyWidgetFontScale(AppSettings.WIDGET_FONT_LARGE) }
                        )
                        ChoiceChip(
                            label = "아주 크게",
                            selected = widgetFontScale == AppSettings.WIDGET_FONT_XLARGE,
                            onClick = { applyWidgetFontScale(AppSettings.WIDGET_FONT_XLARGE) }
                        )
                    }

                    Text(text = "위젯 테마", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextDark)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ChoiceChip(
                            label = "라이트",
                            selected = widgetTheme == AppSettings.WIDGET_THEME_LIGHT,
                            onClick = { applyWidgetTheme(AppSettings.WIDGET_THEME_LIGHT) }
                        )
                        ChoiceChip(
                            label = "다크",
                            selected = widgetTheme == AppSettings.WIDGET_THEME_DARK,
                            onClick = { applyWidgetTheme(AppSettings.WIDGET_THEME_DARK) },
                            selectedBg = Color(0xFF2B2530),
                            selectedText = Color(0xFFFF8FB1)
                        )
                        ChoiceChip(
                            label = "시스템",
                            selected = widgetTheme == AppSettings.WIDGET_THEME_SYSTEM,
                            onClick = { applyWidgetTheme(AppSettings.WIDGET_THEME_SYSTEM) }
                        )
                    }

                    Text(text = "위젯 배경 투명도", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextDark)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ChoiceChip(
                            label = "불투명",
                            selected = widgetBgAlpha == AppSettings.WIDGET_ALPHA_OPAQUE,
                            onClick = { applyWidgetBgAlpha(AppSettings.WIDGET_ALPHA_OPAQUE) }
                        )
                        ChoiceChip(
                            label = "살짝 투명",
                            selected = widgetBgAlpha == AppSettings.WIDGET_ALPHA_SOFT,
                            onClick = { applyWidgetBgAlpha(AppSettings.WIDGET_ALPHA_SOFT) }
                        )
                        ChoiceChip(
                            label = "투명하게",
                            selected = widgetBgAlpha == AppSettings.WIDGET_ALPHA_CLEAR,
                            onClick = { applyWidgetBgAlpha(AppSettings.WIDGET_ALPHA_CLEAR) }
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Brush.horizontalGradient(listOf(Color(0xFFFFE4EC), Color(0xFFE9E0FF))))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(previewBg)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "♡ 12월",
                                    fontSize = (13f * widgetFontScale).sp,
                                    fontWeight = FontWeight.Bold,
                                    color = previewAccent
                                )
                                Text(
                                    text = "23",
                                    fontSize = (10f * widgetFontScale).sp,
                                    color = previewText
                                )
                            }
                        }
                        Text(
                            text = "지금 위젯: 글자 $fontLabel · $themeLabel · $alphaLabel\n탭하면 위젯에 바로 적용돼요 ♥",
                            fontSize = 11.sp,
                            color = TextSoft,
                            lineHeight = 16.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                SettingsCard(
                    title = "홈 화면 위젯 ♥",
                    subtitle = "홈 화면을 길게 눌러 [위젯] → [초르핸일기장♥ 캘린더]를 추가해 보세요"
                ) {
                    Button(
                        onClick = {
                            WidgetUpdater.updateAll(context)
                            Toast.makeText(context, "위젯을 새로고침했어요 ♥", Toast.LENGTH_SHORT).show()
                        },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF9EB5), contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(text = "위젯 새로고침", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "앱을 켜 둔 동안에는 일정이 바뀌면 위젯이 바로 새로 그려져요. 앱을 완전히 닫으면 안드로이드 배터리 최적화(Doze) 때문에 백그라운드 동기화가 15분~수십 분 늦게 반영될 수 있어요.",
                        fontSize = 11.sp,
                        color = TextSoft,
                        lineHeight = 16.sp
                    )
                }
            }

            // =========================================================
            // 오프닝 사진
            // =========================================================
            SETTINGS_PAGE_SPLASH -> {
                SettingsSubHeader(title = "오프닝 사진", onBack = { page = SETTINGS_PAGE_MAIN })
                SettingsCard(
                    title = "오프닝 사진 ♥",
                    subtitle = "앱을 열 때 우리 사진이 잠깐 반짝 나타났다가 사라져요 (이 휴대폰에만 저장)"
                ) {
                    if (splashHasPhoto) {
                        key(splashPhotoVersion) {
                            AsyncImage(
                                model = SplashStore.photoFile(context),
                                contentDescription = "오프닝 사진 미리보기",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(150.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFFF3EEF0))
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(96.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFFFFE4EC)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "아직 오프닝 사진이 없어요 ♡\n사진을 고르면 앱을 열 때 잠깐 나타나요",
                                fontSize = 12.sp,
                                color = TextSoft,
                                textAlign = TextAlign.Center,
                                lineHeight = 18.sp
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { splashPicker.launch("image/*") },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = RoseAccent, contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = if (splashHasPhoto) "사진 바꾸기" else "사진 고르기",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        OutlinedButton(
                            onClick = { onPreviewSplash() },
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(text = "미리보기", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        if (splashHasPhoto) {
                            OutlinedButton(
                                onClick = {
                                    SplashStore.delete(context)
                                    splashHasPhoto = false
                                    Toast.makeText(context, "오프닝 사진을 삭제했어요", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(text = "삭제", fontSize = 12.sp, color = DangerRed, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Switch(checked = splashEnabled, onCheckedChange = { applySplashEnabled(it) })
                        Text(text = "오프닝 화면 켜기", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextDark)
                    }
                    Text(
                        text = "사진은 이 휴대폰 안에만 저장돼요 (클라우드·GitHub에 올라가지 않아요 ♥). 사진을 고르지 않으면 귀여운 하트 화면이 나와요. 앱을 열고 화면을 탭하면 바로 넘어가요.",
                        fontSize = 11.sp,
                        color = TextSoft,
                        lineHeight = 16.sp
                    )
                }
            }

            // =========================================================
            // 앱 배경사진
            // =========================================================
            SETTINGS_PAGE_BACKGROUND -> {
                SettingsSubHeader(title = "앱 배경사진", onBack = { page = SETTINGS_PAGE_MAIN })
                SettingsCard(
                    title = "앱 배경사진 ♥",
                    subtitle = "모든 화면 뒤에 우리 사진이 은은하게 비춰요 (이 휴대폰에만 저장)"
                ) {
                    if (bgHasPhoto) {
                        key(bgPhotoVersion) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(150.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFFF3EEF0))
                            ) {
                                AsyncImage(
                                    model = BackgroundStore.photoFile(context),
                                    contentDescription = "앱 배경사진 미리보기",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().height(150.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .background(CreamBg.copy(alpha = bgMode.let { mode ->
                                            when (mode) {
                                                BackgroundStore.MODE_SOFT -> 0.84f
                                                BackgroundStore.MODE_CLEAR -> 0.52f
                                                else -> 0.70f
                                            }
                                        }))
                                )
                                Text(
                                    text = "글자 위에 겹쳐 보이는 밝기 미리보기예요",
                                    fontSize = 10.sp,
                                    color = TextSoft,
                                    modifier = Modifier.align(Alignment.BottomCenter).padding(6.dp)
                                )
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(96.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFFFFE4EC)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "아직 배경사진이 없어요 ♡\n사진을 고르면 앱 화면 뒤에 은은하게 비춰요",
                                fontSize = 12.sp,
                                color = TextSoft,
                                textAlign = TextAlign.Center,
                                lineHeight = 18.sp
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { bgPicker.launch("image/*") },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = RoseAccent, contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = if (bgHasPhoto) "사진 바꾸기" else "사진 고르기",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (bgHasPhoto) {
                            OutlinedButton(
                                onClick = {
                                    BackgroundStore.delete(context)
                                    bgHasPhoto = false
                                    bgPhotoVersion += 1
                                    Toast.makeText(context, "앱 배경사진을 삭제했어요", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(text = "삭제", fontSize = 12.sp, color = DangerRed, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Text(text = "배경 밝기 (글자가 잘 읽히도록)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextDark)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ChoiceChip(
                            label = "은은하게",
                            selected = bgMode == BackgroundStore.MODE_SOFT,
                            onClick = { applyBgMode(BackgroundStore.MODE_SOFT) }
                        )
                        ChoiceChip(
                            label = "보통",
                            selected = bgMode == BackgroundStore.MODE_NORMAL,
                            onClick = { applyBgMode(BackgroundStore.MODE_NORMAL) }
                        )
                        ChoiceChip(
                            label = "선명하게",
                            selected = bgMode == BackgroundStore.MODE_CLEAR,
                            onClick = { applyBgMode(BackgroundStore.MODE_CLEAR) }
                        )
                    }
                    Text(
                        text = "사진은 이 휴대폰 안에만 저장돼요 (클라우드·GitHub에 올라가지 않아요 ♥). 배경사진이 없으면 원래의 크림색 배경 그대로 보여요.",
                        fontSize = 11.sp,
                        color = TextSoft,
                        lineHeight = 16.sp
                    )
                }
            }

            // =========================================================
            // 미니 커플 사진 (최대 3장) — v1.4.0
            // =========================================================
            SETTINGS_PAGE_MINI_PHOTO -> {
                SettingsSubHeader(title = "미니 커플 사진", onBack = { page = SETTINGS_PAGE_MAIN })
                SettingsCard(
                    title = "미니 커플 사진 ♥",
                    subtitle = "앱 안에 보일지 · 어떤 사진을 넣을지 · 뺄지 모두 내가 정해요 (이 휴대폰에만 저장 · ${miniCount}/3장)"
                ) {
                    // 1) 마스터 스위치: 앱 안에 미니 사진 표시하기 ON/OFF
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(text = "앱 안에 미니 사진 표시하기", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextDark)
                            Text(
                                text = if (miniVisibleNow) {
                                    "켜짐 · 달력 헤더 · 디데이 줄 · 메모장 · 설정 프로필에 보여요"
                                } else {
                                    "꺼짐 · 앱 곳곳의 미니 사진이 모두 숨겨져요"
                                },
                                fontSize = 11.sp,
                                color = if (miniVisibleNow) RoseAccent else TextSoft,
                                lineHeight = 15.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = miniVisibleNow,
                            onCheckedChange = { checked ->
                                MiniPhotosStore.setVisible(context, checked)
                                Toast.makeText(
                                    context,
                                    if (checked) "앱 안에 미니 사진을 표시할게요 ♥" else "앱 안의 미니 사진을 모두 숨겼어요",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(LineColor.copy(alpha = 0.7f)))

                    // 2) 빈 자리는 최근 사진기록으로 채우기 ON/OFF
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(text = "빈 자리는 최근 사진기록으로 채우기", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextDark)
                            Text(
                                text = if (miniGalleryNow) {
                                    "켜짐 · 아직 고르지 않은 자리에 최근 공유 사진이 대신 보여요 (사진도 없으면 하트)"
                                } else {
                                    "꺼짐 · 비어 있는 자리는 앱에 표시하지 않아요 (설정 화면에서만 하트로 보여요)"
                                },
                                fontSize = 11.sp,
                                color = if (miniGalleryNow) RoseAccent else TextSoft,
                                lineHeight = 15.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = miniGalleryNow,
                            onCheckedChange = { checked ->
                                MiniPhotosStore.setUseGalleryFallback(context, checked)
                                Toast.makeText(
                                    context,
                                    if (checked) "빈 자리를 최근 사진기록으로 채울게요 ♥" else "빈 자리는 앱에 표시하지 않을게요",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(LineColor.copy(alpha = 0.7f)))

                    // 3) 자리별 카드 (1·2·3번) — 사진 선택/바꾸기 · 빼기(삭제)
                    for (slot in 1..MiniPhotosStore.SLOT_COUNT) {
                        val customFile = remember(miniRevision) { MiniPhotosStore.customPhotoFile(context, slot) }
                        val galleryFile = remember(miniRevision, data) {
                            if (MiniPhotosStore.useGalleryFallback(context)) MiniPhotosStore.galleryPhotoFile(context, slot, data) else null
                        }
                        val previewFile = customFile ?: galleryFile
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFFFFF3F7))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            key(miniRevision, slot) {
                                MiniPhotoCircle(file = previewFile, size = 54.dp, seed = slot)
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${slot}번 미니 사진",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextDark
                                )
                                Text(
                                    text = when {
                                        customFile != null && !miniVisibleNow -> "설정됨 ✓ · 지금은 숨김"
                                        customFile != null -> "설정됨 ✓"
                                        !miniGalleryNow -> "비어 있음 · 앱에 표시 안 함"
                                        galleryFile != null -> "최근 공유 사진으로 대신 보여주는 중"
                                        else -> "아직 없음 · 귀여운 하트로 보여줘요"
                                    },
                                    fontSize = 10.5.sp,
                                    color = if (customFile != null) RoseAccent else TextSoft,
                                    lineHeight = 14.sp
                                )
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        pendingMiniSlot = slot
                                        miniPicker.launch("image/*")
                                    },
                                    shape = RoundedCornerShape(50),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = if (customFile != null) "사진 바꾸기" else "사진 선택",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = RoseAccent
                                    )
                                }
                                if (customFile != null) {
                                    Text(
                                        text = "빼기(삭제)",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = DangerRed,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .clickable {
                                                MiniPhotosStore.delete(context, slot)
                                                Toast.makeText(context, "${slot}번 미니 커플 사진을 뺐어요", Toast.LENGTH_SHORT).show()
                                            }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = "사진은 이 휴대폰 안에만 저장돼요 (클라우드·GitHub에 올라가지 않아요 ♥). ‘빼기(삭제)’를 누르면 그 사진이 삭제돼요.",
                        fontSize = 11.sp,
                        color = TextSoft,
                        lineHeight = 16.sp
                    )
                }

                SettingsCard(title = "어디에 보이나요? ♥", subtitle = "앱 곳곳의 미니 사진을 탭하면 이 화면으로 돌아와요") {
                    if (!miniVisibleNow) {
                        Text(
                            text = "지금은 ‘앱 안에 미니 사진 표시하기’가 꺼져 있어서 앱 어디에도 보이지 않아요 ♡",
                            fontSize = 11.sp,
                            color = TextSoft,
                            lineHeight = 16.sp
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MiniCoupleAvatars(slots = miniSlots, avatarSize = 30.dp)
                        Text(
                            text = if (miniSlots.take(2).any { it.visible }) "달력 헤더 · 설정 프로필 카드 (겹친 동그라미 두 장)" else "달력 헤더 · 설정 프로필 카드 (지금은 숨김)",
                            fontSize = 11.sp,
                            color = TextSoft,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val badgeSlot = miniSlots.getOrNull(2)
                        val badgeVisible = badgeSlot != null && badgeSlot.visible
                        if (badgeVisible) {
                            MiniPhotoCircle(file = badgeSlot?.file, size = 30.dp, seed = 2)
                        }
                        Text(
                            text = if (badgeVisible) "디데이(D-Day) 줄 옆 미니 배지" else "디데이(D-Day) 줄 옆 미니 배지 (지금은 숨김)",
                            fontSize = 11.sp,
                            color = TextSoft,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val stickerSlot = miniSlots.getOrNull(0)
                        val stickerVisible = stickerSlot != null && stickerSlot.visible
                        if (stickerVisible) {
                            MiniPolaroidSticker(file = stickerSlot?.file, size = 22.dp, rotation = -7f, seed = 1)
                        }
                        Text(
                            text = if (stickerVisible) "메모장 헤더의 살짝 기울어진 폴라로이드 스티커" else "메모장 헤더 폴라로이드 스티커 (지금은 숨김)",
                            fontSize = 11.sp,
                            color = TextSoft,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // =========================================================
            // 앱 정보 · 데이터
            // =========================================================
            SETTINGS_PAGE_ABOUT -> {
                SettingsSubHeader(title = "앱 정보 · 데이터", onBack = { page = SETTINGS_PAGE_MAIN })
                SettingsCard(title = "앱 정보 ♥", subtitle = null) {
                    Text(text = "초르핸일기장♥ v$APP_VERSION_NAME", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TextDark)
                    Text(
                        text = "우리 둘만의 공유 일기장 — 캘린더 · 메모장 · 사진기록 · 홈 위젯\nOffline-first + Supabase 실시간 동기화 (OkHttp WebSocket)",
                        fontSize = 11.sp,
                        color = TextSoft,
                        lineHeight = 16.sp
                    )
                    Text(text = "Made with ♥ for 초르 & 핸", fontSize = 11.sp, color = RoseAccent, fontWeight = FontWeight.Bold)
                }
                SettingsCard(title = "데이터 관리 ♥", subtitle = "샘플은 눈에 띄지 않게 지우면 돼요") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showClearSamplesConfirm = true },
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(text = "샘플 데이터 지우기", fontSize = 12.sp, color = RoseAccent, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { showClearAllConfirm = true },
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(text = "모든 데이터 삭제", fontSize = 12.sp, color = DangerRed, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // =========================================================
            // 설정 메인 (기본)
            // =========================================================
            else -> {
                Text(
                    text = "설정 ⚙️",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 22.sp,
                    color = RoseAccent,
                    modifier = Modifier.padding(top = 12.dp)
                )
                Text(text = "우리 둘만의 연결과 위젯을 관리해요", fontSize = 12.sp, color = TextSoft)

                // v1.4.0: 미니 커플 프로필 헤더 카드 (겹친 동그라미 + 초르 ♥ 핸 + 닉네임 배지)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .clickable { page = SETTINGS_PAGE_MINI_PHOTO },
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = CardWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val polaroidRotations = listOf(-8f, 4f, -4f)
                        val visibleMiniCount = miniSlots.count { it.visible }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            MiniCoupleAvatars(slots = miniSlots, avatarSize = 42.dp)
                            if (miniSlots.take(2).any { it.visible }) {
                                Spacer(modifier = Modifier.width(12.dp))
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(text = "초르", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = TextDark)
                                    Text(text = " ♥ ", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = PinkPastel)
                                    Text(text = "핸", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = TextDark)
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    AuthorBadge(author = myNickname)
                                    Text(
                                        text = if (miniVisibleNow) "미니 커플 사진 ${miniCount}/3장" else "미니 사진 숨김 중 · ${miniCount}/3장",
                                        fontSize = 11.sp,
                                        color = TextSoft
                                    )
                                }
                            }
                            Text(text = "›", fontSize = 20.sp, color = TextLight, fontWeight = FontWeight.Bold)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            miniSlots.forEachIndexed { index, display ->
                                if (display.visible) {
                                    MiniPolaroidSticker(
                                        file = display.file,
                                        size = 26.dp,
                                        rotation = polaroidRotations.getOrElse(index) { 0f },
                                        seed = index
                                    )
                                }
                            }
                            if (visibleMiniCount > 0) {
                                Text(text = "우리 미니 사진 바꾸러 가기 ♡", fontSize = 11.sp, color = RoseAccent, fontWeight = FontWeight.Bold)
                            } else {
                                Text(
                                    text = if (!miniVisibleNow) "미니 사진 숨김 중 · 탭해서 켜기 ♡" else "미니 사진을 골라 보세요 · 탭해서 설정하기 ♡",
                                    fontSize = 11.sp,
                                    color = RoseAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // v1.4.0: 네이티브 설정처럼 깔끔한 메뉴 목록 → 하위 페이지
                SettingsMenuCard {
                    SettingsMenuRow(
                        icon = "💗",
                        title = "내 닉네임",
                        summary = myNickname,
                        onClick = { page = SETTINGS_PAGE_NICKNAME }
                    )
                    SettingsMenuRow(
                        icon = "🔄",
                        title = "Supabase 연결 · 실시간 동기화",
                        summary = supabaseMenuSummary,
                        summaryColor = if (settings.isSupabaseConfigured) supabaseStatusColor else TextSoft,
                        onClick = { page = SETTINGS_PAGE_SUPABASE }
                    )
                    SettingsMenuRow(
                        icon = "🎯",
                        title = "디데이(D-Day) 관리",
                        summary = "${ddays.size}개 등록됨",
                        onClick = { page = SETTINGS_PAGE_DDAY }
                    )
                    SettingsMenuRow(
                        icon = "🎨",
                        title = "위젯 꾸미기",
                        summary = "$fontLabel · $themeShortLabel · ${widgetBgAlpha}%",
                        onClick = { page = SETTINGS_PAGE_WIDGET }
                    )
                    SettingsMenuRow(
                        icon = "✨",
                        title = "오프닝 사진",
                        summary = if (splashHasPhoto) "설정됨" else "기본 하트",
                        onClick = { page = SETTINGS_PAGE_SPLASH }
                    )
                    SettingsMenuRow(
                        icon = "🖼️",
                        title = "앱 배경사진",
                        summary = if (bgHasPhoto) "설정됨" else "기본 크림",
                        onClick = { page = SETTINGS_PAGE_BACKGROUND }
                    )
                    SettingsMenuRow(
                        icon = "💞",
                        title = "미니 커플 사진",
                        summary = if (miniVisibleNow) "${miniCount}/3장" else "숨김 · ${miniCount}/3장",
                        summaryColor = if (miniVisibleNow) TextSoft else TextLight,
                        onClick = { page = SETTINGS_PAGE_MINI_PHOTO }
                    )
                    SettingsMenuRow(
                        icon = "📦",
                        title = "앱 정보 · 데이터",
                        summary = "v$APP_VERSION_NAME",
                        onClick = { page = SETTINGS_PAGE_ABOUT },
                        showDivider = false
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
    }

    // v1.4.0: 설정 → 디데이 편집 다이얼로그 (달력과 같은 편집기)
    if (showDdayEditor) {
        DdayEditorDialog(
            initial = editingDdayRecord,
            today = today,
            onDismiss = { showDdayEditor = false },
            onSave = { record ->
                val memoId = editingDdayId ?: newDdayId()
                val memo = record.toMemo(id = memoId, author = myNickname, updatedAt = System.currentTimeMillis())
                repo.saveMemo(originalId = editingDdayId, memo = memo)
                Toast.makeText(
                    context,
                    if (editingDdayId == null) "디데이를 추가했어요 ♥" else "디데이를 수정했어요 ♥",
                    Toast.LENGTH_SHORT
                ).show()
            },
            onDelete = if (editingDdayId != null) {
                {
                    val id = editingDdayId
                    if (id != null) {
                        repo.deleteMemo(id)
                        Toast.makeText(context, "디데이를 삭제했어요", Toast.LENGTH_SHORT).show()
                    }
                }
            } else {
                null
            }
        )
    }

    ddayDeleteTarget?.let { target ->
        ConfirmDialog(
            title = "디데이를 지울까요?",
            message = "‘${target.second.label}’ 디데이가 삭제되고, 두 분의 휴대폰에서도 곧 사라져요.",
            confirmLabel = "삭제",
            onConfirm = {
                repo.deleteMemo(target.first)
                ddayDeleteTarget = null
                Toast.makeText(context, "디데이를 삭제했어요", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { ddayDeleteTarget = null }
        )
    }

    if (showClearSamplesConfirm) {
        ConfirmDialog(
            title = "샘플 데이터를 지울까요?",
            message = "처음에 넣어 둔 샘플 일정 4개와 샘플 메모 2개만 지워져요. 직접 만든 데이터는 그대로 남아요 ♥",
            confirmLabel = "지우기",
            onConfirm = {
                repo.clearSamples()
                showClearSamplesConfirm = false
                Toast.makeText(context, "샘플 데이터를 지웠어요 ♥", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showClearSamplesConfirm = false }
        )
    }

    if (showClearAllConfirm) {
        ConfirmDialog(
            title = "모든 데이터를 삭제할까요?",
            message = "내 기기의 일정·메모·사진이 모두 삭제되고, Supabase에 연결되어 있으면 두 분의 휴대폰에서도 삭제돼요. 되돌릴 수 없어요!",
            confirmLabel = "모두 삭제",
            onConfirm = {
                repo.clearAllData()
                showClearAllConfirm = false
                Toast.makeText(context, "모든 데이터를 삭제했어요", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showClearAllConfirm = false }
        )
    }
}

/** v1.4.0: 하위 페이지 상단의 ‘← 설정’ 뒤로가기 헤더 */
@Composable
private fun SettingsSubHeader(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(PinkSoft.copy(alpha = 0.75f))
                .clickable(onClick = onBack)
                .padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Text(text = "← 설정", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = RoseAccent)
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = title,
            fontSize = 17.sp,
            fontWeight = FontWeight.ExtraBold,
            color = RoseAccent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

/** v1.4.0: 설정 메뉴 목록을 담는 둥근 카드 */
@Composable
private fun SettingsMenuCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

/** v1.4.0: iOS/카카오톡 스타일 설정 메뉴 한 줄 (아이콘 · 제목 · 현재 상태 요약 · ›) */
@Composable
private fun SettingsMenuRow(
    icon: String,
    title: String,
    summary: String,
    onClick: () -> Unit,
    summaryColor: Color = TextSoft,
    showDivider: Boolean = true
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(PinkSoft.copy(alpha = 0.75f)),
                contentAlignment = Alignment.Center
            ) {
                Text(text = icon, fontSize = 16.sp)
            }
            Spacer(modifier = Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = summary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = summaryColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = "›", fontSize = 20.sp, color = TextLight, fontWeight = FontWeight.Bold)
        }
        if (showDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .height(1.dp)
                    .background(LineColor.copy(alpha = 0.7f))
            )
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    subtitle: String?,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(text = title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextDark)
                    if (!subtitle.isNullOrBlank()) {
                        Text(text = subtitle, fontSize = 11.sp, color = TextSoft, lineHeight = 16.sp)
                    }
                }
                if (trailing != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    trailing()
                }
            }
            content()
        }
    }
}
