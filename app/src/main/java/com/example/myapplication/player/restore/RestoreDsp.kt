package com.example.myapplication.player.restore

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * YCRM v2 signal processing, kept in exact lockstep with tools/restore/dsp.py (verified by
 * RestoreDspTest against shared Python test vectors):
 *   - Closed-form 2-biquad bandpass (2.5-9.5 kHz) + smooth C-inf harmonic waveshaper
 *   - Reference-free multi-cue codec detector (MP3/AAC brickwall cutoff + Opus intensity-stereo
 *     coherence jump + 8-16 kHz spectral hole sparsity)
 *   - Perceptual Mid/Side band grid, causal EMA flux, and spectral flatness feature extraction
 *   - Phase-preserving spectral patch plan and frequency-aware synthesis helpers.
 */
internal object RestoreDsp {
    const val FRAME = 1024
    const val HOP = 256
    const val BINS = FRAME / 2 + 1
    const val EPS = 1e-10f
    private const val LN10 = 2.3025851f

    // Brickwall cutoff detection (MP3 64-160k, AAC 64-128k)
    private const val DETECT_SPAN = 8
    private const val DETECT_CLIFF_DB = 25f
    private const val DETECT_STAYS_DB = 15f
    const val LOW_QUALITY_HZ = 18_200f

    /** Sentinel verdict stored when a track is full-band lossy (Opus / holey without a sharp cliff). */
    const val FULL_BAND_LOSSY_HZ = 22_050f

    // Calibrated zero-false-positive multi-cue thresholds (0/8 lossless, 8/8 Opus 64/96k, 8/8 MP3)
    private const val COH_LO_MAX = 0.88f
    private const val COH_HI_MIN = 0.86f
    private const val COH_JUMP_MIN = 0.24f
    private const val HOLES_MIN = 0.098f
    private const val SFM_MAX = -7.7f

    const val FILL_BINS = 16
    const val FLUX_ALPHA = 0.09f

    /** Square root of periodic Hann: analysis & synthesis windows multiply to overlap-add constant 2. */
    val window = FloatArray(FRAME) { n -> sqrt(0.5 - 0.5 * cos(2.0 * PI * n / FRAME)).toFloat() }

    fun db(power: Float): Float = 10f * log10(power + EPS)

    fun dbToAmplitude(gainDb: Float): Float = 10f.pow(gainDb / 20f)

    fun dbToPower(levelDb: Float): Float = 10f.pow(levelDb / 10f)

    fun sigmoid(v: Float): Float = 1f / (1f + kotlin.math.exp(-v))

    /** Exact closed-form 2-biquad cascade (HP 2500 Hz + LP 9500 Hz), Direct Form II Transposed. */
    class BandpassFilter(rate: Int) {
        private val hpB0: Double; private val hpB1: Double; private val hpB2: Double
        private val hpA1: Double; private val hpA2: Double
        private val lpB0: Double; private val lpB1: Double; private val lpB2: Double
        private val lpA1: Double; private val lpA2: Double
        private var hpZ1 = 0.0; private var hpZ2 = 0.0
        private var lpZ1 = 0.0; private var lpZ2 = 0.0

        init {
            val q = 0.7071067811865476
            val wHp = 2.0 * PI * 2500.0 / rate
            val cHp = cos(wHp); val aHp = sin(wHp) / (2.0 * q); val a0Hp = 1.0 + aHp
            hpB0 = (1.0 + cHp) / 2.0 / a0Hp
            hpB1 = -(1.0 + cHp) / a0Hp
            hpB2 = (1.0 + cHp) / 2.0 / a0Hp
            hpA1 = -2.0 * cHp / a0Hp
            hpA2 = (1.0 - aHp) / a0Hp

            val wLp = 2.0 * PI * 9500.0 / rate
            val cLp = cos(wLp); val aLp = sin(wLp) / (2.0 * q); val a0Lp = 1.0 + aLp
            lpB0 = (1.0 - cLp) / 2.0 / a0Lp
            lpB1 = (1.0 - cLp) / a0Lp
            lpB2 = (1.0 - cLp) / 2.0 / a0Lp
            lpA1 = -2.0 * cLp / a0Lp
            lpA2 = (1.0 - aLp) / a0Lp
        }

        fun reset() {
            hpZ1 = 0.0; hpZ2 = 0.0; lpZ1 = 0.0; lpZ2 = 0.0
        }

        fun process(x: Float): Float {
            val xd = x.toDouble()
            val y1 = hpB0 * xd + hpZ1
            hpZ1 = hpB1 * xd - hpA1 * y1 + hpZ2
            hpZ2 = hpB2 * xd - hpA2 * y1
            val y2 = lpB0 * y1 + lpZ1
            lpZ1 = lpB1 * y1 - lpA1 * y2 + lpZ2
            lpZ2 = lpB2 * y1 - lpA2 * y2
            return y2.toFloat()
        }
    }

    /**
     * Smooth C-infinity even (2f) + gentle odd (3f) harmonic waveshaper on one band-passed frame
     * (bpL, bpR) -> windowed time-domain excitation (outL, outR) ready for packed FFT.
     */
    fun harmonicExciteFrame(
        bpL: FloatArray, bpR: FloatArray?, channels: Int, outL: FloatArray, outR: FloatArray
    ) {
        var ss = 0.0
        if (channels == 2 && bpR != null) {
            for (n in 0 until FRAME) {
                val a = bpL[n].toDouble()
                val b = bpR[n].toDouble()
                ss += a * a + b * b
            }
            ss /= (2.0 * FRAME)
        } else {
            for (n in 0 until FRAME) {
                val a = bpL[n].toDouble()
                ss += a * a
            }
            ss /= FRAME
        }
        val rms = sqrt(ss + 1e-10).toFloat()
        val invRms = 1f / (rms + 1e-6f)
        var meanL = 0f
        var meanR = 0f
        for (n in 0 until FRAME) {
            val ul = (bpL[n] * invRms).coerceIn(-6f, 6f)
            val el = (0.72f * (sqrt(ul * ul + 0.04f) - 0.2f) + 0.28f * (tanh(1.5f * ul) - ul)) * rms
            outL[n] = el
            meanL += el
            if (channels == 2 && bpR != null) {
                val ur = (bpR[n] * invRms).coerceIn(-6f, 6f)
                val er = (0.72f * (sqrt(ur * ur + 0.04f) - 0.2f) + 0.28f * (tanh(1.5f * ur) - ur)) * rms
                outR[n] = er
                meanR += er
            } else {
                outR[n] = 0f
            }
        }
        meanL /= FRAME
        meanR /= FRAME
        val w = window
        if (channels == 2 && bpR != null) {
            for (n in 0 until FRAME) {
                outL[n] = (outL[n] - meanL) * w[n]
                outR[n] = (outR[n] - meanR) * w[n]
            }
        } else {
            for (n in 0 until FRAME) {
                outL[n] = (outL[n] - meanL) * w[n]
            }
        }
    }

    /** Whether there is enough sound in 2-8 kHz to tell a lossy track from a clean one. */
    fun loudEnough(longDb: FloatArray, rate: Int): Boolean {
        val hz = rate.toFloat() / FRAME
        val refFrom = (2000f / hz).toInt()
        val refTo = (8000f / hz).toInt()
        var ref = 0f
        for (k in refFrom until refTo) ref += longDb[k]
        return ref / (refTo - refFrom) >= -90f
    }

    /** Steepest brickwall cliff in the long-term spectrum, or null if full-band. */
    fun detectCutoff(longDb: FloatArray, rate: Int): Float? {
        val hz = rate.toFloat() / FRAME
        if (!loudEnough(longDb, rate)) return null
        val top = min((22050f / hz).toInt(), longDb.size - 1)
        val span = DETECT_SPAN
        var best = -1e9f
        var edge = -1
        for (k in (6000f / hz).toInt() until top - span - 2) {
            var before = 0f
            var after = 0f
            for (i in 0 until span) {
                before += longDb[k - span + i]
                after += longDb[k + 2 + i]
            }
            val drop = (before - after) / span
            if (drop > best) {
                best = drop
                edge = k
            }
        }
        if (best < DETECT_CLIFF_DB) return null
        var before = 0f
        for (i in 0 until span) before += longDb[edge - span + i]
        before /= span
        for (k in edge + 2 until top) if (longDb[k] > before - DETECT_STAYS_DB) return null
        var k = edge - span
        while (k < edge + 2 && longDb[k] >= before - 10f) k++
        return k * hz
    }

    data class QualityVerdict(
        val lossy: Boolean,
        val cutoffHz: Float,
        val hasCutoff: Boolean,
        val degScore: Float
    )

    /** Multi-cue codec verdict combining brickwall cutoff, HF coherence jump (Opus), and bin holes. */
    fun evaluateQuality(
        longDb: FloatArray,
        sfmDb: Float,
        deepHoles: Float,
        cohLo: Float,
        cohHi: Float,
        smLoDb: Float,
        rate: Int
    ): QualityVerdict {
        val cutoff = detectCutoff(longDb, rate)
        val hasCutoff = cutoff != null && cutoff < LOW_QUALITY_HZ
        val cohJump = if (smLoDb > -20f) cohHi - cohLo else 0f
        val opusStereoLossy = smLoDb > -20f && cohLo < COH_LO_MAX && cohHi > COH_HI_MIN && cohJump > COH_JUMP_MIN
        val holeLossy = deepHoles > HOLES_MIN && sfmDb < SFM_MAX
        val lossy = hasCutoff || opusStereoLossy || holeLossy

        val effCut = if (hasCutoff) cutoff!! else 18_500f
        val sCut = ((18_500f - effCut) / 5_500f).coerceIn(0f, 1f)
        val sHole = ((deepHoles - 0.04f) / 0.25f).coerceIn(0f, 1f)
        val sCoh = if (smLoDb > -20f && cohLo < COH_LO_MAX) ((cohJump - 0.05f) / 0.35f).coerceIn(0f, 1f) else 0f
        val degScore = max(sCut, max(sHole, sCoh)).coerceIn(0f, 1f)
        return QualityVerdict(
            lossy = lossy,
            cutoffHz = if (hasCutoff) cutoff!! else FULL_BAND_LOSSY_HZ,
            hasCutoff = hasCutoff,
            degScore = degScore
        )
    }

    /** Perceptual band layout at a given sample rate, matching dsp_v2.band_bins. */
    class Bands(edges: FloatArray, val ctxBands: Int, rate: Int) {
        val total = edges.size - 1
        val restored = total - ctxBands
        val lo = IntArray(total)
        val hi = IntArray(total)
        val hfWeight = FloatArray(restored)
        val holeScale = FloatArray(restored)

        init {
            val hz = rate.toFloat() / FRAME
            for (b in 0 until total) {
                var a = ceil(edges[b] / hz).toInt()
                var z = ceil(edges[b + 1] / hz).toInt()
                if (b == total - 1) z = min(z, BINS)
                z = min(max(z, a + 1), BINS)
                a = min(a, z - 1)
                lo[b] = a
                hi[b] = z
            }
            for (r in 0 until restored) {
                val center = 0.5f * (edges[ctxBands + r] + edges[ctxBands + r + 1])
                hfWeight[r] = ((center - 3000f) / 8000f).coerceIn(0.15f, 1f)
                holeScale[r] = ((center - 4000f) / 3000f).coerceIn(0f, 1f)
            }
        }
    }

    fun cutoffBin(cutoffHz: Float, rate: Int): Int = (cutoffHz / (rate.toFloat() / FRAME)).roundToInt()

    fun topBin(rate: Int): Int = min(BINS, (22050f / (rate.toFloat() / FRAME)).toInt() + 1)

    /** Stable broadband reference level (1-8 kHz Mid power in dB). */
    fun refDb(pm: FloatArray, rate: Int): Float {
        val hz = rate.toFloat() / FRAME
        val a = (1000f / hz).toInt()
        val b = (8000f / hz).toInt()
        var sum = 0f
        for (k in a until b) sum += pm[k]
        return db(sum / (b - a))
    }

    /**
     * Extracts one frame's YCRM v2 input vector into [out] while updating the causal EMA [emaMidDb]
     * in place (initialized on the first frame when [firstFrame] is true). Returns frame [refDb].
     */
    fun features(
        pm: FloatArray,
        ps: FloatArray,
        bands: Bands,
        rate: Int,
        cutoffHz: Float,
        hasCutoff: Boolean,
        degScore: Float,
        emaMidDb: FloatArray,
        firstFrame: Boolean,
        out: FloatArray
    ): Float {
        val ref = refDb(pm, rate)
        val B = bands.total
        val R = bands.restored
        val offSide = B
        val offFlux = 2 * B
        val offHoles = 3 * B
        val offGlobal = 3 * B + R

        for (b in 0 until B) {
            val a = bands.lo[b]
            val z = bands.hi[b]
            val cnt = z - a
            var sumM = 0f
            var sumS = 0f
            var sumLogM = 0f
            val calcHoles = b >= bands.ctxBands
            for (k in a until z) {
                val m = pm[k]
                sumM += m
                sumS += ps[k]
                if (calcHoles) sumLogM += ln(m + 1e-12f)
            }
            val meanM = sumM / cnt
            val meanS = sumS / cnt
            val midDb = db(meanM)
            val sideDb = db(meanS)

            out[b] = ((midDb - ref) / 20f).coerceIn(-4f, 4f)
            out[offSide + b] = ((sideDb - midDb) / 20f).coerceIn(-3f, 1.5f)

            val ema = if (firstFrame) midDb else emaMidDb[b] + FLUX_ALPHA * (midDb - emaMidDb[b])
            emaMidDb[b] = ema
            out[offFlux + b] = ((midDb - ema) / 12f).coerceIn(-2f, 3f)

            if (calcHoles) {
                val logGeom10 = (sumLogM / cnt) / LN10
                val logArith10 = log10(meanM + 1e-12f)
                val sfmDb = 10f * (logGeom10 - logArith10)
                out[offHoles + (b - bands.ctxBands)] = (sfmDb / 15f).coerceIn(-3f, 0f)
            }
        }

        val hz = rate.toFloat() / FRAME
        val b1 = (1000f / hz).toInt()
        val b6 = (6000f / hz).toInt()
        var mBase = 0f
        var sBase = 0f
        for (k in b1 until b6) {
            mBase += pm[k]
            sBase += ps[k]
        }
        val stereoBase = ((db(sBase / (b6 - b1)) - db(mBase / (b6 - b1))) / 20f).coerceIn(-3f, 1f)
        out[offGlobal] = ((ref + 50f) / 30f).coerceIn(-3f, 3f)
        out[offGlobal + 1] = stereoBase
        out[offGlobal + 2] = cutoffHz / 22050f
        out[offGlobal + 3] = if (hasCutoff) 1f else 0f
        out[offGlobal + 4] = degScore
        return ref
    }

    /** Computes phase-preserving clean spectral patch source bins (multiple of 4 bins). */
    fun buildPatchSources(kc: Int, rate: Int, top: Int): IntArray {
        val hz = rate.toFloat() / FRAME
        val anchorHi = max((6000f / hz).toInt(), min(kc - FILL_BINS, (14500f / hz).toInt()))
        var w = min(anchorHi / 2, (4800f / hz).toInt())
        w -= w % 4
        w = max(w, 16)
        return IntArray(top) { k ->
            if (k >= anchorHi) {
                val steps = 1 + (k - anchorHi) / w
                (k - w * steps).coerceIn(1, BINS - 1)
            } else {
                k.coerceIn(1, BINS - 1)
            }
        }
    }
}
