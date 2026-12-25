package com.example.myapplication.data

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.FileProvider
import com.example.myapplication.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * "Отправить журнал": what the app has logged since it started, with what it runs on, as a file
 * for whoever is asked to look into something that doesn't work on someone else's phone — a
 * friend's clips that never show, say.
 *
 * It also keeps uncaught crash stacktraces across restarts, recent system exit reasons (including
 * native crashes and ANRs via [ActivityManager.getHistoricalProcessExitReasons]), and the app's
 * own `logcat -b crash` ring buffer so fatal traces from a dead PID are never lost after restart.
 *
 * It says which accounts are connected, not whose; and what the log carries that is no one else's
 * business goes: the queries of addresses (stream links are signed for the phone's address, and
 * name it), tokens, cookies.
 */
object DiagnosticsReport {
    private const val LOG_LINES = 6000
    private const val CRASH_LOG_LINES = 400
    private const val MAX_EXIT_REASONS = 8
    private const val MAX_ANR_TRACE_LINES = 120
    private const val MAX_ANR_TRACE_CHARS = 16 * 1024
    private const val LOGCAT_TIMEOUT_SECONDS = 5L
    internal const val MAX_SAVED_CRASHES = 3
    internal const val MAX_SAVED_CRASH_BYTES = 48 * 1024
    internal const val MAX_CRASH_TRACE_LINES = 200
    internal const val MAX_CRASH_RECORD_CHARS = 16 * 1024
    internal const val CRASH_ENTRY_SEPARATOR = "\n--- crash ---\n"

    private const val CRASH_DIR = "diagnostics"
    private const val CRASH_FILE = "last-crash.txt"

    private val crashHandlerInstalled = AtomicBoolean(false)
    private val handlingCrash = AtomicBoolean(false)

    /**
     * Installs an idempotent default [Thread.UncaughtExceptionHandler] that synchronously writes
     * a redacted crash record to app-private storage before delegating to the previous handler.
     */
    fun installCrashHandler(context: Context) {
        if (!crashHandlerInstalled.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            if (handlingCrash.compareAndSet(false, true)) {
                try {
                    val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS Z", Locale.US).format(Date())
                    val record = formatCrashRecord(
                        threadName = thread.name,
                        threadId = thread.id,
                        throwable = throwable,
                        versionName = BuildConfig.VERSION_NAME,
                        versionCode = BuildConfig.VERSION_CODE,
                        pid = android.os.Process.myPid(),
                        timestamp = timestamp
                    )
                    recordCrashToFile(crashFile(appContext), record)
                } catch (_: Throwable) {
                    // Never mask the original crash if writing diagnostics fails.
                } finally {
                    handlingCrash.set(false)
                }
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    private fun crashFile(context: Context): File =
        File(File(context.filesDir, CRASH_DIR), CRASH_FILE)

    suspend fun share(context: Context, settings: SettingsRepository) {
        val file = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "shared").apply { mkdirs() }
            File(dir, "youcloud-journal.txt").apply { writeText(report(context, settings)) }
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, "Журнал YouCloud ${BuildConfig.VERSION_NAME}")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, "Отправить журнал").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun report(context: Context, settings: SettingsRepository): String = buildString {
        val memory = ActivityManager.MemoryInfo().also {
            context.getSystemService(ActivityManager::class.java)?.getMemoryInfo(it)
        }
        fun yesNo(value: Boolean) = if (value) "да" else "нет"
        appendLine("YouCloud ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("Собран: ${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())}, PID: ${android.os.Process.myPid()}")
        appendLine("Телефон: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE}), Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
        appendLine("Процессор: ${Build.SUPPORTED_ABIS.joinToString()}; ${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}")
        appendLine("Память: ${memory.totalMem / (1 shl 20)} МБ, свободно ${memory.availMem / (1 shl 20)} МБ${if (memory.lowMemory) ", мало" else ""}")
        appendLine("VP9 в железе: ${yesNo(VideoDecoders.vp9(context))}")
        appendLine("yt-dlp: ${runCatching { com.yausername.youtubedl_android.YoutubeDL.versionName(context) }.getOrNull() ?: "не обновлялся"}")
        appendLine("Аккаунты: Яндекс ${yesNo(settings.yandexTokenValue().isNotBlank())}, YouTube Music ${yesNo(settings.ytMusicAuth() != null)}, SoundCloud ${yesNo(settings.oauthTokenValue().isNotBlank())}")
        appendLine(
            "Настройки: клипы ${yesNo(settings.playerVideos.value)}, клипы с YouTube ${yesNo(settings.videoYouTube.value)}, " +
                "видеошоты Яндекса ${yesNo(settings.videoYandex.value)}, кроссфейд ${settings.crossfadeSeconds.value} с, " +
                "автопродолжение ${yesNo(settings.autoContinue.value)}"
        )

        val savedCrashes = readSavedCrashes(crashFile(context))
        if (savedCrashes.isNotBlank()) {
            appendLine()
            appendLine("— сохранённые сбои —")
            savedCrashes.lineSequence().forEach { appendLine(redact(it)) }
        }

        val exitReasons = historicalExitReasonLines(context)
        if (exitReasons.isNotEmpty()) {
            appendLine()
            appendLine("— причины прошлых завершений —")
            exitReasons.forEach { appendLine(redact(it)) }
        }

        val crashLog = filterCrashLogLines(crashLogLines())
        if (crashLog.isNotEmpty()) {
            appendLine()
            appendLine("— журнал сбоев (logcat -b crash) —")
            crashLog.forEach { appendLine(redact(it)) }
        }

        appendLine()
        appendLine("— журнал —")
        logLines().forEach { appendLine(redact(it)) }
    }

    /** This run of the app's own log: an app reads only its own, and no permission is needed. */
    private fun logLines(): List<String> = runLogcat(
        "logcat", "-d", "-v", "time", "--pid", android.os.Process.myPid().toString(), "-t", LOG_LINES.toString()
    ).getOrElse { listOf("(журнал не прочитался: $it)") }

    /**
     * Crash buffer for this app's UID without `--pid`: includes fatal Java/native crash traces
     * from a recently restarted prior PID if still present in `logd`'s ring buffer.
     */
    private fun crashLogLines(): List<String> = runLogcat(
        "logcat", "-b", "crash", "-d", "-v", "time", "-t", CRASH_LOG_LINES.toString()
    ).getOrDefault(emptyList())

    private fun runLogcat(vararg command: String): Result<List<String>> = runCatching {
        val process = ProcessBuilder(*command).redirectErrorStream(true).start()
        try {
            val lines = process.inputStream.bufferedReader().use { it.readLines() }
            if (!process.waitFor(LOGCAT_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                process.destroyForcibly()
            }
            lines
        } catch (t: Throwable) {
            process.destroyForcibly()
            throw t
        }
    }

    private fun historicalExitReasonLines(context: Context): List<String> = runCatching {
        val am = context.getSystemService(ActivityManager::class.java) ?: return@runCatching emptyList()
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val reasons = am.getHistoricalProcessExitReasons(context.packageName, 0, MAX_EXIT_REASONS)
        val out = ArrayList<String>(reasons.size)
        for (info in reasons) {
            out += formatExitReasonLine(
                timestamp = fmt.format(Date(info.timestamp)),
                pid = info.pid,
                reason = info.reason,
                status = info.status,
                importance = info.importance,
                pssKb = info.pss,
                rssKb = info.rss,
                description = info.description
            )
            // Only ANR traces are guaranteed UTF-8 plain text; REASON_CRASH_NATIVE traces are binary protobuf tombstones.
            if (info.reason == ApplicationExitInfo.REASON_ANR) {
                runCatching {
                    info.traceInputStream?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                        var chars = 0
                        var lines = 0
                        while (lines < MAX_ANR_TRACE_LINES && chars < MAX_ANR_TRACE_CHARS) {
                            val line = reader.readLine() ?: break
                            out += "  $line"
                            lines++
                            chars += line.length + 1
                        }
                    }
                }
            }
        }
        out
    }.getOrDefault(emptyList())

    private fun readSavedCrashes(file: File): String = runCatching {
        if (!file.isFile) return@runCatching ""
        val text = file.readText(Charsets.UTF_8).trim()
        if (text.toByteArray(Charsets.UTF_8).size <= MAX_SAVED_CRASH_BYTES) {
            text
        } else {
            truncateUtf8(text, MAX_SAVED_CRASH_BYTES)
        }
    }.getOrDefault("")

    internal fun formatCrashRecord(
        threadName: String,
        threadId: Long,
        throwable: Throwable,
        versionName: String,
        versionCode: Int,
        pid: Int,
        timestamp: String
    ): String {
        val traceText = StringWriter().also { sw ->
            PrintWriter(sw).use { pw -> throwable.printStackTrace(pw) }
        }.toString()
        val rawLines = traceText.lines()
        val keptLines = if (rawLines.size <= MAX_CRASH_TRACE_LINES) {
            rawLines
        } else {
            val keep = BooleanArray(rawLines.size)
            val headCount = minOf(120, rawLines.size)
            for (i in 0 until headCount) keep[i] = true
            // Always preserve every `Caused by:` / `Suppressed:` header and its top frames.
            for (i in rawLines.indices) {
                val trimmed = rawLines[i].trimStart()
                if (trimmed.startsWith("Caused by:") || trimmed.startsWith("Suppressed:")) {
                    val end = minOf(rawLines.size, i + 13)
                    for (j in i until end) keep[j] = true
                }
            }
            val tailStart = (rawLines.size - 20).coerceAtLeast(0)
            for (i in tailStart until rawLines.size) keep[i] = true

            buildList {
                var i = 0
                while (i < rawLines.size) {
                    if (keep[i]) {
                        add(rawLines[i])
                        i++
                    } else {
                        val start = i
                        while (i < rawLines.size && !keep[i]) i++
                        add("... (${i - start} lines omitted) ...")
                    }
                }
            }
        }
        val body = buildString {
            appendLine("Время: $timestamp")
            appendLine("Версия: $versionName ($versionCode), PID: $pid, поток: $threadName (#$threadId)")
            for (line in keptLines) {
                appendLine(redact(line))
            }
        }.trimEnd()
        return if (body.length <= MAX_CRASH_RECORD_CHARS) {
            body
        } else {
            body.take(MAX_CRASH_RECORD_CHARS) + "\n... (truncated)"
        }
    }

    internal fun appendCrashRecord(
        existing: String?,
        record: String,
        maxEntries: Int = MAX_SAVED_CRASHES,
        maxBytes: Int = MAX_SAVED_CRASH_BYTES
    ): String {
        val cleanNew = record.trim()
        if (cleanNew.isEmpty()) return existing?.trim().orEmpty()
        val prior = existing
            ?.split(CRASH_ENTRY_SEPARATOR)
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
        val entries = (listOf(cleanNew) + prior).take(maxEntries.coerceAtLeast(1))
        val kept = mutableListOf<String>()
        var totalBytes = 0
        for (entry in entries) {
            val sepBytes = if (kept.isEmpty()) 0 else CRASH_ENTRY_SEPARATOR.toByteArray(Charsets.UTF_8).size
            val entryBytes = entry.toByteArray(Charsets.UTF_8).size
            if (kept.isNotEmpty() && totalBytes + sepBytes + entryBytes > maxBytes) break
            kept += entry
            totalBytes += sepBytes + entryBytes
        }
        val joined = kept.joinToString(CRASH_ENTRY_SEPARATOR)
        if (joined.toByteArray(Charsets.UTF_8).size <= maxBytes) return joined
        return truncateUtf8(joined, maxBytes)
    }

    internal fun recordCrashToFile(
        file: File,
        record: String,
        maxEntries: Int = MAX_SAVED_CRASHES,
        maxBytes: Int = MAX_SAVED_CRASH_BYTES
    ) {
        val parent = file.parentFile
        if (parent != null && !parent.exists()) parent.mkdirs()
        val existing = runCatching { if (file.isFile) file.readText(Charsets.UTF_8) else null }.getOrNull()
        val updated = appendCrashRecord(existing, record, maxEntries, maxBytes)
        val tmp = File(file.parentFile, "${file.name}.tmp")
        try {
            tmp.writeText(updated, Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.writeText(updated, Charsets.UTF_8)
                tmp.delete()
            }
        } catch (_: Throwable) {
            runCatching { tmp.delete() }
            file.writeText(updated, Charsets.UTF_8)
        }
    }

    internal fun filterCrashLogLines(lines: List<String>): List<String> {
        val meaningful = lines.filter { line ->
            val trimmed = line.trim()
            trimmed.isNotEmpty() && !trimmed.startsWith("--------- beginning of ")
        }
        return meaningful.map(::redact)
    }

    internal fun formatExitReasonLine(
        timestamp: String,
        pid: Int,
        reason: Int,
        status: Int,
        importance: Int,
        pssKb: Long,
        rssKb: Long,
        description: String?
    ): String {
        val reasonLabel = exitReasonName(reason)
        val statusLabel = when (reason) {
            ApplicationExitInfo.REASON_CRASH_NATIVE,
            ApplicationExitInfo.REASON_SIGNALED -> signalName(status)?.let { "$status ($it)" } ?: status.toString()
            else -> status.toString()
        }
        val pssMb = pssKb / 1024L
        val rssMb = rssKb / 1024L
        val desc = description?.trim()?.takeIf { it.isNotEmpty() }?.let { " | ${redact(it)}" }.orEmpty()
        return "$timestamp PID=$pid reason=$reasonLabel status=$statusLabel imp=$importance pss=${pssMb}MB rss=${rssMb}MB$desc"
    }

    internal fun exitReasonName(reason: Int): String = when (reason) {
        ApplicationExitInfo.REASON_EXIT_SELF -> "EXIT_SELF"
        ApplicationExitInfo.REASON_SIGNALED -> "SIGNALED"
        ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY"
        ApplicationExitInfo.REASON_CRASH -> "CRASH"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "CRASH_NATIVE"
        ApplicationExitInfo.REASON_ANR -> "ANR"
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "INITIALIZATION_FAILURE"
        ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "PERMISSION_CHANGE"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "EXCESSIVE_RESOURCE_USAGE"
        ApplicationExitInfo.REASON_USER_REQUESTED -> "USER_REQUESTED"
        ApplicationExitInfo.REASON_USER_STOPPED -> "USER_STOPPED"
        ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "DEPENDENCY_DIED"
        ApplicationExitInfo.REASON_OTHER -> "OTHER"
        ApplicationExitInfo.REASON_FREEZER -> "FREEZER"
        ApplicationExitInfo.REASON_PACKAGE_STATE_CHANGE -> "PACKAGE_STATE_CHANGE"
        ApplicationExitInfo.REASON_PACKAGE_UPDATED -> "PACKAGE_UPDATED"
        else -> "UNKNOWN($reason)"
    }

    internal fun signalName(signal: Int): String? = when (signal) {
        4 -> "SIGILL"
        5 -> "SIGTRAP"
        6 -> "SIGABRT"
        7 -> "SIGBUS"
        8 -> "SIGFPE"
        9 -> "SIGKILL"
        11 -> "SIGSEGV"
        15 -> "SIGTERM"
        31 -> "SIGSYS"
        else -> null
    }

    private fun truncateUtf8(text: String, maxBytes: Int): String {
        if (maxBytes <= 0) return ""
        val bytes = text.toByteArray(Charsets.UTF_8)
        if (bytes.size <= maxBytes) return text
        var end = maxBytes
        // Avoid splitting a multi-byte UTF-8 sequence.
        while (end > 0 && (bytes[end].toInt() and 0xC0) == 0x80) end--
        return String(bytes, 0, end, Charsets.UTF_8)
    }

    private val URL_QUERY = Regex("""(https?://[^\s?"'<>]+)\?[^\s"'<>]*""")
    private val CREDENTIAL_HEADER = Regex("""(?i)\b(authorization|proxy-authorization|set-cookie|cookie)["']?\s*[:=]\s*[^\r\n]+""")
    private val SECRET = Regex("""(?i)\b(oauth|bearer|token|authorization|cookie|sapisid\w*|client_id|access_token|refresh_token|code_verifier|sp_dc)\b(\s*[:=]\s*|\s+)("[^"]*"|[^\s,;&]+)""")

    /** A line without what is no one else's: the queries of addresses, tokens, cookies. */
    internal fun redact(line: String): String = line
        .replace(URL_QUERY, "$1?…")
        .replace(CREDENTIAL_HEADER) { "${it.groupValues[1]}: …" }
        .replace(SECRET) { "${it.groupValues[1]}${it.groupValues[2]}…" }
}
