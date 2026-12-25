package com.example.myapplication.data

import android.content.Context
import android.net.Uri
import android.webkit.CookieManager
import com.example.myapplication.BuildConfig
import com.example.myapplication.i18n.tr
import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Full local data export & import for migrating YouCloud cleanly between separate package IDs
 * (for example when moving from `com.example.myapplication` to a new package in v8.6) or backing
 * up to another phone.
 *
 * Archive format: standard ZIP (`*.youcloud-backup.zip`) containing:
 * - `manifest.json`: schema version, app version, source packageName, timestamp, entry counts.
 * - `prefs.json`: all user SharedPreferences (`app_settings`, `favorite_tracks`, `playlists_store`,
 *   `listening_history`, `favorites_sync`, `social`, `spotify_session`, `soundcloud_mixes_cache`).
 * - `cookies.json`: WebView session cookies for Spotify / SoundCloud / YouTube / Yandex so signed-in
 *   web sessions survive migration too.
 * - `files/<relative>`: downloaded tracks (`offline_music/`), covers (`offline_art/`), offline
 *   clips (`offline_video/`), imported local audio/art (`local_music/`, `local_music_artworks/`),
 *   lyrics caches (`lyrics/`, `lyrics-lrclib/`), listening stats (`plays.jsonl`), saved queue/radio
 *   state, pending offline action queue, and Spotify audio metadata.
 *
 * Security & portability:
 * - Zip-slip protection rejects `..`, absolute paths, and non-whitelisted roots on import.
 * - Paths inside restored JSON preferences (`offline_music`, `offline_art`, `offline_video`,
 *   `local_music`, `local_music_artworks`) are automatically rebased to the target app's
 *   `filesDir` so files move seamlessly across different `applicationId`s.
 */
object AppBackupManager {

    const val FORMAT_VERSION = 1
    private const val MANIFEST_ENTRY = "manifest.json"
    private const val PREFS_ENTRY = "prefs.json"
    private const val COOKIES_ENTRY = "cookies.json"
    private const val FILES_PREFIX = "files/"

    /** SharedPreferences files that carry user state, library, settings, and sessions. */
    internal val BACKUP_PREF_NAMES = listOf(
        "app_settings",
        "favorite_tracks",
        "playlists_store",
        "listening_history",
        "favorites_sync",
        "social",
        "spotify_session",
        "soundcloud_mixes_cache"
    )

    /** Top-level directories under `filesDir` included in the archive. */
    internal val BACKUP_DIRS = listOf(
        "offline_music",
        "offline_art",
        "offline_video",
        "local_music",
        "local_music_artworks",
        "lyrics",
        "lyrics-lrclib"
    )

    /** Top-level files under `filesDir` included in the archive. */
    internal val BACKUP_ROOT_FILES = listOf(
        "plays.jsonl",
        "player_queue.json",
        "player_radio_state.json",
        "pending_action_queue.json",
        "spotify_audio_variants.json",
        "spotify_track_meta.json"
    )

    /** WebView cookie origins exported so Spotify / SoundCloud / YouTube / Yandex logins survive. */
    private val COOKIE_URLS = listOf(
        "https://open.spotify.com/",
        "https://accounts.spotify.com/",
        "https://soundcloud.com/",
        "https://music.youtube.com/",
        "https://www.youtube.com/",
        "https://music.yandex.ru/"
    )

    private val gson = GsonBuilder().serializeNulls().create()

    data class Progress(
        val phase: String,
        val completed: Int = 0,
        val total: Int = 0
    ) {
        val fraction: Float? get() = if (total > 0) (completed.toFloat() / total).coerceIn(0f, 1f) else null
    }

    data class Summary(
        val sourceVersion: String,
        val sourcePackage: String,
        val prefsCount: Int,
        val filesCount: Int,
        val totalBytes: Long,
        val includeMedia: Boolean
    )

    fun suggestedFileName(nowMs: Long = System.currentTimeMillis()): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.US).format(Date(nowMs))
        return "YouCloud-backup-$stamp.zip"
    }

    /** Estimates total size of local files that will be included in an export. */
    fun estimateBackupSizeBytes(filesDir: File, includeMedia: Boolean = true): Long {
        var total = 0L
        for (name in BACKUP_ROOT_FILES) {
            val f = File(filesDir, name)
            if (f.isFile) total += f.length()
        }
        val dirs = if (includeMedia) BACKUP_DIRS else listOf("offline_art", "lyrics", "lyrics-lrclib")
        for (dirName in dirs) {
            val dir = File(filesDir, dirName)
            if (!dir.isDirectory) continue
            dir.walkTopDown().filter { it.isFile && !it.name.endsWith(".tmp") }.forEach {
                total += it.length()
            }
        }
        return total
    }

    suspend fun exportToUri(
        context: Context,
        uri: Uri,
        includeMedia: Boolean = true,
        onProgress: (Progress) -> Unit = {}
    ): Summary = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val cookies = readWebViewCookies()
        val prefsMap = readAllPreferences(app)
        val output = app.contentResolver.openOutputStream(uri)
            ?: throw IllegalStateException(tr("Не удалось открыть файл для записи"))
        output.use { stream ->
            exportToStream(
                filesDir = app.filesDir,
                packageName = app.packageName,
                versionName = BuildConfig.VERSION_NAME,
                prefsSnapshot = prefsMap,
                cookiesSnapshot = cookies,
                output = stream,
                includeMedia = includeMedia,
                onProgress = onProgress
            )
        }
    }

    suspend fun importFromUri(
        context: Context,
        uri: Uri,
        onProgress: (Progress) -> Unit = {}
    ): Summary = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val input = app.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException(tr("Не удалось открыть файл резервной копии"))
        val imported = input.use { stream ->
            importFromStream(
                filesDir = app.filesDir,
                input = stream,
                onProgress = onProgress
            )
        }
        onProgress(Progress(tr("Применяю настройки и аккаунты…")))
        writeAllPreferences(app, imported.prefsSnapshot)
        if (imported.cookiesSnapshot.isNotEmpty()) {
            writeWebViewCookies(imported.cookiesSnapshot)
        }
        imported.summary
    }

    internal data class ImportedPayload(
        val summary: Summary,
        val prefsSnapshot: Map<String, Map<String, Any?>>,
        val cookiesSnapshot: Map<String, List<String>>
    )

    internal fun exportToStream(
        filesDir: File,
        packageName: String,
        versionName: String,
        prefsSnapshot: Map<String, Map<String, Any?>>,
        cookiesSnapshot: Map<String, List<String>>,
        output: OutputStream,
        includeMedia: Boolean = true,
        onProgress: (Progress) -> Unit = {}
    ): Summary {
        val fileEntries = collectBackupFiles(filesDir, includeMedia)
        val totalSteps = fileEntries.size + 3
        var step = 0
        var totalBytes = 0L

        ZipOutputStream(BufferedOutputStream(output, 64 * 1024)).use { zip ->
            zip.setLevel(java.util.zip.Deflater.BEST_SPEED)

            onProgress(Progress(tr("Сохраняю настройки и медиатеку…"), ++step, totalSteps))
            val prefsJson = encodePrefsSnapshot(prefsSnapshot)
            writeTextEntry(zip, PREFS_ENTRY, prefsJson)
            totalBytes += prefsJson.toByteArray(Charsets.UTF_8).size

            onProgress(Progress(tr("Сохраняю сессии…"), ++step, totalSteps))
            val cookiesJson = gson.toJson(cookiesSnapshot)
            writeTextEntry(zip, COOKIES_ENTRY, cookiesJson)
            totalBytes += cookiesJson.toByteArray(Charsets.UTF_8).size

            val buffer = ByteArray(64 * 1024)
            for ((relPath, file) in fileEntries) {
                step++
                if (step == 3 || step % 8 == 0 || step == totalSteps - 1) {
                    onProgress(Progress(tr("Упаковываю файлы (%s из %s)…", step - 2, fileEntries.size), step, totalSteps))
                }
                val entryName = FILES_PREFIX + relPath
                val entry = ZipEntry(entryName).apply {
                    time = file.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis()
                }
                zip.putNextEntry(entry)
                FileInputStream(file).use { fis ->
                    while (true) {
                        val read = fis.read(buffer)
                        if (read <= 0) break
                        zip.write(buffer, 0, read)
                        totalBytes += read
                    }
                }
                zip.closeEntry()
            }

            onProgress(Progress(tr("Завершаю архив…"), totalSteps, totalSteps))
            val manifest = JsonObject().apply {
                addProperty("formatVersion", FORMAT_VERSION)
                addProperty("appVersion", versionName)
                addProperty("packageName", packageName)
                addProperty("exportedAtMs", System.currentTimeMillis())
                addProperty("includeMedia", includeMedia)
                addProperty("prefsCount", prefsSnapshot.size)
                addProperty("filesCount", fileEntries.size)
                addProperty("totalBytes", totalBytes)
            }
            writeTextEntry(zip, MANIFEST_ENTRY, gson.toJson(manifest))
        }

        return Summary(
            sourceVersion = versionName,
            sourcePackage = packageName,
            prefsCount = prefsSnapshot.size,
            filesCount = fileEntries.size,
            totalBytes = totalBytes,
            includeMedia = includeMedia
        )
    }

    internal fun importFromStream(
        filesDir: File,
        input: InputStream,
        onProgress: (Progress) -> Unit = {}
    ): ImportedPayload {
        filesDir.mkdirs()
        val canonicalRoot = filesDir.canonicalFile
        var manifestJson: JsonObject? = null
        var prefsJsonRaw: String? = null
        var cookiesJsonRaw: String? = null
        var filesCount = 0
        var totalBytes = 0L

        val buffer = ByteArray(64 * 1024)
        ZipInputStream(BufferedInputStream(input, 64 * 1024)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name.replace('\\', '/')
                if (entry.isDirectory) {
                    zip.closeEntry()
                    continue
                }
                when {
                    name == MANIFEST_ENTRY -> {
                        manifestJson = runCatching {
                            JsonParser.parseString(zip.readBytes().toString(Charsets.UTF_8)).asJsonObject
                        }.getOrNull()
                    }
                    name == PREFS_ENTRY -> {
                        onProgress(Progress(tr("Читаю настройки и плейлисты…")))
                        prefsJsonRaw = zip.readBytes().toString(Charsets.UTF_8)
                    }
                    name == COOKIES_ENTRY -> {
                        cookiesJsonRaw = zip.readBytes().toString(Charsets.UTF_8)
                    }
                    name.startsWith(FILES_PREFIX) -> {
                        val rel = name.removePrefix(FILES_PREFIX)
                        if (isSafeRelativeBackupPath(rel)) {
                            val target = File(filesDir, rel)
                            val canonicalTarget = target.canonicalFile
                            if (canonicalTarget.path.startsWith(canonicalRoot.path + File.separator)) {
                                canonicalTarget.parentFile?.mkdirs()
                                val tmp = File(canonicalTarget.parentFile, "${canonicalTarget.name}.import.tmp")
                                try {
                                    FileOutputStream(tmp).use { fos ->
                                        while (true) {
                                            val read = zip.read(buffer)
                                            if (read <= 0) break
                                            fos.write(buffer, 0, read)
                                            totalBytes += read
                                        }
                                    }
                                    if (canonicalTarget.exists()) canonicalTarget.delete()
                                    if (!tmp.renameTo(canonicalTarget)) {
                                        tmp.copyTo(canonicalTarget, overwrite = true)
                                        tmp.delete()
                                    }
                                    filesCount++
                                    if (filesCount == 1 || filesCount % 10 == 0) {
                                        onProgress(Progress(tr("Распаковываю файлы: %s…", filesCount)))
                                    }
                                } catch (e: Exception) {
                                    tmp.delete()
                                    throw e
                                }
                            }
                        }
                    }
                }
                zip.closeEntry()
            }
        }

        val manifest = manifestJson
        val rawPrefs = prefsJsonRaw
            ?: throw IllegalArgumentException(tr("Этот файл не является резервной копией YouCloud"))
        val formatVersion = manifest?.get("formatVersion")?.asInt ?: FORMAT_VERSION
        if (formatVersion > FORMAT_VERSION) {
            throw IllegalArgumentException(tr("Резервная копия создана более новой версией YouCloud"))
        }

        val sourcePackage = manifest?.get("packageName")?.asString.orEmpty()
        val sourceVersion = manifest?.get("appVersion")?.asString.orEmpty()
        val includeMedia = manifest?.get("includeMedia")?.asBoolean ?: true

        val decodedPrefs = decodePrefsSnapshot(rawPrefs)
        val rebasedPrefs = rebasePrefPaths(decodedPrefs, filesDir)
        val cookies = cookiesJsonRaw?.let(::decodeCookiesSnapshot).orEmpty()

        return ImportedPayload(
            summary = Summary(
                sourceVersion = sourceVersion,
                sourcePackage = sourcePackage,
                prefsCount = rebasedPrefs.size,
                filesCount = filesCount,
                totalBytes = totalBytes,
                includeMedia = includeMedia
            ),
            prefsSnapshot = rebasedPrefs,
            cookiesSnapshot = cookies
        )
    }

    internal fun isSafeRelativeBackupPath(relative: String): Boolean {
        if (relative.isBlank() || relative.startsWith("/") || relative.contains("..")) return false
        val firstSegment = relative.substringBefore('/')
        if (relative == firstSegment) {
            return firstSegment in BACKUP_ROOT_FILES
        }
        return firstSegment in BACKUP_DIRS
    }

    private fun collectBackupFiles(filesDir: File, includeMedia: Boolean): List<Pair<String, File>> {
        val result = ArrayList<Pair<String, File>>()
        for (name in BACKUP_ROOT_FILES) {
            val file = File(filesDir, name)
            if (file.isFile) result += name to file
        }
        val dirs = if (includeMedia) BACKUP_DIRS else listOf("offline_art", "lyrics", "lyrics-lrclib")
        for (dirName in dirs) {
            val dir = File(filesDir, dirName)
            if (!dir.isDirectory) continue
            dir.walkTopDown()
                .filter { it.isFile && !it.name.endsWith(".tmp") }
                .forEach { file ->
                    val rel = file.relativeTo(filesDir).path.replace('\\', '/')
                    if (isSafeRelativeBackupPath(rel)) {
                        result += rel to file
                    }
                }
        }
        return result
    }

    private fun writeTextEntry(zip: ZipOutputStream, name: String, content: String) {
        val bytes = content.toByteArray(Charsets.UTF_8)
        zip.putNextEntry(ZipEntry(name))
        zip.write(bytes)
        zip.closeEntry()
    }

    /**
     * Rewrites absolute Android `/data/.../files/<dir>/<name>` paths stored inside preference
     * JSONs (downloaded tracks, playlists, local audio, covers) to the target app's [filesDir]
     * so everything resolves cleanly even when `applicationId` changed.
     */
    internal fun rebasePrefPaths(
        prefs: Map<String, Map<String, Any?>>,
        targetFilesDir: File
    ): Map<String, Map<String, Any?>> {
        val targetFilesPrefix = targetFilesDir.absolutePath.trimEnd('/')
        val regex = Regex("""/data/[^"\\,\s]+/files/(offline_music|offline_art|offline_video|local_music|local_music_artworks)/""")
        return prefs.mapValues { (_, entries) ->
            entries.mapValues { (_, value) ->
                if (value is String && value.contains("/files/")) {
                    regex.replace(value) { match ->
                        "$targetFilesPrefix/${match.groupValues[1]}/"
                    }
                } else {
                    value
                }
            }
        }
    }

    internal fun encodePrefsSnapshot(prefs: Map<String, Map<String, Any?>>): String {
        val root = JsonObject()
        for ((prefName, values) in prefs) {
            val prefObj = JsonObject()
            for ((key, value) in values) {
                val entry = JsonObject()
                when (value) {
                    is Boolean -> {
                        entry.addProperty("t", "b")
                        entry.addProperty("v", value)
                    }
                    is Int -> {
                        entry.addProperty("t", "i")
                        entry.addProperty("v", value)
                    }
                    is Long -> {
                        entry.addProperty("t", "l")
                        entry.addProperty("v", value)
                    }
                    is Float -> {
                        entry.addProperty("t", "f")
                        entry.addProperty("v", value)
                    }
                    is String -> {
                        entry.addProperty("t", "s")
                        entry.addProperty("v", value)
                    }
                    is Set<*> -> {
                        entry.addProperty("t", "ss")
                        val arr = JsonArray()
                        value.filterIsInstance<String>().forEach { arr.add(JsonPrimitive(it)) }
                        entry.add("v", arr)
                    }
                    else -> continue
                }
                prefObj.add(key, entry)
            }
            root.add(prefName, prefObj)
        }
        return gson.toJson(root)
    }

    internal fun decodePrefsSnapshot(json: String): Map<String, Map<String, Any?>> {
        val root = JsonParser.parseString(json).asJsonObject
        val result = LinkedHashMap<String, Map<String, Any?>>()
        for ((prefName, prefElem) in root.entrySet()) {
            if (prefName !in BACKUP_PREF_NAMES || !prefElem.isJsonObject) continue
            val entries = LinkedHashMap<String, Any?>()
            for ((key, valElem) in prefElem.asJsonObject.entrySet()) {
                if (!valElem.isJsonObject) continue
                val obj = valElem.asJsonObject
                val type = obj.get("t")?.asString ?: continue
                val raw: JsonElement = obj.get("v") ?: continue
                val parsed: Any? = when (type) {
                    "b" -> raw.asBoolean
                    "i" -> raw.asInt
                    "l" -> raw.asLong
                    "f" -> raw.asFloat
                    "s" -> raw.asString
                    "ss" -> if (raw.isJsonArray) raw.asJsonArray.mapNotNull { runCatching { it.asString }.getOrNull() }.toSet() else emptySet<String>()
                    else -> null
                }
                if (parsed != null) entries[key] = parsed
            }
            result[prefName] = entries
        }
        return result
    }

    private fun readAllPreferences(context: Context): Map<String, Map<String, Any?>> {
        val result = LinkedHashMap<String, Map<String, Any?>>()
        for (name in BACKUP_PREF_NAMES) {
            val all = context.getSharedPreferences(name, Context.MODE_PRIVATE).all
            if (all.isNotEmpty()) {
                result[name] = HashMap(all)
            }
        }
        return result
    }

    @Suppress("UNCHECKED_CAST")
    private fun writeAllPreferences(context: Context, prefs: Map<String, Map<String, Any?>>) {
        for ((name, values) in prefs) {
            if (name !in BACKUP_PREF_NAMES) continue
            val sp = context.getSharedPreferences(name, Context.MODE_PRIVATE)
            val editor = sp.edit().clear()
            for ((key, value) in values) {
                when (value) {
                    is Boolean -> editor.putBoolean(key, value)
                    is Int -> editor.putInt(key, value)
                    is Long -> editor.putLong(key, value)
                    is Float -> editor.putFloat(key, value)
                    is String -> editor.putString(key, value)
                    is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toSet())
                }
            }
            // Synchronous commit so an immediate process restart never loses imported state.
            editor.commit()
        }
    }

    private fun readWebViewCookies(): Map<String, List<String>> = runCatching {
        val cm = CookieManager.getInstance()
        val out = LinkedHashMap<String, List<String>>()
        for (url in COOKIE_URLS) {
            val raw = cm.getCookie(url)?.takeIf { it.isNotBlank() } ?: continue
            val pairs = raw.split(';').map { it.trim() }.filter { it.contains('=') }
            if (pairs.isNotEmpty()) out[url] = pairs
        }
        out
    }.getOrDefault(emptyMap())

    private fun writeWebViewCookies(cookies: Map<String, List<String>>) {
        runCatching {
            val cm = CookieManager.getInstance()
            for ((url, pairs) in cookies) {
                if (url !in COOKIE_URLS) continue
                for (pair in pairs) {
                    if (pair.contains('=')) {
                        cm.setCookie(url, "$pair; Path=/; Secure")
                    }
                }
            }
            cm.flush()
        }
    }

    private fun decodeCookiesSnapshot(json: String): Map<String, List<String>> = runCatching {
        val root = JsonParser.parseString(json).asJsonObject
        val out = LinkedHashMap<String, List<String>>()
        for ((url, elem) in root.entrySet()) {
            if (url !in COOKIE_URLS || !elem.isJsonArray) continue
            val pairs = elem.asJsonArray.mapNotNull { runCatching { it.asString }.getOrNull() }
            if (pairs.isNotEmpty()) out[url] = pairs
        }
        out
    }.getOrDefault(emptyMap())
}
