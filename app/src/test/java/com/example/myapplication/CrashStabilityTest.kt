package com.example.myapplication

import android.app.ApplicationExitInfo
import androidx.compose.ui.unit.IntSize
import com.example.myapplication.data.DiagnosticsReport
import com.example.myapplication.data.TrackFx
import com.example.myapplication.ui.safeVideoIntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class CrashStabilityTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun formatCrashRecordIncludesMetadataRedactsSecretsAndBoundsStackOverflow() {
        val secretCause = IllegalStateException(
            "HTTP 500 on https://storage.yandex.net/track.mp3?sign=secret123&uid=42 " +
                "Authorization: Bearer super_secret_token Cookie: sp_dc=abc123; sid=xyz"
        )
        val deepError = StackOverflowError("deep recursion").apply {
            stackTrace = Array(400) { i ->
                StackTraceElement("com.example.myapplication.Fake", "frame$i", "Fake.kt", i + 1)
            }
            initCause(secretCause)
        }

        val record = DiagnosticsReport.formatCrashRecord(
            threadName = "main",
            threadId = 2L,
            throwable = deepError,
            versionName = "8.4",
            versionCode = 80400,
            pid = 12160,
            timestamp = "2026-12-25 18:40:16.123 +0300"
        )

        assertTrue(record.contains("Время: 2026-12-25 18:40:16.123 +0300"))
        assertTrue(record.contains("Версия: 8.4 (80400), PID: 12160, поток: main (#2)"))
        assertTrue(record.contains("StackOverflowError"))
        assertTrue(record.contains("lines omitted"))
        assertTrue(record.contains("https://storage.yandex.net/track.mp3?…"))
        assertFalse("Query params must be redacted", record.contains("secret123"))
        assertFalse("Bearer token must be redacted", record.contains("super_secret_token"))
        assertFalse("Cookie must be redacted", record.contains("sp_dc=abc123"))
        assertTrue("Record must stay bounded", record.length <= DiagnosticsReport.MAX_CRASH_RECORD_CHARS + 32)
    }

    @Test
    fun recordCrashToFilePersistsNewestFirstCapsEntriesAndLeavesNoTempFile() {
        val crashFile = File(tempFolder.root, "diagnostics/last-crash.txt")

        DiagnosticsReport.recordCrashToFile(crashFile, "crash-1")
        DiagnosticsReport.recordCrashToFile(crashFile, "crash-2")
        DiagnosticsReport.recordCrashToFile(crashFile, "crash-3")
        DiagnosticsReport.recordCrashToFile(crashFile, "crash-4")

        assertTrue(crashFile.isFile)
        assertFalse(File(crashFile.parentFile, "last-crash.txt.tmp").exists())

        val entries = crashFile.readText(Charsets.UTF_8)
            .split(DiagnosticsReport.CRASH_ENTRY_SEPARATOR)
        assertEquals(listOf("crash-4", "crash-3", "crash-2"), entries)
    }

    @Test
    fun appendCrashRecordRespectsByteCapAndMultibyteUtf8() {
        val cyrillicEntry = "Ошибка: " + "Я".repeat(200)
        val combined = DiagnosticsReport.appendCrashRecord(
            existing = "предыдущий сбой",
            record = cyrillicEntry,
            maxEntries = 3,
            maxBytes = 128
        )
        assertTrue(combined.toByteArray(Charsets.UTF_8).size <= 128)
        assertFalse("Must not produce replacement char from split UTF-8 byte", combined.contains('\uFFFD'))
    }

    @Test
    fun formatExitReasonLineHandlesNativeSignalsAndRedactsDescription() {
        val nativeLine = DiagnosticsReport.formatExitReasonLine(
            timestamp = "2026-12-25 18:38:55",
            pid = 11900,
            reason = ApplicationExitInfo.REASON_CRASH_NATIVE,
            status = 11,
            importance = 100,
            pssKb = 256 * 1024L,
            rssKb = 400 * 1024L,
            description = "Fatal signal 11 while playing https://cdn.example/a.mp3?token=hidden"
        )
        assertTrue(nativeLine.contains("PID=11900"))
        assertTrue(nativeLine.contains("reason=CRASH_NATIVE"))
        assertTrue(nativeLine.contains("status=11 (SIGSEGV)"))
        assertTrue(nativeLine.contains("pss=256MB rss=400MB"))
        assertTrue(nativeLine.contains("https://cdn.example/a.mp3?…"))
        assertFalse(nativeLine.contains("hidden"))

        val abortLine = DiagnosticsReport.formatExitReasonLine(
            timestamp = "2026-12-25 18:38:55",
            pid = 11901,
            reason = ApplicationExitInfo.REASON_CRASH_NATIVE,
            status = 6,
            importance = 100,
            pssKb = 0L,
            rssKb = 0L,
            description = null
        )
        assertTrue(abortLine.contains("status=6 (SIGABRT)"))
    }

    @Test
    fun filterCrashLogLinesDropsBannerOnlyAndRedactsPriorPidLines() {
        assertTrue(
            DiagnosticsReport.filterCrashLogLines(
                listOf("--------- beginning of crash", "", "   ")
            ).isEmpty()
        )

        val filtered = DiagnosticsReport.filterCrashLogLines(
            listOf(
                "--------- beginning of crash",
                "12-25 18:38:55.001 E/AndroidRuntime(11900): FATAL EXCEPTION: main",
                "12-25 18:38:55.002 E/AndroidRuntime(11900): URL https://api.example/x?access_token=topsecret"
            )
        )
        assertEquals(2, filtered.size)
        assertTrue(filtered[0].contains("11900"))
        assertTrue(filtered[1].contains("https://api.example/x?…"))
        assertFalse(filtered[1].contains("topsecret"))
    }

    @Test
    fun trackFxDecodeRejectsNaNAndInfinitySpeed() {
        val nanFx = TrackFx.decode("NaN;1;25;150")
        assertEquals(1f, nanFx.speed, 0f)
        assertTrue(nanFx.keepPitch)
        assertEquals(25, nanFx.reverb)
        assertEquals(150, nanFx.volume)

        val infFx = TrackFx.decode("Infinity;0;-10;9999")
        assertEquals(1f, infFx.speed, 0f)
        assertEquals(0, infFx.reverb)
        assertEquals(TrackFx.MAX_VOLUME, infFx.volume)

        val negInfFx = TrackFx.decode("-Infinity;0;50;10")
        assertEquals(1f, negInfFx.speed, 0f)
        assertEquals(50, negInfFx.reverb)
        assertEquals(TrackFx.MIN_VOLUME, negInfFx.volume)

        val validFx = TrackFx.decode("1.25;1;40;180")
        assertEquals(1.25f, validFx.speed, 0.0001f)
    }

    @Test
    fun safeVideoIntSizeGuardsInvalidDimensionsAndPixelAspectRatio() {
        assertEquals(IntSize(1280, 720), safeVideoIntSize(1280, 720, 1f))
        assertEquals(IntSize(1920, 1080), safeVideoIntSize(1440, 1080, 4f / 3f))
        assertEquals(IntSize(1280, 720), safeVideoIntSize(1280, 720, Float.NaN))
        assertEquals(IntSize(1280, 720), safeVideoIntSize(1280, 720, Float.POSITIVE_INFINITY))
        assertEquals(IntSize(1280, 720), safeVideoIntSize(1280, 720, 0f))
        assertEquals(IntSize(1280, 720), safeVideoIntSize(1280, 720, -1f))
        assertNull(safeVideoIntSize(0, 720, 1f))
        assertNull(safeVideoIntSize(1280, 0, 1f))
        assertNull(safeVideoIntSize(-10, 720, 1f))
        // Tiny positive ratio that rounds width down to 0 must return null, never IntSize(0, h).
        assertNull(safeVideoIntSize(10, 720, 0.01f))
    }
}
