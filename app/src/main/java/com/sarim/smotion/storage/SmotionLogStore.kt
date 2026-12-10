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
import java.util.concurrent.Executors

/**
 * v10.18 Persistent, Crash-Safe In-App Diagnostic Log System.
 * - Installs a global UncaughtExceptionHandler so crashes are written synchronously to disk
 *   before the Android process exits.
 * - Restores the previous session's log tail and any captured crash stack trace on next launch
 *   so logs never reset to blank after a crash.
 * - Performs routine disk appends on a background single-thread executor to keep UI editing smooth.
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

    private const val MAX_ENTRIES = 600
    private const val RESTORE_TAIL_LINES = 300
    private const val LOG_FILE_NAME = "smotion_diagnostics.log"
    private const val CRASH_FILE_NAME = "smotion_last_crash.txt"
    private val lock = Any()
    private val buffer = ArrayDeque<LogEntry>(MAX_ENTRIES)
    private var nextId = 1L
    private var appFilesDir: File? = null
    @Volatile
    private var initialized = false
    private val ioExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "SmotionLogWriter").apply { isDaemon = true }
    }

    private val _entries = MutableStateFlow<List<LogEntry>>(emptyList())
    val entries: StateFlow<List<LogEntry>> = _entries.asStateFlow()

    fun init(context: Context) {
        synchronized(lock) {
            if (appFilesDir == null) {
                appFilesDir = context.applicationContext.filesDir
            }
            if (initialized) return
            initialized = true
            restorePreviousLogsLocked()
        }
        installCrashHandler()
        val ver = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "10.27.2"
        i("App", "Smotion v$ver Diagnostic Logger initialized (crash persistence active).")
    }

    private fun restorePreviousLogsLocked() {
        val dir = appFilesDir ?: return
        runCatching {
            val crashFile = File(dir, CRASH_FILE_NAME)
            if (crashFile.exists() && crashFile.length() > 0L) {
                val crashLines = crashFile.readLines(Charsets.UTF_8).take(80)
                if (crashLines.isNotEmpty()) {
                    pushEntryLocked(
                        LogEntry(
                            id = nextId++,
                            timestamp = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date()),
                            level = Level.ERROR,
                            tag = "LAST_CRASH",
                            message = "=== PREVIOUS SESSION CRASH CAPTURED ==="
                        )
                    )
                    crashLines.forEach { line ->
                        if (line.isNotBlank()) {
                            pushEntryLocked(
                                LogEntry(
                                    id = nextId++,
                                    timestamp = "CRASH",
                                    level = Level.ERROR,
                                    tag = "Trace",
                                    message = line.take(900)
                                )
                            )
                        }
                    }
                }
            }

            val logFile = File(dir, LOG_FILE_NAME)
            if (logFile.exists() && logFile.length() > 0L) {
                val allLines = logFile.readLines(Charsets.UTF_8)
                val tail = if (allLines.size > RESTORE_TAIL_LINES) {
                    allLines.subList(allLines.size - RESTORE_TAIL_LINES, allLines.size)
                } else {
                    allLines
                }
                if (tail.isNotEmpty()) {
                    tail.forEach { raw ->
                        parseStoredLine(raw)?.let { pushEntryLocked(it) }
                    }
                }
            }
            _entries.value = buffer.toList()
        }
    }

    private fun parseStoredLine(raw: String): LogEntry? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("[") && trimmed.contains("] [")) {
            val tsEnd = trimmed.indexOf(']')
            val tagStart = trimmed.indexOf('[', tsEnd + 1)
            val tagEnd = if (tagStart > 0) trimmed.indexOf(']', tagStart + 1) else -1
            if (tsEnd > 1 && tagEnd > tagStart + 2) {
                val ts = trimmed.substring(1, tsEnd)
                val levelTag = trimmed.substring(tagStart + 1, tagEnd)
                val slashIdx = levelTag.indexOf('/')
                val lvlChar = if (slashIdx > 0) levelTag.substring(0, slashIdx) else "I"
                val tag = if (slashIdx > 0) levelTag.substring(slashIdx + 1) else levelTag
                val msg = trimmed.substring(tagEnd + 1).trimStart()
                val level = when (lvlChar) {
                    "E" -> Level.ERROR
                    "W" -> Level.WARN
                    else -> Level.INFO
                }
                return LogEntry(
                    id = nextId++,
                    timestamp = ts,
                    level = level,
                    tag = tag,
                    message = msg.take(900)
                )
            }
        }
        return LogEntry(
            id = nextId++,
            timestamp = "PREV",
            level = if (trimmed.contains("CRASH", ignoreCase = true) || trimmed.contains("Exception")) Level.ERROR else Level.INFO,
            tag = "Prev",
            message = trimmed.take(900)
        )
    }

    private fun pushEntryLocked(entry: LogEntry) {
        if (buffer.size >= MAX_ENTRIES) {
            buffer.removeFirst()
        }
        buffer.addLast(entry)
    }

    private fun installCrashHandler() {
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        if (prev is SmotionCrashHandler) return
        Thread.setDefaultUncaughtExceptionHandler(SmotionCrashHandler(prev))
    }

    private class SmotionCrashHandler(
        private val previous: Thread.UncaughtExceptionHandler?
    ) : Thread.UncaughtExceptionHandler {
        override fun uncaughtException(thread: Thread, throwable: Throwable) {
            writeCrashSync(thread, throwable)
            previous?.uncaughtException(thread, throwable)
        }
    }

    private fun writeCrashSync(thread: Thread, throwable: Throwable) {
        val dir = appFilesDir ?: return
        runCatching {
            val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
            val stack = Log.getStackTraceString(throwable)
            val report = buildString {
                appendLine("=== SMOTION CRASH REPORT ($ts) ===")
                appendLine("Thread: ${thread.name}")
                appendLine("Exception: ${throwable.javaClass.name}: ${throwable.message ?: "no detail"}")
                appendLine(stack)
                appendLine("=== END CRASH REPORT ===")
            }
            File(dir, CRASH_FILE_NAME).writeText(report, Charsets.UTF_8)
            val logFile = File(dir, LOG_FILE_NAME)
            logFile.appendText("[$ts] [E/CRASH] Uncaught exception on ${thread.name}: ${throwable.javaClass.simpleName}: ${throwable.message}\n$stack\n")
        }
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
            pushEntryLocked(e)
            _entries.value = buffer.toList()
            e
        }
        val dir = appFilesDir ?: return
        val line = entry.formatted() + "\n"
        ioExecutor.execute {
            runCatching {
                val file = File(dir, LOG_FILE_NAME)
                if (file.exists() && file.length() > 512 * 1024L) {
                    val tail = file.readLines(Charsets.UTF_8).takeLast(RESTORE_TAIL_LINES)
                    file.writeText("--- Log rotated at $ts ---\n" + tail.joinToString("\n") + "\n")
                }
                file.appendText(line)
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
            ioExecutor.execute {
                runCatching {
                    File(dir, LOG_FILE_NAME).delete()
                    File(dir, CRASH_FILE_NAME).delete()
                }
            }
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
