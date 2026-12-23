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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.chohrhaen.diary.data.AUTHOR_NAMES
import com.chohrhaen.diary.data.AppSettings
import com.chohrhaen.diary.data.BackgroundStore
import com.chohrhaen.diary.data.DiaryRepository
import com.chohrhaen.diary.data.RealtimeStatus
import com.chohrhaen.diary.data.RealtimeSyncManager
import com.chohrhaen.diary.data.SettingsStore
import com.chohrhaen.diary.data.SplashStore
import com.chohrhaen.diary.data.SyncEngine
import com.chohrhaen.diary.data.SyncWorker
import com.chohrhaen.diary.ui.theme.CardWhite
import com.chohrhaen.diary.ui.theme.CreamBg
import com.chohrhaen.diary.ui.theme.DangerRed
import com.chohrhaen.diary.ui.theme.PinkSoft
import com.chohrhaen.diary.ui.theme.RoseAccent
import com.chohrhaen.diary.ui.theme.TextDark
import com.chohrhaen.diary.ui.theme.TextLight
import com.chohrhaen.diary.ui.theme.TextSoft
import com.chohrhaen.diary.widget.WidgetUpdater
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    repo: DiaryRepository,
    modifier: Modifier = Modifier,
    onPreviewSplash: () -> Unit = {}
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

    // v1.3.0: Supabase 연결 카드 접기/펼치기 — 이미 연결돼 있으면 기본으로 접혀 있어요
    var supabaseExpanded by remember { mutableStateOf(!initialSettings.isSupabaseConfigured) }

    // v1.3.0: 앱 배경사진 (이 기기에만 비공개 저장)
    val initialBg = remember { BackgroundStore.load(context) }
    var bgHasPhoto by remember { mutableStateOf(initialBg.hasPhoto) }
    var bgMode by remember { mutableStateOf(initialBg.mode) }
    var bgPhotoVersion by remember { mutableStateOf(0) }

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

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = "설정 ⚙️",
            fontWeight = FontWeight.ExtraBold,
            fontSize = 22.sp,
            color = RoseAccent,
            modifier = Modifier.padding(top = 12.dp)
        )
        Text(text = "우리 둘만의 연결과 위젯을 관리해요", fontSize = 12.sp, color = TextSoft)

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
        }

        SettingsCard(
            title = "Supabase 연결 · 실시간 동기화 ♥",
            subtitle = if (supabaseExpanded) "두 분의 휴대폰을 1~2초 만에 똑같이 맞춰줘요" else null,
            trailing = {
                CollapseToggle(
                    expanded = supabaseExpanded,
                    onClick = { supabaseExpanded = !supabaseExpanded }
                )
            }
        ) {
            val statusText: String
            val statusColor: Color
            if (!settings.isSupabaseConfigured) {
                statusText = "로컬 모드 (이 기기에만 저장)"
                statusColor = TextSoft
            } else {
                when (realtimeStatus) {
                    RealtimeStatus.CONNECTED -> {
                        statusText = "실시간 연결됨 ●"
                        statusColor = Color(0xFF3E9B6B)
                    }
                    RealtimeStatus.CONNECTING -> {
                        statusText = "연결 중... ●"
                        statusColor = Color(0xFFD9982F)
                    }
                    else -> {
                        statusText = "연결 끊김 ● (다시 연결 중...)"
                        statusColor = DangerRed
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .clickable { supabaseExpanded = !supabaseExpanded }
                    .background(PinkSoft.copy(alpha = 0.6f))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = statusText, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = statusColor)
                }
                if (!supabaseExpanded) {
                    Text(
                        text = if (settings.isSupabaseConfigured) "탭해서 펼치기" else "탭해서 설정하기",
                        fontSize = 10.sp,
                        color = TextSoft
                    )
                }
            }

            if (supabaseExpanded) {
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

        SettingsCard(
            title = "위젯 꾸미기 ♥",
            subtitle = "탭하면 홈 화면 위젯에 바로 적용돼요 (저장 버튼 없이 즉시 반영!)"
        ) {
            val fontLabel = when {
                widgetFontScale <= AppSettings.WIDGET_FONT_SMALL + 0.01f -> "작게"
                widgetFontScale < AppSettings.WIDGET_FONT_LARGE - 0.01f -> "보통"
                widgetFontScale < AppSettings.WIDGET_FONT_XLARGE - 0.01f -> "크게"
                else -> "아주 크게"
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
                                .background(CreamBg.copy(alpha = BackgroundStore.load(context).overlayAlpha))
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

        SettingsCard(title = "앱 정보 ♥", subtitle = null) {
            Text(text = "초르핸일기장♥ v1.3.0", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TextDark)
            Text(
                text = "우리 둘만의 공유 일기장 — 캘린더 · 메모장 · 사진기록 · 홈 위젯\nOffline-first + Supabase 실시간 동기화 (OkHttp WebSocket)",
                fontSize = 11.sp,
                color = TextSoft,
                lineHeight = 16.sp
            )
            Text(text = "Made with ♥ for 초르 & 핸", fontSize = 11.sp, color = RoseAccent, fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(28.dp))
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

@Composable
private fun CollapseToggle(expanded: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(PinkSoft.copy(alpha = 0.75f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (expanded) "▲" else "▼",
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            color = RoseAccent
        )
    }
}
