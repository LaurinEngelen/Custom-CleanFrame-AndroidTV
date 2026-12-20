package com.example.tv.ascii.scenes

import com.example.tv.ascii.AsciiMath
import com.example.tv.ascii.AsciiScene
import com.example.tv.ascii.CellSample
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Photo-grade calm ocean waves with lacy cellular sea-foam webs trailing behind
 * breaking crests, translucent emerald-teal subsurface scatter below wave peaks,
 * moonlight shimmer, drifting spray, and richly textured deep-water troughs.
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
        val turb = (AsciiMath.fastFbm(nx * 2.8 - t * 0.08, ny * 2.4 + t * 0.05) - 0.5) * 1.65
        val fineFoam = AsciiMath.fastFbm(nx * 6.8 - t * 0.14 + 2.1, ny * 6.0 + t * 0.09)

        val crestSignal = (swell1 + swell2 + swell3) * 0.34 + turb

        // Rich deep-ocean current bands in the darker troughs so it's never flat black
        val currentBand = AsciiMath.waveSin(
            nx * 5.0 + ny * 12.0 - t * 0.48 +
                AsciiMath.fastFbm(nx * 1.8, ny * 1.8) * 2.6
        )

        // Lacy cellular sea-foam webs trailing behind breaking crests
        val foamWeb = AsciiMath.smoothstep(0.40, 0.72, fineFoam) *
            AsciiMath.smoothstep(-0.18, 0.36, crestSignal)
        val foamBand = AsciiMath.smoothstep(-0.04, 0.64, crestSignal)
        val whitecap = AsciiMath.smoothstep(0.38, 0.84, crestSignal) *
            (0.62 + 0.38 * AsciiMath.waveSin(t * 1.5 + col * 0.53 + row * 0.89))

        // Translucent emerald-teal subsurface glow right beneath the wave peaks
        val subsurface = AsciiMath.smoothstep(-0.22, 0.18, crestSignal) *
            AsciiMath.smoothstep(0.62, 0.18, crestSignal)

        // Slow fading mist/spray above the brightest crests
        val sprayNoise = AsciiMath.hash2D(col + (t * 0.9).toInt(), row, 31)
        val spray = if (crestSignal > 0.24 && sprayNoise > 0.90) 0.58 else 0.0

        // Gentle moonlight shimmer path drifting vertically on the right-center
        val moonX = 0.72 + 0.03 * sin(t * 0.22)
        val moonMask = AsciiMath.smoothstep(0.24, 0.0, abs(nx - moonX)) *
            AsciiMath.waveSin(ny * 28.0 - t * 1.2 + sin(nx * 12.0))

        val edgeX = 1.0 - abs(nx - 0.5) * 0.96
        val edgeY = 1.0 - abs(ny - 0.5) * 0.92
        val vignette = AsciiMath.clamp01(edgeX * 0.85 + 0.28) * AsciiMath.clamp01(edgeY * 0.85 + 0.30)

        val baseCurrent = 0.22 + 0.16 * currentBand
        val intensity = AsciiMath.clamp01(
            maxOf(baseCurrent, foamBand * 0.68 + whitecap * 0.44 + foamWeb * 0.34 + spray * 0.22 + moonMask * 0.30) * vignette
        )
        if (intensity <= 0.06) {
            out.clear()
            return
        }

        val warmth = AsciiMath.smoothstep(0.26, 0.88, nx + 0.12 * sin(ny * 3.5 + t * 0.32))
        val crestWhite = intensity.pow(2.0)

        val r = (AsciiMath.lerp(28.0, 230.0, warmth) * (0.48 + 0.52 * intensity) + crestWhite * 76.0 + moonMask * 42.0 + foamWeb * 38.0).toInt()
        val g = (AsciiMath.lerp(156.0, 178.0, warmth) * (0.48 + 0.52 * intensity) + crestWhite * 80.0 + moonMask * 38.0 + subsurface * 46.0 + foamWeb * 40.0).toInt()
        val b = (AsciiMath.lerp(194.0, 108.0, warmth) * (0.48 + 0.52 * intensity) + crestWhite * 82.0 + moonMask * 26.0 + subsurface * 24.0 + foamWeb * 42.0).toInt()

        val ch = when {
            crestSignal < -0.10 && moonMask < 0.25 && foamWeb < 0.22 ->
                if (currentBand > 0.58) '~' else if (currentBand > 0.32) '-' else ','
            foamWeb > 0.52 && whitecap < 0.25 -> if (fineFoam > 0.66) ':' else ';'
            else -> AsciiMath.charFromRamp(intensity.toFloat(), waveRamp)
        }
        out.set(intensity.toFloat(), r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255), ch)
    }
}
