package com.sarim.smotion.storage

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * v10.4 Thread-safe in-app Live Diagnostic Log System.
 * Captures Neural TTS, Local AI (.litertlm), Auto-Pilot, Media Fetcher, and Video Render events
 * so the user can inspect, copy, or export logs directly on Android with zero PC dependency.
 */
object SmotionLogStore {

    enum class Level(val short: String) {
        INFO("I"),
        WARN("W"),
        ERROR("E")
    }

    data class LogEntry(
        val id: Long,
        val timestamp: String,
        val level: Level,
        val tag: String,
        val message: String
    ) {
        fun formatted(): String = "[$timestamp] [${level.short}/$tag] $message"
    }

    private const val MAX_ENTRIES = 500
    private const val LOG_FILE_NAME = "smotion_diagnostics.log"
    private val lock = Any()
    private val buffer = ArrayDeque<LogEntry>(MAX_ENTRIES)
    private var nextId = 1L
    private var appFilesDir: File? = null

    private val _entries = MutableStateFlow<List<LogEntry>>(emptyList())
    val entries: StateFlow<List<LogEntry>> = _entries.asStateFlow()

    fun init(context: Context) {
        synchronized(lock) {
            if (appFilesDir == null) {
                appFilesDir = context.applicationContext.filesDir
            }
        }
        i("App", "Smotion v10.4.0 Diagnostic Logger initialized.")
    }

    fun i(tag: String, message: String) {
        Log.i("Smotion/$tag", message)
        append(Level.INFO, tag, message)
    }

    fun w(tag: String, message: String, throwable: Throwable? = null) {
        val fullMsg = if (throwable != null) {
            "$message (${throwable.javaClass.simpleName}: ${throwable.message ?: "no detail"})"
        } else {
            message
        }
        Log.w("Smotion/$tag", fullMsg, throwable)
        append(Level.WARN, tag, fullMsg)
    }

    fun e(tag: String, message: String, throwable: Throwable? = null) {
        val fullMsg = if (throwable != null) {
            "$message (${throwable.javaClass.simpleName}: ${throwable.message ?: "no detail"})"
        } else {
            message
        }
        Log.e("Smotion/$tag", fullMsg, throwable)
        append(Level.ERROR, tag, fullMsg)
    }

    private fun append(level: Level, tag: String, message: String) {
        val ts = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date())
        val entry = synchronized(lock) {
            val e = LogEntry(
                id = nextId++,
                timestamp = ts,
                level = level,
                tag = tag,
                message = message.replace('\n', ' ').take(900)
            )
            if (buffer.size >= MAX_ENTRIES) {
                buffer.removeFirst()
            }
            buffer.addLast(e)
            _entries.value = buffer.toList()
            e
        }
        val dir = appFilesDir
        if (dir != null) {
            runCatching {
                val file = File(dir, LOG_FILE_NAME)
                if (file.exists() && file.length() > 256 * 1024L) {
                    file.writeText("--- Log rotated at $ts ---\n")
                }
                file.appendText(entry.formatted() + "\n")
            }
        }
    }

    fun getFormattedText(): String {
        val snapshot = synchronized(lock) { buffer.toList() }
        if (snapshot.isEmpty()) return "No diagnostic logs recorded yet."
        return snapshot.joinToString("\n") { it.formatted() }
    }

    fun clear() {
        synchronized(lock) {
            buffer.clear()
            _entries.value = emptyList()
        }
        appFilesDir?.let { dir ->
            runCatching { File(dir, LOG_FILE_NAME).delete() }
        }
    }

    fun exportToDownloads(context: Context): String? {
        val text = getFormattedText()
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "Smotion-Logs-$stamp.txt"
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Smotion")
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return@runCatching null
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(text.toByteArray(Charsets.UTF_8))
                }
                "Downloads/Smotion/$fileName"
            } else {
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "Smotion"
                ).apply { mkdirs() }
                val outFile = File(dir, fileName)
                outFile.writeText(text, Charsets.UTF_8)
                outFile.absolutePath
            }
        }.getOrNull()
    }
}
