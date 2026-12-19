package com.example.tv.ascii.scenes

import com.example.tv.ascii.AsciiMath
import com.example.tv.ascii.AsciiScene
import com.example.tv.ascii.CellSample
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Understated, natural coastal sunset with calm twilight hues (slate-blue to
 * muted dusty rose to soft peach-amber), two slender subtle palm silhouettes
 * on the far left edge, gentle surf, and muted natural sand.
 */
class BeachSunsetScene : AsciiScene {
    override val id = "beach_sunset"
    override val displayName = "Strand & Sonnenuntergang"

    private data class PalmSpec(
        val baseX: Double,
        val baseY: Double,
        val crownX: Double,
        val crownY: Double,
        val trunkWidth: Double,
        val frondLen: Double,
        val swayOffset: Double
    )

    // Two slender, understated palm silhouettes tucked gently on the far left edge
    private val palms = listOf(
        PalmSpec(0.05, 0.98, 0.12, 0.36, 0.010, 0.18, 0.0),
        PalmSpec(0.11, 0.98, 0.16, 0.47, 0.008, 0.14, 1.8)
    )

    private val frondAngles = doubleArrayOf(-2.65, -2.10, -1.55, -0.95, -0.38, 0.18)

    private val horizonY = 0.57
    private val sunX = 0.55
    private val sunY = 0.49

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
        val t = timeSec * 0.34

        val curSunY = sunY + 0.010 * sin(t * 0.12)

        // 1. Subtle slender dusk palm silhouettes on the far left
        for (i in palms.indices) {
            if (sampleSubtlePalm(nx, ny, t, palms[i], out)) return
        }

        // 2. Calm natural coastal twilight sky & soft warm sun
        if (ny < horizonY) {
            // Occasional distant gliding seabirds
            for (b in 0 until 3) {
                val bx = ((0.24 + b * 0.24 + t * (0.014 + b * 0.002)) % 1.0)
                val by = 0.18 + 0.055 * b + 0.012 * sin(t * 0.7 + b * 1.9)
                val bdx = abs(nx - bx)
                val bdy = ny - by
                val wingFlap = sin(t * 1.9 + b * 2.4) * 0.006
                if (bdx < 0.013 && abs(bdy - (bdx * 0.45 - wingFlap * (bdx / 0.013))) < 0.0045) {
                    out.set(0.55f, 76, 82, 98, if (bdx < 0.004) 'v' else if (nx < bx) '\\' else '/')
                    return
                }
            }

            val dx = (nx - sunX) * 1.75
            val dy = ny - curSunY
            val dist = sqrt(dx * dx + dy * dy)

            val cloud = AsciiMath.fbm2(nx * 4.8 - t * 0.025, ny * 10.0, seed = 211)
            val thinVeil = ny in 0.39..0.54 && cloud > 0.66

            // Soft, natural warm sun disc (not blinding or neon)
            if (dist < 0.088) {
                val rim = AsciiMath.smoothstep(0.088, 0.018, dist)
                if (thinVeil) {
                    out.set(0.72f, 206, 152, 114, '~')
                } else {
                    val r = AsciiMath.lerp(232.0, 246.0, rim).toInt()
                    val g = AsciiMath.lerp(168.0, 212.0, rim).toInt()
                    val b = AsciiMath.lerp(116.0, 156.0, rim).toInt()
                    val ch = if (rim > 0.72) '@' else if (rim > 0.38) '0' else 'o'
                    out.set((0.76 + 0.16 * rim).toFloat(), r, g, b, ch)
                }
                return
            }

            val skyT = (ny / horizonY).coerceIn(0.0, 1.0)
            val sunGlow = (1.0 - (dist / 0.56).coerceIn(0.0, 1.0))

            if (cloud > 0.59 && ny < 0.50) {
                val cInt = (0.30 + (cloud - 0.59) / 0.41 * 0.28 + sunGlow * 0.16).coerceIn(0.0, 0.72).toFloat()
                out.set(
                    cInt,
                    AsciiMath.lerp(122.0, 208.0, sunGlow).toInt(),
                    AsciiMath.lerp(108.0, 152.0, sunGlow).toInt(),
                    AsciiMath.lerp(128.0, 126.0, sunGlow).toInt(),
                    if (cloud > 0.71) '~' else '-'
                )
                return
            }

            // Natural muted dusk gradient: slate-blue (#2C3E5E) -> dusty lavender-rose (#7C6878) -> warm peach-amber (#D4946A)
            val r: Int
            val g: Int
            val b: Int
            if (skyT < 0.55) {
                val u = skyT / 0.55
                r = AsciiMath.lerp(44.0, 124.0, u).toInt()
                g = AsciiMath.lerp(62.0, 104.0, u).toInt()
                b = AsciiMath.lerp(94.0, 120.0, u).toInt()
            } else {
                val u = (skyT - 0.55) / 0.45
                r = AsciiMath.lerp(124.0, 212.0, u).toInt()
                g = AsciiMath.lerp(104.0, 148.0, u).toInt()
                b = AsciiMath.lerp(120.0, 106.0, u).toInt()
            }
            val glowMix = sunGlow * sunGlow * 0.45
            val fr = AsciiMath.lerp(r.toDouble(), 242.0, glowMix).toInt()
            val fg = AsciiMath.lerp(g.toDouble(), 190.0, glowMix).toInt()
            val fb = AsciiMath.lerp(b.toDouble(), 140.0, glowMix).toInt()
            val intensity = (0.24 + 0.24 * skyT + 0.24 * sunGlow * sunGlow).coerceIn(0.0, 0.80)
            out.set(intensity.toFloat(), fr, fg, fb, if (intensity > 0.50) ':' else '.')
            return
        }

        // 3. Calm dark-blue sea with delicate narrow golden reflection path & soft shore foam
        val shoreCycle = 0.5 + 0.5 * sin(t * 0.60 + sin(nx * 3.6) * 0.35)
        val shoreY = 0.75 + shoreCycle * 0.048 + 0.010 * sin(nx * 14.0 + t * 0.30)
        val recedeY = shoreY - 0.028 - 0.016 * (1.0 - shoreCycle)

        if (ny < shoreY) {
            val depth = (ny - horizonY) / (shoreY - horizonY).coerceAtLeast(0.01)
            val sunPathWidth = 0.026 + depth * 0.088
            val dxSun = abs(nx - sunX)
            val shimmer = AsciiMath.waveSin(t * 1.6 + row * 1.4 + sin(col * 0.35))
            val onSunPath = dxSun < sunPathWidth * (0.68 + 0.32 * shimmer)

            if (shoreY - ny < 0.016) {
                val tight = shoreY - ny < 0.007
                out.set(if (tight) 0.78f else 0.62f, 224, 218, 212, if (tight) '=' else '~')
                return
            }
            if (abs(ny - recedeY) < 0.010) {
                out.set(0.48f, 194, 192, 194, if (col % 2 == 0) '~' else '-')
                return
            }

            val waveLine = sin(ny * 48.0 - t * 1.2 + sin(nx * 8.0) * 1.1)
            if (onSunPath && shimmer > 0.34) {
                out.set((0.58 + 0.24 * shimmer).toFloat(), 238, 198, 134, if (shimmer > 0.70) '=' else '~')
            } else if (waveLine > 0.70) {
                out.set(0.42f, 94, 126, 152, '~')
            } else {
                val r = AsciiMath.lerp(36.0, 26.0, depth).toInt()
                val g = AsciiMath.lerp(56.0, 68.0, depth).toInt()
                val b = AsciiMath.lerp(88.0, 98.0, depth).toInt()
                out.set(0.32f, r, g, b, '-')
            }
            return
        }

        // 4. Natural muted sandy beach (#A8947C)
        val sandDist = ny - shoreY
        val wetSand = sandDist < 0.042
        val sandGrain = AsciiMath.hash2D(col, row, 55)
        if (wetSand) {
            val sunReflect = AsciiMath.smoothstep(0.18, 0.0, abs(nx - sunX)) * (1.0 - sandDist / 0.042)
            val r = (112 + sunReflect * 68).toInt()
            val g = (94 + sunReflect * 52).toInt()
            val b = (82 + sunReflect * 28).toInt()
            out.set((0.36 + sunReflect * 0.24 + sandGrain * 0.08).toFloat(), r, g, b, if (sunReflect > 0.35) '=' else ':')
        } else {
            val sandInt = (0.34f + 0.16f * sandGrain).coerceAtMost(0.56f)
            val ch = when {
                sandGrain > 0.86 -> ','
                sandGrain > 0.54 -> ':'
                else -> '.'
            }
            out.set(sandInt, 168, 148, 124, ch)
        }
    }

    private fun sampleSubtlePalm(
        nx: Double,
        ny: Double,
        t: Double,
        palm: PalmSpec,
        out: CellSample
    ): Boolean {
        val crownX = palm.crownX + 0.008 * sin(t * 0.50 + palm.swayOffset)
        val crownY = palm.crownY

        // Slender dark-silhouette dusk trunk with very subtle muted warm edge
        if (ny in crownY..palm.baseY) {
            val u = (palm.baseY - ny) / (palm.baseY - crownY)
            val trunkX = palm.baseX + (crownX - palm.baseX) * (u * u * 0.58 + u * 0.42)
            val halfW = palm.trunkWidth * (1.0 - u * 0.45) + 0.003
            val dx = nx - trunkX
            if (abs(dx) < halfW) {
                val warmEdge = dx > halfW * 0.45
                if (warmEdge) {
                    out.set(0.46f, 122, 100, 84, ')')
                } else {
                    out.set(0.38f, 42, 48, 56, '#')
                }
                return true
            }
        }

        // 6 understated slender fronds in calm dark dusk tones
        val dxCrown = (nx - crownX) * 1.65
        val dyCrown = ny - crownY
        val dist = sqrt(dxCrown * dxCrown + dyCrown * dyCrown)
        if (dist > palm.frondLen + 0.02) return false

        for (i in frondAngles.indices) {
            val sway = sin(t * 0.65 + i * 0.8 + palm.swayOffset) * 0.032
            val ang = frondAngles[i] + sway
            val ca = cos(-ang)
            val sa = sin(-ang)
            val along = dxCrown * ca - dyCrown * sa
            val across = dxCrown * sa + dyCrown * ca
            if (along in 0.0..palm.frondLen) {
                val u = along / palm.frondLen
                val droop = u * u * 0.068
                val distSpine = abs(across - droop)
                val leafW = 0.015 * sin(u * 2.85).coerceAtLeast(0.0) + 0.003
                val belowSpine = across - droop
                if (distSpine < leafW) {
                    val isEdge = abs(belowSpine) > leafW * 0.58
                    if (isEdge) {
                        out.set(0.44f, 122, 100, 84, if (u > 0.68) '/' else '-')
                    } else {
                        out.set(0.38f, 61, 70, 72, if (belowSpine > 0) '\\' else '/')
                    }
                    return true
                }
                val fringeDrop = leafW + 0.011 * sin(u * 3.1).coerceAtLeast(0.0)
                if (belowSpine in leafW..fringeDrop && u > 0.18 && ((u * 22.0).toInt() % 2 == 0)) {
                    out.set(0.36f, 61, 70, 72, '\'')
                    return true
                }
            }
        }
        return false
    }
}
