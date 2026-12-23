package com.chohrhaen.diary.data

import android.content.Context
import com.chohrhaen.diary.BuildConfig

data class AppSettings(
    val supabaseUrl: String = "",
    val supabaseAnonKey: String = "",
    val coupleCode: String = "chohrhaen",
    val myNickname: String = "초르",
    val lastSyncAt: Long = 0L,
    val widgetFontScale: Float = 1.0f,
    val widgetTheme: String = "light",
    val widgetBgAlpha: Int = 100,
    val splashEnabled: Boolean = true
) {
    val isSupabaseConfigured: Boolean
        get() = supabaseUrl.isNotBlank() &&
            supabaseAnonKey.isNotBlank() &&
            coupleCode.isNotBlank() &&
            (supabaseUrl.startsWith("https://") || supabaseUrl.startsWith("http://"))

    companion object {
        const val DEFAULT_COUPLE_CODE = "chohrhaen"
        const val DEFAULT_NICKNAME = "초르"

        const val WIDGET_THEME_LIGHT = "light"
        const val WIDGET_THEME_DARK = "dark"
        const val WIDGET_THEME_SYSTEM = "system"

        const val WIDGET_FONT_SMALL = 0.85f
        const val WIDGET_FONT_NORMAL = 1.0f
        const val WIDGET_FONT_LARGE = 1.15f
        const val WIDGET_FONT_XLARGE = 1.3f

        const val WIDGET_ALPHA_OPAQUE = 100
        const val WIDGET_ALPHA_SOFT = 85
        const val WIDGET_ALPHA_CLEAR = 70

        fun normalizeFontScale(scale: Float): Float {
            if (scale <= 0f) return WIDGET_FONT_NORMAL
            return scale.coerceIn(WIDGET_FONT_SMALL, WIDGET_FONT_XLARGE)
        }

        fun normalizeTheme(theme: String?): String = when (theme) {
            WIDGET_THEME_DARK -> WIDGET_THEME_DARK
            WIDGET_THEME_SYSTEM -> WIDGET_THEME_SYSTEM
            WIDGET_THEME_LIGHT -> WIDGET_THEME_LIGHT
            else -> WIDGET_THEME_LIGHT
        }

        fun normalizeAlpha(alpha: Int): Int = when {
            alpha <= 0 -> WIDGET_ALPHA_OPAQUE
            else -> alpha.coerceIn(WIDGET_ALPHA_CLEAR, WIDGET_ALPHA_OPAQUE)
        }
    }
}

class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): AppSettings = AppSettings(
        supabaseUrl = prefs.getString(KEY_URL, "") ?: "",
        supabaseAnonKey = prefs.getString(KEY_ANON, "") ?: "",
        coupleCode = prefs.getString(KEY_COUPLE, AppSettings.DEFAULT_COUPLE_CODE) ?: AppSettings.DEFAULT_COUPLE_CODE,
        myNickname = prefs.getString(KEY_NICKNAME, AppSettings.DEFAULT_NICKNAME) ?: AppSettings.DEFAULT_NICKNAME,
        lastSyncAt = prefs.getLong(KEY_LAST_SYNC, 0L),
        widgetFontScale = AppSettings.normalizeFontScale(prefs.getFloat(KEY_WIDGET_FONT_SCALE, AppSettings.WIDGET_FONT_NORMAL)),
        widgetTheme = AppSettings.normalizeTheme(prefs.getString(KEY_WIDGET_THEME, AppSettings.WIDGET_THEME_LIGHT)),
        widgetBgAlpha = AppSettings.normalizeAlpha(prefs.getInt(KEY_WIDGET_BG_ALPHA, AppSettings.WIDGET_ALPHA_OPAQUE)),
        splashEnabled = prefs.getBoolean(KEY_SPLASH_ENABLED, true)
    )

    fun save(settings: AppSettings) {
        prefs.edit()
            .putString(KEY_URL, settings.supabaseUrl.trim().trimEnd('/'))
            .putString(KEY_ANON, settings.supabaseAnonKey.trim())
            .putString(KEY_COUPLE, settings.coupleCode.trim().ifBlank { AppSettings.DEFAULT_COUPLE_CODE })
            .putString(KEY_NICKNAME, settings.myNickname)
            .putLong(KEY_LAST_SYNC, settings.lastSyncAt)
            .putFloat(KEY_WIDGET_FONT_SCALE, AppSettings.normalizeFontScale(settings.widgetFontScale))
            .putString(KEY_WIDGET_THEME, AppSettings.normalizeTheme(settings.widgetTheme))
            .putInt(KEY_WIDGET_BG_ALPHA, AppSettings.normalizeAlpha(settings.widgetBgAlpha))
            .putBoolean(KEY_SPLASH_ENABLED, settings.splashEnabled)
            .apply()
    }

    fun setLastSyncAt(timestamp: Long) {
        prefs.edit().putLong(KEY_LAST_SYNC, timestamp).apply()
    }

    fun widgetMonthOffset(): Int = prefs.getInt(KEY_WIDGET_OFFSET, 0)

    fun setWidgetMonthOffset(offset: Int) {
        prefs.edit().putInt(KEY_WIDGET_OFFSET, offset.coerceIn(-120, 120)).apply()
    }

    fun setWidgetFontScale(scale: Float) {
        prefs.edit().putFloat(KEY_WIDGET_FONT_SCALE, AppSettings.normalizeFontScale(scale)).apply()
    }

    fun setWidgetTheme(theme: String) {
        prefs.edit().putString(KEY_WIDGET_THEME, AppSettings.normalizeTheme(theme)).apply()
    }

    fun setWidgetBgAlpha(alpha: Int) {
        prefs.edit().putInt(KEY_WIDGET_BG_ALPHA, AppSettings.normalizeAlpha(alpha)).apply()
    }

    fun setSplashEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SPLASH_ENABLED, enabled).apply()
    }

    // ---------- v1.5.0: first-launch setup PIN (verified once, never asked again) ----------
    fun isSetupPinVerified(): Boolean = prefs.getBoolean(KEY_SETUP_PIN_VERIFIED, false)

    fun setSetupPinVerified(verified: Boolean) {
        prefs.edit().putBoolean(KEY_SETUP_PIN_VERIFIED, verified).apply()
    }

    /**
     * Fills Supabase config from BuildConfig (injected via GitHub Actions Secrets)
     * when the user has not entered their own values yet. Returns true when something was filled.
     */
    fun prefillFromBuildConfigIfEmpty(): Boolean {
        val url = BuildConfig.SUPABASE_URL.trim()
        val anon = BuildConfig.SUPABASE_ANON_KEY.trim()
        val couple = BuildConfig.COUPLE_CODE.trim()
        if (url.isBlank() || anon.isBlank()) return false
        val current = load()
        if (current.supabaseUrl.isNotBlank() && current.supabaseAnonKey.isNotBlank()) return false
        val useCouple = if (current.supabaseUrl.isBlank() || current.coupleCode.isBlank() || current.coupleCode == AppSettings.DEFAULT_COUPLE_CODE) {
            couple.ifBlank { current.coupleCode }
        } else {
            current.coupleCode
        }
        save(
            current.copy(
                supabaseUrl = current.supabaseUrl.ifBlank { url },
                supabaseAnonKey = current.supabaseAnonKey.ifBlank { anon },
                coupleCode = useCouple
            )
        )
        return true
    }

    companion object {
        private const val PREFS_NAME = "chohrhaen_settings"
        private const val KEY_URL = "supabase_url"
        private const val KEY_ANON = "supabase_anon_key"
        private const val KEY_COUPLE = "couple_code"
        private const val KEY_NICKNAME = "my_nickname"
        private const val KEY_LAST_SYNC = "last_sync_at"
        private const val KEY_WIDGET_OFFSET = "widget_month_offset"
        private const val KEY_WIDGET_FONT_SCALE = "widget_font_scale"
        private const val KEY_WIDGET_THEME = "widget_theme"
        private const val KEY_WIDGET_BG_ALPHA = "widget_bg_alpha"
        private const val KEY_SPLASH_ENABLED = "splash_enabled"
        private const val KEY_SETUP_PIN_VERIFIED = "setup_pin_verified"
    }
}
