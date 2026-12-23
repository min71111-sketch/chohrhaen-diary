package com.chohrhaen.diary

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.chohrhaen.diary.data.DiaryRepository
import com.chohrhaen.diary.data.RealtimeSyncManager
import com.chohrhaen.diary.data.SettingsStore
import com.chohrhaen.diary.data.SyncEngine
import com.chohrhaen.diary.data.SyncWorker
import com.chohrhaen.diary.ui.CalendarScreen
import com.chohrhaen.diary.ui.MemoScreen
import com.chohrhaen.diary.ui.PhotoScreen
import com.chohrhaen.diary.ui.SettingsScreen
import com.chohrhaen.diary.ui.theme.ChohrhaenTheme
import com.chohrhaen.diary.ui.theme.CreamBg
import com.chohrhaen.diary.ui.theme.PinkSoft
import com.chohrhaen.diary.ui.theme.RoseAccent
import com.chohrhaen.diary.ui.theme.TextSoft
import com.chohrhaen.diary.widget.WidgetUpdater
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val tabRequest = mutableStateOf<Pair<Int, Long>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        DiaryRepository.getInstance(applicationContext)
        if (savedInstanceState == null) {
            handleIntent(intent)
        }
        setContent {
            ChohrhaenTheme {
                val request = tabRequest.value
                var selectedTab by rememberSaveable { mutableStateOf(0) }
                LaunchedEffect(request) {
                    if (request != null) {
                        selectedTab = request.first
                        tabRequest.value = null
                    }
                }
                MainApp(
                    selectedTab = selectedTab,
                    onSelectTab = { index -> selectedTab = index }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        WidgetUpdater.updateAll(applicationContext)
        val settings = SettingsStore(applicationContext).load()
        if (settings.isSupabaseConfigured) {
            RealtimeSyncManager.start(applicationContext)
            SyncWorker.schedulePeriodic(applicationContext)
            lifecycleScope.launch {
                SyncEngine.sync(applicationContext)
            }
        }
    }

    override fun onStop() {
        RealtimeSyncManager.stop()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val tab = intent?.getStringExtra(EXTRA_OPEN_TAB) ?: return
        val index = when (tab) {
            TAB_MEMOS -> 1
            TAB_PHOTOS -> 2
            TAB_SETTINGS -> 3
            else -> 0
        }
        tabRequest.value = index to System.currentTimeMillis()
    }

    companion object {
        const val EXTRA_OPEN_TAB = "extra_open_tab"
        const val TAB_CALENDAR = "calendar"
        const val TAB_MEMOS = "memos"
        const val TAB_PHOTOS = "photos"
        const val TAB_SETTINGS = "settings"
    }
}

private data class DiaryTab(val index: Int, val label: String, val icon: ImageVector)

@Composable
private fun MainApp(selectedTab: Int, onSelectTab: (Int) -> Unit) {
    val context = LocalContext.current
    val repo = remember { DiaryRepository.getInstance(context.applicationContext) }
    val tabs = listOf(
        DiaryTab(0, "캘린더", Icons.Filled.DateRange),
        DiaryTab(1, "메모장", Icons.Filled.Edit),
        DiaryTab(2, "사진기록", Icons.Filled.Favorite),
        DiaryTab(3, "설정", Icons.Filled.Settings)
    )
    Scaffold(
        containerColor = CreamBg,
        bottomBar = {
            NavigationBar(containerColor = Color.White, tonalElevation = 4.dp) {
                tabs.forEach { tab ->
                    val selected = selectedTab == tab.index
                    NavigationBarItem(
                        selected = selected,
                        onClick = { onSelectTab(tab.index) },
                        icon = { Icon(imageVector = tab.icon, contentDescription = tab.label) },
                        label = {
                            Text(
                                text = tab.label,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = RoseAccent,
                            selectedTextColor = RoseAccent,
                            indicatorColor = PinkSoft,
                            unselectedIconColor = TextSoft,
                            unselectedTextColor = TextSoft
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
        ) {
            when (selectedTab) {
                1 -> MemoScreen(repo = repo, modifier = Modifier.fillMaxSize())
                2 -> PhotoScreen(repo = repo, modifier = Modifier.fillMaxSize())
                3 -> SettingsScreen(repo = repo, modifier = Modifier.fillMaxSize())
                else -> CalendarScreen(repo = repo, modifier = Modifier.fillMaxSize())
            }
        }
    }
}
