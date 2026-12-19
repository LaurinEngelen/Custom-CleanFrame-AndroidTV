package com.example.tv.ascii.scenes

import com.example.tv.ascii.AsciiMath
import com.example.tv.ascii.AsciiScene
import com.example.tv.ascii.CellSample
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Detailed snowy park scene with a Victorian wrought-iron streetlamp,
 * a snow-dusted park bench, wrought-iron park fence, snow-laden distant trees,
 * a warm illuminated snow patch beneath the lamp, and calm 4-layer snowfall.
 */
class SnowlightScene : AsciiScene {
    override val id = "snowlight"
    override val displayName = "Schneelicht"

    private val snowRamp = " .,:;+*ox0@"
    private val lightRamp = " .:-=+*%8#@"

    private var pulse = 1.0
    private var windGust = 0.0

    override fun prepareFrame(cols: Int, rows: Int, timeSec: Double) {
        pulse = 0.91 + 0.09 * sin(timeSec * 0.85) * sin(timeSec * 0.35 + 1.1)
        windGust = 0.016 * sin(timeSec * 0.20) + 0.009 * sin(timeSec * 0.45)
    }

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

        val poleX = 0.72
        val lampHeadX = 0.56
        val lampHeadY = 0.26

        val dx = (nx - lampHeadX) * 1.75
        val dy = ny - (lampHeadY + 0.035)
        val dist = sqrt(dx * dx + dy * dy)

        val coneMask = if (ny >= lampHeadY) {
            val spread = 0.045 + (ny - lampHeadY) * 0.64
            exp(-(dx * dx) / (2.0 * spread * spread)) * AsciiMath.smoothstep(0.96, 0.24, ny)
        } else {
            0.0
        }
        val halo = exp(-(dist * dist) / (2.0 * 0.13 * 0.13)) * 0.86
        val glow = AsciiMath.clamp01((halo + coneMask * 0.64) * pulse)

        // Slow, gentle 4-layer vertical snowfall with subtle sway (no timeSec*drift runaway)
        var snow = 0.0
        for (layer in 0 until 4) {
            val fallSpeed = 0.032 + layer * 0.014
            val sway = sin(timeSec * 0.45 + layer * 2.1 + ny * 4.5) * 0.008 +
                windGust * 0.35
            val scaleX = 0.95 + layer * 0.22
            val scaleY = 0.95 + layer * 0.22

            val sc = kotlin.math.floor((nx - sway) * cols * scaleX).toInt()
            val sr = kotlin.math.floor((ny - timeSec * fallSpeed) * rows * scaleY).toInt()
            val cellSeed = AsciiMath.hash2D(sc, sr, seed = 101 + layer * 31)
            val threshold = 0.950 - layer * 0.008
            if (cellSeed > threshold) {
                val flakeStrength = ((cellSeed - threshold) / (1.0 - threshold))
                snow = maxOf(snow, flakeStrength * (0.58 + 0.42 * (1.0 - layer * 0.18)))
            }
        }

        // Foreground lamp, bench & wrought-iron fence
        val structChar = sampleLampBenchAndFence(nx, ny, col, poleX, lampHeadX, lampHeadY)
        if (structChar != '\u0000') {
            if (structChar == '@' || structChar == '#') {
                out.set(0.98f, 255, 228, 175, structChar)
            } else if (structChar == '~') {
                // Snow cap resting on bench/fence
                out.set((0.68 + 0.28 * glow).toFloat(), (192 + 58 * glow).toInt(), (208 + 38 * glow).toInt(), (232 + 12 * glow).toInt(), '*')
            } else {
                val lit = (0.30 + 0.58 * glow).toFloat()
                out.set(lit, (108 + 112 * glow).toInt(), (104 + 94 * glow).toInt(), (108 + 60 * glow).toInt(), structChar)
            }
            return
        }

        // Snow-covered ground with warm pool of light under the lamp
        val bankHeight = 0.895 + 0.015 * sin(nx * 8.5)
        if (ny >= bankHeight - 0.025) {
            val ground = AsciiMath.smoothstep(bankHeight - 0.025, bankHeight + 0.04, ny)
            val lampPool = exp(-((nx - lampHeadX) * (nx - lampHeadX)) / (2.0 * 0.18 * 0.18)) * pulse
            val gNoise = AsciiMath.hash2D(col, row, 73)
            val totalG = (ground * (0.34 + 0.54 * lampPool + 0.12 * gNoise)).coerceIn(0.0, 0.96)
            val r = AsciiMath.lerp(142.0, 252.0, lampPool).toInt()
            val g = AsciiMath.lerp(164.0, 214.0, lampPool).toInt()
            val b = AsciiMath.lerp(202.0, 156.0, lampPool).toInt()
            val ch = when {
                lampPool > 0.55 && gNoise > 0.5 -> ':'
                gNoise > 0.82 -> '*'
                gNoise > 0.45 -> '.'
                else -> '_'
            }
            out.set(totalG.toFloat(), r, g, b, ch)
            return
        }

        // Distant faint snow-laden shrubs/trees behind the fence
        if (ny in 0.52..0.89) {
            val treeTop = 0.62 + 0.06 * sin(nx * 18.0 + 0.5) + 0.04 * sin(nx * 41.0)
            if (ny > treeTop && (nx < 0.34 || nx > 0.78 || (nx in 0.34..0.52 && ny > 0.68))) {
                if (snow > 0.25) {
                    val sLit = snow * (0.50 + 0.50 * glow)
                    out.set(sLit.toFloat(), (160 + 90 * glow).toInt(), (180 + 55 * glow).toInt(), (218 + 20 * glow).toInt(), AsciiMath.charFromRamp(sLit.toFloat(), snowRamp))
                    return
                }
                val isFrost = ny < treeTop + 0.032
                val bgShade = (if (isFrost) 0.26 else 0.16) + 0.16 * glow
                out.set(
                    bgShade.toFloat(),
                    (52 + 65 * glow).toInt(),
                    (66 + 60 * glow).toInt(),
                    (92 + 32 * glow).toInt(),
                    if (isFrost) ',' else ':'
                )
                return
            }
        }

        // Snowflakes lit brightly inside the lamp cone + soft atmospheric glow
        val hazeIntensity = glow * 0.42
        val snowLit = snow * (0.50 + 0.50 * glow)
        val total = AsciiMath.clamp01(maxOf(snowLit, hazeIntensity))

        if (total <= 0.03) {
            out.clear()
            return
        }

        val warmMix = AsciiMath.clamp01(glow * 1.38)
        val r = AsciiMath.lerp(158.0, 254.0, warmMix).toInt()
        val g = AsciiMath.lerp(178.0, 214.0, warmMix).toInt()
        val b = AsciiMath.lerp(218.0, 152.0, warmMix).toInt()

        val ch = if (snowLit > hazeIntensity + 0.05) {
            AsciiMath.charFromRamp(snowLit.toFloat(), snowRamp)
        } else {
            AsciiMath.charFromRamp(total.toFloat(), lightRamp)
        }
        out.set(total.toFloat(), r, g, b, ch)
    }

    private fun sampleLampBenchAndFence(
        nx: Double,
        ny: Double,
        col: Int,
        poleX: Double,
        lampHeadX: Double,
        lampHeadY: Double
    ): Char {
        // Ornate stepped base of the pole
        if (ny in 0.85..0.92 && abs(nx - poleX) < 0.015) return '|'
        if (ny in 0.90..0.93 && abs(nx - poleX) < 0.025) return '='

        // Main tapered pole with decorative collars
        if (ny in 0.13..0.85 && abs(nx - poleX) < 0.0065) {
            return if (abs(ny - 0.50) < 0.012 || abs(ny - 0.26) < 0.012 || abs(ny - 0.72) < 0.010) '+' else '|'
        }

        // Curved swan-neck arm + wrought-iron scroll brace
        if (nx in (lampHeadX - 0.004)..(poleX + 0.004) && ny in 0.10..lampHeadY) {
            val u = (nx - lampHeadX) / (poleX - lampHeadX)
            val armY = 0.12 + (1.0 - u) * (1.0 - u) * 0.095
            if (abs(ny - armY) < 0.010) {
                return if (u < 0.25) '/' else if (u > 0.75) '\\' else '-'
            }
            if (u in 0.42..0.95) {
                val braceY = 0.205 + (1.0 - u) * 0.115
                if (abs(ny - braceY) < 0.008) return '/'
            }
        }

        // Victorian lantern hood, glass pane frame & glowing filament core
        val dx = abs(nx - lampHeadX)
        val dy = ny - lampHeadY
        if (dy in -0.044..-0.026 && dx < 0.006) return '^'
        if (dy in -0.026..-0.005 && dx < 0.028 * (1.0 - (-dy - 0.005) / 0.026)) {
            return if (dx > 0.012) '/' else '-'
        }
        if (dy in -0.005..0.008 && dx < 0.030) return '='
        if (dy in 0.008..0.056 && dx < 0.025) {
            return when {
                dx > 0.018 -> '|'
                dx in 0.009..0.012 -> '|' // glass pane muntin bar
                dx < 0.007 && dy in 0.018..0.046 -> '@' // glowing filament core
                else -> '#'
            }
        }
        if (dy in 0.056..0.070 && dx < 0.019) return '='

        // Snow-dusted park bench (x: 0.34..0.53, y: 0.78..0.90)
        if (nx in 0.34..0.53 && ny in 0.78..0.90) {
            val bx = nx - 0.34
            val by = ny - 0.78
            if (by in 0.0..0.010) return '~' // snow resting on backrest top
            if (by in 0.010..0.048) {
                if (abs(by - 0.014) < 0.006 || abs(by - 0.036) < 0.006) return '='
            }
            if (abs(by - 0.056) < 0.006) return '~' // snow on seat
            if (abs(by - 0.064) < 0.006) return '='
            if (bx < 0.011 || bx > 0.178) {
                if (by in 0.012..0.112) return '|'
            }
        }

        // Snow-dusted wrought-iron park fence in the background (ny in 0.72..0.89)
        if (ny in 0.72..0.89 && (nx < 0.31 || nx > 0.75)) {
            if (abs(ny - 0.735) < 0.006) return '~' // snow along top rail
            if (abs(ny - 0.745) < 0.006 || abs(ny - 0.855) < 0.006) return '='
            if (col % 4 == 0) {
                if (ny < 0.732) return '^'
                return '|'
            }
        }

        return '\u0000'
    }
}
