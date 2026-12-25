package com.example.myapplication

import com.example.myapplication.data.AppBackupManager
import com.example.myapplication.data.Version
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupMigrationTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun separateInstallMigrationTriggersOnlyForVersion86FromPre86() {
        assertTrue(Version.isSeparateInstallMigration("8.6", "8.4"))
        assertTrue(Version.isSeparateInstallMigration("v8.6", "8.5"))
        assertTrue(Version.isSeparateInstallMigration("8.6.0", "8.4"))
        assertTrue(Version.isSeparateInstallMigration("8.6.1", "8.4"))
        assertTrue(Version.isSeparateInstallMigration("8.6-beta", "8.4"))

        // Other versions do NOT trigger the 8.6 migration notice.
        assertFalse(Version.isSeparateInstallMigration("8.5", "8.4"))
        assertFalse(Version.isSeparateInstallMigration("8.7", "8.4"))
        assertFalse(Version.isSeparateInstallMigration("9.0", "8.4"))

        // Already on 8.6+ does NOT trigger the migration notice.
        assertFalse(Version.isSeparateInstallMigration("8.6.1", "8.6"))
        assertFalse(Version.isSeparateInstallMigration("8.6", "8.6"))
    }

    @Test
    fun exportAndImportRoundTripPreservesPrefsCookiesFilesAndRebasesPaths() {
        val sourceFiles = tempFolder.newFolder("old_pkg_files")
        File(sourceFiles, "offline_music").apply { mkdirs() }
            .let { File(it, "track_1.mp3").writeText("mp3-bytes") }
        File(sourceFiles, "offline_music/downloaded_order.json").writeText("[1,2,3]")
        File(sourceFiles, "offline_art").apply { mkdirs() }
            .let { File(it, "cover_1.jpg").writeText("jpg-bytes") }
        File(sourceFiles, "local_music").apply { mkdirs() }
            .let { File(it, "local_track_9.mp3").writeText("local-bytes") }
        File(sourceFiles, "plays.jsonl").writeText("{\"id\":1,\"title\":\"Song\"}\n")
        File(sourceFiles, "pending_action_queue.json").writeText("[]")
        // Temp files and unknown directories must NOT be packed.
        File(sourceFiles, "offline_music/part.tmp").writeText("ignore")
        File(sourceFiles, "updates").apply { mkdirs() }
            .let { File(it, "YouCloud-8.6.apk").writeText("apk-should-not-backup") }

        val sourcePrefs = mapOf(
            "app_settings" to mapOf<String, Any?>(
                "soundcloud_oauth_token" to "tok_123",
                "equalizer_enabled" to true,
                "equalizer_preset" to 3,
                "yandex_music_uid" to 99887766L,
                "pending_soundcloud_likes" to setOf("11", "22")
            ),
            "favorite_tracks" to mapOf<String, Any?>(
                "tracks" to "[{\"id\":1,\"streamUrl\":\"/data/user/0/com.example.myapplication/files/offline_music/track_1.mp3\",\"localArtworkPath\":\"/data/user/0/com.example.myapplication/files/offline_art/cover_1.jpg\"}]"
            ),
            "playlists_store" to mapOf<String, Any?>(
                "playlists" to "[{\"id\":\"p1\",\"tracks\":[{\"streamUrl\":\"/data/user/0/com.example.myapplication/files/local_music/local_track_9.mp3\"}]}]"
            )
        )
        val sourceCookies = mapOf(
            "https://open.spotify.com/" to listOf("sp_dc=secret_cookie", "sp_key=abc")
        )

        val archiveBytes = ByteArrayOutputStream()
        val exported = AppBackupManager.exportToStream(
            filesDir = sourceFiles,
            packageName = "com.example.myapplication",
            versionName = "8.4",
            prefsSnapshot = sourcePrefs,
            cookiesSnapshot = sourceCookies,
            output = archiveBytes,
            includeMedia = true
        )

        assertEquals("8.4", exported.sourceVersion)
        assertEquals("com.example.myapplication", exported.sourcePackage)
        assertEquals(6, exported.filesCount) // track_1, downloaded_order, cover_1, local_track_9, plays.jsonl, pending_action_queue
        assertEquals(3, exported.prefsCount)

        val targetFiles = tempFolder.newFolder("new_pkg_files")
        val imported = AppBackupManager.importFromStream(
            filesDir = targetFiles,
            input = ByteArrayInputStream(archiveBytes.toByteArray())
        )

        assertEquals(6, imported.summary.filesCount)
        assertTrue(File(targetFiles, "offline_music/track_1.mp3").readText() == "mp3-bytes")
        assertTrue(File(targetFiles, "offline_music/downloaded_order.json").readText() == "[1,2,3]")
        assertTrue(File(targetFiles, "offline_art/cover_1.jpg").readText() == "jpg-bytes")
        assertTrue(File(targetFiles, "local_music/local_track_9.mp3").readText() == "local-bytes")
        assertTrue(File(targetFiles, "plays.jsonl").exists())
        assertFalse(File(targetFiles, "offline_music/part.tmp").exists())
        assertFalse(File(targetFiles, "updates/YouCloud-8.6.apk").exists())

        // Verify preference types survived round-trip.
        val appSettings = imported.prefsSnapshot.getValue("app_settings")
        assertEquals("tok_123", appSettings["soundcloud_oauth_token"])
        assertEquals(true, appSettings["equalizer_enabled"])
        assertEquals(3, appSettings["equalizer_preset"])
        assertEquals(99887766L, appSettings["yandex_music_uid"])
        assertEquals(setOf("11", "22"), appSettings["pending_soundcloud_likes"])

        // Verify paths were rebased to target package's filesDir.
        val rebasedFavs = imported.prefsSnapshot.getValue("favorite_tracks")["tracks"] as String
        assertTrue(rebasedFavs.contains("${targetFiles.absolutePath.trimEnd('/')}/offline_music/track_1.mp3"))
        assertTrue(rebasedFavs.contains("${targetFiles.absolutePath.trimEnd('/')}/offline_art/cover_1.jpg"))
        assertFalse(rebasedFavs.contains("com.example.myapplication"))

        val rebasedPlaylists = imported.prefsSnapshot.getValue("playlists_store")["playlists"] as String
        assertTrue(rebasedPlaylists.contains("${targetFiles.absolutePath.trimEnd('/')}/local_music/local_track_9.mp3"))

        // Verify WebView cookies survived.
        assertEquals(listOf("sp_dc=secret_cookie", "sp_key=abc"), imported.cookiesSnapshot["https://open.spotify.com/"])
    }

    @Test
    fun importRejectsZipSlipAndUnlistedPaths() {
        assertFalse(AppBackupManager.isSafeRelativeBackupPath("../evil.txt"))
        assertFalse(AppBackupManager.isSafeRelativeBackupPath("/etc/passwd"))
        assertFalse(AppBackupManager.isSafeRelativeBackupPath("offline_music/../../escape.mp3"))
        assertFalse(AppBackupManager.isSafeRelativeBackupPath("updates/malicious.apk"))
        assertTrue(AppBackupManager.isSafeRelativeBackupPath("offline_music/track.mp3"))
        assertTrue(AppBackupManager.isSafeRelativeBackupPath("plays.jsonl"))

        val targetFiles = tempFolder.newFolder("safe_target")
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            zip.putNextEntry(ZipEntry("prefs.json"))
            zip.write("{}".toByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("files/../escaped.txt"))
            zip.write("bad".toByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("files/updates/evil.apk"))
            zip.write("bad".toByteArray())
            zip.closeEntry()
        }

        val imported = AppBackupManager.importFromStream(
            filesDir = targetFiles,
            input = ByteArrayInputStream(baos.toByteArray())
        )
        assertEquals(0, imported.summary.filesCount)
        assertFalse(File(targetFiles.parentFile, "escaped.txt").exists())
        assertFalse(File(targetFiles, "updates/evil.apk").exists())
    }

    @Test(expected = IllegalArgumentException::class)
    fun importRejectsNonBackupArchive() {
        val targetFiles = tempFolder.newFolder("invalid_target")
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            zip.putNextEntry(ZipEntry("hello.txt"))
            zip.write("not a backup".toByteArray())
            zip.closeEntry()
        }
        AppBackupManager.importFromStream(
            filesDir = targetFiles,
            input = ByteArrayInputStream(baos.toByteArray())
        )
    }
}
