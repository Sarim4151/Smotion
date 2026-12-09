package com.sarim.smotion.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

/**
 * Custom Channel Logo PNG Manager (100% On-Device):
 * Stores the user's actual channel logo PNG permanently in app storage so the top-right
 * circular paper seal stamps their real channel logo instead of plain text.
 */
object CustomLogoManager {

    private const val LOGO_DIR = "channel_logo"
    private const val LOGO_FILE = "channel_logo.png"

    @Volatile
    private var cachedLogo: Bitmap? = null

    fun importLogo(context: Context, uri: Uri): Bitmap? {
        return runCatching {
            val dir = File(context.filesDir, LOGO_DIR).apply { mkdirs() }
            val out = File(dir, LOGO_FILE)
            val raw = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                ?: return null
            val scaled = Bitmap.createScaledBitmap(raw, 256, 256, true)
            if (scaled !== raw) raw.recycle()
            FileOutputStream(out).use { fos ->
                scaled.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            cachedLogo = scaled
            scaled
        }.getOrNull()
    }

    fun loadLogo(context: Context): Bitmap? {
        cachedLogo?.let { if (!it.isRecycled) return it }
        val f = File(File(context.filesDir, LOGO_DIR), LOGO_FILE)
        if (!f.exists()) return null
        val bmp = runCatching { BitmapFactory.decodeFile(f.absolutePath) }.getOrNull()
        cachedLogo = bmp
        return bmp
    }

    fun hasLogo(context: Context): Boolean {
        return File(File(context.filesDir, LOGO_DIR), LOGO_FILE).exists()
    }

    fun clearLogo(context: Context) {
        cachedLogo = null
        runCatching { File(File(context.filesDir, LOGO_DIR), LOGO_FILE).delete() }
    }
}
