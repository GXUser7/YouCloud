package com.example.myapplication.player.restore

import org.json.JSONObject
import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.exp
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * YCRM v2 full-band stereo neural audio restoration model as tools/restore/train.py writes it:
 *   Input -> Linear -> RMSNorm -> SiLU
 *         -> Causal dilated depthwise-separable Conv1D residual blocks
 *         -> Pre-Norm Residual GRU stack (1 layer for Light v2, 2 layers for Strong v2)
 *         -> RMSNorm -> Linear -> multi-head outputs per restored band (2-22.05 kHz):
 *              [mid_rel (R), hole_rel (R), harm_logit (R), side_rel (R), optional tilt (R)].
 *
 * Weights are stored as compact IEEE-754 float16 (or float32) and unpacked to FloatArray once on
 * load. Inference runs in plain Kotlin with 2-row blocked 4-way unrolled dot products — no native
 * runtime required and zero per-frame heap allocations.
 */
class RestoreModel private constructor(
    val name: String,
    /** Band edges in Hz, totalBands + 1 values from 0 to 22050. */
    val edges: FloatArray,
    val ctxBands: Int,
    private val hidden: Int,
    private val layers: Int,
    private val dilations: IntArray,
    val hasTilt: Boolean,
    private val inW: FloatArray,
    private val inB: FloatArray,
    private val inNorm: FloatArray,
    private val convNorm: Array<FloatArray>,
    private val convDwW: Array<FloatArray>,
    private val convDwB: Array<FloatArray>,
    private val convPwW: Array<FloatArray>,
    private val convPwB: Array<FloatArray>,
    private val gruNorm: Array<FloatArray>,
    private val wih: Array<FloatArray>,
    private val whh: Array<FloatArray>,
    private val bih: Array<FloatArray>,
    private val bhh: Array<FloatArray>,
    private val outNorm: FloatArray,
    private val outW: FloatArray,
    private val outB: FloatArray
) {
    val totalBands: Int get() = edges.size - 1
    val restoredBands: Int get() = totalBands - ctxBands
    val inputs: Int get() = 3 * totalBands + restoredBands + 5
    val outputs: Int get() = (if (hasTilt) 5 else 4) * restoredBands

    /** Streaming state for one audio stream: causal conv ring buffers, GRU hidden states, scratch. */
    inner class State {
        internal val h = Array(layers) { FloatArray(hidden) }
        private val convRings = Array(dilations.size) { i ->
            val len = 2 * dilations[i] + 1
            Array(len) { FloatArray(hidden) }
        }
        private val convPos = IntArray(dilations.size)
        private val x = FloatArray(hidden)
        private val normBuf = FloatArray(hidden)
        private val dwBuf = FloatArray(hidden)
        private val pwBuf = FloatArray(hidden)
        private val gates = FloatArray(3 * hidden)
        private val recurrent = FloatArray(3 * hidden)

        fun reset() {
            for (layer in h) layer.fill(0f)
            for (ring in convRings) for (slot in ring) slot.fill(0f)
            convPos.fill(0)
        }

        /** One causal frame step: [input] of length [inputs] -> [output] of length [outputs]. */
        fun step(input: FloatArray, output: FloatArray) {
            val hDim = hidden
            // 1. Input linear -> RMSNorm -> SiLU
            matVecBias(inW, inB, input, x, hDim, inputs)
            rmsNormInPlace(x, inNorm, hDim)
            for (i in 0 until hDim) x[i] = silu(x[i])

            // 2. Causal dilated depthwise-separable Conv1D residual blocks
            for (c in dilations.indices) {
                val d = dilations[c]
                val ring = convRings[c]
                val ringLen = ring.size
                val pos = convPos[c]

                rmsNorm(x, convNorm[c], normBuf, hDim)
                System.arraycopy(normBuf, 0, ring[pos], 0, hDim)

                val p0 = (pos - 2 * d + ringLen) % ringLen
                val p1 = (pos - d + ringLen) % ringLen
                val r0 = ring[p0]
                val r1 = ring[p1]
                val r2 = ring[pos]
                val dw = convDwW[c]
                val db = convDwB[c]
                for (i in 0 until hDim) {
                    val o = i * 3
                    dwBuf[i] = db[i] + dw[o] * r0[i] + dw[o + 1] * r1[i] + dw[o + 2] * r2[i]
                }
                convPos[c] = (pos + 1) % ringLen

                matVecBias(convPwW[c], convPwB[c], dwBuf, pwBuf, hDim, hDim)
                for (i in 0 until hDim) x[i] += silu(pwBuf[i])
            }

            // 3. Pre-Norm Residual GRU stack
            for (layer in 0 until layers) {
                rmsNorm(x, gruNorm[layer], normBuf, hDim)
                val prev = h[layer]
                matVecBias(wih[layer], bih[layer], normBuf, gates, 3 * hDim, hDim)
                matVecBias(whh[layer], bhh[layer], prev, recurrent, 3 * hDim, hDim)
                // PyTorch GRU gate order: reset, update, new.
                for (i in 0 until hDim) {
                    val reset = sigmoid(gates[i] + recurrent[i])
                    val update = sigmoid(gates[hDim + i] + recurrent[hDim + i])
                    val candidate = tanh(gates[2 * hDim + i] + reset * recurrent[2 * hDim + i])
                    val next = (1f - update) * candidate + update * prev[i]
                    prev[i] = next
                    x[i] += next
                }
            }

            // 4. Final RMSNorm -> multi-head linear output
            rmsNorm(x, outNorm, normBuf, hDim)
            matVecBias(outW, outB, normBuf, output, outputs, hDim)
        }
    }

    companion object {
        private val MAGIC = byteArrayOf('Y'.code.toByte(), 'C'.code.toByte(), 'R'.code.toByte(), 'M'.code.toByte())
        private const val RMS_EPS = 1e-5f

        private fun sigmoid(v: Float): Float = 1f / (1f + exp(-v))
        private fun silu(v: Float): Float = v / (1f + exp(-v))

        private fun rmsNorm(src: FloatArray, weight: FloatArray, dst: FloatArray, n: Int) {
            var ss = 0f
            for (i in 0 until n) ss += src[i] * src[i]
            val inv = 1f / sqrt(ss / n + RMS_EPS)
            for (i in 0 until n) dst[i] = src[i] * inv * weight[i]
        }

        private fun rmsNormInPlace(x: FloatArray, weight: FloatArray, n: Int) {
            var ss = 0f
            for (i in 0 until n) ss += x[i] * x[i]
            val inv = 1f / sqrt(ss / n + RMS_EPS)
            for (i in 0 until n) x[i] = x[i] * inv * weight[i]
        }

        /**
         * 2-row blocked, 4-way unrolled matrix-vector multiply with bias: keeps input [v] hot in
         * ARM64 registers and exposes multiple FMA chains in flight per core.
         */
        @JvmStatic
        private fun matVecBias(
            w: FloatArray, bias: FloatArray, v: FloatArray, out: FloatArray, rows: Int, cols: Int
        ) {
            var r = 0
            while (r + 1 < rows) {
                var a0 = 0f; var a1 = 0f; var a2 = 0f; var a3 = 0f
                var b0 = 0f; var b1 = 0f; var b2 = 0f; var b3 = 0f
                var oA = r * cols
                var oB = oA + cols
                var j = 0
                while (j + 3 < cols) {
                    val v0 = v[j]; val v1 = v[j + 1]; val v2 = v[j + 2]; val v3 = v[j + 3]
                    a0 += w[oA] * v0; a1 += w[oA + 1] * v1; a2 += w[oA + 2] * v2; a3 += w[oA + 3] * v3
                    b0 += w[oB] * v0; b1 += w[oB + 1] * v1; b2 += w[oB + 2] * v2; b3 += w[oB + 3] * v3
                    j += 4; oA += 4; oB += 4
                }
                while (j < cols) {
                    val vj = v[j]
                    a0 += w[oA] * vj
                    b0 += w[oB] * vj
                    j++; oA++; oB++
                }
                out[r] = bias[r] + ((a0 + a1) + (a2 + a3))
                out[r + 1] = bias[r + 1] + ((b0 + b1) + (b2 + b3))
                r += 2
            }
            if (r < rows) {
                var a0 = 0f; var a1 = 0f; var a2 = 0f; var a3 = 0f
                var oA = r * cols
                var j = 0
                while (j + 3 < cols) {
                    a0 += w[oA] * v[j]; a1 += w[oA + 1] * v[j + 1]
                    a2 += w[oA + 2] * v[j + 2]; a3 += w[oA + 3] * v[j + 3]
                    j += 4; oA += 4
                }
                while (j < cols) {
                    a0 += w[oA] * v[j]
                    j++; oA++
                }
                out[r] = bias[r] + ((a0 + a1) + (a2 + a3))
            }
        }

        /** Pure bitwise IEEE-754 half-precision (binary16) to float32 conversion. */
        internal fun halfToFloat(bits: Int): Float {
            val sign = (bits and 0x8000) shl 16
            val exp = (bits ushr 10) and 0x1F
            val mant = bits and 0x03FF
            val fBits = when (exp) {
                0 -> {
                    if (mant == 0) {
                        sign
                    } else {
                        var m = mant
                        var e = -14
                        while ((m and 0x0400) == 0) {
                            m = m shl 1
                            e--
                        }
                        m = m and 0x03FF
                        sign or ((e + 127) shl 23) or (m shl 13)
                    }
                }
                31 -> sign or 0x7F800000 or (mant shl 13)
                else -> sign or ((exp + 112) shl 23) or (mant shl 13)
            }
            return Float.fromBits(fBits)
        }

        fun read(stream: InputStream): RestoreModel {
            val input = DataInputStream(stream.buffered())
            val magic = ByteArray(4).also(input::readFully)
            if (!magic.contentEquals(MAGIC)) throw IOException("not a restoration model")
            val ints = ByteArray(8).also(input::readFully)
            val head = ByteBuffer.wrap(ints).order(ByteOrder.LITTLE_ENDIAN)
            val version = head.int
            if (version != 2) throw IOException("restoration model version $version (expected 2)")
            val header = JSONObject(String(ByteArray(head.int).also(input::readFully), Charsets.UTF_8))
            if (header.getInt("frame") != RestoreDsp.FRAME || header.getInt("hop") != RestoreDsp.HOP) {
                throw IOException("restoration model made for other frames")
            }
            val isF16 = header.optString("dtype", "f32") == "f16"
            val tensors = mutableMapOf<String, FloatArray>()
            val list = header.getJSONArray("tensors")
            for (i in 0 until list.length()) {
                val t = list.getJSONObject(i)
                val shape = t.getJSONArray("shape")
                var count = 1
                for (d in 0 until shape.length()) count *= shape.getInt(d)
                val floats = FloatArray(count)
                if (isF16) {
                    val bytes = ByteArray(count * 2).also(input::readFully)
                    val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
                    for (k in 0 until count) floats[k] = halfToFloat(bb.short.toInt() and 0xFFFF)
                } else {
                    val bytes = ByteArray(count * 4).also(input::readFully)
                    ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(floats)
                }
                tensors[t.getString("name")] = floats
            }
            fun tensor(name: String) = tensors[name] ?: throw IOException("restoration model lacks $name")

            val edgesJson = header.getJSONArray("edges")
            val dilJson = header.getJSONArray("dilations")
            val dilations = IntArray(dilJson.length()) { dilJson.getInt(it) }
            val layers = header.getInt("layers")
            val hidden = header.getInt("hidden")
            val ctxBands = header.getInt("ctxBands")
            val hasTilt = header.optBoolean("hasTilt", false)

            return RestoreModel(
                name = header.getString("name"),
                edges = FloatArray(edgesJson.length()) { edgesJson.getDouble(it).toFloat() },
                ctxBands = ctxBands,
                hidden = hidden,
                layers = layers,
                dilations = dilations,
                hasTilt = hasTilt,
                inW = tensor("inp.weight"),
                inB = tensor("inp.bias"),
                inNorm = tensor("inp_norm.weight"),
                convNorm = Array(dilations.size) { tensor("convs.$it.norm.weight") },
                convDwW = Array(dilations.size) { tensor("convs.$it.dw.weight") },
                convDwB = Array(dilations.size) { tensor("convs.$it.dw.bias") },
                convPwW = Array(dilations.size) { tensor("convs.$it.pw.weight") },
                convPwB = Array(dilations.size) { tensor("convs.$it.pw.bias") },
                gruNorm = Array(layers) { tensor("gru_norms.$it.weight") },
                wih = Array(layers) { tensor("grus.$it.weight_ih_l0") },
                whh = Array(layers) { tensor("grus.$it.weight_hh_l0") },
                bih = Array(layers) { tensor("grus.$it.bias_ih_l0") },
                bhh = Array(layers) { tensor("grus.$it.bias_hh_l0") },
                outNorm = tensor("out_norm.weight"),
                outW = tensor("out.weight"),
                outB = tensor("out.bias")
            ).also { m ->
                if (m.inW.size != m.hidden * m.inputs || m.outW.size != m.outputs * m.hidden) {
                    throw IOException("restoration model tensors do not match its bands")
                }
            }
        }
    }
}
