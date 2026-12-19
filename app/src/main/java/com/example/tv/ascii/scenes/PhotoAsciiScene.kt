package com.example.tv.ascii.scenes

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import com.example.tv.ascii.AsciiMath
import com.example.tv.ascii.AsciiScene
import com.example.tv.ascii.CellSample
import kotlin.math.sin

/**
 * Renders a pre-bundled 16:9 photo asset as crisp, animated colored ASCII art
 * with subtle calm atmospheric motion matching the photo's mood.
 */
class PhotoAsciiScene(
    private val context: Context,
    private val assetPath: String,
    override val id: String,
    override val displayName: String,
    private val motionStyle: MotionStyle
) : AsciiScene {

    enum class MotionStyle {
        PETALS,
        SNOW_MIST,
        WATER_MIST,
        FIREFLIES_WIND,
        MIST_DRIFT
    }

    private val asciiRamp = " .,:;~=+*ox08#%@"

    private var cachedCols = -1
    private var cachedRows = -1
    private var pixels: IntArray = IntArray(0)
    private var loadFailed = false

    override fun prepareFrame(cols: Int, rows: Int, timeSec: Double) {
        if (loadFailed || (cachedCols == cols && cachedRows == rows && pixels.isNotEmpty())) return
        try {
            context.assets.open(assetPath).use { stream ->
                val raw = BitmapFactory.decodeStream(stream)
                if (raw != null) {
                    val scaled = Bitmap.createScaledBitmap(raw, cols.coerceAtLeast(1), rows.coerceAtLeast(1), true)
                    val buf = IntArray(cols * rows)
                    scaled.getPixels(buf, 0, cols, 0, 0, cols, rows)
                    pixels = buf
                    cachedCols = cols
                    cachedRows = rows
                    if (scaled !== raw) scaled.recycle()
                    raw.recycle()
                } else {
                    loadFailed = true
                }
            }
        } catch (_: Throwable) {
            loadFailed = true
        }
    }

    override fun sampleCell(
        col: Int,
        row: Int,
        cols: Int,
        rows: Int,
        timeSec: Double,
        out: CellSample
    ) {
        if (pixels.isEmpty() || cachedCols != cols || cachedRows != rows) {
            out.clear()
            return
        }

        val nx = col.toDouble() / cols.coerceAtLeast(1)
        val ny = row.toDouble() / rows.coerceAtLeast(1)
        val t = timeSec * 0.38

        // Gentle source coordinate modulation for alive water/wind feel
        var srcCol = col
        if (motionStyle == MotionStyle.WATER_MIST && ny > 0.52) {
            val ripple = sin(ny * 42.0 - t * 2.2 + nx * 12.0) * 1.15
            srcCol = (col + ripple.toInt()).coerceIn(0, cols - 1)
        } else if (motionStyle == MotionStyle.FIREFLIES_WIND && ny < 0.65) {
            val sway = sin(t * 0.75 + ny * 6.0 + nx * 4.0) * 0.45
            srcCol = (col + sway.toInt()).coerceIn(0, cols - 1)
        }

        val px = pixels[row * cols + srcCol]
        var r = (px ushr 16) and 0xFF
        var g = (px ushr 8) and 0xFF
        var b = px and 0xFF

        val luma = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
        // Subtle calm atmospheric shimmer across the photo
        val shimmer = 0.90 + 0.10 * sin(t * 0.9 + nx * 5.0 + ny * 3.5)
        var intensity = AsciiMath.clamp01(luma * shimmer)
        var ch = AsciiMath.charFromRamp(intensity.toFloat(), asciiRamp)

        when (motionStyle) {
            MotionStyle.PETALS -> {
                val sway = sin(t * 1.1 + ny * 5.0) * 0.015
                val pc = ((nx - t * 0.038 + sway) * cols).toInt()
                val pr = ((ny - t * 0.028) * rows).toInt()
                val pHash = AsciiMath.hash2D(pc, pr, 307)
                if (pHash > 0.985) {
                    out.set(0.88f, 250, 198, 222, if (pHash > 0.993) '*' else ',')
                    return
                }
            }
            MotionStyle.SNOW_MIST -> {
                val drift = sin(t * 0.35 + ny * 4.0) * 0.012
                val sc = ((nx - drift) * cols).toInt()
                val sr = ((ny - t * 0.026) * rows).toInt()
                val sHash = AsciiMath.hash2D(sc, sr, 101)
                if (sHash > 0.982) {
                    out.set(0.86f, 232, 240, 252, if (sHash > 0.992) '*' else '.')
                    return
                }
                if (ny in 0.45..0.85) {
                    val mist = AsciiMath.fbm2(nx * 4.2 - t * 0.05, ny * 6.0, 211)
                    if (mist > 0.62) {
                        val mBoost = (mist - 0.62) * 0.65
                        r = (r + (220 - r) * mBoost).toInt()
                        g = (g + (230 - g) * mBoost).toInt()
                        b = (b + (242 - b) * mBoost).toInt()
                        intensity = AsciiMath.clamp01(intensity + mBoost * 0.25)
                    }
                }
            }
            MotionStyle.WATER_MIST -> {
                if (ny in 0.36..0.70) {
                    val mist = AsciiMath.fbm2(nx * 4.0 - t * 0.045, ny * 7.5, 409)
                    if (mist > 0.58) {
                        val mBoost = (mist - 0.58) * 0.55
                        r = (r + (214 - r) * mBoost).toInt()
                        g = (g + (226 - g) * mBoost).toInt()
                        b = (b + (238 - b) * mBoost).toInt()
                        intensity = AsciiMath.clamp01(intensity + mBoost * 0.20)
                    }
                }
            }
            MotionStyle.FIREFLIES_WIND -> {
                val fc = ((nx + sin(t * 0.7 + ny * 6.0) * 0.02) * cols * 0.5).toInt()
                val fr = ((ny + sin(t * 0.5 + nx * 5.0) * 0.02) * rows * 0.5).toInt()
                val fHash = AsciiMath.hash2D(fc, fr, 909)
                if (fHash > 0.992 && ny in 0.28..0.88) {
                    val pulse = 0.45 + 0.55 * AsciiMath.waveSin(t * 1.9 + fHash * 40.0)
                    if (pulse > 0.55) {
                        out.set((0.88 * pulse).toFloat(), 220, 248, 142, '*')
                        return
                    }
                }
            }
            MotionStyle.MIST_DRIFT -> {
                val mist = AsciiMath.fbm2(nx * 3.8 - t * 0.04, ny * 5.0, 613)
                if (mist > 0.64) {
                    val mBoost = (mist - 0.64) * 0.45
                    r = (r + (210 - r) * mBoost).toInt()
                    g = (g + (220 - g) * mBoost).toInt()
                    b = (b + (235 - b) * mBoost).toInt()
                    intensity = AsciiMath.clamp01(intensity + mBoost * 0.16)
                }
            }
        }

        if (intensity <= 0.03) {
            out.clear()
            return
        }
        out.set(intensity.toFloat(), r, g, b, ch)
    }
}
