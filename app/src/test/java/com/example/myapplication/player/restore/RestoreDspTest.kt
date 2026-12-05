package com.example.myapplication.player.restore

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/**
 * Verifies exact Kotlin <-> Python numerical parity for YCRM v2 (tools/restore/vectors.py):
 *   - Brickwall cutoff detection
 *   - Closed-form 2-biquad bandpass + smooth waveshaper harmonic exciter (Hm, Hs)
 *   - Causal feature extraction across 4 consecutive frames (Mid/Side/EMA-flux/SFM holes/globals)
 *   - YCRM v2 FP16 streaming inference (RMSNorm, CausalConv1D ring buffer, Pre-Norm Residual GRU)
 *   - Strong v2 model file size, SHA-256, and inference integrity.
 */
class RestoreDspTest {
    private val vectors = JSONObject(javaClass.getResource("/restore/vectors.json")!!.readText())
    private val rate = vectors.getInt("rate")

    private fun floats(arr: JSONArray): FloatArray = FloatArray(arr.length()) { arr.getDouble(it).toFloat() }
    private fun floats(name: String): FloatArray = floats(vectors.getJSONArray(name))

    private fun light(): RestoreModel = File("src/main/assets/restore/light-v2.ycrm").inputStream().use(RestoreModel::read)

    @Test
    fun findsTheCutoffWherePythonDoes() {
        val cutoff = RestoreDsp.detectCutoff(floats("longDbMp3"), rate)
        assertNotNull(cutoff)
        assertEquals(vectors.getDouble("mp3Cutoff").toFloat(), cutoff!!, 1f)
    }

    @Test
    fun harmonicExciterMatchesPython() {
        val l = floats("excSamplesL")
        val r = floats("excSamplesR")
        val bp0 = RestoreDsp.BandpassFilter(rate)
        val bp1 = RestoreDsp.BandpassFilter(rate)
        val bpL = FloatArray(RestoreDsp.FRAME)
        val bpR = FloatArray(RestoreDsp.FRAME)
        for (i in 0 until RestoreDsp.FRAME) {
            bpL[i] = bp0.process(l[i])
            bpR[i] = bp1.process(r[i])
        }
        val excL = FloatArray(RestoreDsp.FRAME)
        val excR = FloatArray(RestoreDsp.FRAME)
        RestoreDsp.harmonicExciteFrame(bpL, bpR, 2, excL, excR)

        val fft = Fft(RestoreDsp.FRAME)
        fft.transform(excL, excR, inverse = false)
        val expHmRe = floats("hmFrame0Re")
        val expHmIm = floats("hmFrame0Im")
        val expHsRe = floats("hsFrame0Re")
        val expHsIm = floats("hsFrame0Im")

        for (k in 0 until RestoreDsp.BINS) {
            val m = (RestoreDsp.FRAME - k) and (RestoreDsp.FRAME - 1)
            val ar = excL[k]; val ai = excR[k]
            val br = excL[m]; val bi = excR[m]
            val lRe = 0.5f * (ar + br); val lIm = 0.5f * (ai - bi)
            val rRe = 0.5f * (ai + bi); val rIm = 0.5f * (br - ar)
            val hmRe = 0.5f * (lRe + rRe); val hmIm = 0.5f * (lIm + rIm)
            val hsRe = 0.5f * (lRe - rRe); val hsIm = 0.5f * (lIm - rIm)
            assertEquals("Hm.re[$k]", expHmRe[k], hmRe, 1e-3f)
            assertEquals("Hm.im[$k]", expHmIm[k], hmIm, 1e-3f)
            assertEquals("Hs.re[$k]", expHsRe[k], hsRe, 1e-3f)
            assertEquals("Hs.im[$k]", expHsIm[k], hsIm, 1e-3f)
        }
    }

    @Test
    fun extractsCausalFeaturesAndMatchesPyTorchAcrossFourFrames() {
        val model = light()
        val bands = RestoreDsp.Bands(model.edges, model.ctxBands, rate)
        val cutoff = vectors.getDouble("mp3Cutoff").toFloat()
        val hasCutoff = vectors.getBoolean("mp3HasCutoff")
        val degScore = vectors.getDouble("mp3DegScore").toFloat()

        val pm4 = vectors.getJSONArray("pm4")
        val ps4 = vectors.getJSONArray("ps4")
        val ref4 = floats("ref4")
        val feats4 = vectors.getJSONArray("features4")
        val modelOut4 = vectors.getJSONArray("modelOut4")

        val emaMidDb = FloatArray(bands.total)
        val input = FloatArray(model.inputs)
        val output = FloatArray(model.outputs)
        val state = model.State()

        for (t in 0 until 4) {
            val ref = RestoreDsp.features(
                floats(pm4.getJSONArray(t)),
                floats(ps4.getJSONArray(t)),
                bands, rate, cutoff, hasCutoff, degScore,
                emaMidDb, t == 0, input
            )
            assertEquals("ref[$t]", ref4[t], ref, 1e-3f)
            val expFeat = floats(feats4.getJSONArray(t))
            for (i in expFeat.indices) {
                assertEquals("feat[$t][$i]", expFeat[i], input[i], 1e-3f)
            }
            state.step(input, output)
            val expOut = floats(modelOut4.getJSONArray(t))
            for (i in expOut.indices) {
                assertEquals("out[$t][$i]", expOut[i], output[i], 2e-3f)
            }
        }
    }

    @Test
    fun strongModelFileMatchesPinnedSizeAndSha256AndRunsCleanly() {
        val file = File("../models/restore/strong-v2.ycrm")
        assertTrue("strong-v2.ycrm exists at ${file.absolutePath}", file.exists())
        assertEquals("STRONG_SIZE", STRONG_SIZE, file.length())
        val sha = MessageDigest.getInstance("SHA-256")
            .digest(file.readBytes())
            .joinToString("") { "%02x".format(it) }
        assertEquals("STRONG_SHA256", STRONG_SHA256, sha)

        val model = file.inputStream().use(RestoreModel::read)
        assertTrue(model.hasTilt)
        assertEquals(72, model.totalBands)
        assertEquals(64, model.restoredBands)

        val state = model.State()
        val x = FloatArray(model.inputs)
        val y = FloatArray(model.outputs)
        repeat(8) {
            state.step(x, y)
            for (v in y) assertTrue("finite output", v.isFinite())
        }
    }
}
