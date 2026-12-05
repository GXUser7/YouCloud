package com.example.myapplication.player.restore

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.log10
import kotlin.random.Random

class RestoreAudioProcessorTest {
    private val rate = 44_100
    private val size = 1 shl 18 // ~5.9 seconds

    private fun lightModel(): RestoreModel =
        File("src/main/assets/restore/light-v2.ycrm").inputStream().use(RestoreModel::read)

    private fun strongModel(): RestoreModel =
        File("../models/restore/strong-v2.ycrm").inputStream().use(RestoreModel::read)

    @Test
    fun fullBandSoundPassesUntouched() {
        val input = noise(channels = 2, cutoffHz = null)
        var reported = false
        val output = run(input, channels = 2, model = lightModel()) { reported = reported || it }
        assertArrayEquals("a lossless file is not changed by a bit", input, output)
        assertFalse(reported)
    }

    @Test
    fun lossyFileGetsItsTopBack() {
        val input = noise(channels = 2, cutoffHz = 15_000f)
        var reported = false
        val output = run(input, channels = 2, model = lightModel()) { reported = reported || it }
        assertEquals("as long as it came", input.size, output.size)
        assertTrue("+AI shown", reported)
        val before = bandDb(input, 2, 16_000f, 20_000f)
        val after = bandDb(output, 2, 16_000f, 20_000f)
        val body = bandDb(input, 2, 2_000f, 8_000f)
        assertTrue("nothing over the cutoff before: $before dB", before < body - 60)
        assertTrue("the top is back: $after dB against $body dB", after > body - 45 && after < body)
    }

    @Test
    fun opusStyleIntensityStereoCollapseIsDetectedAndRestored() {
        // Stereo below 10 kHz, mono-folded (intensity stereo) above 10 kHz — no brickwall cutoff!
        val input = intensityStereoNoise(foldHz = 10_000f)
        var reported = false
        val output = run(input, channels = 2, model = lightModel()) { reported = reported || it }
        assertEquals(input.size, output.size)
        assertTrue("+AI shown on Opus-style stereo collapse", reported)
        val sideBefore = sideBandDb(input, 12_000f, 18_000f)
        val sideAfter = sideBandDb(output, 12_000f, 18_000f)
        assertTrue("Side air restored: before=$sideBefore dB, after=$sideAfter dB", sideAfter > sideBefore + 15.0)
    }

    @Test
    fun aLosslessTrackAfterALossyOneIsLeftAloneAtOnce() {
        val lossy = noise(channels = 2, cutoffHz = 15_000f)
        val lossless = noise(channels = 2, cutoffHz = null, seed = 9)
        val output = run(lossy + lossless, channels = 2, model = lightModel())
        val half = rate
        val tail = output.copyOfRange(lossy.size + half, output.size)
        val expected = lossless.copyOfRange(half, lossless.size)
        assertArrayEquals("half a second in, the lossless track is as it came", expected, tail)
    }

    @Test
    fun switchedOffLeavesEvenALossyFileAlone() {
        val input = noise(channels = 2, cutoffHz = 15_000f)
        val output = run(input, channels = 2, model = lightModel(), enabled = false)
        assertArrayEquals(input, output)
    }

    @Test
    fun monoToo() {
        val input = noise(channels = 1, cutoffHz = 14_000f)
        var reported = false
        val output = run(input, channels = 1, model = lightModel()) { reported = reported || it }
        assertEquals(input.size, output.size)
        assertTrue(reported)
        assertTrue(bandDb(output, 1, 15_000f, 20_000f) > bandDb(input, 1, 15_000f, 20_000f) + 25)
    }

    @Test
    fun strongModelRestoresAndRunsWellFasterThanRealTime() {
        val input = noise(channels = 2, cutoffHz = 15_500f, seed = 11)
        val model = strongModel()
        // Warmup JIT
        run(input.copyOf(rate * 2), channels = 2, model = model)
        val t0 = System.nanoTime()
        var reported = false
        val output = run(input, channels = 2, model = model) { reported = reported || it }
        val elapsedSec = (System.nanoTime() - t0) / 1e9
        val audioSec = size.toDouble() / rate
        val rtf = elapsedSec / audioSec
        println("Strong v2 JVM speed: %.3fs for %.2fs stereo audio (RTF=%.3f, %.1f%% of 1 core)".format(elapsedSec, audioSec, rtf, rtf * 100))
        assertTrue("+AI shown for Strong v2", reported)
        assertTrue("Strong v2 restored top", bandDb(output, 2, 16_000f, 20_000f) > bandDb(input, 2, 16_000f, 20_000f) + 25)
        assertTrue("Faster than real time (RTF=$rtf)", rtf < 0.5)
    }

    private fun run(
        input: ShortArray,
        channels: Int,
        model: RestoreModel,
        enabled: Boolean = true,
        onShown: (Boolean) -> Unit = {}
    ): ShortArray {
        val processor = RestoreAudioProcessor(onShown)
        processor.enabled = enabled
        processor.model = model
        processor.configure(AudioProcessor.AudioFormat(rate, channels, C.ENCODING_PCM_16BIT))
        processor.flush()
        val out = ArrayList<Short>(input.size)
        fun drain() {
            val buffer = processor.output.order(ByteOrder.nativeOrder())
            while (buffer.remaining() >= 2) out += buffer.short
        }
        var at = 0
        val chunk = 4096 * channels
        while (at < input.size) {
            val n = minOf(chunk, input.size - at)
            val bytes = ByteBuffer.allocateDirect(n * 2).order(ByteOrder.nativeOrder())
            for (i in at until at + n) bytes.putShort(input[i])
            bytes.flip()
            processor.queueInput(bytes)
            drain()
            at += n
        }
        processor.queueEndOfStream()
        while (!processor.isEnded) drain()
        return out.toShortArray()
    }

    private fun noise(channels: Int, cutoffHz: Float?, seed: Int = 5): ShortArray {
        val random = Random(seed)
        val fft = Fft(size)
        val result = ShortArray(size * channels)
        for (c in 0 until channels) {
            val re = FloatArray(size) { (random.nextFloat() * 2 - 1) * 0.25f }
            val im = FloatArray(size)
            if (cutoffHz != null) {
                fft.transform(re, im, inverse = false)
                val cut = (cutoffHz / rate * size).toInt()
                for (k in cut..size - cut) {
                    re[k] = 0f
                    im[k] = 0f
                }
                fft.transform(re, im, inverse = true)
                for (i in 0 until size) re[i] /= size
            }
            for (i in 0 until size) result[i * channels + c] = (re[i].coerceIn(-1f, 1f) * 32_767f).toInt().toShort()
        }
        return result
    }

    /** Wide stereo noise below [foldHz] whose Side channel is collapsed to zero above [foldHz]. */
    private fun intensityStereoNoise(foldHz: Float, seed: Int = 19): ShortArray {
        val random = Random(seed)
        val fft = Fft(size)
        val midRe = FloatArray(size) { (random.nextFloat() * 2 - 1) * 0.20f }
        val midIm = FloatArray(size)
        val sideRe = FloatArray(size) { (random.nextFloat() * 2 - 1) * 0.14f }
        val sideIm = FloatArray(size)
        fft.transform(sideRe, sideIm, inverse = false)
        val cut = (foldHz / rate * size).toInt()
        for (k in cut..size - cut) {
            sideRe[k] = 0f
            sideIm[k] = 0f
        }
        fft.transform(sideRe, sideIm, inverse = true)
        for (i in 0 until size) sideRe[i] /= size
        val result = ShortArray(size * 2)
        for (i in 0 until size) {
            val l = (midRe[i] + sideRe[i]).coerceIn(-1f, 1f)
            val r = (midRe[i] - sideRe[i]).coerceIn(-1f, 1f)
            result[i * 2] = (l * 32_767f).toInt().toShort()
            result[i * 2 + 1] = (r * 32_767f).toInt().toShort()
        }
        return result
    }

    private fun bandDb(samples: ShortArray, channels: Int, fromHz: Float, toHz: Float): Double {
        val n = 1024
        val fft = Fft(n)
        val frames = samples.size / channels
        var sum = 0.0
        var count = 0
        var start = frames - 2 * rate
        while (start + n <= frames) {
            val re = FloatArray(n) { samples[(start + it) * channels] / 32_768f * RestoreDsp.window[it] }
            val im = FloatArray(n)
            fft.transform(re, im, inverse = false)
            for (k in (fromHz / rate * n).toInt() until (toHz / rate * n).toInt()) {
                sum += re[k] * re[k] + im[k] * im[k]
                count++
            }
            start += n
        }
        return 10 * log10(sum / count + 1e-12)
    }

    private fun sideBandDb(samples: ShortArray, fromHz: Float, toHz: Float): Double {
        val n = 1024
        val fft = Fft(n)
        val frames = samples.size / 2
        var sum = 0.0
        var count = 0
        var start = frames - 2 * rate
        while (start + n <= frames) {
            val re = FloatArray(n) {
                val l = samples[(start + it) * 2] / 32_768f
                val r = samples[(start + it) * 2 + 1] / 32_768f
                0.5f * (l - r) * RestoreDsp.window[it]
            }
            val im = FloatArray(n)
            fft.transform(re, im, inverse = false)
            for (k in (fromHz / rate * n).toInt() until (toHz / rate * n).toInt()) {
                sum += re[k] * re[k] + im[k] * im[k]
                count++
            }
            start += n
        }
        return 10 * log10(sum / count + 1e-12)
    }
}
