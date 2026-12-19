package com.example.tv.ascii.scenes

import com.example.tv.ascii.AsciiMath
import com.example.tv.ascii.AsciiScene
import com.example.tv.ascii.CellSample
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Crisp harmonic procedural code-art interference streams with glowing contour
 * ribbons, harmonic nodes, rich color drift, and a faint starry deep-space backdrop.
 */
class AuroraFlowScene : AsciiScene {
    override val id = "aurora"
    override val displayName = "Code-Art Fluss"

    private val flowRamp = " .:-=+*#%@"

    override fun sampleCell(
        col: Int,
        row: Int,
        cols: Int,
        rows: Int,
        timeSec: Double,
        out: CellSample
    ) {
        val nx = col.toDouble() / cols.coerceAtLeast(1)
        val ny = row.toDouble() / rows.coerceAtLeast(1)
        val t = timeSec * 0.48

        // Domain-warped harmonic flow field
        val warpX = nx + 0.17 * sin(ny * 4.4 + t * 0.85) + 0.07 * cos(nx * 5.2 - t * 0.55)
        val warpY = ny + 0.17 * cos(nx * 3.9 - t * 0.65) + 0.07 * sin(ny * 5.4 + t * 0.48)

        val field1 = sin(warpX * 9.0 + warpY * 4.8 - t * 1.2)
        val field2 = cos(warpX * 5.6 - warpY * 7.8 + t * 1.0)
        val radial = sin(sqrt((warpX - 0.5) * (warpX - 0.5) * 2.6 + (warpY - 0.5) * (warpY - 0.5)) * 13.5 - t * 1.35)

        val combined = field1 + field2 * 0.82 + radial * 0.46
        val contour = 1.0 - abs(sin(combined * 1.65))
        val ribbon = 1.0 - abs(combined) * 0.42
        val node = AsciiMath.smoothstep(0.86, 1.0, AsciiMath.waveSin(field1 * 2.0) * AsciiMath.waveSin(field2 * 2.0))

        val n = AsciiMath.fbm2(warpX * 5.2, warpY * 5.2 + t * 0.22, seed = 29)
        val signal = AsciiMath.smoothstep(0.30, 0.94, ribbon * 0.60 + contour * 0.30 + n * 0.32)

        val edge = AsciiMath.clamp01(1.0 - abs(nx - 0.5) * 1.08) *
            AsciiMath.clamp01(1.0 - abs(ny - 0.5) * 1.08)

        val intensity = AsciiMath.clamp01((signal * edge * 0.94) + node * 0.38 * edge)
        if (intensity <= 0.06) {
            // Subtle starry deep-space backdrop behind the ribbons
            val starHash = AsciiMath.hash2D(col, row, 941)
            if (starHash > 0.985) {
                val twinkle = 0.35 + 0.65 * AsciiMath.waveSin(t * 1.4 + starHash * 40.0)
                out.set((0.26 + 0.36 * twinkle).toFloat(), 175, 195, 232, if (starHash > 0.995) '+' else '.')
            } else {
                out.clear()
            }
            return
        }

        // Rich teal -> emerald -> violet -> warm gold node highlights
        val shift = AsciiMath.waveSin(nx * 2.8 + ny * 2.0 - t * 0.60)
        val shift2 = AsciiMath.waveSin(nx * 1.9 - ny * 2.4 + t * 0.42)
        val highlight = AsciiMath.smoothstep(0.76, 1.0, intensity)

        val r = (AsciiMath.lerp(36.0, 182.0, shift) + node * 105.0 + highlight * 55.0).toInt()
        val g = (AsciiMath.lerp(198.0, 126.0, shift * 0.7 + shift2 * 0.3) + node * 82.0 + highlight * 48.0).toInt()
        val b = (AsciiMath.lerp(186.0, 236.0, shift) + highlight * 42.0 - node * 36.0).toInt()

        val ch = if (node > 0.65) '@' else AsciiMath.charFromRamp(intensity.toFloat(), flowRamp)
        out.set(intensity.toFloat(), r, g, b, ch)
    }
}
