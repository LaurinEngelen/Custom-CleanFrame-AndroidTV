package com.example.tv.ascii

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.os.SystemClock
import android.view.View
import com.example.tv.CleanConfig

/**
 * Thread-safe handoff for the screensaver intro source image.
 * Captures the live CleanFrame home screen right before launch/dreaming,
 * or falls back to CleanFrame's configured wallpaper when dreaming starts
 * over another app.
 */
object IntroSnapshotHolder {

    data class IntroSource(
        val bitmap: Bitmap,
        val isLiveScreen: Boolean
    )

    private const val TARGET_W = 960
    private const val TARGET_H = 540
    private const val MAX_STALE_MS = 3500L

    private var pendingBitmap: Bitmap? = null
    private var capturedAtElapsedMs: Long = 0L

    @Synchronized
    @JvmStatic
    fun captureView(view: View) {
        val w = view.width
        val h = view.height
        if (w <= 0 || h <= 0) return
        try {
            val bmp = Bitmap.createBitmap(TARGET_W, TARGET_H, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            if (view is com.example.tv.NativeHomeView) {
                view.drawCleanIntroBackground(canvas)
            } else {
                canvas.scale(TARGET_W.toFloat() / w, TARGET_H.toFloat() / h)
                view.draw(canvas)
            }
            pendingBitmap = bmp
            capturedAtElapsedMs = SystemClock.elapsedRealtime()
        } catch (_: Throwable) {
            // Leave previous state untouched if view cannot be drawn
        }
    }

    @Synchronized
    @JvmStatic
    fun consumeIntroSource(context: Context): IntroSource? {
        val now = SystemClock.elapsedRealtime()
        val live = pendingBitmap
        if (live != null && !live.isRecycled && (now - capturedAtElapsedMs) <= MAX_STALE_MS) {
            pendingBitmap = null
            capturedAtElapsedMs = 0L
            return IntroSource(live, isLiveScreen = true)
        }
        pendingBitmap = null
        capturedAtElapsedMs = 0L

        return loadFallbackWallpaper(context)
    }

    private fun loadFallbackWallpaper(context: Context): IntroSource? {
        val wallId = try {
            CleanConfig.load(context).wall
        } catch (_: Throwable) {
            "misty"
        }
        val candidates = listOf(
            "cleanframe/assets/wallpapers/$wallId.jpg",
            "cleanframe/assets/wallpapers/misty.jpg"
        )
        for (path in candidates) {
            try {
                context.assets.open(path).use { stream ->
                    val decoded = BitmapFactory.decodeStream(stream) ?: return@use
                    val scaled = Bitmap.createScaledBitmap(decoded, TARGET_W, TARGET_H, true)
                    val argb = if (scaled.config == Bitmap.Config.ARGB_8888) {
                        scaled
                    } else {
                        val copy = scaled.copy(Bitmap.Config.ARGB_8888, false)
                        if (scaled !== decoded) scaled.recycle()
                        copy
                    }
                    if (decoded !== argb && decoded !== scaled) decoded.recycle()
                    if (argb != null) {
                        return IntroSource(argb, isLiveScreen = false)
                    }
                }
            } catch (_: Throwable) {
                // Try next fallback asset
            }
        }
        return null
    }
}
