package com.example.tv.ascii.scenes

import com.example.tv.ascii.AsciiMath
import com.example.tv.ascii.AsciiScene
import com.example.tv.ascii.CellSample
import kotlin.math.abs
import kotlin.math.sin

/**
 * Looking out across 5 depth-layered misty evergreen/fir treetop ridges stretching
 * into a soft dawn/twilight horizon, with gently swaying pointed spires,
 * rim-lit conifer tiers, rolling valley mist, and distant gliding birds.
 */
class PineCanopyScene : AsciiScene {
    override val id = "pine_canopy"
    override val displayName = "Tannenwipfel"

    private data class CanopyLayer(
        val ridgeBaseY: Double,
        val treeCount: Int,
        val minHeight: Double,
        val maxHeight: Double,
        val baseHalfW: Double,
        val tierCount: Double,
        val swayAmp: Double,
        val seed: Int,
        val darkR: Int, val darkG: Int, val darkB: Int,
        val rimR: Int, val rimG: Int, val rimB: Int,
        val baseAlpha: Double
    )

    // Front-to-back order (index 0 = closest foreground treetops)
    private val layers = arrayOf(
        // 1. Foreground framing treetops (deep rich pine green)
        CanopyLayer(
            ridgeBaseY = 0.88, treeCount = 15, minHeight = 0.24, maxHeight = 0.34,
            baseHalfW = 0.048, tierCount = 7.0, swayAmp = 0.0045, seed = 101,
            darkR = 44, darkG = 106, darkB = 79,
            rimR = 100, rimG = 180, rimB = 136,
            baseAlpha = 0.84
        ),
        // 2. Near-mid treetops (lush forest green)
        CanopyLayer(
            ridgeBaseY = 0.78, treeCount = 19, minHeight = 0.22, maxHeight = 0.31,
            baseHalfW = 0.040, tierCount = 6.5, swayAmp = 0.0036, seed = 211,
            darkR = 58, darkG = 124, darkB = 100,
            rimR = 124, rimG = 196, rimB = 158,
            baseAlpha = 0.76
        ),
        // 3. Mid treetops (misty sage-pine)
        CanopyLayer(
            ridgeBaseY = 0.67, treeCount = 24, minHeight = 0.19, maxHeight = 0.28,
            baseHalfW = 0.034, tierCount = 6.0, swayAmp = 0.0028, seed = 313,
            darkR = 74, darkG = 134, darkB = 124,
            rimR = 148, rimG = 207, rimB = 192,
            baseAlpha = 0.68
        ),
        // 4. Far-mid treetops (cool blue-teal pine)
        CanopyLayer(
            ridgeBaseY = 0.56, treeCount = 30, minHeight = 0.16, maxHeight = 0.24,
            baseHalfW = 0.028, tierCount = 5.5, swayAmp = 0.0020, seed = 419,
            darkR = 91, darkG = 138, darkB = 152,
            rimR = 168, rimG = 210, rimB = 220,
            baseAlpha = 0.60
        ),
        // 5. Distant horizon treetops (soft atmospheric slate-blue)
        CanopyLayer(
            ridgeBaseY = 0.47, treeCount = 36, minHeight = 0.13, maxHeight = 0.20,
            baseHalfW = 0.023, tierCount = 5.0, swayAmp = 0.0012, seed = 523,
            darkR = 114, darkG = 152, darkB = 180,
            rimR = 186, rimG = 212, rimB = 228,
            baseAlpha = 0.52
        )
    )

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
        val t = timeSec * 0.36

        // 1. Evaluate 5 depth-layered fir treetop rows front-to-back with mist bands between them
        for (li in layers.indices) {
            val layer = layers[li]
            val hit = sampleCanopyLayer(nx, ny, t, layer, out)
            if (hit) return

            // Drifting valley mist band floating right behind layers 0, 1, 2
            if (li < 3) {
                val mistCenterY = layer.ridgeBaseY - 0.14
                val mistDist = abs(ny - mistCenterY)
                if (mistDist < 0.105) {
                    val mistNoise = AsciiMath.fbm2(nx * 4.2 - t * (0.045 - li * 0.008), ny * 11.0 + li * 3.1, seed = 701 + li * 19)
                    val bandEnv = AsciiMath.smoothstep(0.105, 0.012, mistDist)
                    val mistDensity = (mistNoise - 0.44).coerceAtLeast(0.0) * 2.1 * bandEnv
                    if (mistDensity > 0.26) {
                        val mInt = (0.34 + mistDensity * 0.42).coerceIn(0.0, 0.80).toFloat()
                        val r = AsciiMath.lerp(184.0, 218.0, bandEnv).toInt()
                        val g = AsciiMath.lerp(212.0, 234.0, bandEnv).toInt()
                        val b = AsciiMath.lerp(230.0, 244.0, bandEnv).toInt()
                        val ch = if (mistDensity > 0.56) '~' else if (mistDensity > 0.38) ':' else '.'
                        out.set(mInt, r, g, b, ch)
                        return
                    }
                }
            }
        }

        // 2. Small distant flock of gliding birds in the upper dawn sky
        if (ny < 0.34) {
            for (b in 0 until 4) {
                val bx = ((0.14 + b * 0.038 + t * 0.022) % 1.08) - 0.04
                val by = 0.16 + (b % 2) * 0.028 + 0.010 * sin(t * 1.1 + b * 1.7)
                val bdx = abs(nx - bx)
                val bdy = ny - by
                val flap = sin(t * 2.2 + b * 1.9) * 0.006
                if (bdx < 0.012 && abs(bdy - (bdx * 0.42 - flap * (bdx / 0.012))) < 0.005) {
                    out.set(0.76f, 68, 86, 114, if (bdx < 0.004) 'v' else if (nx < bx) '\\' else '/')
                    return
                }
            }
        }

        // 3. Soft misty dawn/twilight sky gradient (cool indigo top -> pale misty gold-teal horizon)
        val skyT = (ny / 0.46).coerceIn(0.0, 1.0)
        val starHash = AsciiMath.hash2D(col, row, 887)
        if (ny < 0.28 && starHash > 0.978) {
            val twinkle = 0.45 + 0.55 * AsciiMath.waveSin(t * 1.8 + starHash * 35.0)
            val fade = 1.0 - (ny / 0.28)
            out.set((0.36 + 0.48 * twinkle * fade).toFloat(), 218, 232, 255, if (starHash > 0.993) '+' else '.')
            return
        }

        val skyGlow = AsciiMath.smoothstep(0.0, 1.0, skyT)
        val r = AsciiMath.lerp(36.0, 168.0, skyGlow).toInt()
        val g = AsciiMath.lerp(52.0, 198.0, skyGlow).toInt()
        val b = AsciiMath.lerp(98.0, 206.0, skyGlow).toInt()
        val skyInt = (0.24 + 0.34 * skyGlow).toFloat()
        out.set(skyInt, r, g, b, if (skyT > 0.72) ':' else '.')
    }

    private fun sampleCanopyLayer(
        nx: Double,
        ny: Double,
        t: Double,
        layer: CanopyLayer,
        out: CellSample
    ): Boolean {
        val ridgeWave = 0.028 * sin(nx * 4.8 + layer.seed * 0.1)
        val baseY = layer.ridgeBaseY + ridgeWave
        if (ny < baseY - layer.maxHeight - 0.02) return false

        // Dense solid lower forest floor behind trunks within this ridge
        val slotF = nx * layer.treeCount
        val centerSlot = slotF.toInt()

        var bestHit = false
        var bestShade = 0.0
        var bestChar = ' '
        var bestR = 0
        var bestG = 0
        var bestB = 0

        // Check nearest 3 tree slots so overlapping boughs layer organically
        for (offset in -1..1) {
            val idx = centerSlot + offset
            val h1 = AsciiMath.hash2D(idx, 1, layer.seed).toDouble()
            val h2 = AsciiMath.hash2D(idx, 2, layer.seed).toDouble()
            val h3 = AsciiMath.hash2D(idx, 3, layer.seed).toDouble()

            val spacing = 1.0 / layer.treeCount
            val treeX = (idx + 0.22 + 0.56 * h1) * spacing
            val treeH = layer.minHeight + (layer.maxHeight - layer.minHeight) * h2
            val treeBaseY = baseY + (h3 - 0.5) * 0.045
            val tipY = treeBaseY - treeH

            if (ny < tipY || ny > 1.0) continue

            val u = ((ny - tipY) / treeH).coerceIn(0.0, 2.0) // 0 at pointed spire tip, 1 at ridge base
            val tipFactor = (1.0 - u).coerceIn(0.0, 1.0)
            val sway = sin(t * 0.65 + idx * 1.15 + layer.seed) * layer.swayAmp * tipFactor * tipFactor
            val dx = nx - (treeX + sway)

            // Tiered conifer branch envelope widening downward
            val tierPhase = (u * layer.tierCount) % 1.0
            val tierFlare = 0.48 + 0.52 * tierPhase
            val halfW = layer.baseHalfW * (0.10 + u * 0.92) * tierFlare

            if (abs(dx) <= halfW || (ny > treeBaseY && abs(dx) < layer.baseHalfW * 0.95)) {
                val isRim = (dx > halfW * 0.46) || (u < 0.14) || (tierPhase < 0.18 && dx > 0.0)
                val isTip = u < 0.08
                val rimMix = if (isTip) 1.0 else if (isRim) 0.82 else (0.15 + 0.35 * (dx / halfW.coerceAtLeast(0.001)).coerceIn(-0.5, 0.8))

                val shade = (layer.baseAlpha * (0.68 + 0.32 * rimMix) * (1.0 - (u - 0.8).coerceAtLeast(0.0) * 0.25)).coerceIn(0.32, 0.96)
                val r = AsciiMath.lerp(layer.darkR.toDouble(), layer.rimR.toDouble(), rimMix.coerceIn(0.0, 1.0)).toInt()
                val g = AsciiMath.lerp(layer.darkG.toDouble(), layer.rimG.toDouble(), rimMix.coerceIn(0.0, 1.0)).toInt()
                val b = AsciiMath.lerp(layer.darkB.toDouble(), layer.rimB.toDouble(), rimMix.coerceIn(0.0, 1.0)).toInt()

                val ch = when {
                    isTip -> '^'
                    abs(dx) > halfW * 0.72 -> if (dx < 0) '/' else '\\'
                    tierPhase > 0.78 -> '*'
                    isRim -> '+'
                    else -> '#'
                }

                if (!bestHit || shade > bestShade) {
                    bestHit = true
                    bestShade = shade
                    bestChar = ch
                    bestR = r
                    bestG = g
                    bestB = b
                }
            }
        }

        if (bestHit) {
            out.set(bestShade.toFloat(), bestR, bestG, bestB, bestChar)
            return true
        }
        return false
    }
}
