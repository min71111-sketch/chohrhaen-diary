package com.chohrhaen.diary.data

import android.content.Context

data class AppSettings(
    val supabaseUrl: String = "",
    val supabaseAnonKey: String = "",
    val coupleCode: String = "chohrhaen",
    val myNickname: String = "초르",
    val lastSyncAt: Long = 0L
) {
    val isSupabaseConfigured: Boolean
        get() = supabaseUrl.isNotBlank() &&
            supabaseAnonKey.isNotBlank() &&
            coupleCode.isNotBlank() &&
            (supabaseUrl.startsWith("https://") || supabaseUrl.startsWith("http://"))

    companion object {
        const val DEFAULT_COUPLE_CODE = "chohrhaen"
        const val DEFAULT_NICKNAME = "초르"
    }
}

class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): AppSettings = AppSettings(
        supabaseUrl = prefs.getString(KEY_URL, "") ?: "",
        supabaseAnonKey = prefs.getString(KEY_ANON, "") ?: "",
        coupleCode = prefs.getString(KEY_COUPLE, AppSettings.DEFAULT_COUPLE_CODE) ?: AppSettings.DEFAULT_COUPLE_CODE,
        myNickname = prefs.getString(KEY_NICKNAME, AppSettings.DEFAULT_NICKNAME) ?: AppSettings.DEFAULT_NICKNAME,
        lastSyncAt = prefs.getLong(KEY_LAST_SYNC, 0L)
    )

    fun save(settings: AppSettings) {
        prefs.edit()
            .putString(KEY_URL, settings.supabaseUrl.trim().trimEnd('/'))
            .putString(KEY_ANON, settings.supabaseAnonKey.trim())
            .putString(KEY_COUPLE, settings.coupleCode.trim().ifBlank { AppSettings.DEFAULT_COUPLE_CODE })
            .putString(KEY_NICKNAME, settings.myNickname)
            .putLong(KEY_LAST_SYNC, settings.lastSyncAt)
            .apply()
    }

    fun setLastSyncAt(timestamp: Long) {
        prefs.edit().putLong(KEY_LAST_SYNC, timestamp).apply()
    }

    fun widgetMonthOffset(): Int = prefs.getInt(KEY_WIDGET_OFFSET, 0)

    fun setWidgetMonthOffset(offset: Int) {
        prefs.edit().putInt(KEY_WIDGET_OFFSET, offset.coerceIn(-120, 120)).apply()
    }

    companion object {
        private const val PREFS_NAME = "chohrhaen_settings"
        private const val KEY_URL = "supabase_url"
        private const val KEY_ANON = "supabase_anon_key"
        private const val KEY_COUPLE = "couple_code"
        private const val KEY_NICKNAME = "my_nickname"
        private const val KEY_LAST_SYNC = "last_sync_at"
        private const val KEY_WIDGET_OFFSET = "widget_month_offset"
    }
}
