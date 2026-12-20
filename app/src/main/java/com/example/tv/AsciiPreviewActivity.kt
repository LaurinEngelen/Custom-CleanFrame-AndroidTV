package com.example.tv

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import com.example.tv.ascii.AsciiDreamView
import com.example.tv.ascii.DreamPreferences
import com.example.tv.ascii.DreamSettings

/**
 * Interactive fullscreen live preview of CleanFrame's ASCII Art screensaver.
 * Users can move and resize the clock live with the TV remote D-Pad:
 * - D-Pad arrows: move clock position (or resize when in resize mode)
 * - OK / Enter: toggle between Move mode and Resize mode
 * - Back: save & exit preview
 */
class AsciiPreviewActivity : Activity() {

    private var dreamView: AsciiDreamView? = null
    private var hudText: TextView? = null
    private var currentSettings = DreamSettings()
    private var resizeMode = false

    private val handler = Handler(Looper.getMainLooper())
    private val hideHudRunnable = Runnable {
        hudText?.animate()?.alpha(0f)?.setDuration(400L)?.start()
    }
    private val showIntroHudRunnable = Runnable {
        showHud()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        currentSettings = DreamPreferences.load(this)

        val root = FrameLayout(this)
        val view = AsciiDreamView(this)
        dreamView = view
        root.addView(
            view,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        val hud = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.parseColor("#E6EBF2"))
            setPadding(dp(20), dp(10), dp(20), dp(10))
            background = GradientDrawable().apply {
                setColor(Color.argb(195, 16, 20, 28))
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.argb(70, 255, 255, 255))
            }
        }
        hudText = hud
        root.addView(
            hud,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.CENTER_HORIZONTAL
            ).apply {
                topMargin = dp(24)
            }
        )

        setContentView(root)

        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            )

        hud.alpha = 0f
        view.setOnClickListener { finish() }
    }

    override fun onResume() {
        super.onResume()
        currentSettings = DreamPreferences.load(this)
        dreamView?.setLiveSettings(currentSettings)
        dreamView?.startAnimation()
        hudText?.animate()?.cancel()
        hudText?.alpha = 0f
        handler.removeCallbacks(hideHudRunnable)
        handler.removeCallbacks(showIntroHudRunnable)
        handler.postDelayed(showIntroHudRunnable, 6600L)
    }

    override fun onPause() {
        handler.removeCallbacks(hideHudRunnable)
        handler.removeCallbacks(showIntroHudRunnable)
        dreamView?.stopAnimation()
        super.onPause()
    }

    override fun finish() {
        super.finish()
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER ||
            keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_LEFT ||
            keyCode == KeyEvent.KEYCODE_DPAD_RIGHT || keyCode == KeyEvent.KEYCODE_DPAD_UP ||
            keyCode == KeyEvent.KEYCODE_DPAD_DOWN
        ) {
            handler.removeCallbacks(showIntroHudRunnable)
            dreamView?.revealClockImmediately()
        }
        when (keyCode) {
            KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> {
                finish()
                return true
            }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                resizeMode = !resizeMode
                showHud()
                return true
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                if (!resizeMode) {
                    applySettings(currentSettings.copy(clockPosX = (currentSettings.clockPosX - 2).coerceAtLeast(5)))
                } else {
                    applySettings(currentSettings.copy(clockScale = (currentSettings.clockScale - 10).coerceAtLeast(50)))
                }
                return true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (!resizeMode) {
                    applySettings(currentSettings.copy(clockPosX = (currentSettings.clockPosX + 2).coerceAtMost(95)))
                } else {
                    applySettings(currentSettings.copy(clockScale = (currentSettings.clockScale + 10).coerceAtMost(350)))
                }
                return true
            }
            KeyEvent.KEYCODE_DPAD_UP -> {
                if (!resizeMode) {
                    applySettings(currentSettings.copy(clockPosY = (currentSettings.clockPosY - 2).coerceAtLeast(8)))
                } else {
                    applySettings(currentSettings.copy(clockScale = (currentSettings.clockScale + 10).coerceAtMost(350)))
                }
                return true
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                if (!resizeMode) {
                    applySettings(currentSettings.copy(clockPosY = (currentSettings.clockPosY + 2).coerceAtMost(95)))
                } else {
                    applySettings(currentSettings.copy(clockScale = (currentSettings.clockScale - 10).coerceAtLeast(50)))
                }
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun applySettings(updated: DreamSettings) {
        currentSettings = updated.copy(showClock = true)
        DreamPreferences.save(this, currentSettings)
        dreamView?.setLiveSettings(currentSettings)
        showHud()
    }

    private fun showHud() {
        val hud = hudText ?: return
        hud.text = if (resizeMode) {
            "Größe: ${currentSettings.clockScale}%  (▲/▼/◄/► ändern · OK: Verschieben · Zurück: Fertig)"
        } else {
            "Position: ${currentSettings.clockPosX}% / ${currentSettings.clockPosY}%  (▲/▼/◄/► verschieben · OK: Größe · Zurück: Fertig)"
        }
        hud.animate().cancel()
        hud.alpha = 1f
        handler.removeCallbacks(hideHudRunnable)
        handler.postDelayed(hideHudRunnable, 3500L)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
