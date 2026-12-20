package com.example.tv.ascii.scenes

import com.example.tv.ascii.AsciiMath
import com.example.tv.ascii.AsciiScene
import com.example.tv.ascii.CellSample
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Photo-grade winter park night scene:
 * - Moonlit slate-indigo winter sky with soft drifting snow-clouds & upper-left moon glow
 * - Multi-layered snow-laden evergreen firs & frosted park trees behind the wrought-iron fence
 * - Ornate Victorian streetlamp, snow-dusted park bench & fence with warm amber vs cool moonlight
 * - Sculpted FBM snowdrifts, subtle footpath texture & calm vertical 4-layer snowfall
 */
class SnowlightScene : AsciiScene {
    override val id = "snowlight"
    override val displayName = "Schneelicht"

    private val snowRamp = " .,:;+*ox0@"
    private val lightRamp = " .:-=+*%8#@"

    private var pulse = 1.0
    private var windGust = 0.0

    override fun prepareFrame(cols: Int, rows: Int, timeSec: Double) {
        pulse = 0.92 + 0.08 * sin(timeSec * 0.85) * sin(timeSec * 0.35 + 1.1)
        windGust = 0.014 * sin(timeSec * 0.20) + 0.007 * sin(timeSec * 0.45)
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
            val spread = 0.045 + (ny - lampHeadY) * 0.66
            exp(-(dx * dx) / (2.0 * spread * spread)) * AsciiMath.smoothstep(0.96, 0.24, ny)
        } else 0.0
        val halo = exp(-(dist * dist) / (2.0 * 0.14 * 0.14)) * 0.88
        val glow = AsciiMath.clamp01((halo + coneMask * 0.68) * pulse)

        // Moonlit winter glow from upper left so shadows stay rich blue instead of pure black
        val moonX = 0.18
        val moonY = 0.14
        val mdx = (nx - moonX) * 1.75
        val mdy = ny - moonY
        val moonDist = sqrt(mdx * mdx + mdy * mdy)
        val moonGlow = exp(-moonDist * moonDist / (2.0 * 0.26 * 0.26))

        // Slow, gentle 4-layer vertical snowfall with subtle sway
        var snow = 0.0
        for (layer in 0 until 4) {
            val fallSpeed = 0.032 + layer * 0.014
            val sway = sin(timeSec * 0.45 + layer * 2.1 + ny * 4.5) * 0.008 + windGust * 0.35
            val scaleX = 0.95 + layer * 0.22
            val scaleY = 0.95 + layer * 0.22

            val sc = floor((nx - sway) * cols * scaleX).toInt()
            val sr = floor((ny - timeSec * fallSpeed) * rows * scaleY).toInt()
            val cellSeed = AsciiMath.hash2D(sc, sr, seed = 101 + layer * 31)
            val threshold = 0.948 - layer * 0.008
            if (cellSeed > threshold) {
                val flakeStrength = (cellSeed - threshold) / (1.0 - threshold)
                snow = maxOf(snow, flakeStrength * (0.60 + 0.40 * (1.0 - layer * 0.18)))
            }
        }

        // 1. Foreground Victorian lamp, park bench & wrought-iron fence
        val structChar = sampleLampBenchAndFence(nx, ny, col, poleX, lampHeadX, lampHeadY)
        if (structChar != '\u0000') {
            if (structChar == '@' || structChar == '#') {
                out.set(0.98f, 255, 228, 175, structChar)
            } else if (structChar == '~') {
                out.set(
                    (0.72 + 0.26 * glow).toFloat(),
                    (202 + 50 * glow).toInt().coerceIn(0, 255),
                    (216 + 32 * glow).toInt().coerceIn(0, 255),
                    (238 + 10 * glow).toInt().coerceIn(0, 255),
                    '*'
                )
            } else {
                val lit = (0.34 + 0.58 * glow).toFloat()
                out.set(lit, (112 + 114 * glow).toInt(), (110 + 96 * glow).toInt(), (122 + 56 * glow).toInt(), structChar)
            }
            return
        }

        // 2. Sculpted snowdrifts & subtle park footpath texture (ny >= 0.86)
        val driftNoise = AsciiMath.fastFbm(nx * 2.2, ny * 6.0)
        val bankHeight = 0.882 + 0.018 * sin(nx * 7.2) + (driftNoise - 0.5) * 0.022
        if (ny >= bankHeight - 0.028) {
            val ground = AsciiMath.smoothstep(bankHeight - 0.028, bankHeight + 0.036, ny)
            val lampPool = exp(-((nx - lampHeadX) * (nx - lampHeadX)) / (2.0 * 0.20 * 0.20)) * pulse
            val gNoise = AsciiMath.hash2D(col, row, 73)
            val pathBand = AsciiMath.smoothstep(0.14, 0.03, abs(ny - 0.945 - 0.01 * sin(nx * 5.0)))
            val totalG = (ground * (0.42 + 0.44 * lampPool + 0.14 * driftNoise + 0.08 * gNoise) - pathBand * 0.08).coerceIn(0.28, 0.98)
            val r = AsciiMath.lerp(154.0, 254.0, lampPool).toInt()
            val g = AsciiMath.lerp(178.0, 218.0, lampPool).toInt()
            val b = AsciiMath.lerp(222.0, 158.0, lampPool).toInt()
            val ch = when {
                snow > 0.55 -> '*'
                lampPool > 0.55 && gNoise > 0.46 -> ':'
                pathBand > 0.5 && gNoise > 0.5 -> '-'
                driftNoise > 0.62 -> '~'
                gNoise > 0.80 -> '+'
                gNoise > 0.42 -> '.'
                else -> '_'
            }
            out.set(totalG.toFloat(), r, g, b, ch)
            return
        }

        // 3. Multi-layered snow-laden evergreen firs & frosted park trees behind the fence
        if (ny in 0.42..0.89) {
            if (sampleSnowyTrees(nx, ny, glow, moonGlow, snow, out)) return
        }

        // 4. Crisp full moon disc upper left
        if (moonDist < 0.044) {
            val rim = AsciiMath.smoothstep(0.044, 0.012, moonDist)
            out.set((0.76 + 0.22 * rim).toFloat(), 234, 240, 255, if (rim > 0.68) '@' else if (rim > 0.35) '0' else 'o')
            return
        }

        // 5. Moonlit winter night sky with soft drifting snow-clouds + illuminated falling snow
        val skyT = (ny / 0.86).coerceIn(0.0, 1.0)
        val cl = AsciiMath.fastFbm(nx * 1.4 - timeSec * 0.008, ny * 3.0 + 0.5)
        val cloud = ((cl - 0.38).coerceAtLeast(0.0) * 1.8).coerceIn(0.0, 1.0)

        var r = AsciiMath.lerp(42.0, 72.0, skyT) + cloud * 38.0 + moonGlow * 84.0
        var g = AsciiMath.lerp(56.0, 88.0, skyT) + cloud * 44.0 + moonGlow * 96.0
        var b = AsciiMath.lerp(104.0, 138.0, skyT) + cloud * 54.0 + moonGlow * 108.0
        var baseInt = 0.22 + 0.14 * skyT + cloud * 0.18 + moonGlow * 0.26

        val hazeInt = glow * 0.48
        val snowLit = snow * (0.58 + 0.42 * glow)
        val warmMix = AsciiMath.clamp01(glow * 1.38)

        r = AsciiMath.lerp(r, 254.0, warmMix * 0.82)
        g = AsciiMath.lerp(g, 214.0, warmMix * 0.82)
        b = AsciiMath.lerp(b, 152.0, warmMix * 0.82)
        val total = maxOf(baseInt, maxOf(snowLit, hazeInt)).coerceIn(0.0, 1.0)

        val ch = when {
            snowLit > maxOf(hazeInt, baseInt) + 0.04 -> AsciiMath.charFromRamp(snowLit.toFloat(), snowRamp)
            hazeInt > baseInt + 0.06 -> AsciiMath.charFromRamp(total.toFloat(), lightRamp)
            cloud > 0.38 -> '~'
            cloud > 0.18 -> ':'
            else -> '.'
        }
        out.set(total.toFloat(), r.toInt().coerceIn(0, 255), g.toInt().coerceIn(0, 255), b.toInt().coerceIn(0, 255), ch)
    }

    private fun sampleSnowyTrees(
        nx: Double,
        ny: Double,
        glow: Double,
        moonGlow: Double,
        snow: Double,
        out: CellSample
    ): Boolean {
        // Two depth layers of snow-laden conifers (front row left/right flanking the park bench)
        for (layer in 0..1) {
            val count = if (layer == 0) 11 else 16
            val baseH = if (layer == 0) 0.27 else 0.22
            val baseY = if (layer == 0) 0.88 else 0.83
            val hwBase = if (layer == 0) 0.062 else 0.048
            val seed = if (layer == 0) 311 else 617

            val slot = floor(nx * count).toInt()
            for (off in -1..1) {
                val idx = slot + off
                val h1 = AsciiMath.hash2D(idx, 1, seed).toDouble()
                val h2 = AsciiMath.hash2D(idx, 2, seed).toDouble()
                val tx = (idx + 0.22 + 0.56 * h1) / count
                // Keep a calm open vista right behind the park bench & lamp head
                if (layer == 0 && tx in 0.38..0.60) continue

                val th = baseH + h2 * 0.14
                val tipY = baseY - th
                if (ny < tipY || ny > 0.90) continue

                val u = ((ny - tipY) / th).coerceIn(0.0, 1.3)
                val boughN = AsciiMath.fastFbm(nx * 8.0 + idx * 0.3, ny * 11.0 + seed * 0.02)
                val tierPhase = ((u * 6.0 + (boughN - 0.5) * 0.4) % 1.0 + 1.0) % 1.0
                val hw = hwBase * (0.12 + u * 0.92) * (0.48 + 0.52 * tierPhase)
                val dx = nx - tx
                if (abs(dx) <= hw) {
                    val tex = AsciiMath.fastFbm(nx * 14.0 + layer, ny * 16.0)
                    val isSnowCap = (tierPhase > 0.56 || u < 0.16) && tex > 0.36
                    val warmM = (glow * 1.15).coerceIn(0.0, 1.0)
                    val coolM = (moonGlow * 0.65).coerceIn(0.0, 0.8)

                    if (snow > 0.45) {
                        val sLit = (snow * (0.62 + 0.38 * glow)).coerceIn(0.0, 1.0)
                        out.set(sLit.toFloat(), AsciiMath.lerp(182.0, 254.0, warmM).toInt(), AsciiMath.lerp(202.0, 224.0, warmM).toInt(), AsciiMath.lerp(236.0, 168.0, warmM).toInt(), AsciiMath.charFromRamp(sLit.toFloat(), snowRamp))
                        return true
                    }

                    if (isSnowCap) {
                        val sr = AsciiMath.lerp(168.0 + coolM * 48.0, 252.0, warmM).toInt()
                        val sg = AsciiMath.lerp(190.0 + coolM * 40.0, 218.0, warmM).toInt()
                        val sb = AsciiMath.lerp(228.0 + coolM * 22.0, 166.0, warmM).toInt()
                        val inten = (0.48 + 0.30 * glow + 0.14 * tex + if (layer == 0) 0.08 else 0.0).coerceIn(0.36, 0.92)
                        out.set(inten.toFloat(), sr.coerceIn(0, 255), sg.coerceIn(0, 255), sb.coerceIn(0, 255), if (tex > 0.68) '*' else if (tex > 0.50) '+' else '~')
                    } else {
                        val dr = AsciiMath.lerp(52.0 + coolM * 28.0, 138.0, warmM).toInt()
                        val dg = AsciiMath.lerp(76.0 + coolM * 30.0, 128.0, warmM).toInt()
                        val db = AsciiMath.lerp(108.0 + coolM * 34.0, 118.0, warmM).toInt()
                        val inten = (0.28 + 0.24 * glow + 0.16 * tex - layer * 0.05).coerceIn(0.22, 0.72)
                        out.set(inten.toFloat(), dr.coerceIn(0, 255), dg.coerceIn(0, 255), db.coerceIn(0, 255), if (tex > 0.56) ':' else if (tex > 0.34) ',' else '.')
                    }
                    return true
                }
            }
        }
        return false
    }

    private fun sampleLampBenchAndFence(
        nx: Double,
        ny: Double,
        col: Int,
        poleX: Double,
        lampHeadX: Double,
        lampHeadY: Double
    ): Char {
        if (ny in 0.85..0.92 && abs(nx - poleX) < 0.015) return '|'
        if (ny in 0.90..0.93 && abs(nx - poleX) < 0.025) return '='

        if (ny in 0.13..0.85 && abs(nx - poleX) < 0.0065) {
            return if (abs(ny - 0.50) < 0.012 || abs(ny - 0.26) < 0.012 || abs(ny - 0.72) < 0.010) '+' else '|'
        }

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
                dx in 0.009..0.012 -> '|'
                dx < 0.007 && dy in 0.018..0.046 -> '@'
                else -> '#'
            }
        }
        if (dy in 0.056..0.070 && dx < 0.019) return '='

        if (nx in 0.34..0.53 && ny in 0.78..0.90) {
            val bx = nx - 0.34
            val by = ny - 0.78
            if (by in 0.0..0.010) return '~'
            if (by in 0.010..0.048) {
                if (abs(by - 0.014) < 0.006 || abs(by - 0.036) < 0.006) return '='
            }
            if (abs(by - 0.056) < 0.006) return '~'
            if (abs(by - 0.064) < 0.006) return '='
            if (bx < 0.011 || bx > 0.178) {
                if (by in 0.012..0.112) return '|'
            }
        }

        if (ny in 0.72..0.89 && (nx < 0.31 || nx > 0.75)) {
            if (abs(ny - 0.735) < 0.006) return '~'
            if (abs(ny - 0.745) < 0.006 || abs(ny - 0.855) < 0.006) return '='
            if (col % 4 == 0) {
                if (ny < 0.732) return '^'
                return '|'
            }
        }

        return '\u0000'
    }
}
