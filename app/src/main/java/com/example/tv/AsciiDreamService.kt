package com.example.tv

import android.service.dreams.DreamService
import android.view.ViewGroup
import com.example.tv.ascii.AsciiDreamView

/**
 * Android TV system screensaver service (DreamService) embedded inside CleanFrame.
 */
class AsciiDreamService : DreamService() {

    private var dreamView: AsciiDreamView? = null

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        MainActivity.captureIfCurrentlyResumed()
        isInteractive = false
        isFullscreen = true
        isScreenBright = true

        val view = AsciiDreamView(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        dreamView = view
        setContentView(view)
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        dreamView?.reloadSettings()
        dreamView?.startAnimation()
    }

    override fun onDreamingStopped() {
        dreamView?.stopAnimation()
        super.onDreamingStopped()
    }

    override fun onDetachedFromWindow() {
        dreamView?.stopAnimation()
        dreamView = null
        super.onDetachedFromWindow()
    }
}
