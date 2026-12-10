package com.sarim.smotion.storage

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

/**
 * v10.24 Pro Documentary Font Studio + Custom Font Importer (.ttf / .otf).
 * Supports both bundled studio editorial fonts in assets/fonts/ and user-imported fonts.
 */
object CustomFontManager {

    private const val PREFS = "smotion_font_prefs"
    private const val KEY_PATH = "custom_font_path"
    private const val KEY_NAME = "custom_font_name"
    private const val ASSET_PREFIX = "asset://fonts/"

    data class BundledFontOption(val fileName: String, val displayName: String)

    private val KNOWN_BUNDLED = listOf(
        BundledFontOption("PlayfairDisplay-Bold.ttf", "Playfair Editorial"),
        BundledFontOption("Oswald-Bold.ttf", "Oswald Documentary"),
        BundledFontOption("Cinzel-Bold.ttf", "Cinzel Mythology"),
        BundledFontOption("CourierPrime-Bold.ttf", "Courier Dossier"),
        BundledFontOption("Merriweather-Bold.ttf", "Merriweather Press"),
        BundledFontOption("Bangers-Regular.ttf", "Bangers Comic")
    )

    fun listBundledFonts(context: Context): List<BundledFontOption> {
        val available = runCatching { context.assets.list("fonts")?.toSet() ?: emptySet() }.getOrDefault(emptySet())
        return KNOWN_BUNDLED.filter { it.fileName in available }
    }

    fun selectBundledFont(context: Context, fileName: String, displayName: String): Pair<String, Typeface>? {
        return runCatching {
            val tf = Typeface.createFromAsset(context.assets, "fonts/$fileName")
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_PATH, "$ASSET_PREFIX$fileName")
                .putString(KEY_NAME, displayName)
                .apply()
            displayName to tf
        }.getOrNull()
    }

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
        if (path.startsWith(ASSET_PREFIX)) {
            return prefs.getString(KEY_NAME, "Studio Font")
        }
        if (!File(path).exists()) return null
        return prefs.getString(KEY_NAME, "Custom Channel Font")
    }

    fun loadSavedTypeface(context: Context): Typeface? {
        val path = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_PATH, null)
            ?: return null
        if (path.startsWith(ASSET_PREFIX)) {
            val file = path.removePrefix(ASSET_PREFIX)
            return runCatching { Typeface.createFromAsset(context.assets, "fonts/$file") }.getOrNull()
        }
        val f = File(path)
        if (!f.exists()) return null
        return runCatching { Typeface.createFromFile(f) }.getOrNull()
    }

    fun clearCustomFont(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.getString(KEY_PATH, null)?.let {
            if (!it.startsWith(ASSET_PREFIX)) runCatching { File(it).delete() }
        }
        prefs.edit().remove(KEY_PATH).remove(KEY_NAME).apply()
    }
}
