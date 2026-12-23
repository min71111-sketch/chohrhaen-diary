package com.chohrhaen.diary.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * In-app background wallpaper photo (v1.3.0).
 * Stored ONLY in the app's private internal storage (context.filesDir/app_bg_photo.jpg) —
 * never uploaded to Supabase or GitHub.
 *
 * overlayAlpha = how strongly the cream overlay covers the photo (higher = softer/은은하게).
 */
data class BackgroundState(
    val hasPhoto: Boolean = false,
    val mode: String = BackgroundStore.MODE_NORMAL
) {
    val overlayAlpha: Float
        get() = when (mode) {
            BackgroundStore.MODE_SOFT -> 0.84f
            BackgroundStore.MODE_CLEAR -> 0.52f
            else -> 0.70f
        }

    val label: String
        get() = when (mode) {
            BackgroundStore.MODE_SOFT -> "은은하게"
            BackgroundStore.MODE_CLEAR -> "선명하게"
            else -> "보통"
        }
}

object BackgroundStore {
    const val FILE_NAME = "app_bg_photo.jpg"
    const val MODE_SOFT = "soft"
    const val MODE_NORMAL = "normal"
    const val MODE_CLEAR = "clear"

    private const val PREFS_NAME = "chohrhaen_background"
    private const val KEY_MODE = "bg_mode"

    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()

    private fun notifyChanged() {
        _revision.value = _revision.value + 1
    }

    fun photoFile(context: Context): File = File(context.applicationContext.filesDir, FILE_NAME)

    fun hasPhoto(context: Context): Boolean {
        return try {
            val file = photoFile(context)
            file.exists() && file.length() > 0L
        } catch (_: Exception) {
            false
        }
    }

    fun normalizeMode(mode: String?): String = when (mode) {
        MODE_SOFT -> MODE_SOFT
        MODE_CLEAR -> MODE_CLEAR
        else -> MODE_NORMAL
    }

    fun load(context: Context): BackgroundState {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return BackgroundState(
            hasPhoto = hasPhoto(context),
            mode = normalizeMode(prefs.getString(KEY_MODE, MODE_NORMAL))
        )
    }

    fun setMode(context: Context, mode: String) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MODE, normalizeMode(mode))
            .apply()
        notifyChanged()
    }

    /** Compresses the picked gallery image (max 1280px, JPEG 80%) into private app storage. */
    fun saveFromUri(context: Context, uri: Uri): Boolean {
        val target = photoFile(context)
        val processed = PhotoProcessor.processToFile(context, uri, target)
        val ok = processed != null && hasPhoto(context)
        if (ok) notifyChanged()
        return ok
    }

    fun delete(context: Context) {
        try {
            val file = photoFile(context)
            if (file.exists()) file.delete()
        } catch (_: Exception) {
        }
        notifyChanged()
    }
}
