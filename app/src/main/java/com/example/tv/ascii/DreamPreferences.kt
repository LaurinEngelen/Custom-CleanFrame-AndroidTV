package com.example.tv.ascii

import android.content.Context
import android.content.SharedPreferences

/**
 * Persistent preferences for the built-in CleanFrame ASCII Dream screensaver.
 */
data class DreamSettings(
    val brightness: Float = 0.85f,
    val speed: Float = 0.75f,
    val sceneDurationSec: Int = 45,
    val transitionDurationSec: Int = 8,
    val showClock: Boolean = true,
    val clockScale: Int = 100,
    val clockPosX: Int = 95,
    val clockPosY: Int = 92
)

object DreamPreferences {
    private const val PREFS_NAME = "ascii_dream_prefs"
    private const val KEY_BRIGHTNESS = "brightness"
    private const val KEY_SPEED = "speed"
    private const val KEY_SCENE_DURATION = "scene_duration_sec"
    private const val KEY_SHOW_CLOCK = "show_clock"
    private const val KEY_CLOCK_SCALE = "clock_scale"
    private const val KEY_CLOCK_POS_X = "clock_pos_x"
    private const val KEY_CLOCK_POS_Y = "clock_pos_y"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @JvmStatic
    fun load(context: Context): DreamSettings {
        val p = prefs(context)
        return DreamSettings(
            brightness = p.getFloat(KEY_BRIGHTNESS, 0.85f).coerceIn(0.30f, 1.25f),
            speed = p.getFloat(KEY_SPEED, 0.75f).coerceIn(0.3f, 1.5f),
            sceneDurationSec = p.getInt(KEY_SCENE_DURATION, 45).coerceIn(20, 180),
            transitionDurationSec = 8,
            showClock = p.getBoolean(KEY_SHOW_CLOCK, true),
            clockScale = p.getInt(KEY_CLOCK_SCALE, 100).coerceIn(50, 200),
            clockPosX = p.getInt(KEY_CLOCK_POS_X, 95).coerceIn(5, 95),
            clockPosY = p.getInt(KEY_CLOCK_POS_Y, 92).coerceIn(8, 95)
        )
    }

    @JvmStatic
    fun save(context: Context, settings: DreamSettings) {
        prefs(context).edit()
            .putFloat(KEY_BRIGHTNESS, settings.brightness.coerceIn(0.30f, 1.25f))
            .putFloat(KEY_SPEED, settings.speed.coerceIn(0.3f, 1.5f))
            .putInt(KEY_SCENE_DURATION, settings.sceneDurationSec.coerceIn(20, 180))
            .putBoolean(KEY_SHOW_CLOCK, settings.showClock)
            .putInt(KEY_CLOCK_SCALE, settings.clockScale.coerceIn(50, 200))
            .putInt(KEY_CLOCK_POS_X, settings.clockPosX.coerceIn(5, 95))
            .putInt(KEY_CLOCK_POS_Y, settings.clockPosY.coerceIn(8, 95))
            .apply()
    }

    @JvmStatic
    fun getAxisValue(context: Context, axis: String): String {
        val s = load(context)
        return when (axis) {
            "ascii.brightness" -> when {
                s.brightness < 0.62f -> "55"
                s.brightness < 0.77f -> "70"
                s.brightness < 0.92f -> "85"
                s.brightness < 1.10f -> "100"
                else -> "120"
            }
            "ascii.speed" -> when {
                s.speed < 0.60f -> "slow"
                s.speed < 0.90f -> "calm"
                else -> "normal"
            }
            "ascii.duration" -> s.sceneDurationSec.toString()
            "ascii.clock" -> if (s.showClock) "on" else "off"
            "ascii.clockscale" -> when {
                s.clockScale < 88 -> "75"
                s.clockScale < 112 -> "100"
                s.clockScale < 138 -> "125"
                else -> "150"
            }
            "ascii.clockpos" -> when {
                s.clockPosX < 50 && s.clockPosY < 50 -> "tl"
                s.clockPosX >= 50 && s.clockPosY < 50 -> "tr"
                s.clockPosX < 50 && s.clockPosY >= 50 -> "bl"
                else -> "br"
            }
            else -> ""
        }
    }

    @JvmStatic
    fun setAxisValue(context: Context, axis: String, value: String) {
        val s = load(context)
        val updated = when (axis) {
            "ascii.brightness" -> s.copy(brightness = (value.toFloatOrNull() ?: 85f) / 100f)
            "ascii.speed" -> s.copy(
                speed = when (value) {
                    "slow" -> 0.45f
                    "normal" -> 1.05f
                    else -> 0.75f
                }
            )
            "ascii.duration" -> s.copy(sceneDurationSec = value.toIntOrNull() ?: 45)
            "ascii.clock" -> s.copy(showClock = value == "on")
            "ascii.clockscale" -> s.copy(clockScale = value.toIntOrNull() ?: 100)
            "ascii.clockpos" -> when (value) {
                "tl" -> s.copy(clockPosX = 6, clockPosY = 12)
                "tr" -> s.copy(clockPosX = 95, clockPosY = 12)
                "bl" -> s.copy(clockPosX = 6, clockPosY = 92)
                else -> s.copy(clockPosX = 95, clockPosY = 92)
            }
            else -> s
        }
        save(context, updated)
    }
}
