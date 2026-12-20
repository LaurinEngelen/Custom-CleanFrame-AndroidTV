package com.example.tv.ascii

import android.graphics.Bitmap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

/**
 * Mutable per-cell sample reused across frames to avoid allocations in the render loop.
 */
class CellSample {
    var intensity: Float = 0f
    var r: Int = 0
    var g: Int = 0
    var b: Int = 0
    var charHint: Char = '\u0000'

    fun set(intensity: Float, r: Int, g: Int, b: Int, charHint: Char = '\u0000') {
        this.intensity = intensity.coerceIn(0f, 1f)
        this.r = r.coerceIn(0, 255)
        this.g = g.coerceIn(0, 255)
        this.b = b.coerceIn(0, 255)
        this.charHint = charHint
    }

    fun clear() {
        intensity = 0f
        r = 0
        g = 0
        b = 0
        charHint = '\u0000'
    }
}

/**
 * Contract for a procedural ASCII art scene.
 */
interface AsciiScene {
    val id: String
    val displayName: String

    /**
     * Called once per frame before sampling cells so the scene can update any frame-level state.
     */
    fun prepareFrame(cols: Int, rows: Int, timeSec: Double) {}

    /**
     * Populates [out] for cell ([col], [row]) at [timeSec].
     */
    fun sampleCell(
        col: Int,
        row: Int,
        cols: Int,
        rows: Int,
        timeSec: Double,
        out: CellSample
    )
}

/**
 * Lightweight math & deterministic noise helpers for calm procedural ASCII art.
 */
object AsciiMath {
    const val DEFAULT_RAMP = " .,:;~=+*ox08#%@"
    const val TAU = 2.0 * PI

    fun clamp01(v: Float): Float = v.coerceIn(0f, 1f)
    fun clamp01(v: Double): Double = v.coerceIn(0.0, 1.0)

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
    fun lerp(a: Double, b: Double, t: Double): Double = a + (b - a) * t

    fun smoothstep(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    fun smoothstep(edge0: Double, edge1: Double, x: Double): Double {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0.0, 1.0)
        return t * t * (3.0 - 2.0 * t)
    }

    /**
     * Deterministic hash in [0, 1) for integer coordinates.
     */
    fun hash2D(x: Int, y: Int, seed: Int = 0): Float {
        var n = x * 374761393 + y * 668265263 + seed * 1442695041
        n = (n xor (n ushr 13)) * 1274126177
        n = n xor (n ushr 16)
        return ((n and 0x7FFFFFFF) / 2147483647.0f)
    }

    /**
     * Smooth 2D value noise in [0, 1].
     */
    fun valueNoise2D(x: Double, y: Double, seed: Int = 0): Double {
        val xi = kotlin.math.floor(x).toInt()
        val yi = kotlin.math.floor(y).toInt()
        val xf = x - xi
        val yf = y - yi

        val u = xf * xf * (3.0 - 2.0 * xf)
        val v = yf * yf * (3.0 - 2.0 * yf)

        val n00 = hash2D(xi, yi, seed).toDouble()
        val n10 = hash2D(xi + 1, yi, seed).toDouble()
        val n01 = hash2D(xi, yi + 1, seed).toDouble()
        val n11 = hash2D(xi + 1, yi + 1, seed).toDouble()

        val nx0 = n00 + (n10 - n00) * u
        val nx1 = n01 + (n11 - n01) * u
        return nx0 + (nx1 - nx0) * v
    }

    /**
     * 2-octave FBM noise in [0, 1].
     */
    fun fbm2(x: Double, y: Double, seed: Int = 0): Double {
        val a = valueNoise2D(x, y, seed)
        val b = valueNoise2D(x * 2.03 + 11.7, y * 2.03 + 5.3, seed + 17)
        return a * 0.67 + b * 0.33
    }

    /**
     * 3-octave FBM noise in [0, 1] for richer organic surface textures.
     */
    fun fbm3(x: Double, y: Double, seed: Int = 0): Double {
        val a = valueNoise2D(x, y, seed)
        val b = valueNoise2D(x * 2.07 + 11.7, y * 2.07 + 5.3, seed + 17)
        val c = valueNoise2D(x * 4.23 + 23.1, y * 4.23 + 19.7, seed + 43)
        return a * 0.57 + b * 0.29 + c * 0.14
    }

    // Seamless tileable 256x256 3-octave periodic value-noise table for fast 60 FPS shading.
    private const val TILE_SIZE = 256
    private const val TILE_MASK = TILE_SIZE - 1

    private fun periodicNoise(tx: Int, ty: Int, freq: Int, seed: Int): Double {
        val px = (tx * freq) / TILE_SIZE.toDouble()
        val py = (ty * freq) / TILE_SIZE.toDouble()
        val xi = kotlin.math.floor(px).toInt()
        val yi = kotlin.math.floor(py).toInt()
        val xf = px - xi
        val yf = py - yi
        val u = xf * xf * (3.0 - 2.0 * xf)
        val v = yf * yf * (3.0 - 2.0 * yf)
        val x0 = ((xi % freq) + freq) % freq
        val y0 = ((yi % freq) + freq) % freq
        val x1 = (x0 + 1) % freq
        val y1 = (y0 + 1) % freq
        val n00 = hash2D(x0, y0, seed).toDouble()
        val n10 = hash2D(x1, y0, seed).toDouble()
        val n01 = hash2D(x0, y1, seed).toDouble()
        val n11 = hash2D(x1, y1, seed).toDouble()
        val nx0 = n00 + (n10 - n00) * u
        val nx1 = n01 + (n11 - n01) * u
        return nx0 + (nx1 - nx0) * v
    }

    private val FBM_TILE: FloatArray = FloatArray(TILE_SIZE * TILE_SIZE) { idx ->
        val tx = idx and TILE_MASK
        val ty = idx ushr 8
        val a = periodicNoise(tx, ty, 8, 101)
        val b = periodicNoise(tx, ty, 16, 233)
        val c = periodicNoise(tx, ty, 32, 389)
        (a * 0.56 + b * 0.29 + c * 0.15).toFloat()
    }

    /**
     * Ultra-fast seamless bilinear-interpolated 3-octave FBM noise in [0, 1].
     * Repeats smoothly every 8.0 units with zero per-call hash computations.
     */
    fun fastFbm(x: Double, y: Double): Double {
        val sx = x * 32.0
        val sy = y * 32.0
        val xi = kotlin.math.floor(sx).toInt()
        val yi = kotlin.math.floor(sy).toInt()
        val xf = sx - xi
        val yf = sy - yi
        val x0 = xi and TILE_MASK
        val y0 = yi and TILE_MASK
        val x1 = (x0 + 1) and TILE_MASK
        val y1 = (y0 + 1) and TILE_MASK
        val r0 = y0 shl 8
        val r1 = y1 shl 8
        val n00 = FBM_TILE[r0 + x0].toDouble()
        val n10 = FBM_TILE[r0 + x1].toDouble()
        val n01 = FBM_TILE[r1 + x0].toDouble()
        val n11 = FBM_TILE[r1 + x1].toDouble()
        val nx0 = n00 + (n10 - n00) * xf
        val nx1 = n01 + (n11 - n01) * xf
        return nx0 + (nx1 - nx0) * yf
    }

    fun charFromRamp(intensity: Float, ramp: String = DEFAULT_RAMP): Char {
        if (intensity <= 0.02f) return ' '
        val idx = (intensity.coerceIn(0f, 1f) * (ramp.length - 1) + 0.5f).toInt()
            .coerceIn(0, ramp.length - 1)
        return ramp[idx]
    }

    fun waveSin(v: Double): Double = 0.5 + 0.5 * sin(v)
    fun waveCos(v: Double): Double = 0.5 + 0.5 * cos(v)
}

/**
 * Shared 2x supersampled Sobel edge-aware & sky-calmed ASCII converter
 * for both photo scenes and the CleanFrame wallpaper intro transformation.
 */
object PhotoAsciiConverter {
    private const val CLEAN_RAMP = " .,:;+*o0#@"
    private const val NIGHT_CITY_RAMP = " .,:==##@"

    class ConvertedPhoto(
        val cols: Int,
        val rows: Int,
        val r: IntArray,
        val g: IntArray,
        val b: IntArray,
        val luma: FloatArray,
        val glyphLuma: FloatArray,
        val charHints: CharArray,
        val edgeMag: FloatArray,
        val isNight: Boolean
    )

    fun convert(
        rawBitmap: Bitmap,
        cols: Int,
        rows: Int,
        architecturalNightMode: Boolean = false
    ): ConvertedPhoto {
        val cCount = cols.coerceAtLeast(1)
        val rCount = rows.coerceAtLeast(1)
        val w2 = cCount * 2
        val h2 = rCount * 2

        val scaled2 = Bitmap.createScaledBitmap(rawBitmap, w2, h2, true)
        val px2 = IntArray(w2 * h2)
        scaled2.getPixels(px2, 0, w2, 0, 0, w2, h2)
        if (scaled2 !== rawBitmap) scaled2.recycle()

        val lum2 = DoubleArray(w2 * h2)
        for (i in px2.indices) {
            val px = px2[i]
            val rr = (px ushr 16) and 0xFF
            val gg = (px ushr 8) and 0xFF
            val bb = px and 0xFF
            lum2[i] = (0.299 * rr + 0.587 * gg + 0.114 * bb) / 255.0
        }

        val n = cCount * rCount
        val rawR = DoubleArray(n)
        val rawG = DoubleArray(n)
        val rawB = DoubleArray(n)
        val rawL = DoubleArray(n)
        val gxArr = DoubleArray(n)
        val gyArr = DoubleArray(n)
        val hist = IntArray(256)

        for (y in 0 until rCount) {
            val y2 = y * 2
            val ym = (y2 - 1).coerceAtLeast(0)
            val yp = (y2 + 2).coerceAtMost(h2 - 1)
            val rowOff = y * cCount
            for (x in 0 until cCount) {
                val x2 = x * 2
                val xm = (x2 - 1).coerceAtLeast(0)
                val xp = (x2 + 2).coerceAtMost(w2 - 1)

                val p00 = px2[y2 * w2 + x2]
                val p10 = px2[y2 * w2 + x2 + 1]
                val p01 = px2[(y2 + 1) * w2 + x2]
                val p11 = px2[(y2 + 1) * w2 + x2 + 1]

                val idx = rowOff + x
                rawR[idx] = (((p00 ushr 16) and 0xFF) + ((p10 ushr 16) and 0xFF) + ((p01 ushr 16) and 0xFF) + ((p11 ushr 16) and 0xFF)) * 0.25
                rawG[idx] = (((p00 ushr 8) and 0xFF) + ((p10 ushr 8) and 0xFF) + ((p01 ushr 8) and 0xFF) + ((p11 ushr 8) and 0xFF)) * 0.25
                rawB[idx] = ((p00 and 0xFF) + (p10 and 0xFF) + (p01 and 0xFF) + (p11 and 0xFF)) * 0.25

                val l = 0.25 * (lum2[y2 * w2 + x2] + lum2[y2 * w2 + x2 + 1] + lum2[(y2 + 1) * w2 + x2] + lum2[(y2 + 1) * w2 + x2 + 1])
                rawL[idx] = l
                hist[(l * 255.0).toInt().coerceIn(0, 255)]++

                val c00 = lum2[ym * w2 + xm]; val c10 = lum2[ym * w2 + x2]; val c20 = lum2[ym * w2 + xp]
                val c01 = lum2[y2 * w2 + xm]; val c21 = lum2[y2 * w2 + xp]
                val c02 = lum2[yp * w2 + xm]; val c12 = lum2[yp * w2 + x2]; val c22 = lum2[yp * w2 + xp]
                gxArr[idx] = ((c20 + 2.0 * c21 + c22) - (c00 + 2.0 * c01 + c02)) * 0.25
                gyArr[idx] = ((c02 + 2.0 * c12 + c22) - (c00 + 2.0 * c10 + c20)) * 0.25
            }
        }

        val t03 = (n * 0.03).toInt()
        val t50 = (n * 0.50).toInt()
        val t97 = (n * 0.97).toInt()
        var acc = 0
        var p03 = 0.0
        var p50 = 0.5
        var p97 = 1.0
        var f03 = false
        var f50 = false
        for (bin in 0..255) {
            acc += hist[bin]
            if (!f03 && acc >= t03) { p03 = bin / 255.0; f03 = true }
            if (!f50 && acc >= t50) { p50 = bin / 255.0; f50 = true }
            if (acc >= t97) { p97 = bin / 255.0; break }
        }

        val isNight = (p50 < 0.24) || architecturalNightMode
        val bp = if (isNight) (p03 + 0.025) else (p03 * 0.55)
        val wp = p97.coerceIn(0.28, 0.98)
        val invSpan = 1.0 / maxOf(0.15, wp - bp)

        val outR = IntArray(n)
        val outG = IntArray(n)
        val outB = IntArray(n)
        val outL = FloatArray(n)
        val outGL = FloatArray(n)
        val outCh = CharArray(n)
        val outEdge = FloatArray(n)

        for (y in 0 until rCount) {
            val yU = if (y > 0) y - 1 else 0
            val yD = if (y < rCount - 1) y + 1 else rCount - 1
            val ny = y.toDouble() / rCount
            val rowOff = y * cCount
            for (x in 0 until cCount) {
                val xL = if (x > 0) x - 1 else 0
                val xR = if (x < cCount - 1) x + 1 else cCount - 1
                val i = rowOff + x

                val l = rawL[i]
                val gx = gxArr[i]
                val gy = gyArr[i]
                val mag = hypot(gx, gy)
                outEdge[i] = mag.toFloat()

                val nb = (rawL[rowOff + xL] + rawL[rowOff + xR] + rawL[yU * cCount + x] + rawL[yD * cCount + x]) * 0.25
                val wSmooth = (1.0 - mag / 0.14).coerceIn(0.0, 1.0)
                val sharp = l * (1.0 - 0.45 * wSmooth) + nb * (0.45 * wSmooth) + (l - nb) * 0.18 * (1.0 - wSmooth)
                val norm = ((sharp - bp) * invSpan).coerceIn(0.0, 1.0)

                val lifted = if (isNight && norm <= 0.045 && mag < 0.06) {
                    0.0
                } else {
                    val blended = 0.78 * norm + 0.22 * sharp.coerceIn(0.0, 1.0)
                    val floorV = if (isNight) 0.0 else 0.05
                    (floorV + 0.94 * blended.pow(0.82)).coerceIn(0.0, 1.0)
                }

                var gLuma = lifted
                var visLuma = lifted
                if (!isNight && ny < 0.56 && mag < 0.065 && l > 0.48) {
                    val flatness = (1.0 - mag / 0.065) * ((0.56 - ny) / 0.22).coerceIn(0.0, 1.0)
                    gLuma = lifted * (1.0 - 0.76 * flatness)
                    visLuma = AsciiMath.lerp(lifted, gLuma, 0.55)
                }

                // De-attenuate RGB so AsciiDreamView's gammaLut multiply preserves surface colors
                val safeL = maxOf(l, 0.045)
                val colorGain = (visLuma / safeL).coerceIn(1.0, 3.6)
                val deAtten = 1.0 / (0.38 + 0.62 * visLuma.coerceAtLeast(0.001).pow(0.58))
                val gain = (colorGain * deAtten * 0.90).coerceIn(0.95, 4.2)

                var rf = rawR[i] * gain
                var gf = rawG[i] * gain
                var bf = rawB[i] * gain
                val mid = 0.299 * rf + 0.587 * gf + 0.114 * bf
                rf = mid + (rf - mid) * 1.12
                gf = mid + (gf - mid) * 1.12
                bf = mid + (bf - mid) * 1.12
                val maxC = maxOf(rf, maxOf(gf, bf))
                if (maxC > 255.0) {
                    val s = 255.0 / maxC
                    rf *= s; gf *= s; bf *= s
                }

                outR[i] = rf.toInt().coerceIn(0, 255)
                outG[i] = gf.toInt().coerceIn(0, 255)
                outB[i] = bf.toInt().coerceIn(0, 255)
                outL[i] = visLuma.toFloat()
                outGL[i] = gLuma.toFloat()

                outCh[i] = if (architecturalNightMode) {
                    when {
                        lifted <= 0.045 -> ' '
                        abs(gx) > abs(gy) * 1.65 && mag > 0.14 -> '|'
                        abs(gy) > abs(gx) * 1.65 && mag > 0.14 -> '-'
                        else -> AsciiMath.charFromRamp(gLuma.toFloat(), NIGHT_CITY_RAMP)
                    }
                } else {
                    val mgx = (gx + gxArr[rowOff + xL] + gxArr[rowOff + xR] + gxArr[yU * cCount + x] + gxArr[yD * cCount + x]) * 0.2
                    val mgy = (gy + gyArr[rowOff + xL] + gyArr[rowOff + xR] + gyArr[yU * cCount + x] + gyArr[yD * cCount + x]) * 0.2
                    val coh = hypot(mgx, mgy) / maxOf(0.001, mag)
                    if (mag > 0.20 && coh > 0.70 && lifted > 0.14) {
                        val tx = -mgy
                        val ty = mgx * 1.45
                        val ang = abs(atan2(ty, tx))
                        val ang2 = if (ang > PI * 0.5) PI - ang else ang
                        when {
                            ang2 < 0.34 -> '-'
                            ang2 > 1.18 -> '|'
                            tx * ty < 0.0 -> '/'
                            else -> '\\'
                        }
                    } else if (gLuma <= 0.045) {
                        ' '
                    } else {
                        AsciiMath.charFromRamp(gLuma.toFloat(), CLEAN_RAMP)
                    }
                }
            }
        }

        return ConvertedPhoto(cCount, rCount, outR, outG, outB, outL, outGL, outCh, outEdge, isNight)
    }
}
