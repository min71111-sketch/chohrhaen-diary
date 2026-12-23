package com.chohrhaen.diary.data

import android.content.Context
import android.net.Uri
import java.io.File

/**
 * Opening splash photo — stored ONLY in the app's private internal storage
 * (context.filesDir/splash_photo.jpg). It is never uploaded to Supabase or GitHub.
 */
object SplashStore {
    const val FILE_NAME = "splash_photo.jpg"

    fun photoFile(context: Context): File = File(context.applicationContext.filesDir, FILE_NAME)

    fun hasPhoto(context: Context): Boolean {
        val file = photoFile(context)
        return try {
            file.exists() && file.length() > 0L
        } catch (_: Exception) {
            false
        }
    }

    /** Compresses the picked gallery image (max 1280px, JPEG 80%) into private app storage. */
    fun saveFromUri(context: Context, uri: Uri): Boolean {
        val target = photoFile(context)
        val processed = PhotoProcessor.processToFile(context, uri, target)
        return processed != null && hasPhoto(context)
    }

    fun delete(context: Context) {
        try {
            val file = photoFile(context)
            if (file.exists()) file.delete()
        } catch (_: Exception) {
        }
    }
}
