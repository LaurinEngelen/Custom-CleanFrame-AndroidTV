package com.example.tv.ascii

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Mutable per-cell sample reused across frames to avoid allocations in the render loop.
 */
class CellSample {
    var intensity: Float = 0f
    var r: Int = 0
    var g: Int = 0
    var b: Int = 0
    var charHint: Char = '\u0000'

    fun set(intensity: Float, r: Int, g: Int, b: Int, charHint: Char = '\u0000') {
        this.intensity = intensity.coerceIn(0f, 1f)
        this.r = r.coerceIn(0, 255)
        this.g = g.coerceIn(0, 255)
        this.b = b.coerceIn(0, 255)
        this.charHint = charHint
    }

    fun clear() {
        intensity = 0f
        r = 0
        g = 0
        b = 0
        charHint = '\u0000'
    }
}

/**
 * Contract for a procedural ASCII art scene.
 */
interface AsciiScene {
    val id: String
    val displayName: String

    /**
     * Called once per frame before sampling cells so the scene can update any frame-level state.
     */
    fun prepareFrame(cols: Int, rows: Int, timeSec: Double) {}

    /**
     * Populates [out] for cell ([col], [row]) at [timeSec].
     */
    fun sampleCell(
        col: Int,
        row: Int,
        cols: Int,
        rows: Int,
        timeSec: Double,
        out: CellSample
    )
}

/**
 * Lightweight math & deterministic noise helpers for calm procedural ASCII art.
 */
object AsciiMath {
    const val DEFAULT_RAMP = " .,:;~=+*ox08#%@"
    const val TAU = 2.0 * PI

    fun clamp01(v: Float): Float = v.coerceIn(0f, 1f)
    fun clamp01(v: Double): Double = v.coerceIn(0.0, 1.0)

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
    fun lerp(a: Double, b: Double, t: Double): Double = a + (b - a) * t

    fun smoothstep(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    fun smoothstep(edge0: Double, edge1: Double, x: Double): Double {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0.0, 1.0)
        return t * t * (3.0 - 2.0 * t)
    }

    /**
     * Deterministic hash in [0, 1) for integer coordinates.
     */
    fun hash2D(x: Int, y: Int, seed: Int = 0): Float {
        var n = x * 374761393 + y * 668265263 + seed * 1442695041
        n = (n xor (n ushr 13)) * 1274126177
        n = n xor (n ushr 16)
        return ((n and 0x7FFFFFFF) / 2147483647.0f)
    }

    /**
     * Smooth 2D value noise in [0, 1].
     */
    fun valueNoise2D(x: Double, y: Double, seed: Int = 0): Double {
        val xi = kotlin.math.floor(x).toInt()
        val yi = kotlin.math.floor(y).toInt()
        val xf = x - xi
        val yf = y - yi

        val u = xf * xf * (3.0 - 2.0 * xf)
        val v = yf * yf * (3.0 - 2.0 * yf)

        val n00 = hash2D(xi, yi, seed).toDouble()
        val n10 = hash2D(xi + 1, yi, seed).toDouble()
        val n01 = hash2D(xi, yi + 1, seed).toDouble()
        val n11 = hash2D(xi + 1, yi + 1, seed).toDouble()

        val nx0 = n00 + (n10 - n00) * u
        val nx1 = n01 + (n11 - n01) * u
        return nx0 + (nx1 - nx0) * v
    }

    /**
     * 2-octave FBM noise in [0, 1].
     */
    fun fbm2(x: Double, y: Double, seed: Int = 0): Double {
        val a = valueNoise2D(x, y, seed)
        val b = valueNoise2D(x * 2.03 + 11.7, y * 2.03 + 5.3, seed + 17)
        return a * 0.67 + b * 0.33
    }

    fun charFromRamp(intensity: Float, ramp: String = DEFAULT_RAMP): Char {
        if (intensity <= 0.02f) return ' '
        val idx = (intensity.coerceIn(0f, 1f) * (ramp.length - 1) + 0.5f).toInt()
            .coerceIn(0, ramp.length - 1)
        return ramp[idx]
    }

    fun waveSin(v: Double): Double = 0.5 + 0.5 * sin(v)
    fun waveCos(v: Double): Double = 0.5 + 0.5 * cos(v)
}
