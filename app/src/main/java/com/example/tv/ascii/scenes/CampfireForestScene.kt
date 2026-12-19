package com.example.tv.ascii.scenes

import com.example.tv.ascii.AsciiMath
import com.example.tv.ascii.AsciiScene
import com.example.tv.ascii.CellSample
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Detailed pine forest campsite at night with a ring of hearth stones,
 * layered flickering campfire flames, rising embers & smoke wisps,
 * a small tent catching warm firelight, and fuller tiered pine trees.
 */
class CampfireForestScene : AsciiScene {
    override val id = "campfire"
    override val displayName = "Wald & Lagerfeuer"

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
        val t = timeSec * 0.72

        val fireX = 0.50
        val fireY = 0.79

        val fdx = (nx - fireX) * 1.75
        val fdy = ny - fireY
        val fDist = sqrt(fdx * fdx + fdy * fdy)
        val flicker = 0.87 + 0.13 * sin(t * 2.6) * sin(t * 1.65 + 0.5)
        val fireGlow = exp(-fDist * 3.6) * flicker

        // 1. Hearth stone ring around the campfire base
        if (ny in 0.80..0.855 && abs(nx - fireX) in 0.036..0.072) {
            val stoneCenterY = 0.828
            if (abs(ny - stoneCenterY) < 0.018) {
                val stoneLit = (0.48 + fireGlow * 0.42).toFloat()
                out.set(stoneLit, (96 + fireGlow * 90).toInt(), (88 + fireGlow * 55).toInt(), (82 + fireGlow * 32).toInt(), if (col % 2 == 0) 'O' else 'o')
                return
            }
        }

        // 2. Layered campfire flames (white-yellow core -> orange -> deep red tips) & logs
        if (abs(nx - fireX) < 0.056 && ny in 0.62..0.84) {
            if (ny > 0.805) {
                // Crossed glowing logs & embers
                val isEmber = abs(nx - fireX) < 0.028 && ((col + row) % 2 == 0)
                if (isEmber) {
                    out.set((0.85 * flicker).toFloat(), 255, 118, 36, '*')
                } else {
                    out.set(0.68f, 128, 76, 46, '=')
                }
                return
            }
            val flameH = (0.81 - ny) / 0.19
            val sway = sin(t * 3.0 - flameH * 5.2) * 0.013 * flameH +
                sin(t * 1.9 + flameH * 3.0) * 0.005 * flameH
            val halfW = 0.036 * (1.0 - flameH * 0.84)
            val dFlame = abs(nx - (fireX + sway))
            if (dFlame < halfW) {
                val core = (1.0 - dFlame / halfW) * (1.0 - flameH * 0.35)
                val r: Int
                val g: Int
                val b: Int
                val ch: Char
                when {
                    core > 0.66 -> {
                        r = 255; g = 242; b = 178; ch = '@'
                    }
                    core > 0.42 -> {
                        r = 255; g = 166; b = 52; ch = '#'
                    }
                    core > 0.22 -> {
                        r = 238; g = 92; b = 32; ch = '*'
                    }
                    else -> {
                        r = 186; g = 46; b = 26; ch = '^'
                    }
                }
                out.set((0.76 + 0.24 * core).toFloat(), r, g, b, ch)
                return
            }
        }

        // 3. Slowly rising embers & faint smoke wisps above the fire
        if (abs(nx - fireX) < 0.13 && ny in 0.18..0.66) {
            val drift = sin(t * 0.85 + ny * 7.5) * 0.022
            val ec = ((nx + drift) * cols).toInt()
            val er = ((ny + t * 0.060) * rows).toInt()
            val eHash = AsciiMath.hash2D(ec, er, 613)
            if (eHash > 0.966) {
                val fade = AsciiMath.smoothstep(0.18, 0.64, ny)
                out.set((0.78 * fade).toFloat(), 254, 172, 74, if (eHash > 0.985) '*' else '.')
                return
            }

            // Faint curling smoke wisp
            val smokeNoise = AsciiMath.fbm2((nx + drift * 0.8) * 14.0, (ny + t * 0.035) * 7.0, seed = 271)
            val centerMask = AsciiMath.smoothstep(0.08 + (0.66 - ny) * 0.10, 0.0, abs(nx - fireX - drift * 0.6))
            if (smokeNoise > 0.56 && centerMask > 0.15) {
                val sInt = ((smokeNoise - 0.56) / 0.44 * centerMask * 0.30).toFloat()
                if (sInt > 0.06f) {
                    out.set(sInt, 118, 122, 134, if (sInt > 0.16f) '~' else '.')
                    return
                }
            }
        }

        // 4. Small A-frame tent silhouette catching warm firelight on the right (nx: 0.60..0.77, ny: 0.69..0.82)
        if (ny in 0.69..0.825 && nx in 0.59..0.78) {
            val tentCenter = 0.685
            val u = (ny - 0.69) / 0.135
            val halfSpan = 0.010 + u * 0.082
            val dx = nx - tentCenter
            if (abs(dx) <= halfSpan) {
                // Dark door flap facing viewer
                if (ny > 0.74 && abs(dx + 0.018) < 0.022 * ((ny - 0.74) / 0.085)) {
                    out.set(0.32f, 48, 36, 32, ':')
                    return
                }
                val edge = abs(dx) / halfSpan
                val leftLit = AsciiMath.clamp01((0.5 - dx / halfSpan) * 0.8 + 0.25) * fireGlow * 1.4
                if (edge > 0.88) {
                    out.set(0.60f, (118 + leftLit * 90).toInt(), (92 + leftLit * 55).toInt(), (72 + leftLit * 22).toInt(), if (dx < 0) '/' else '\\')
                } else {
                    val r = (74 + leftLit * 138).toInt()
                    val g = (82 + leftLit * 88).toInt()
                    val b = (68 + leftLit * 30).toInt()
                    out.set((0.36 + leftLit * 0.42).toFloat(), r, g, b, if (edge < 0.12) '|' else '#')
                }
                return
            }
        }

        // 5. Forest floor with scattered grass & warm firelight pool (ny > 0.82)
        if (ny > 0.82) {
            val gNoise = AsciiMath.hash2D(col, row, 25)
            val intensity = (0.18 + fireGlow * 0.64 + gNoise * 0.09).coerceIn(0.0, 0.92)
            val r = AsciiMath.lerp(32.0, 184.0, fireGlow).toInt()
            val g = AsciiMath.lerp(58.0, 122.0, fireGlow).toInt()
            val b = AsciiMath.lerp(44.0, 62.0, fireGlow).toInt()
            out.set(intensity.toFloat(), r, g, b, if (gNoise > 0.72) '"' else if (gNoise > 0.42) ',' else '_')
            return
        }

        // 6. Fuller multi-tiered pine trees framing both sides
        val treeCenters = listOf(0.07, 0.16, 0.25, 0.35, 0.82, 0.91)
        for (idx in treeCenters.indices) {
            val tx = treeCenters[idx]
            val topY = 0.15 + (idx % 3) * 0.075
            if (ny in topY..0.82) {
                val u = (ny - topY) / (0.82 - topY)
                if (u > 0.88 && abs(nx - tx) < 0.011) {
                    // Tree trunk at base
                    out.set((0.26 + fireGlow * 0.38).toFloat(), (64 + fireGlow * 68).toInt(), (48 + fireGlow * 42).toInt(), 36, '|')
                    return
                }
                val tier = ((u * 6.0) % 1.0)
                val maxW = (0.048 + u * 0.048) * (0.42 + 0.58 * tier)
                val dx = abs(nx - tx)
                if (dx < maxW) {
                    val litFace = if ((tx < 0.5 && nx > tx) || (tx > 0.5 && nx < tx)) fireGlow * 1.35 else fireGlow * 0.65
                    val intensity = (0.24 + litFace * 0.52).coerceIn(0.0, 0.88)
                    val r = AsciiMath.lerp(26.0, 156.0, litFace.coerceIn(0.0, 1.0)).toInt()
                    val g = AsciiMath.lerp(72.0, 114.0, litFace.coerceIn(0.0, 1.0)).toInt()
                    val b = AsciiMath.lerp(52.0, 68.0, litFace.coerceIn(0.0, 1.0)).toInt()
                    val ch = when {
                        dx > maxW * 0.72 -> if (nx < tx) '/' else '\\'
                        tier > 0.82 -> '^'
                        else -> '#'
                    }
                    out.set(intensity.toFloat(), r, g, b, ch)
                    return
                }
            }
        }

        // 7. Night sky stars
        val starHash = AsciiMath.hash2D(col, row, 719)
        if (starHash > 0.978 && ny < 0.75) {
            val twinkle = 0.45 + 0.55 * AsciiMath.waveSin(t * 1.2 + starHash * 30.0)
            out.set((0.30 + 0.35 * twinkle).toFloat(), 190, 206, 234, if (starHash > 0.992) '+' else '.')
            return
        }

        out.clear()
    }
}
