package com.example.tv.ascii

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.SystemClock
import android.util.AttributeSet
import android.util.Log
import android.view.SurfaceHolder
import android.view.SurfaceView
import com.example.tv.ascii.scenes.AuroraFlowScene
import com.example.tv.ascii.scenes.BeachSunsetScene
import com.example.tv.ascii.scenes.CampfireForestScene
import com.example.tv.ascii.scenes.KoiScene
import com.example.tv.ascii.scenes.NightHarborScene
import com.example.tv.ascii.scenes.PhotoAsciiScene
import com.example.tv.ascii.scenes.PineCanopyScene
import com.example.tv.ascii.scenes.RainWindowScene
import com.example.tv.ascii.scenes.SnowlightScene
import com.example.tv.ascii.scenes.WavesScene
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Native full-resolution (1920x1080) GPU-accelerated SurfaceView ASCII renderer
 * using a pre-rasterized glyph atlas and chunked Canvas.drawVertices batches
 * (API 28 compatible, zero per-frame allocations, crisp 1:1 pixel alignment).
 */
class AsciiDreamView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : SurfaceView(context, attrs), SurfaceHolder.Callback {

    private val scenes: List<AsciiScene> = listOf(
        WavesScene(),
        KoiScene(),
        BeachSunsetScene(),
        SnowlightScene(),
        AuroraFlowScene(),
        NightHarborScene(),
        CampfireForestScene(),
        PineCanopyScene(),
        RainWindowScene(),
        PhotoAsciiScene(context, "ascii_photos/sakura_photo.jpg", "photo_sakura", "Kirschblüte", PhotoAsciiScene.MotionStyle.PETALS),
        PhotoAsciiScene(context, "ascii_photos/snow_peaks.jpg", "photo_peaks", "Schneegipfel", PhotoAsciiScene.MotionStyle.SNOW_MIST),
        PhotoAsciiScene(context, "ascii_photos/misty_lake_forest.jpg", "photo_lake_forest", "Nebelsee & Wald", PhotoAsciiScene.MotionStyle.WATER_MIST),
        PhotoAsciiScene(context, "ascii_photos/green_forest.jpg", "photo_forest", "Grüner Wald", PhotoAsciiScene.MotionStyle.FIREFLIES_WIND),
        PhotoAsciiScene(context, "ascii_photos/landscape_1.jpg", "photo_land_1", "Landschaft I", PhotoAsciiScene.MotionStyle.MIST_DRIFT),
        PhotoAsciiScene(context, "ascii_photos/landscape_2.jpg", "photo_land_2", "Landschaft II", PhotoAsciiScene.MotionStyle.MIST_DRIFT),
        PhotoAsciiScene(context, "ascii_photos/landscape_3.jpg", "photo_land_3", "Landschaft III", PhotoAsciiScene.MotionStyle.MIST_DRIFT)
    )

    @Volatile
    private var settings = DreamPreferences.load(context)

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.LEFT
        color = Color.WHITE
        isSubpixelText = true
        hinting = Paint.HINTING_ON
    }

    private val outfitTypeface: Typeface = try {
        context.resources.getFont(com.example.tv.R.font.outfit)
    } catch (_: Throwable) {
        Typeface.SANS_SERIF
    }

    private val clockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = outfitTypeface
        textAlign = Paint.Align.RIGHT
        isSubpixelText = true
        hinting = Paint.HINTING_ON
        isLinearText = true
        letterSpacing = -0.02f
        color = Color.argb(230, 240, 244, 248)
        setShadowLayer(12f, 0f, 3f, 0x99080A0E.toInt())
    }

    private val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = outfitTypeface
        textAlign = Paint.Align.RIGHT
        isSubpixelText = true
        hinting = Paint.HINTING_ON
        isLinearText = true
        color = Color.argb(175, 180, 192, 208)
        setShadowLayer(8f, 0f, 2f, 0x88080A0E.toInt())
    }

    private val clockBackdropPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var cachedShadowCx = -1f
    private var cachedShadowCy = -1f
    private var cachedShadowRadius = -1f

    private val sampleA = CellSample()
    private val sampleB = CellSample()

    private val bufferLock = Any()
    private var surfaceWidth = 0
    private var surfaceHeight = 0

    // Precomputed perceptual gamma lookup table (0..255 -> base alpha before brightness)
    private val gammaLut = IntArray(256) { i ->
        val norm = i / 255.0
        val lifted = norm.pow(0.58).toFloat()
        ((0.14f + 0.86f * lifted) * 255f * 1.18f).toInt().coerceIn(0, 300)
    }

    // GPU Glyph Atlas & pre-allocated chunked drawVertices buffers (API 28 safe)
    private val chunkMaxSprites = 4096 // 4096 * 4 = 16,384 vertices (< Short.MAX_VALUE)
    private var atlasBitmap: Bitmap? = null
    private val atlasPaint = Paint().apply {
        isFilterBitmap = false
        isAntiAlias = false
    }
    private val atlasL = FloatArray(95)
    private val atlasT = FloatArray(95)
    private val atlasR = FloatArray(95)
    private val atlasB = FloatArray(95)

    private val verts = FloatArray(chunkMaxSprites * 8)
    private val texs = FloatArray(chunkMaxSprites * 8)
    private val vColors = IntArray(chunkMaxSprites * 4)
    private val indices = ShortArray(chunkMaxSprites * 6)

    private var glyphW = 10
    private var glyphH = 16
    private var cols = 192
    private var rows = 67
    private var startOffsetX = 0
    private var startOffsetY = 0

    private var surfaceReady = false
    private var shouldRun = false
    private var renderThread: Thread? = null

    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val dateFormat = SimpleDateFormat("EEE, d. MMM", Locale.GERMAN)
    private val dateObj = Date()

    // Target 60 FPS
    private val frameIntervalMs = 16L

    // Shuffled deck state for random non-repeating scene order
    private val rng = Random(System.nanoTime())
    private var currentCycleIndex = -1
    private var currentOrder = IntArray(scenes.size) { it }
    private var nextOrder = IntArray(scenes.size) { it }

    private fun shuffleDeck(avoidFirst: Int): IntArray {
        val arr = IntArray(scenes.size) { it }
        for (i in arr.size - 1 downTo 1) {
            val j = rng.nextInt(i + 1)
            val tmp = arr[i]
            arr[i] = arr[j]
            arr[j] = tmp
        }
        if (arr.size > 1 && arr[0] == avoidFirst) {
            val tmp = arr[0]
            arr[0] = arr[1]
            arr[1] = tmp
        }
        return arr
    }

    init {
        // Pre-fill quad triangle indices once
        var idx = 0
        for (i in 0 until chunkMaxSprites) {
            val v = (i * 4).toShort()
            val v1 = (v + 1).toShort()
            val v2 = (v + 2).toShort()
            val v3 = (v + 3).toShort()
            indices[idx++] = v
            indices[idx++] = v1
            indices[idx++] = v2
            indices[idx++] = v
            indices[idx++] = v2
            indices[idx++] = v3
        }
        holder.addCallback(this)
    }

    fun reloadSettings() {
        settings = DreamPreferences.load(context)
    }

    fun setLiveSettings(newSettings: DreamSettings) {
        settings = newSettings
    }

    fun startAnimation() {
        shouldRun = true
        if (surfaceReady && renderThread == null) {
            startRenderThread()
        }
    }

    fun stopAnimation() {
        shouldRun = false
        stopRenderThread()
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        surfaceReady = true
        if (shouldRun && renderThread == null) {
            startRenderThread()
        }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        configureGrid(width, height)
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        surfaceReady = false
        stopRenderThread()
    }

    private fun configureGrid(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return

        synchronized(bufferLock) {
            surfaceWidth = w
            surfaceHeight = h

            // Native 1:1 full resolution grid (no 720p downscale blur)
            val targetCols = 192
            val approxCellW = w.toFloat() / targetCols

            textPaint.textSize = approxCellW * 1.66f
            var measuredW = textPaint.measureText("M")
            if (measuredW > 0f) {
                textPaint.textSize = textPaint.textSize * (approxCellW / measuredW)
                measuredW = textPaint.measureText("M")
            }

            val fm = textPaint.fontMetrics
            val lineH = (fm.descent - fm.ascent) * 1.04f

            glyphW = measuredW.toInt().coerceAtLeast(5)
            glyphH = lineH.toInt().coerceAtLeast(8)
            val baseline = -fm.ascent

            cols = (w / glyphW).coerceAtLeast(24)
            rows = (h / glyphH).coerceAtLeast(16)

            startOffsetX = ((w - cols * glyphW) * 0.5f).toInt().coerceAtLeast(0)
            startOffsetY = ((h - rows * glyphH) * 0.5f).toInt().coerceAtLeast(0)

            buildGlyphAtlas(glyphW, glyphH, baseline)
        }
    }

    private fun buildGlyphAtlas(gw: Int, gh: Int, baseline: Float) {
        val atlasCols = 16
        val atlasRows = 6 // 16 * 6 = 96 >= 95 printable ASCII chars (32..126)
        val slotW = gw + 2 // 1px transparent padding on each side to prevent bleeding
        val slotH = gh + 2
        val atlasW = atlasCols * slotW
        val atlasH = atlasRows * slotH

        val bmp = Bitmap.createBitmap(atlasW, atlasH, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.TRANSPARENT)
        val canvas = Canvas(bmp)
        val chArr = CharArray(1)

        for (code in 32..126) {
            val idx = code - 32
            val ax = (idx % atlasCols) * slotW
            val ay = (idx / atlasCols) * slotH
            chArr[0] = code.toChar()
            canvas.drawText(chArr, 0, 1, (ax + 1).toFloat(), (ay + 1).toFloat() + baseline, textPaint)

            atlasL[idx] = (ax + 1).toFloat()
            atlasT[idx] = (ay + 1).toFloat()
            atlasR[idx] = (ax + 1 + gw).toFloat()
            atlasB[idx] = (ay + 1 + gh).toFloat()
        }

        atlasBitmap?.recycle()
        atlasBitmap = bmp
        atlasPaint.shader = BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    }

    private fun startRenderThread() {
        val thread = Thread({
            val startTimeMs = SystemClock.elapsedRealtime()
            var fpsFrames = 0
            var fpsWindowStart = startTimeMs
            while (shouldRun && surfaceReady) {
                val frameStart = SystemClock.elapsedRealtime()
                val canvas = try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        holder.lockHardwareCanvas()
                    } else {
                        holder.lockCanvas()
                    }
                } catch (_: Throwable) {
                    try {
                        holder.lockCanvas()
                    } catch (_: Throwable) {
                        null
                    }
                }
                if (canvas != null) {
                    try {
                        renderFrame(canvas, startTimeMs)
                    } finally {
                        try {
                            holder.unlockCanvasAndPost(canvas)
                        } catch (_: Throwable) {
                        }
                    }
                }
                fpsFrames++
                val now = SystemClock.elapsedRealtime()
                if (now - fpsWindowStart >= 3000L) {
                    val fps = fpsFrames * 1000f / (now - fpsWindowStart).coerceAtLeast(1L)
                    Log.d(
                        "AsciiDreamFPS",
                        String.format(Locale.US, "FPS: %.1f (native %dx%d, grid %dx%d)", fps, surfaceWidth, surfaceHeight, cols, rows)
                    )
                    fpsFrames = 0
                    fpsWindowStart = now
                }
                val elapsed = now - frameStart
                val sleepMs = frameIntervalMs - elapsed
                if (sleepMs > 2L) {
                    try {
                        Thread.sleep(sleepMs)
                    } catch (_: InterruptedException) {
                        break
                    }
                }
            }
        }, "AsciiDreamRender")
        renderThread = thread
        thread.start()
    }

    private fun stopRenderThread() {
        val thread = renderThread ?: return
        renderThread = null
        thread.interrupt()
        try {
            thread.join(350L)
        } catch (_: InterruptedException) {
        }
    }

    private fun flushChunk(canvas: Canvas, count: Int) {
        if (count <= 0) return
        canvas.drawVertices(
            Canvas.VertexMode.TRIANGLES,
            count * 8, verts, 0,
            texs, 0,
            vColors, 0,
            indices, 0, count * 6,
            atlasPaint
        )
    }

    private fun renderFrame(canvas: Canvas, startTimeMs: Long) {
        val curSettings = settings
        synchronized(bufferLock) {
            if (atlasBitmap == null || surfaceWidth <= 0 || surfaceHeight <= 0 || cols <= 0 || rows <= 0 || scenes.isEmpty()) {
                canvas.drawColor(Color.BLACK)
                return
            }

            canvas.drawColor(Color.BLACK)

            val elapsedSec = ((SystemClock.elapsedRealtime() - startTimeMs) / 1000.0) * curSettings.speed
            val sceneDur = curSettings.sceneDurationSec.toDouble().coerceAtLeast(15.0)
            val transDur = curSettings.transitionDurationSec.toDouble().coerceIn(2.0, sceneDur * 0.45)

            val cyclePos = elapsedSec / sceneDur
            val totalStep = kotlin.math.floor(cyclePos).toInt()
            val n = scenes.size
            val cycleIdx = totalStep / n
            val posInDeck = totalStep % n

            if (currentCycleIndex == -1) {
                currentCycleIndex = cycleIdx
                currentOrder = shuffleDeck(-1)
                nextOrder = shuffleDeck(currentOrder[n - 1])
            } else if (cycleIdx != currentCycleIndex) {
                currentCycleIndex = cycleIdx
                currentOrder = nextOrder
                nextOrder = shuffleDeck(currentOrder[n - 1])
            }

            val sceneIdx = currentOrder[posInDeck]
            val nextIdx = if (posInDeck + 1 < n) currentOrder[posInDeck + 1] else nextOrder[0]
            val timeInScene = elapsedSec % sceneDur

            val transitionStart = sceneDur - transDur
            val isTransitioning = timeInScene >= transitionStart
            val baseBlend = if (isTransitioning) {
                ((timeInScene - transitionStart) / transDur).toFloat().coerceIn(0f, 1f)
            } else {
                0f
            }

            val sceneA = scenes[sceneIdx]
            val sceneB = scenes[nextIdx]

            sceneA.prepareFrame(cols, rows, elapsedSec)
            if (isTransitioning) {
                sceneB.prepareFrame(cols, rows, elapsedSec)
            }

            val brightness = curSettings.brightness
            val gw = glyphW.toFloat()
            val gh = glyphH.toFloat()
            var spriteInChunk = 0

            for (r in 0 until rows) {
                val y0 = (startOffsetY + r * glyphH).toFloat()
                val y1 = y0 + gh
                for (c in 0 until cols) {
                    sceneA.sampleCell(c, r, cols, rows, elapsedSec, sampleA)

                    var intensity: Float
                    var cr: Int
                    var cg: Int
                    var cb: Int
                    var ch: Char

                    if (!isTransitioning) {
                        intensity = sampleA.intensity
                        if (intensity <= 0.03f) continue
                        cr = sampleA.r
                        cg = sampleA.g
                        cb = sampleA.b
                        ch = if (sampleA.charHint != '\u0000') {
                            sampleA.charHint
                        } else {
                            AsciiMath.charFromRamp(intensity)
                        }
                    } else {
                        sceneB.sampleCell(c, r, cols, rows, elapsedSec, sampleB)

                        val waveOffset = (c.toFloat() / cols) * 0.28f +
                            (r.toFloat() / rows) * 0.14f +
                            0.06f * sin(c * 0.15 + r * 0.12).toFloat() +
                            0.04f * cos(r * 0.21).toFloat()
                        val localT = AsciiMath.smoothstep(
                            ((baseBlend * 1.48f) - waveOffset).coerceIn(0f, 1f)
                        )

                        intensity = AsciiMath.lerp(sampleA.intensity, sampleB.intensity, localT)
                        if (intensity <= 0.03f) continue

                        cr = AsciiMath.lerp(sampleA.r.toFloat(), sampleB.r.toFloat(), localT).toInt()
                        cg = AsciiMath.lerp(sampleA.g.toFloat(), sampleB.g.toFloat(), localT).toInt()
                        cb = AsciiMath.lerp(sampleA.b.toFloat(), sampleB.b.toFloat(), localT).toInt()

                        ch = when {
                            localT < 0.22f && sampleA.charHint != '\u0000' -> sampleA.charHint
                            localT > 0.78f && sampleB.charHint != '\u0000' -> sampleB.charHint
                            else -> AsciiMath.charFromRamp(intensity)
                        }
                    }

                    if (ch == ' ') continue
                    val maskIdx = ch.code - 32
                    if (maskIdx !in 0 until 95) continue

                    val lutIdx = (intensity * 255f).toInt().coerceIn(0, 255)
                    val alpha = (gammaLut[lutIdx] * brightness).toInt().coerceIn(0, 255)
                    if (alpha < 10) continue

                    val x0 = (startOffsetX + c * glyphW).toFloat()
                    val x1 = x0 + gw
                    val u0 = atlasL[maskIdx]
                    val v0 = atlasT[maskIdx]
                    val u1 = atlasR[maskIdx]
                    val v1 = atlasB[maskIdx]
                    val colInt = (alpha shl 24) or (cr shl 16) or (cg shl 8) or cb

                    val vo = spriteInChunk * 8
                    val co = spriteInChunk * 4

                    // TL, TR, BR, BL
                    verts[vo] = x0; verts[vo + 1] = y0
                    verts[vo + 2] = x1; verts[vo + 3] = y0
                    verts[vo + 4] = x1; verts[vo + 5] = y1
                    verts[vo + 6] = x0; verts[vo + 7] = y1

                    texs[vo] = u0; texs[vo + 1] = v0
                    texs[vo + 2] = u1; texs[vo + 3] = v0
                    texs[vo + 4] = u1; texs[vo + 5] = v1
                    texs[vo + 6] = u0; texs[vo + 7] = v1

                    vColors[co] = colInt
                    vColors[co + 1] = colInt
                    vColors[co + 2] = colInt
                    vColors[co + 3] = colInt

                    spriteInChunk++
                    if (spriteInChunk == chunkMaxSprites) {
                        flushChunk(canvas, spriteInChunk)
                        spriteInChunk = 0
                    }
                }
            }

            if (spriteInChunk > 0) {
                flushChunk(canvas, spriteInChunk)
            }

            if (curSettings.showClock) {
                drawSubtleClock(canvas, surfaceWidth, surfaceHeight, curSettings)
            }
        }
    }

    private fun drawSubtleClock(canvas: Canvas, w: Int, h: Int, curSettings: DreamSettings) {
        val nowMs = System.currentTimeMillis()
        dateObj.time = nowMs
        val timeText = timeFormat.format(dateObj)
        val dateText = dateFormat.format(dateObj)

        val scale = curSettings.clockScale / 100f
        clockPaint.textSize = (h * 0.052f * scale).coerceIn(20f, 340f)
        datePaint.textSize = (h * 0.020f * scale).coerceIn(12f, 130f)

        val align = when {
            curSettings.clockPosX <= 33 -> Paint.Align.LEFT
            curSettings.clockPosX >= 67 -> Paint.Align.RIGHT
            else -> Paint.Align.CENTER
        }
        clockPaint.textAlign = align
        datePaint.textAlign = align

        val minuteBucket = (nowMs / 60_000L).toInt()
        val shiftX = ((minuteBucket % 7) - 3) * 3f
        val shiftY = (((minuteBucket / 7) % 5) - 2) * 3f

        val brightness = curSettings.brightness
        val clockAlpha = (225f * brightness).toInt().coerceIn(90, 250)
        val dateAlpha = (165f * brightness).toInt().coerceIn(65, 200)
        clockPaint.color = Color.argb(clockAlpha, 240, 244, 248)
        datePaint.color = Color.argb(dateAlpha, 180, 192, 208)

        val x = w * (curSettings.clockPosX / 100f) + shiftX
        val yClock = h * (curSettings.clockPosY / 100f) + shiftY
        val yDate = yClock + datePaint.textSize * 1.45f

        val blockW = maxOf(clockPaint.measureText(timeText), datePaint.measureText(dateText))
        val cx = when (align) {
            Paint.Align.LEFT -> x + blockW * 0.5f
            Paint.Align.RIGHT -> x - blockW * 0.5f
            else -> x
        }
        val cy = yClock - clockPaint.textSize * 0.25f + datePaint.textSize * 0.55f
        val radius = maxOf(blockW * 0.95f, clockPaint.textSize * 2.1f).coerceAtLeast(40f)
        if (cx != cachedShadowCx || cy != cachedShadowCy || radius != cachedShadowRadius) {
            cachedShadowCx = cx
            cachedShadowCy = cy
            cachedShadowRadius = radius
            clockBackdropPaint.shader = RadialGradient(
                cx, cy, radius,
                intArrayOf(
                    Color.argb(190, 0, 0, 0),
                    Color.argb(120, 0, 0, 0),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.save()
        canvas.scale(1.25f, 0.85f, cx, cy)
        canvas.drawCircle(cx, cy, radius, clockBackdropPaint)
        canvas.restore()

        canvas.drawText(timeText, x, yClock, clockPaint)
        canvas.drawText(dateText, x, yDate, datePaint)
    }
}
