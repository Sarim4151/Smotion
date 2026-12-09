package com.sarim.smotion.storage

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

/**
 * Custom Font Importer (.ttf / .otf):
 * Copies a user-selected font into private app storage and loads it as an Android Typeface
 * for headlines, kinetic typography, captions, and map labels across preview & 30 fps MP4 export.
 */
object CustomFontManager {

    private const val PREFS = "smotion_font_prefs"
    private const val KEY_PATH = "custom_font_path"
    private const val KEY_NAME = "custom_font_name"

    fun importFont(context: Context, uri: Uri, displayName: String?): Pair<String, Typeface>? {
        return runCatching {
            val dir = File(context.filesDir, "custom_fonts").apply { mkdirs() }
            val ext = if (displayName?.lowercase()?.endsWith(".otf") == true) ".otf" else ".ttf"
            val target = File(dir, "channel_font$ext")
            context.contentResolver.openInputStream(uri)?.use { inp ->
                FileOutputStream(target).use { out -> inp.copyTo(out) }
            } ?: return@runCatching null
            val tf = Typeface.createFromFile(target)
            val label = displayName?.ifBlank { "Custom Channel Font" } ?: "Custom Channel Font"
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_PATH, target.absolutePath)
                .putString(KEY_NAME, label)
                .apply()
            label to tf
        }.getOrNull()
    }

    fun loadSavedFontName(context: Context): String? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val path = prefs.getString(KEY_PATH, null) ?: return null
        if (!File(path).exists()) return null
        return prefs.getString(KEY_NAME, "Custom Channel Font")
    }

    fun loadSavedTypeface(context: Context): Typeface? {
        val path = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_PATH, null)
            ?: return null
        val f = File(path)
        if (!f.exists()) return null
        return runCatching { Typeface.createFromFile(f) }.getOrNull()
    }

    fun clearCustomFont(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.getString(KEY_PATH, null)?.let { runCatching { File(it).delete() } }
        prefs.edit().remove(KEY_PATH).remove(KEY_NAME).apply()
    }
}
