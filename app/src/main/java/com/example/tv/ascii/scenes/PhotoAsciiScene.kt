package com.example.tv.ascii.scenes

import android.content.Context
import android.graphics.BitmapFactory
import com.example.tv.ascii.AsciiMath
import com.example.tv.ascii.AsciiScene
import com.example.tv.ascii.CellSample
import com.example.tv.ascii.PhotoAsciiConverter
import kotlin.math.sin

/**
 * Renders a pre-bundled 16:9 photo asset as crisp, animated colored ASCII art
 * using the shared 2x supersampled Sobel edge-aware & sky-calmed converter.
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
        MIST_DRIFT,
        CITY_NIGHT
    }

    private var cachedCols = -1
    private var cachedRows = -1
    private var converted: PhotoAsciiConverter.ConvertedPhoto? = null
    private var loadFailed = false

    override fun prepareFrame(cols: Int, rows: Int, timeSec: Double) {
        if (loadFailed || (cachedCols == cols && cachedRows == rows && converted != null)) return
        try {
            val cCount = cols.coerceAtLeast(1)
            val rCount = rows.coerceAtLeast(1)
            context.assets.open(assetPath).use { stream ->
                val raw = BitmapFactory.decodeStream(stream)
                if (raw != null) {
                    val result = PhotoAsciiConverter.convert(
                        raw, cCount, rCount,
                        architecturalNightMode = (motionStyle == MotionStyle.CITY_NIGHT)
                    )
                    raw.recycle()
                    converted = result
                    cachedCols = cCount
                    cachedRows = rCount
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
        val data = converted ?: run {
            out.clear()
            return
        }
        if (cachedCols != cols || cachedRows != rows) {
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
        } else if (motionStyle == MotionStyle.CITY_NIGHT && ny > 0.78) {
            val ripple = sin(ny * 48.0 - t * 1.6 + nx * 10.0) * 0.85
            srcCol = (col + ripple.toInt()).coerceIn(0, cols - 1)
        } else if (motionStyle == MotionStyle.FIREFLIES_WIND && ny < 0.65) {
            val sway = sin(t * 0.75 + ny * 6.0 + nx * 4.0) * 0.45
            srcCol = (col + sway.toInt()).coerceIn(0, cols - 1)
        }

        val idx = row * cols + srcCol
        var r = data.r[idx]
        var g = data.g[idx]
        var b = data.b[idx]
        val baseCh = data.charHints[idx]

        // Subtle calm atmospheric shimmer across lit cells
        val shimmer = 0.94 + 0.06 * sin(t * 0.9 + nx * 5.0 + ny * 3.5)
        var intensity = AsciiMath.clamp01(data.luma[idx].toDouble() * shimmer)
        var ch = baseCh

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
                    val mist = AsciiMath.fastFbm(nx * 1.3 - t * 0.018, ny * 2.1)
                    if (mist > 0.62) {
                        val mBoost = (mist - 0.62) * 0.55
                        r = (r + (220 - r) * mBoost).toInt()
                        g = (g + (230 - g) * mBoost).toInt()
                        b = (b + (242 - b) * mBoost).toInt()
                        intensity = AsciiMath.clamp01(intensity + mBoost * 0.22)
                    }
                }
            }
            MotionStyle.WATER_MIST -> {
                if (ny in 0.36..0.70) {
                    val mist = AsciiMath.fastFbm(nx * 1.2 - t * 0.016, ny * 2.4 + 1.1)
                    if (mist > 0.60) {
                        val mBoost = (mist - 0.60) * 0.48
                        r = (r + (214 - r) * mBoost).toInt()
                        g = (g + (226 - g) * mBoost).toInt()
                        b = (b + (238 - b) * mBoost).toInt()
                        intensity = AsciiMath.clamp01(intensity + mBoost * 0.18)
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
                val mist = AsciiMath.fastFbm(nx * 1.1 - t * 0.015, ny * 1.8 + 0.6)
                if (mist > 0.64) {
                    val mBoost = (mist - 0.64) * 0.40
                    r = (r + (210 - r) * mBoost).toInt()
                    g = (g + (220 - g) * mBoost).toInt()
                    b = (b + (235 - b) * mBoost).toInt()
                    intensity = AsciiMath.clamp01(intensity + mBoost * 0.14)
                }
            }
            MotionStyle.CITY_NIGHT -> {
                // Pinpoint twinkling stars in empty dark night sky
                if (ny < 0.45 && intensity <= 0.04) {
                    val sHash = AsciiMath.hash2D(col, row, 719)
                    if (sHash > 0.986) {
                        val tw = 0.45 + 0.55 * AsciiMath.waveSin(t * 1.6 + sHash * 38.0)
                        out.set((0.36 + 0.46 * tw).toFloat(), 218, 232, 255, if (sHash > 0.995) '+' else '.')
                        return
                    }
                }
                // Gentle warm twinkle on bright facade window pixels
                if (baseCh == '#' || baseCh == '@') {
                    val wHash = AsciiMath.hash2D(col, row, 823)
                    if (wHash > 0.78) {
                        val tw = 0.80 + 0.20 * sin(t * 1.2 + wHash * 29.0)
                        intensity = AsciiMath.clamp01(intensity * tw)
                    }
                }
            }
        }

        if (intensity <= 0.03 || ch == ' ') {
            out.clear()
            return
        }
        out.set(intensity.toFloat(), r, g, b, ch)
    }
}
