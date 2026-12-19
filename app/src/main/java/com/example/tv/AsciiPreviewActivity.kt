package com.example.tv

import android.app.Activity
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import com.example.tv.ascii.AsciiDreamView

/**
 * Fullscreen live preview of CleanFrame's built-in ASCII Art screensaver.
 * Any key press exits back to the CleanFrame launcher.
 */
class AsciiPreviewActivity : Activity() {

    private var dreamView: AsciiDreamView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val view = AsciiDreamView(this)
        dreamView = view
        setContentView(view)

        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            )

        view.setOnClickListener { finish() }
    }

    override fun onResume() {
        super.onResume()
        dreamView?.reloadSettings()
        dreamView?.startAnimation()
    }

    override fun onPause() {
        dreamView?.stopAnimation()
        super.onPause()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        finish()
        return true
    }
}
