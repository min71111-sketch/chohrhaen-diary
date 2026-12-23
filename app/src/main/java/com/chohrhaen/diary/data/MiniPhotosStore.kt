package com.chohrhaen.diary.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/** v1.4.0: what a mini-photo slot shows right now (visible=false → hidden across the app). */
data class MiniPhotoDisplay(
    val file: File? = null,
    val visible: Boolean = false,
    val isCustom: Boolean = false
)

/**
 * Cute mini couple photos (v1.4.0) — up to 3 small photos picked from the gallery.
 *
 * Stored ONLY in the app's private internal storage:
 *   context.filesDir/mini_photo_1.jpg .. mini_photo_3.jpg
 * They are never uploaded to Supabase or GitHub (and never bundled in the repo/ZIP).
 *
 * The user has full control (v1.4.0 steering):
 *  - [isVisible]: master switch "앱 안에 미니 사진 표시하기" — when OFF every mini photo is hidden
 *    across Calendar / D-Day / Notes / Settings profile card.
 *  - [useGalleryFallback]: when ON, an empty slot borrows the most recent photos from the shared
 *    "사진기록" gallery (newest first: slot 1 → newest, slot 2 → 2nd, slot 3 → 3rd), and shows a
 *    cute pastel heart if the gallery is empty. When OFF, empty slots stay hidden.
 *  - Each slot can be picked / replaced / removed (빼기).
 */
object MiniPhotosStore {
    const val SLOT_COUNT = 3
    private const val FILE_PREFIX = "mini_photo_"
    private const val FILE_SUFFIX = ".jpg"
    private const val MAX_DIMENSION = 480
    private const val JPEG_QUALITY = 82

    private const val PREFS_NAME = "chohrhaen_mini_photos"
    private const val KEY_VISIBLE = "mini_visible"
    private const val KEY_GALLERY_FALLBACK = "mini_gallery_fallback"

    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()

    private fun notifyChanged() {
        _revision.value = _revision.value + 1
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Master switch: show mini couple photos across the app (default ON). */
    fun isVisible(context: Context): Boolean = prefs(context).getBoolean(KEY_VISIBLE, true)

    fun setVisible(context: Context, visible: Boolean) {
        prefs(context).edit().putBoolean(KEY_VISIBLE, visible).apply()
        notifyChanged()
    }

    /** When ON, empty slots borrow recent shared gallery photos (or a heart if none). */
    fun useGalleryFallback(context: Context): Boolean = prefs(context).getBoolean(KEY_GALLERY_FALLBACK, true)

    fun setUseGalleryFallback(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_GALLERY_FALLBACK, enabled).apply()
        notifyChanged()
    }

    fun slotLabel(slot: Int): String = "${slot}번 미니 사진"

    fun photoFile(context: Context, slot: Int): File {
        val safe = slot.coerceIn(1, SLOT_COUNT)
        return File(context.applicationContext.filesDir, "$FILE_PREFIX$safe$FILE_SUFFIX")
    }

    fun hasPhoto(context: Context, slot: Int): Boolean = customPhotoFile(context, slot) != null

    /** The user-picked file for this slot, or null when the slot was not picked / was removed. */
    fun customPhotoFile(context: Context, slot: Int): File? {
        return try {
            val file = photoFile(context, slot)
            if (file.exists() && file.length() > 0L) file else null
        } catch (_: Exception) {
            null
        }
    }

    /** Most recent local file from the shared "사진기록" gallery for this slot's fallback position. */
    fun galleryPhotoFile(context: Context, slot: Int, data: DiaryData): File? {
        val gallery = data.photos
            .filter { !it.deleted && it.localPath.isNotBlank() }
            .sortedWith(compareByDescending<PhotoRecord> { it.date }.thenByDescending { it.updatedAt })
        val pick = gallery.getOrNull(slot - 1) ?: return null
        val file = DiaryRepository.photoFile(context, pick.localPath)
        return if (file.exists() && file.length() > 0L) file else null
    }

    /** Number of slots that hold a user-picked custom mini photo (0..3). */
    fun count(context: Context): Int {
        var n = 0
        for (slot in 1..SLOT_COUNT) {
            if (hasPhoto(context, slot)) n += 1
        }
        return n
    }

    /** Compresses the picked gallery image (max 480px, JPEG 82%) into private app storage. */
    fun saveFromUri(context: Context, slot: Int, uri: Uri): Boolean {
        val target = photoFile(context, slot)
        val processed = PhotoProcessor.processToFile(
            context = context,
            uri = uri,
            targetFile = target,
            maxDimension = MAX_DIMENSION,
            quality = JPEG_QUALITY
        )
        val ok = processed != null && hasPhoto(context, slot)
        if (ok) notifyChanged()
        return ok
    }

    fun delete(context: Context, slot: Int) {
        try {
            val file = photoFile(context, slot)
            if (file.exists()) file.delete()
        } catch (_: Exception) {
        }
        notifyChanged()
    }

    /**
     * Resolves what each of the 3 slots should show across the app:
     *  - master switch OFF → every slot hidden
     *  - custom photo picked → show it
     *  - custom empty + gallery fallback ON → recent shared gallery photo, else heart placeholder (visible, file=null)
     *  - custom empty + gallery fallback OFF → hidden
     */
    fun resolveDisplay(context: Context, data: DiaryData): List<MiniPhotoDisplay> {
        val master = isVisible(context)
        val fallback = useGalleryFallback(context)
        return (1..SLOT_COUNT).map { slot ->
            if (!master) {
                MiniPhotoDisplay(file = null, visible = false, isCustom = false)
            } else {
                val custom = customPhotoFile(context, slot)
                if (custom != null) {
                    MiniPhotoDisplay(file = custom, visible = true, isCustom = true)
                } else if (fallback) {
                    MiniPhotoDisplay(file = galleryPhotoFile(context, slot, data), visible = true, isCustom = false)
                } else {
                    MiniPhotoDisplay(file = null, visible = false, isCustom = false)
                }
            }
        }
    }
}
