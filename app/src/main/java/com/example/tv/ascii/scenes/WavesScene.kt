package com.example.tv.ascii.scenes

import com.example.tv.ascii.AsciiMath
import com.example.tv.ascii.AsciiScene
import com.example.tv.ascii.CellSample
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Rich, calm ocean waves with subtle deep-water current bands in troughs,
 * crisp multi-layered foam crests, moonlight shimmer, and drifting spray.
 */
class WavesScene : AsciiScene {
    override val id = "waves"
    override val displayName = "Meereswellen"

    private val waveRamp = " .,:;~=+*ox08#%@"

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
        val t = timeSec * 0.42

        // Multi-scale swells
        val swell1 = sin(nx * 7.8 - ny * 3.4 + t * 0.90)
        val swell2 = cos(nx * 4.6 + ny * 6.0 - t * 0.62) * 0.72
        val swell3 = sin(nx * 13.0 - ny * 8.0 + t * 1.18) * 0.36
        val turbulence = (AsciiMath.fbm2(nx * 9.5 - t * 0.20, ny * 7.8 + t * 0.13, seed = 7) - 0.5) * 1.55

        val crestSignal = (swell1 + swell2 + swell3) * 0.34 + turbulence

        // Subtle deep-ocean current bands in the darker troughs so it's never flat black
        val currentBand = AsciiMath.waveSin(nx * 5.0 + ny * 12.0 - t * 0.48 +
            AsciiMath.fbm2(nx * 4.0, ny * 4.0, seed = 19) * 2.2)

        val foamBand = AsciiMath.smoothstep(-0.04, 0.66, crestSignal)
        val whitecap = AsciiMath.smoothstep(0.42, 0.86, crestSignal) *
            (0.62 + 0.38 * AsciiMath.waveSin(t * 1.5 + col * 0.53 + row * 0.89))

        // Slow fading mist/spray above the brightest crests
        val sprayNoise = AsciiMath.hash2D(col + (t * 0.9).toInt(), row, 31)
        val spray = if (crestSignal > 0.26 && sprayNoise > 0.91) 0.52 else 0.0

        // Gentle moonlight shimmer path drifting vertically on the right-center
        val moonX = 0.72 + 0.03 * sin(t * 0.22)
        val moonMask = AsciiMath.smoothstep(0.22, 0.0, abs(nx - moonX)) *
            AsciiMath.waveSin(ny * 28.0 - t * 1.2 + sin(nx * 12.0))

        val edgeX = 1.0 - abs(nx - 0.5) * 1.10
        val edgeY = 1.0 - abs(ny - 0.5) * 1.06
        val vignette = AsciiMath.clamp01(edgeX * 0.9 + 0.18) * AsciiMath.clamp01(edgeY * 0.9 + 0.22)

        val baseCurrent = 0.11 + 0.11 * currentBand
        val intensity = AsciiMath.clamp01(
            maxOf(baseCurrent, (foamBand * 0.66 + whitecap * 0.46 + spray * 0.22 + moonMask * 0.28)) * vignette
        )
        if (intensity <= 0.05) {
            out.clear()
            return
        }

        val warmth = AsciiMath.smoothstep(0.26, 0.88, nx + 0.12 * sin(ny * 3.5 + t * 0.32))
        val crestWhite = intensity.pow(2.1)

        val r = (AsciiMath.lerp(20.0, 226.0, warmth) * (0.40 + 0.60 * intensity) + crestWhite * 76.0 + moonMask * 38.0).toInt()
        val g = (AsciiMath.lerp(148.0, 168.0, warmth) * (0.40 + 0.60 * intensity) + crestWhite * 80.0 + moonMask * 34.0).toInt()
        val b = (AsciiMath.lerp(184.0, 92.0, warmth) * (0.40 + 0.60 * intensity) + crestWhite * 84.0 + moonMask * 22.0).toInt()

        val ch = if (crestSignal < -0.08 && moonMask < 0.25) {
            if (currentBand > 0.58) '~' else if (currentBand > 0.32) '-' else '.'
        } else {
            AsciiMath.charFromRamp(intensity.toFloat(), waveRamp)
        }
        out.set(intensity.toFloat(), r, g, b, ch)
    }
}
