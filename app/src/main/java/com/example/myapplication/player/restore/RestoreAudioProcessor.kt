package com.example.myapplication.player.restore

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * YCRM v2 real-time full-band stereo neural audio restorer for ExoPlayer / Media3.
 *
 * Detects compressed streams across MP3 (64-160 kbps), AAC (64-128 kbps), and Opus (48-96 kbps)
 * via three reference-free cues — brickwall cutoff cliff, high-frequency L/R intensity-stereo
 * coherence jump, and 8-16 kHz spectral hole sparsity — while passing Lossless, FLAC, MP3 320,
 * AAC 256, and Opus 160 through bit-for-bit untouched.
 *
 * When active on a compressed stream, every 5.8 ms (1024-sample frame, 256-sample hop, constant
 * 17.4 ms delay):
 *  1. Decomposes the stereo frame into Mid & Side spectra via one packed FFT.
 *  2. Generates phase-locked, zero-aliasing stereo harmonics (2f/3f) from a continuous 2.5-9.5 kHz
 *     bandpass filter + smooth C-infinity waveshaper via a second packed FFT.
 *  3. Feeds Mid/Side levels, causal EMA transient flux, and per-band spectral hole indicators to
 *     the streaming causal Conv1D + Pre-Norm Residual GRU model.
 *  4. Synthesizes ONLY the 2-22.05 kHz Mid & Side delta (leaving 0-2 kHz untouched):
 *     - Frequency-aware sub-cutoff clarity & transient restoration
 *     - Unified bin-level spectral hole-filling + seamless BWE above the codec slope
 *     - Decorrelated Stereo Side (L-R) air & stage recovery
 *  5. Peak-safe lookahead headroom limiter ([giveWay]) guarantees zero clipping on 0 dBFS masters,
 *     and [keepTime] steps down smoothly (Strong -> Light -> Off) if a slow core cannot keep up.
 */
@UnstableApi
class RestoreAudioProcessor(
    private val onEnhancingChange: (Boolean) -> Unit = {}
) : BaseAudioProcessor() {
    @Volatile
    var enabled: Boolean = false

    @Volatile
    var model: RestoreModel? = null

    /** The lighter model stepped down to when [model] cannot keep up with real time. */
    @Volatile
    var fallback: RestoreModel? = null

    /**
     * Called on the audio thread when the track quality verdict changes:
     *   0f -> clean / untouched;
     *   (0, LOW_QUALITY_HZ) -> lossy with brickwall cutoff in Hz;
     *   FULL_BAND_LOSSY_HZ -> full-band lossy (Opus / spectral holes).
     */
    @Volatile
    var onVerdict: ((cutoffHz: Float, settled: Boolean) -> Unit)? = null

    /** Called on the audio thread when real-time load management changes [Level]. */
    @Volatile
    var onLevel: ((Level) -> Unit)? = null

    enum class Level { Model, Fallback, FallOff, Off }

    @Volatile
    private var hinted = Float.NaN

    /** Applies a saved verdict from a previous play of this track so restoration starts at 0 s. */
    fun hint(cutoffHz: Float) {
        hinted = cutoffHz
    }

    private val frame = RestoreDsp.FRAME
    private val hop = RestoreDsp.HOP
    private val delay = frame - hop

    private var channels = 0
    private var rate = 0
    private var reconfigureOnFlush = false
    private val fft = Fft(frame)

    // Continuous 2.5-9.5 kHz bandpass filters feeding the harmonic exciter without frame boundary clicks.
    private var bpFilters = arrayOf<RestoreDsp.BandpassFilter?>(null, null)
    private var history = Array(2) { FloatArray(frame) }
    private var bpHistory = Array(2) { FloatArray(frame) }
    private var made = Array(2) { FloatArray(frame) }
    private var filled = 0
    private var frameStart = 0L
    private var received = 0L
    private var limit = Long.MAX_VALUE

    // Shared FFT work buffers (packed L + i*R).
    private val zRe = FloatArray(frame)
    private val zIm = FloatArray(frame)
    private val smRe = FloatArray(RestoreDsp.BINS)
    private val smIm = FloatArray(RestoreDsp.BINS)
    private val ssRe = FloatArray(RestoreDsp.BINS)
    private val ssIm = FloatArray(RestoreDsp.BINS)
    private val pm = FloatArray(RestoreDsp.BINS)
    private val ps = FloatArray(RestoreDsp.BINS)

    // Harmonic exciter spectra (Mid & Side).
    private val excL = FloatArray(frame)
    private val excR = FloatArray(frame)
    private val hmRe = FloatArray(RestoreDsp.BINS)
    private val hmIm = FloatArray(RestoreDsp.BINS)
    private val hsRe = FloatArray(RestoreDsp.BINS)
    private val hsIm = FloatArray(RestoreDsp.BINS)

    // Streaming multi-cue detector state.
    private val longPm = FloatArray(RestoreDsp.BINS)
    private val longPs = FloatArray(RestoreDsp.BINS)
    private val longDb = FloatArray(RestoreDsp.BINS)
    private val crossRe = FloatArray(RestoreDsp.BINS)
    private val crossIm = FloatArray(RestoreDsp.BINS)
    private val emaPL = FloatArray(RestoreDsp.BINS)
    private val emaPR = FloatArray(RestoreDsp.BINS)
    private var emaSfmDb = -4f
    private var emaDeepHoles = 0f
    private var hfHeard = 0
    private var heard = 0
    private var sinceCheck = 0

    // Active verdict state: null = clean, otherwise > 0f (brickwall Hz or FULL_BAND_LOSSY_HZ).
    private var verdictHz: Float? = null
    private var hasCutoff = false
    private var degScore = 0f
    private var kept = false
    private var votes = 0
    private var pendingVerdict: Float? = null

    private var mix = 0f
    private var shown = false
    private var ownTop = 0
    private var idleHops = 0
    private var headroom = 1f
    private val need = FloatArray(hop + 1)

    // Prepared model state for active verdict and sample rate.
    private var running: RestoreModel? = null
    private var state: RestoreModel.State? = null
    private var bands: RestoreDsp.Bands? = null
    private var emaMidDb = FloatArray(0)
    private var firstFeatureFrame = true
    private var input = FloatArray(0)
    private var pred = FloatArray(0)
    private var prevGm = FloatArray(0)
    private var prevHd = FloatArray(0)
    private var prevGs = FloatArray(0)
    private var firstSynthFrame = true
    private var kc = 0
    private var top = 0
    private var patchSrc = IntArray(0)
    private var noiseFrac = FloatArray(0)
    private var noiseComp = FloatArray(0)
    private var seed = 0x9E3779B9.toInt()

    // Real-time load management.
    private var load = 0f
    private var level = Level.Model
    private var roomySince = 0L
    private var warmFrames = 0L

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        reconfigureOnFlush = true
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT ||
            inputAudioFormat.channelCount !in 1..2 ||
            inputAudioFormat.sampleRate !in 40_000..48_000
        ) {
            return AudioFormat.NOT_SET
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val frames = inputBuffer.remaining() / (2 * channels)
        if (frames == 0) return
        val started = System.nanoTime()
        val inputBuf = inputBuffer.order(ByteOrder.nativeOrder())
        val out = replaceOutputBuffer((frames + hop) * 2 * channels).order(ByteOrder.nativeOrder())
        val bp0 = bpFilters[0]
        val bp1 = bpFilters[1]
        repeat(frames) {
            val l = inputBuf.short / 32_768f
            history[0][filled] = l
            bpHistory[0][filled] = bp0?.process(l) ?: 0f
            if (channels == 2) {
                val r = inputBuf.short / 32_768f
                history[1][filled] = r
                bpHistory[1][filled] = bp1?.process(r) ?: 0f
            }
            filled++
            received++
            if (filled == frame) hopDone(out)
        }
        inputBuffer.position(inputBuffer.limit())
        out.flip()
        keepTime(System.nanoTime() - started, frames)
    }

    override fun onQueueEndOfStream() {
        if (limit != Long.MAX_VALUE) return
        limit = received
        val out = replaceOutputBuffer((frame + hop) * 2 * channels).order(ByteOrder.nativeOrder())
        val bp0 = bpFilters[0]
        val bp1 = bpFilters[1]
        while (frameStart < limit) {
            history[0][filled] = 0f
            bpHistory[0][filled] = bp0?.process(0f) ?: 0f
            if (channels == 2) {
                history[1][filled] = 0f
                bpHistory[1][filled] = bp1?.process(0f) ?: 0f
            }
            filled++
            if (filled == frame) hopDone(out)
        }
        out.flip()
    }

    private fun hopDone(out: ByteBuffer) {
        process()
        if (mix == 0f) {
            for (i in 0 until hop) {
                val position = frameStart + i
                if (position < 0 || position >= limit) continue
                for (c in 0 until channels) out.putShort(kotlin.math.round(history[c][i] * 32_768f).toInt().toShort())
            }
        } else {
            giveWay()
            var room = headroom
            for (i in 0 until hop) {
                room = min(need[i], room + RELEASE_STEP)
                val position = frameStart + i
                if (position < 0 || position >= limit) continue
                val m = mix * room
                for (c in 0 until channels) {
                    val sample = (history[c][i] + made[c][i] * m) * 32_768f
                    out.putShort(kotlin.math.round(sample).coerceIn(-32_768f, 32_767f).toInt().toShort())
                }
            }
            headroom = room
        }
        frameStart += hop
        for (c in 0 until channels) {
            System.arraycopy(history[c], hop, history[c], 0, frame - hop)
            System.arraycopy(bpHistory[c], hop, bpHistory[c], 0, frame - hop)
            System.arraycopy(made[c], hop, made[c], 0, frame - hop)
            java.util.Arrays.fill(made[c], frame - hop, frame, 0f)
        }
        filled = frame - hop
    }

    private fun giveWay() {
        need[hop] = 1f
        for (i in hop - 1 downTo 0) {
            var n = 1f
            for (c in 0 until channels) {
                val h = history[c][i]
                val a = made[c][i] * mix
                if (abs(h + a) > FULL_SCALE && a != 0f) {
                    val room = ((if (a > 0f) FULL_SCALE - h else -FULL_SCALE - h) / a).coerceIn(0f, 1f)
                    n = min(n, room)
                }
            }
            need[i] = min(n, need[i + 1] + ATTACK_STEP)
        }
    }

    private fun process() {
        val chosen = model
        val activeModel = when (level) {
            Level.Model -> chosen
            Level.Fallback -> fallback ?: chosen
            Level.FallOff -> fallback ?: chosen
            Level.Off -> null
        }
        val restoring = enabled && activeModel != null && level != Level.Off
        if (!restoring && mix == 0f) {
            setShown(false)
            return
        }

        // While clean / only listening, inspect every 4th hop (frames end-to-end) for 1/4 the work.
        val idle = mix == 0f && verdictHz == null && hinted.isNaN()
        if (idle && ++idleHops < IDLE_STRIDE) return
        val stride = if (idle) IDLE_STRIDE else 1
        idleHops = 0

        analyse()

        val known = hinted
        if (!known.isNaN()) {
            hinted = Float.NaN
            if (known > 0f) {
                verdictHz = known
                hasCutoff = known < RestoreDsp.LOW_QUALITY_HZ
                degScore = if (hasCutoff) ((18_500f - known) / 5_500f).coerceIn(0.25f, 1f) else 0.55f
            } else {
                verdictHz = null
                hasCutoff = false
                degScore = 0f
            }
            pendingVerdict = verdictHz
            votes = SETTLED_VOTES + 1
            kept = true
            ownTop = 0
        }

        listen(stride)

        val vHz = verdictHz
        val target = if (restoring && vHz != null) 1f else 0f
        val step = hop / (0.33f * rate)
        mix = if (target > mix) min(target, mix + step) else max(target, mix - step)
        setShown(mix > 0.5f && target == 1f)
        if (mix == 0f || vHz == null || activeModel == null) return

        prepare(activeModel, vHz, hasCutoff)
        val modelState = state ?: return
        val b = bands ?: return

        // Gapless brickwall-lossy -> lossless instant disengage.
        if (hasCutoff) {
            val anchor = anchorDb(kc)
            if (hasOwnTop(anchor)) {
                if (++ownTop >= OWN_TOP_FRAMES) {
                    verdictHz = null
                    hasCutoff = false
                    pendingVerdict = null
                    kept = false
                    votes = 1
                    heard = 0
                    hfHeard = 0
                    ownTop = 0
                }
                return
            }
        }
        ownTop = 0

        val ref = RestoreDsp.features(
            pm, ps, b, rate, vHz, hasCutoff, degScore, emaMidDb, firstFeatureFrame, input
        )
        firstFeatureFrame = false
        if (ref < -75f) return

        modelState.step(input, pred)
        analyseHarmonics()
        synthesize(activeModel, b, ref)
    }

    /** Forward packed stereo FFT -> Mid & Side complex spectra (sm, ss) and powers (pm, ps). */
    private fun analyse() {
        val w = RestoreDsp.window
        val l = history[0]
        if (channels == 2) {
            val r = history[1]
            for (n in 0 until frame) {
                zRe[n] = l[n] * w[n]
                zIm[n] = r[n] * w[n]
            }
        } else {
            for (n in 0 until frame) {
                zRe[n] = l[n] * w[n]
                zIm[n] = 0f
            }
        }
        fft.transform(zRe, zIm, inverse = false)
        if (channels == 2) {
            for (k in 0 until RestoreDsp.BINS) {
                val m = (frame - k) and (frame - 1)
                val ar = zRe[k]; val ai = zIm[k]
                val br = zRe[m]; val bi = zIm[m]
                val lRe = 0.5f * (ar + br)
                val lIm = 0.5f * (ai - bi)
                val rRe = 0.5f * (ai + bi)
                val rIm = 0.5f * (br - ar)
                val mr = 0.5f * (lRe + rRe)
                val mi = 0.5f * (lIm + rIm)
                val sr = 0.5f * (lRe - rRe)
                val si = 0.5f * (lIm - rIm)
                smRe[k] = mr; smIm[k] = mi
                ssRe[k] = sr; ssIm[k] = si
                pm[k] = mr * mr + mi * mi
                ps[k] = sr * sr + si * si
            }
        } else {
            for (k in 0 until RestoreDsp.BINS) {
                val mr = zRe[k]; val mi = zIm[k]
                smRe[k] = mr; smIm[k] = mi
                ssRe[k] = 0f; ssIm[k] = 0f
                pm[k] = mr * mr + mi * mi
                ps[k] = 0f
            }
        }
    }

    /** Smooth band-limited harmonic waveshaper -> packed FFT -> Mid/Side harmonic spectra. */
    private fun analyseHarmonics() {
        RestoreDsp.harmonicExciteFrame(bpHistory[0], if (channels == 2) bpHistory[1] else null, channels, excL, excR)
        System.arraycopy(excL, 0, zRe, 0, frame)
        System.arraycopy(excR, 0, zIm, 0, frame)
        fft.transform(zRe, zIm, inverse = false)
        if (channels == 2) {
            for (k in 0 until RestoreDsp.BINS) {
                val m = (frame - k) and (frame - 1)
                val ar = zRe[k]; val ai = zIm[k]
                val br = zRe[m]; val bi = zIm[m]
                val lRe = 0.5f * (ar + br); val lIm = 0.5f * (ai - bi)
                val rRe = 0.5f * (ai + bi); val rIm = 0.5f * (br - ar)
                hmRe[k] = 0.5f * (lRe + rRe); hmIm[k] = 0.5f * (lIm + rIm)
                hsRe[k] = 0.5f * (lRe - rRe); hsIm[k] = 0.5f * (lIm - rIm)
            }
        } else {
            for (k in 0 until RestoreDsp.BINS) {
                hmRe[k] = zRe[k]; hmIm[k] = zIm[k]
                hsRe[k] = 0f; hsIm[k] = 0f
            }
        }
    }

    /** Streaming multi-cue quality detector (brickwall cliff + Opus coherence jump + bin holes). */
    private fun listen(stride: Int) {
        var total = 0f
        for (k in 0 until RestoreDsp.BINS) total += pm[k]
        if (RestoreDsp.db(total / RestoreDsp.BINS) < -58f) return

        val alpha = (hop * stride / (2f * rate)).coerceAtMost(0.5f)
        if (heard == 0) {
            System.arraycopy(pm, 0, longPm, 0, RestoreDsp.BINS)
            System.arraycopy(ps, 0, longPs, 0, RestoreDsp.BINS)
        } else {
            for (k in 0 until RestoreDsp.BINS) {
                longPm[k] += alpha * (pm[k] - longPm[k])
                longPs[k] += alpha * (ps[k] - longPs[k])
            }
        }

        // Accumulate HF spectral holes & L/R coherence only on active high-frequency frames.
        val hz = rate.toFloat() / frame
        val b8 = (8000f / hz).toInt()
        val b16 = (16000f / hz).toInt()
        var hfSum = 0f
        for (k in b8 until b16) hfSum += pm[k]
        val hfMean = hfSum / (b16 - b8)
        if (RestoreDsp.db(hfMean) > -65f) {
            var sumLog = 0f
            var holes = 0
            val thresh = hfMean * 0.0063095734f // 10^-2.2
            for (k in b8 until b16) {
                val v = pm[k]
                sumLog += ln(v + 1e-12f)
                if (v < thresh) holes++
            }
            val sfmFrame = 10f * ((sumLog / (b16 - b8)) / 2.3025851f - log10(hfMean + 1e-12f))
            val holeFrac = holes.toFloat() / (b16 - b8)
            val hfAlpha = (hop * stride / (2.5f * rate)).coerceAtMost(0.5f)
            if (hfHeard == 0) {
                emaSfmDb = sfmFrame
                emaDeepHoles = holeFrac
            } else {
                emaSfmDb += hfAlpha * (sfmFrame - emaSfmDb)
                emaDeepHoles += hfAlpha * (holeFrac - emaDeepHoles)
            }

            if (channels == 2) {
                val b05 = (500f / hz).toInt()
                val b25 = (2500f / hz).toInt()
                val b12 = (12000f / hz).toInt()
                val b18 = min(RestoreDsp.BINS, (18000f / hz).toInt())
                updateCoherenceRange(b05, b25, hfAlpha, hfHeard == 0)
                updateCoherenceRange(b12, b18, hfAlpha, hfHeard == 0)
            }
            hfHeard += stride
        }

        heard += stride
        sinceCheck += stride
        if (heard < (1.5f * rate / hop).toInt() || sinceCheck < (0.33f * rate / hop).toInt()) return
        sinceCheck = 0

        for (k in 0 until RestoreDsp.BINS) longDb[k] = RestoreDsp.db(longPm[k])
        if (!RestoreDsp.loudEnough(longDb, rate)) return

        val b05 = (500f / hz).toInt()
        val b25 = (2500f / hz).toInt()
        val b12 = (12000f / hz).toInt()
        val b18 = min(RestoreDsp.BINS, (18000f / hz).toInt())
        var smLoM = 0f
        var smLoS = 0f
        for (k in b05 until b25) {
            smLoM += longPm[k]
            smLoS += longPs[k]
        }
        val smLoDb = 10f * log10((smLoS + RestoreDsp.EPS) / (smLoM + RestoreDsp.EPS))
        val enoughHf = hfHeard >= (0.4f * rate / hop).toInt()
        val cohLo = if (channels == 2 && enoughHf) meanCoherence(b05, b25) else 1f
        val cohHi = if (channels == 2 && enoughHf) meanCoherence(b12, b18) else 1f

        val verdict = RestoreDsp.evaluateQuality(
            longDb = longDb,
            sfmDb = if (enoughHf) emaSfmDb else -4f,
            deepHoles = if (enoughHf) emaDeepHoles else 0f,
            cohLo = cohLo,
            cohHi = cohHi,
            smLoDb = smLoDb,
            rate = rate
        )
        val found: Float? = if (verdict.lossy) verdict.cutoffHz else null
        val same = when {
            found == null -> pendingVerdict == null
            else -> pendingVerdict?.let { abs(it - found) < 500f } == true
        }
        votes = if (same) votes + 1 else 1
        pendingVerdict = found
        val current = verdictHz
        if (found == null) {
            if (current != null && votes >= (if (kept) KEPT_CLEAR_VOTES else CLEAR_VOTES)) {
                verdictHz = null
                hasCutoff = false
                degScore = 0f
                kept = false
                onVerdict?.invoke(0f, false)
            } else if (current == null && votes == 2) {
                onVerdict?.invoke(0f, false)
            }
        } else if (votes >= 2 && (current == null || abs(current - found) >= 500f)) {
            verdictHz = found
            hasCutoff = verdict.hasCutoff
            degScore = verdict.degScore
            kept = false
            onVerdict?.invoke(found, false)
        } else if (current != null) {
            degScore = verdict.degScore
        }
        if (votes == SETTLED_VOTES && (found == null) == (verdictHz == null)) {
            onVerdict?.invoke(verdictHz ?: 0f, true)
        }
    }

    private fun updateCoherenceRange(from: Int, to: Int, alpha: Float, first: Boolean) {
        for (k in from until to) {
            val lRe = smRe[k] + ssRe[k]
            val lIm = smIm[k] + ssIm[k]
            val rRe = smRe[k] - ssRe[k]
            val rIm = smIm[k] - ssIm[k]
            val cr = lRe * rRe + lIm * rIm
            val ci = lIm * rRe - lRe * rIm
            val pl = lRe * lRe + lIm * lIm
            val pr = rRe * rRe + rIm * rIm
            if (first) {
                crossRe[k] = cr; crossIm[k] = ci; emaPL[k] = pl; emaPR[k] = pr
            } else {
                crossRe[k] += alpha * (cr - crossRe[k])
                crossIm[k] += alpha * (ci - crossIm[k])
                emaPL[k] += alpha * (pl - emaPL[k])
                emaPR[k] += alpha * (pr - emaPR[k])
            }
        }
    }

    private fun meanCoherence(from: Int, to: Int): Float {
        var sum = 0f
        for (k in from until to) {
            val num = sqrt(crossRe[k] * crossRe[k] + crossIm[k] * crossIm[k])
            val den = sqrt(emaPL[k] * emaPR[k]) + RestoreDsp.EPS
            sum += (num / den).coerceIn(0f, 1f)
        }
        return sum / max(1, to - from)
    }

    private fun prepare(model: RestoreModel, cutoff: Float, brickwall: Boolean) {
        val bin = if (brickwall) RestoreDsp.cutoffBin(cutoff, rate) else RestoreDsp.topBin(rate)
        if (model === running && bin == kc) return
        running = model
        kc = bin
        top = RestoreDsp.topBin(rate)
        val b = RestoreDsp.Bands(model.edges, model.ctxBands, rate)
        bands = b
        state = model.State()
        emaMidDb = FloatArray(b.total)
        firstFeatureFrame = true
        input = FloatArray(model.inputs)
        pred = FloatArray(model.outputs)
        prevGm = FloatArray(b.restored)
        prevHd = FloatArray(b.restored) { -120f }
        prevGs = FloatArray(b.restored)
        firstSynthFrame = true
        patchSrc = RestoreDsp.buildPatchSources(kc, rate, top)
        val hz = rate.toFloat() / frame
        noiseFrac = FloatArray(top) { k -> ((k * hz - 11_000f) / 11_000f).coerceIn(0f, 1f) * 0.35f + 0.05f }
        noiseComp = FloatArray(top) { k ->
            val nf = noiseFrac[k]
            1f / sqrt((1f - nf) * (1f - nf) + nf * nf)
        }
    }

    private fun anchorDb(kcBin: Int): Float {
        val hz = rate.toFloat() / frame
        val from = max(1, kcBin - (2000f / hz).toInt())
        var sum = 0f
        for (k in from until kcBin) sum += pm[k]
        return RestoreDsp.db(sum / max(1, kcBin - from))
    }

    private fun hasOwnTop(anchor: Float): Boolean {
        val from = kc + 4
        val to = min(top, kc + 40)
        if (to <= from) return false
        var sum = 0f
        for (k in from until to) sum += pm[k]
        return RestoreDsp.db(sum / (to - from)) > max(anchor - OWN_TOP_DB, OWN_TOP_FLOOR_DB)
    }

    /**
     * Synthesizes ONLY the 2-22.05 kHz Mid & Side delta into [made], matching dsp_v2.synthesize_v2:
     *   dL = (M_out - Sm) + (S_out - Ss),  dR = (M_out - Sm) - (S_out - Ss).
     * Bins below 2 kHz remain strictly zero so bass & lower-mids pass untouched.
     */
    private fun synthesize(model: RestoreModel, b: RestoreDsp.Bands, ref: Float) {
        val outRe = zRe
        val outIm = zIm
        java.util.Arrays.fill(outRe, 0f)
        java.util.Arrays.fill(outIm, 0f)

        val R = b.restored
        val endBin = min(top, frame / 2)
        val stereo = channels == 2
        // Confirm track is genuinely stereo in 1-6 kHz before restoring Side air.
        var isStereo = false
        if (stereo) {
            val hz = rate.toFloat() / frame
            val b1 = (1000f / hz).toInt()
            val b6 = (6000f / hz).toInt()
            var mSum = 0f; var sSum = 0f
            for (k in b1 until b6) { mSum += longPm[k] + pm[k]; sSum += longPs[k] + ps[k] }
            isStereo = 10f * log10((sSum + RestoreDsp.EPS) / (mSum + RestoreDsp.EPS)) > -24f
        }

        val bweStart = max(b.lo[b.ctxBands], kc - RestoreDsp.FILL_BINS)
        val fillDenom = (RestoreDsp.FILL_BINS + 1).toFloat()

        for (r in 0 until R) {
            val a = b.lo[b.ctxBands + r]
            val z = min(b.hi[b.ctxBands + r], endBin)
            if (a >= z) continue
            val nb = z - a

            val wantMDb = ref + 20f * pred[r]
            val wantHoleDb = ref + 20f * pred[R + r]
            val hmix = RestoreDsp.sigmoid(pred[2 * R + r]).coerceIn(0f, 1f)
            val predSideRel = pred[3 * R + r].coerceIn(-2.5f, 0.4f)
            val wantSDb = wantMDb + 20f * predSideRel
            val tiltSpan = if (model.hasTilt && nb > 1) {
                (6f * tanh(pred[4 * R + r])).coerceIn(-4.5f, 4.5f) * 0.65f
            } else {
                0f
            }

            // Measure existing band powers & excitation RMS.
            var sumPm = 0f; var sumPs = 0f
            var sumHm = 0f; var sumPmSrc = 0f
            var sumHs = 0f; var sumPsSrc = 0f
            for (k in a until z) {
                sumPm += pm[k]
                sumPs += ps[k]
                sumHm += hmRe[k] * hmRe[k] + hmIm[k] * hmIm[k]
                val s = patchSrc[k]
                sumPmSrc += pm[s]
                if (isStereo) {
                    sumHs += hsRe[k] * hsRe[k] + hsIm[k] * hsIm[k]
                    sumPsSrc += ps[s]
                }
            }
            val haveMDb = RestoreDsp.db(sumPm / nb)
            val haveSDb = RestoreDsp.db(sumPs / nb)
            val rmsHm = sqrt(sumHm / nb + RestoreDsp.EPS)
            val rmsPm = sqrt(sumPmSrc / nb + RestoreDsp.EPS)

            // Frequency-aware bounded sub-cutoff Mid gain with soft deadzone & AR smoothing.
            val hfW = b.hfWeight[r]
            var rawGm = (wantMDb - haveMDb).coerceIn(-2.5f * hfW, 4.5f * hfW)
            val dz = 0.35f * (1f - 0.5f * hfW)
            rawGm = when {
                rawGm > dz -> rawGm - dz
                rawGm < -dz -> rawGm + dz
                else -> 0f
            }
            val oldGm = prevGm[r]
            val gm = oldGm + (if (rawGm > oldGm) 0.55f else 0.25f) * (rawGm - oldGm)
            prevGm[r] = gm

            val hd = if (firstSynthFrame) wantHoleDb else {
                val oldHd = prevHd[r]
                oldHd + (if (wantHoleDb > oldHd) 0.60f else 0.28f) * (wantHoleDb - oldHd)
            }
            prevHd[r] = hd

            val gainMLin = RestoreDsp.dbToAmplitude(gm)
            val holeScale = b.holeScale[r]

            // First pass over band bins: build unit-RMS Mid excitation & optional Side excitation.
            val invHm = 1f / rmsHm
            val invPm = 1f / rmsPm
            val rmsHs = if (isStereo) sqrt(sumHs / nb + RestoreDsp.EPS) else 1f
            val rmsPs = if (isStereo) sqrt(sumPsSrc / nb + RestoreDsp.EPS) else 1f
            val invHs = 1f / rmsHs
            val invPs = 1f / rmsPs
            val useSSrc = isStereo && (10f * log10(rmsPs * rmsPs + RestoreDsp.EPS) > haveMDb - 30f)
            val useHsSrc = isStereo && (10f * log10(rmsHs * rmsHs + RestoreDsp.EPS) > 10f * log10(rmsHm * rmsHm + RestoreDsp.EPS) - 24f)

            val gs = if (isStereo) {
                val rawGs = (wantSDb - haveSDb).coerceIn(-3f * hfW, 8f * hfW)
                val oldGs = prevGs[r]
                (oldGs + (if (rawGs > oldGs) 0.55f else 0.25f) * (rawGs - oldGs)).also { prevGs[r] = it }
            } else 0f
            val gainSLin = if (isStereo) RestoreDsp.dbToAmplitude(gs) else 1f
            val sideCollapseW = if (isStereo) ((wantSDb - haveSDb - 2f) / 8f).coerceIn(0f, 1f) else 0f

            // Compute exact normalized excitation RMS for the band (uses small stack/field scratch).
            var sumEmSq = 0f
            var sumEsSq = 0f
            for (i in 0 until nb) {
                val k = a + i
                val s = patchSrc[k]
                val nf = noiseFrac[k]
                val nc = noiseComp[k]
                val phM = nextPhase()
                val pmr = smRe[s]; val pmi = smIm[s]
                val pmMag = sqrt(pm[s])
                val pmaR = ((1f - nf) * pmr + nf * pmMag * PHASE_COS[phM]) * nc
                val pmaI = ((1f - nf) * pmi + nf * pmMag * PHASE_SIN[phM]) * nc
                val emR = hmix * (hmRe[k] * invHm) + (1f - hmix) * (pmaR * invPm)
                val emI = hmix * (hmIm[k] * invHm) + (1f - hmix) * (pmaI * invPm)
                bandEmRe[i] = emR; bandEmIm[i] = emI
                sumEmSq += emR * emR + emI * emI

                if (isStereo) {
                    val phS = nextPhase()
                    val cS = PHASE_COS[phS]; val sS = PHASE_SIN[phS]
                    val psUnitR: Float; val psUnitI: Float
                    if (useSSrc) {
                        val psr = ssRe[s]; val psi = ssIm[s]; val psMag = sqrt(ps[s])
                        psUnitR = ((1f - nf) * psr + nf * psMag * cS) * nc * invPs
                        psUnitI = ((1f - nf) * psi + nf * psMag * sS) * nc * invPs
                    } else {
                        psUnitR = pmMag * cS * invPm
                        psUnitI = pmMag * sS * invPm
                    }
                    val hsUnitR: Float; val hsUnitI: Float
                    if (useHsSrc) {
                        hsUnitR = hsRe[k] * invHs
                        hsUnitI = hsIm[k] * invHs
                    } else {
                        val hmMag = sqrt(hmRe[k] * hmRe[k] + hmIm[k] * hmIm[k])
                        hsUnitR = hmMag * cS * invHm
                        hsUnitI = hmMag * sS * invHm
                    }
                    val esR = hmix * hsUnitR + (1f - hmix) * psUnitR
                    val esI = hmix * hsUnitI + (1f - hmix) * psUnitI
                    bandEsRe[i] = esR; bandEsIm[i] = esI
                    sumEsSq += esR * esR + esI * esI
                }
            }
            val invEm = 1f / sqrt(sumEmSq / nb + RestoreDsp.EPS)
            val invEs = if (isStereo) 1f / sqrt(sumEsSq / nb + RestoreDsp.EPS) else 1f

            // Second pass: synthesize per-bin Mid & Side delta and pack into inverse FFT buffer.
            for (i in 0 until nb) {
                val k = a + i
                val bweW = if (hasCutoff) ((k - bweStart + 1f) / fillDenom).coerceIn(0f, 1f) else 0f
                val binTilt = if (tiltSpan != 0f) tiltSpan * (i.toFloat() / (nb - 1) - 0.5f) else 0f

                val mOrigR = smRe[k]; val mOrigI = smIm[k]
                val adjScale = (1f + (gainMLin - 1f) * (1f - bweW)) * (1f - bweW)
                val mBaseR = mOrigR * adjScale
                val mBaseI = mOrigI * adjScale

                val wantMPow = RestoreDsp.dbToPower(wantMDb + binTilt)
                val holePow = min(RestoreDsp.dbToPower(hd + binTilt), wantMPow * 0.85f)
                val targetFloor = (1f - bweW) * (holePow * holeScale) + bweW * wantMPow
                val defM = max(0f, targetFloor - (mBaseR * mBaseR + mBaseI * mBaseI))
                val fillM = sqrt(defM) * invEm
                val dMr = (mBaseR + bandEmRe[i] * fillM) - mOrigR
                val dMi = (mBaseI + bandEmIm[i] * fillM) - mOrigI

                var dSr = 0f; var dSi = 0f
                if (isStereo) {
                    val sOrigR = ssRe[k]; val sOrigI = ssIm[k]
                    val sScale = gainSLin * (1f - bweW)
                    val sBaseR = sOrigR * sScale
                    val sBaseI = sOrigI * sScale
                    val wantSPow = RestoreDsp.dbToPower(wantSDb + binTilt)
                    val sFloor = max(bweW, sideCollapseW * 0.75f * holeScale) * wantSPow
                    val defS = max(0f, sFloor - (sBaseR * sBaseR + sBaseI * sBaseI))
                    val fillS = sqrt(defS) * invEs
                    dSr = (sBaseR + bandEsRe[i] * fillS) - sOrigR
                    dSi = (sBaseI + bandEsIm[i] * fillS) - sOrigI
                }

                val lr = dMr + dSr; val li = dMi + dSi
                if (stereo) {
                    val rr = dMr - dSr; val ri = dMi - dSi
                    outRe[k] = lr - ri
                    outIm[k] = li + rr
                    outRe[frame - k] = lr + ri
                    outIm[frame - k] = rr - li
                } else {
                    outRe[k] = lr
                    outIm[k] = li
                    outRe[frame - k] = lr
                    outIm[frame - k] = -li
                }
            }
        }
        firstSynthFrame = false

        fft.transform(outRe, outIm, inverse = true)
        val w = RestoreDsp.window
        val scale = 0.5f / frame
        val left = made[0]
        for (n in 0 until frame) left[n] += outRe[n] * w[n] * scale
        if (stereo) {
            val right = made[1]
            for (n in 0 until frame) right[n] += outIm[n] * w[n] * scale
        }
    }

    // Small per-band excitation scratch buffers (max band width < 32 bins).
    private val bandEmRe = FloatArray(64)
    private val bandEmIm = FloatArray(64)
    private val bandEsRe = FloatArray(64)
    private val bandEsIm = FloatArray(64)

    private fun nextPhase(): Int {
        var x = seed
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        seed = x
        return (x ushr 20) and (PHASES - 1)
    }

    private fun keepTime(nanos: Long, frames: Int) {
        if (rate == 0 || !enabled) return
        val playsNanos = frames * 1_000_000_000L / rate
        if (playsNanos <= 0) return
        if (warmFrames < WARM_SECONDS * rate) {
            warmFrames += frames
            return
        }
        val share = nanos.toFloat() / playsNanos
        val alpha = (playsNanos / (LOAD_SECONDS * 1e9f)).coerceAtMost(1f)
        load += alpha * (share - load)
        val now = System.nanoTime() / 1_000_000L
        if (load > SLOW && level != Level.Off) {
            level = when (level) {
                Level.Model -> if (fallback != null && fallback !== model) Level.Fallback else Level.Off
                else -> Level.Off
            }
            load = 0f
            roomySince = now
            running = null
            onLevel?.invoke(level)
        } else if (load < ROOMY && level != Level.Model) {
            if (now - roomySince >= ROOMY_MS) {
                level = when (level) {
                    Level.Off -> if (fallback != null && fallback !== model) Level.Fallback else Level.Model
                    else -> Level.Model
                }
                load = 0f
                roomySince = now
                running = null
                onLevel?.invoke(level)
            }
        } else {
            roomySince = now
        }
    }

    private fun setShown(value: Boolean) {
        if (value != shown) {
            shown = value
            onEnhancingChange(value)
        }
    }

    private fun forgetSound() {
        restart()
        java.util.Arrays.fill(longPm, 0f)
        java.util.Arrays.fill(longPs, 0f)
        java.util.Arrays.fill(crossRe, 0f)
        java.util.Arrays.fill(crossIm, 0f)
        java.util.Arrays.fill(emaPL, 0f)
        java.util.Arrays.fill(emaPR, 0f)
        emaSfmDb = -4f
        emaDeepHoles = 0f
        hfHeard = 0
        heard = 0
        sinceCheck = 0
        verdictHz = null
        hasCutoff = false
        degScore = 0f
        pendingVerdict = null
        kept = false
        votes = 0
        mix = 0f
        load = 0f
        setShown(false)
    }

    private fun restart() {
        for (c in 0 until 2) {
            history[c].fill(0f)
            bpHistory[c].fill(0f)
            made[c].fill(0f)
            bpFilters[c]?.reset()
        }
        filled = delay
        frameStart = -delay.toLong()
        received = 0
        limit = Long.MAX_VALUE
        running = null
        state = null
        kc = 0
        headroom = 1f
        ownTop = 0
        firstFeatureFrame = true
        firstSynthFrame = true
    }

    override fun onFlush() {
        if (reconfigureOnFlush) {
            channels = if (outputAudioFormat == AudioFormat.NOT_SET) 0 else inputAudioFormat.channelCount
            rate = if (outputAudioFormat == AudioFormat.NOT_SET) 0 else inputAudioFormat.sampleRate
            bpFilters[0] = if (rate > 0) RestoreDsp.BandpassFilter(rate) else null
            bpFilters[1] = if (rate > 0 && channels == 2) RestoreDsp.BandpassFilter(rate) else null
            forgetSound()
            reconfigureOnFlush = false
        } else {
            restart()
        }
    }

    override fun onReset() {
        forgetSound()
        channels = 0
        rate = 0
        bpFilters[0] = null
        bpFilters[1] = null
        reconfigureOnFlush = false
        level = Level.Model
    }

    private companion object {
        const val OWN_TOP_DB = 40f
        const val OWN_TOP_FLOOR_DB = -55f
        const val OWN_TOP_FRAMES = 8

        const val CLEAR_VOTES = 6
        const val KEPT_CLEAR_VOTES = 12
        const val SETTLED_VOTES = 9

        const val FULL_SCALE = 32_766f / 32_768f
        const val ATTACK_STEP = 1f / 48f
        const val RELEASE_STEP = 1f / 4_410f

        const val LOAD_SECONDS = 1.5f
        const val SLOW = 0.45f
        const val ROOMY = 0.15f
        const val ROOMY_MS = 20_000L
        const val WARM_SECONDS = 3

        const val IDLE_STRIDE = 4

        const val PHASES = 4096
        @JvmField
        val PHASE_COS = FloatArray(PHASES) { kotlin.math.cos(2.0 * Math.PI * it / PHASES).toFloat() }
        @JvmField
        val PHASE_SIN = FloatArray(PHASES) { kotlin.math.sin(2.0 * Math.PI * it / PHASES).toFloat() }
    }
}
