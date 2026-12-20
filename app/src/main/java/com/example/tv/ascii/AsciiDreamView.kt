package com.example.tv.ascii

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.AttributeSet
import android.util.Log
import android.view.View
import android.widget.FrameLayout
import com.example.tv.ascii.scenes.AuroraFlowScene
import com.example.tv.ascii.scenes.BeachSunsetScene
import com.example.tv.ascii.scenes.KoiScene
import com.example.tv.ascii.scenes.NightHarborScene
import com.example.tv.ascii.scenes.PhotoAsciiScene
import com.example.tv.ascii.scenes.PineCanopyScene
import com.example.tv.ascii.scenes.SnowlightScene
import com.example.tv.ascii.scenes.WavesScene
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Native full-resolution (1920x1080) OpenGL ES 2.0 ASCII Dream container:
 * - Bottom layer: GLSurfaceView running a 192x67 (1:1 pixel-aligned) GPU fragment shader
 *   fed by a tiny ~50 KB grid texture per frame -> smooth 50-60 FPS on TV hardware.
 * - Top layer: lightweight ClockOverlayView rendering crisp native 1080p outfit.ttf
 *   clock & date with a soft radial dark backdrop, redrawn only when time/settings change.
 */
class AsciiDreamView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    @Volatile
    private var settings = DreamPreferences.load(context)

    private val glView: GLSurfaceView
    private val renderer: AsciiGlRenderer
    private val clockOverlay: ClockOverlayView
    private val mainHandler = Handler(Looper.getMainLooper())

    private val clockTickRunnable = object : Runnable {
        override fun run() {
            clockOverlay.invalidate()
            mainHandler.postDelayed(this, 10_000L)
        }
    }

    init {
        setBackgroundColor(Color.BLACK)

        renderer = AsciiGlRenderer(context)
        glView = GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
        addView(
            glView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        )

        clockOverlay = ClockOverlayView(context)
        addView(
            clockOverlay,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        )
    }

    fun reloadSettings() {
        settings = DreamPreferences.load(context)
        renderer.settings = settings
        clockOverlay.settings = settings
        clockOverlay.postInvalidate()
    }

    fun setLiveSettings(newSettings: DreamSettings) {
        settings = newSettings
        renderer.settings = newSettings
        clockOverlay.settings = newSettings
        clockOverlay.postInvalidate()
    }

    fun startAnimation() {
        val introSource = IntroSnapshotHolder.consumeIntroSource(context)
        renderer.prepareIntro(introSource)
        glView.onResume()
        clockOverlay.animate().cancel()
        if (introSource != null) {
            clockOverlay.alpha = 0f
            clockOverlay.animate()
                .alpha(1f)
                .setStartDelay(5600L)
                .setDuration(1800L)
                .start()
        } else {
            clockOverlay.alpha = 1f
        }
        mainHandler.removeCallbacks(clockTickRunnable)
        mainHandler.post(clockTickRunnable)
    }

    fun revealClockImmediately() {
        clockOverlay.animate().cancel()
        clockOverlay.alpha = 1f
    }

    fun stopAnimation() {
        clockOverlay.animate().cancel()
        mainHandler.removeCallbacks(clockTickRunnable)
        glView.onPause()
    }

    override fun onDetachedFromWindow() {
        mainHandler.removeCallbacks(clockTickRunnable)
        super.onDetachedFromWindow()
    }

    // ---------------- CLOCK OVERLAY VIEW (Native 1080p Crisp Typo) ----------------

    private class ClockOverlayView(context: Context) : View(context) {
        @Volatile
        var settings: DreamSettings = DreamPreferences.load(context)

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

        private val backdropPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var cachedCx = -1f
        private var cachedCy = -1f
        private var cachedRadius = -1f

        private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
        private val dateFormat = SimpleDateFormat("EEE, d. MMM", Locale.GERMAN)
        private val dateObj = Date()

        override fun onDraw(canvas: Canvas) {
            val cur = settings
            if (!cur.showClock) return
            val w = width
            val h = height
            if (w <= 0 || h <= 0) return

            val nowMs = System.currentTimeMillis()
            dateObj.time = nowMs
            val timeText = timeFormat.format(dateObj)
            val dateText = dateFormat.format(dateObj)

            val scale = cur.clockScale / 100f
            clockPaint.textSize = (h * 0.052f * scale).coerceIn(20f, 340f)
            datePaint.textSize = (h * 0.020f * scale).coerceIn(12f, 130f)

            val align = when {
                cur.clockPosX <= 33 -> Paint.Align.LEFT
                cur.clockPosX >= 67 -> Paint.Align.RIGHT
                else -> Paint.Align.CENTER
            }
            clockPaint.textAlign = align
            datePaint.textAlign = align

            val minuteBucket = (nowMs / 60_000L).toInt()
            val shiftX = ((minuteBucket % 7) - 3) * 3f
            val shiftY = (((minuteBucket / 7) % 5) - 2) * 3f

            val brightness = cur.brightness
            val clockAlpha = (225f * brightness).toInt().coerceIn(90, 250)
            val dateAlpha = (165f * brightness).toInt().coerceIn(65, 200)
            clockPaint.color = Color.argb(clockAlpha, 240, 244, 248)
            datePaint.color = Color.argb(dateAlpha, 180, 192, 208)

            val x = w * (cur.clockPosX / 100f) + shiftX
            val yClock = h * (cur.clockPosY / 100f) + shiftY
            val yDate = yClock + datePaint.textSize * 1.45f

            val blockW = maxOf(clockPaint.measureText(timeText), datePaint.measureText(dateText))
            val cx = when (align) {
                Paint.Align.LEFT -> x + blockW * 0.5f
                Paint.Align.RIGHT -> x - blockW * 0.5f
                else -> x
            }
            val cy = yClock - clockPaint.textSize * 0.25f + datePaint.textSize * 0.55f
            val radius = maxOf(blockW * 0.95f, clockPaint.textSize * 2.1f).coerceAtLeast(40f)
            if (cx != cachedCx || cy != cachedCy || radius != cachedRadius) {
                cachedCx = cx
                cachedCy = cy
                cachedRadius = radius
                backdropPaint.shader = RadialGradient(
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
            canvas.drawCircle(cx, cy, radius, backdropPaint)
            canvas.restore()

            canvas.drawText(timeText, x, yClock, clockPaint)
            canvas.drawText(dateText, x, yDate, datePaint)
        }
    }

    // ---------------- OPENGL ES 2.0 ASCII RENDERER ----------------

    private class AsciiGlRenderer(context: Context) : GLSurfaceView.Renderer {

        private val scenes: List<AsciiScene> = listOf(
            WavesScene(),
            KoiScene(),
            BeachSunsetScene(),
            SnowlightScene(),
            AuroraFlowScene(),
            NightHarborScene(),
            PineCanopyScene(),
            PhotoAsciiScene(context, "ascii_photos/sakura_photo.jpg", "photo_sakura", "Kirschblüte", PhotoAsciiScene.MotionStyle.PETALS),
            PhotoAsciiScene(context, "ascii_photos/snow_peaks.jpg", "photo_peaks", "Schneegipfel", PhotoAsciiScene.MotionStyle.SNOW_MIST),
            PhotoAsciiScene(context, "ascii_photos/misty_lake_forest.jpg", "photo_lake_forest", "Nebelsee & Wald", PhotoAsciiScene.MotionStyle.WATER_MIST),
            PhotoAsciiScene(context, "ascii_photos/green_forest.jpg", "photo_forest", "Grüner Wald", PhotoAsciiScene.MotionStyle.FIREFLIES_WIND),
            PhotoAsciiScene(context, "ascii_photos/landscape_1.jpg", "photo_land_1", "Landschaft I", PhotoAsciiScene.MotionStyle.MIST_DRIFT),
            PhotoAsciiScene(context, "ascii_photos/landscape_2.jpg", "photo_land_2", "Landschaft II", PhotoAsciiScene.MotionStyle.MIST_DRIFT),
            PhotoAsciiScene(context, "ascii_photos/landscape_3.jpg", "photo_land_3", "Landschaft III", PhotoAsciiScene.MotionStyle.MIST_DRIFT),
            PhotoAsciiScene(context, "ascii_photos/landscape_4.jpg", "photo_land_4", "Landschaft IV", PhotoAsciiScene.MotionStyle.MIST_DRIFT),
            PhotoAsciiScene(context, "ascii_photos/evening_rocks.jpg", "photo_rocks", "Abendfelsen", PhotoAsciiScene.MotionStyle.MIST_DRIFT),
            PhotoAsciiScene(context, "ascii_photos/landscape_5.jpg", "photo_land_5", "Stadt bei Nacht", PhotoAsciiScene.MotionStyle.CITY_NIGHT),
            PhotoAsciiScene(context, "ascii_photos/alpine_lake.jpg", "photo_alpine_lake", "Bergsee & Gipfel", PhotoAsciiScene.MotionStyle.WATER_MIST)
        )

        @Volatile
        var settings: DreamSettings = DreamPreferences.load(context)

        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
            color = Color.WHITE
            isSubpixelText = true
            hinting = Paint.HINTING_ON
        }

        private val gammaLut = IntArray(256) { i ->
            val norm = i / 255.0
            val lifted = norm.pow(0.58).toFloat()
            ((0.14f + 0.86f * lifted) * 255f * 1.18f).toInt().coerceIn(0, 300)
        }

        private val sampleA = CellSample()
        private val sampleB = CellSample()

        private val rng = Random(System.nanoTime())
        private var currentCycleIndex = -1
        private var currentOrder = IntArray(scenes.size) { it }
        private var nextOrder = IntArray(scenes.size) { it }

        private var screenW = 1920
        private var screenH = 1080
        private var glyphW = 10
        private var glyphH = 16
        private var cols = 192
        private var rows = 67
        private var startOffsetX = 0f
        private var startOffsetY = 0f

        private var programId = 0
        private var aPosLoc = 0
        private var aTexLoc = 0
        private var uGridTexLoc = 0
        private var uAtlasTexLoc = 0
        private var uIntroTexLoc = 0
        private var uGridSizeLoc = 0
        private var uScreenOffsetLoc = 0
        private var uGridScaleLoc = 0
        private var uIntroBgAlphaLoc = 0

        private var gridTexId = 0
        private var atlasTexId = 0
        private var introTexId = 0
        private var gridBuffer: ByteBuffer = ByteBuffer.allocateDirect(4)
        private var gridBytes: ByteArray = ByteArray(4)

        // Thread-safe 2-stage intro state
        private val introLock = Any()
        private var pendingIntroSource: IntroSnapshotHolder.IntroSource? = null
        private var introActive = false
        private var sessionHadIntro = false
        private var introIsLiveScreen = false
        private var introUploaded = false
        private var introStartMs = 0L
        private var introGridCols = -1
        private var introGridRows = -1
        private var introR = IntArray(0)
        private var introG = IntArray(0)
        private var introB = IntArray(0)
        private var introLuma = FloatArray(0)
        private var introCharHints = CharArray(0)
        private var introIsNight = false
        private var introAppearAt = FloatArray(0)
        private val introCrystallizeSec = 6.00
        private val introTotalSec = 44.00 // recalculated dynamically per frame from sceneHoldSec + transDur

        private val quadBuffer: FloatBuffer = ByteBuffer
            .allocateDirect(16 * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                // Fullscreen quad: (x, y, u, v) with v=0 at top, v=1 at bottom
                put(floatArrayOf(
                    -1f,  1f, 0f, 0f,
                    -1f, -1f, 0f, 1f,
                     1f,  1f, 1f, 0f,
                     1f, -1f, 1f, 1f
                ))
                position(0)
            }

        private var startTimeMs = SystemClock.elapsedRealtime()
        private var fpsFrames = 0
        private var fpsWindowStart = startTimeMs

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

        fun prepareIntro(source: IntroSnapshotHolder.IntroSource?) {
            synchronized(introLock) {
                pendingIntroSource = source
                introActive = source != null
                sessionHadIntro = source != null
                introIsLiveScreen = source?.isLiveScreen ?: false
                introUploaded = false
                introStartMs = 0L
                introGridCols = -1
                introGridRows = -1
            }
        }

        private fun ensureIntroPreparedOnGlThread(nowMs: Long) {
            val source: IntroSnapshotHolder.IntroSource
            val needUpload: Boolean
            val needGrid: Boolean
            synchronized(introLock) {
                if (!introActive) return
                source = pendingIntroSource ?: return
                needUpload = !introUploaded
                needGrid = introGridCols != cols || introGridRows != rows
                if (!needUpload && !needGrid) return
            }

            val bmp = source.bitmap
            if (bmp.isRecycled) {
                synchronized(introLock) {
                    introActive = false
                    pendingIntroSource = null
                }
                return
            }

            if (needUpload && introTexId != 0) {
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, introTexId)
                GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
            }

            if (needGrid) {
                val cCount = cols.coerceAtLeast(1)
                val rCount = rows.coerceAtLeast(1)
                val conv = PhotoAsciiConverter.convert(bmp, cCount, rCount, architecturalNightMode = false)
                val n = cCount * rCount
                val outAppear = FloatArray(n)

                for (y in 0 until rCount) {
                    val rowOff = y * cCount
                    val ny = y.toDouble() / rCount
                    for (x in 0 until cCount) {
                        val i = rowOff + x
                        val nx = x.toDouble() / cCount
                        val edgeBoost = conv.edgeMag[i] * 1.4
                        val lumaPriority = (1.0 - conv.luma[i]) * 0.36
                        val noise = AsciiMath.hash2D(x, y, 733).toDouble() * 0.38
                        val radial = hypot((nx - 0.5) * 1.3, ny - 0.5) * 0.22
                        val rawOrder = (lumaPriority + noise + radial - edgeBoost * 0.26).coerceIn(0.0, 1.0)
                        outAppear[i] = (0.40 + rawOrder * 4.80).toFloat()
                    }
                }

                synchronized(introLock) {
                    introUploaded = true
                    introGridCols = cCount
                    introGridRows = rCount
                    introR = conv.r
                    introG = conv.g
                    introB = conv.b
                    introLuma = conv.luma
                    introCharHints = conv.charHints
                    introIsNight = conv.isNight
                    introAppearAt = outAppear
                    if (introStartMs == 0L) {
                        introStartMs = nowMs
                        startTimeMs = nowMs
                    }
                }
            } else if (needUpload) {
                synchronized(introLock) {
                    introUploaded = true
                    if (introStartMs == 0L) {
                        introStartMs = nowMs
                        startTimeMs = nowMs
                    }
                }
            }
        }

        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            GLES20.glClearColor(0f, 0f, 0f, 1f)
            GLES20.glDisable(GLES20.GL_DEPTH_TEST)
            GLES20.glDisable(GLES20.GL_BLEND)

            val vsSrc = """
                attribute vec2 aPos;
                attribute vec2 aTex;
                varying vec2 vTexCoord;
                void main() {
                    gl_Position = vec4(aPos, 0.0, 1.0);
                    vTexCoord = aTex;
                }
            """.trimIndent()

            val fsSrc = """
                precision mediump float;
                varying vec2 vTexCoord;
                uniform sampler2D uGridTex;
                uniform sampler2D uAtlasTex;
                uniform sampler2D uIntroTex;
                uniform vec2 uGridSize;
                uniform vec2 uScreenOffset;
                uniform vec2 uGridScale;
                uniform float uIntroBgAlpha;
                void main() {
                    vec3 bgCol = (uIntroBgAlpha > 0.001)
                        ? texture2D(uIntroTex, vTexCoord).rgb * uIntroBgAlpha
                        : vec3(0.0);
                    vec2 gridPos = (vTexCoord - uScreenOffset) / uGridScale;
                    if (gridPos.x < 0.0 || gridPos.x >= 1.0 || gridPos.y < 0.0 || gridPos.y >= 1.0) {
                        gl_FragColor = vec4(bgCol, 1.0);
                        return;
                    }
                    vec2 cellCoord = gridPos * uGridSize;
                    vec2 cellIdx = floor(cellCoord);
                    vec2 localUv = fract(cellCoord);
                    vec2 gridUv = (cellIdx + 0.5) / uGridSize;
                    vec4 cell = texture2D(uGridTex, gridUv);
                    float glyphIdx = floor(cell.a * 255.0 + 0.5);
                    if (glyphIdx > 94.5) {
                        gl_FragColor = vec4(bgCol, 1.0);
                        return;
                    }
                    float gx = mod(glyphIdx, 16.0);
                    float gy = floor(glyphIdx / 16.0);
                    vec2 atlasUv = vec2((gx + localUv.x) / 16.0, (gy + localUv.y) / 6.0);
                    float glyphAlpha = texture2D(uAtlasTex, atlasUv).a;
                    vec3 cellBg = bgCol * 0.22;
                    gl_FragColor = vec4(mix(cellBg, cell.rgb, glyphAlpha), 1.0);
                }
            """.trimIndent()

            val vs = compileShader(GLES20.GL_VERTEX_SHADER, vsSrc)
            val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fsSrc)
            programId = GLES20.glCreateProgram()
            GLES20.glAttachShader(programId, vs)
            GLES20.glAttachShader(programId, fs)
            GLES20.glLinkProgram(programId)

            aPosLoc = GLES20.glGetAttribLocation(programId, "aPos")
            aTexLoc = GLES20.glGetAttribLocation(programId, "aTex")
            uGridTexLoc = GLES20.glGetUniformLocation(programId, "uGridTex")
            uAtlasTexLoc = GLES20.glGetUniformLocation(programId, "uAtlasTex")
            uIntroTexLoc = GLES20.glGetUniformLocation(programId, "uIntroTex")
            uGridSizeLoc = GLES20.glGetUniformLocation(programId, "uGridSize")
            uScreenOffsetLoc = GLES20.glGetUniformLocation(programId, "uScreenOffset")
            uGridScaleLoc = GLES20.glGetUniformLocation(programId, "uGridScale")
            uIntroBgAlphaLoc = GLES20.glGetUniformLocation(programId, "uIntroBgAlpha")

            val textures = IntArray(3)
            GLES20.glGenTextures(3, textures, 0)
            gridTexId = textures[0]
            atlasTexId = textures[1]
            introTexId = textures[2]

            setupTexture(gridTexId)
            setupTexture(atlasTexId)
            setupLinearTexture(introTexId)
            val blackPx = ByteBuffer.allocateDirect(4).apply { put(0); put(0); put(0); put(255.toByte()); position(0) }
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, introTexId)
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, 1, 1, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, blackPx)

            synchronized(introLock) {
                introUploaded = false
            }

            startTimeMs = SystemClock.elapsedRealtime()
            fpsFrames = 0
            fpsWindowStart = startTimeMs
        }

        override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
            if (width <= 0 || height <= 0) return
            screenW = width
            screenH = height
            GLES20.glViewport(0, 0, width, height)

            val targetCols = 192
            val approxCellW = width.toFloat() / targetCols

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

            cols = (width / glyphW).coerceAtLeast(24)
            rows = (height / glyphH).coerceAtLeast(16)

            startOffsetX = ((width - cols * glyphW) * 0.5f).coerceAtLeast(0f)
            startOffsetY = ((height - rows * glyphH) * 0.5f).coerceAtLeast(0f)

            // Upload glyph atlas (16x6 grid, exact glyphW x glyphH slots)
            val atlasBmp = Bitmap.createBitmap(16 * glyphW, 6 * glyphH, Bitmap.Config.ARGB_8888)
            atlasBmp.eraseColor(Color.TRANSPARENT)
            val c = Canvas(atlasBmp)
            val chArr = CharArray(1)
            for (code in 32..126) {
                val idx = code - 32
                val ax = (idx % 16) * glyphW
                val ay = (idx / 16) * glyphH
                chArr[0] = code.toChar()
                c.drawText(chArr, 0, 1, ax.toFloat(), ay.toFloat() + baseline, textPaint)
            }
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, atlasTexId)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, atlasBmp, 0)
            atlasBmp.recycle()

            // Allocate grid texture & CPU byte buffer
            val totalBytes = cols * rows * 4
            gridBytes = ByteArray(totalBytes)
            gridBuffer = ByteBuffer.allocateDirect(totalBytes).order(ByteOrder.nativeOrder())

            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, gridTexId)
            GLES20.glTexImage2D(
                GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA,
                cols, rows, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null
            )
        }

        override fun onDrawFrame(gl: GL10?) {
            if (cols <= 0 || rows <= 0 || scenes.isEmpty() || programId == 0) {
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
                return
            }

            val curSettings = settings
            val nowMs = SystemClock.elapsedRealtime()
            ensureIntroPreparedOnGlThread(nowMs)

            val transDur = curSettings.transitionDurationSec.toDouble().coerceAtLeast(6.0)
            val minDwellSec = 30.0
            val sceneHoldSec = maxOf(minDwellSec, curSettings.sceneDurationSec.toDouble() - transDur)
            val introHoldEndSec = introCrystallizeSec + sceneHoldSec
            val introTotalEndSec = introHoldEndSec + transDur

            var runningIntro = false
            var introSec = introTotalEndSec
            var introBgAlpha = 0f
            var morphBase = 1f
            synchronized(introLock) {
                if (introActive && introStartMs > 0L && introLuma.size == cols * rows) {
                    introSec = (nowMs - introStartMs) / 1000.0
                    if (introSec < introTotalEndSec) {
                        runningIntro = true
                        introBgAlpha = if (introIsLiveScreen) {
                            (1.0 - AsciiMath.smoothstep(0.35, introCrystallizeSec, introSec)).pow(1.20).toFloat()
                        } else {
                            (AsciiMath.smoothstep(0.0, 0.70, introSec) *
                                (1.0 - AsciiMath.smoothstep(0.55, introCrystallizeSec, introSec)).pow(1.20) * 0.58).toFloat()
                        }
                        morphBase = ((introSec - introHoldEndSec) / transDur).coerceIn(0.0, 1.0).toFloat()
                    } else {
                        introActive = false
                        pendingIntroSource = null
                    }
                }
            }

            val wallSec = (nowMs - startTimeMs) / 1000.0
            val animSec = wallSec * curSettings.speed
            val postIntroWallSec = (wallSec - if (sessionHadIntro) introTotalEndSec else 0.0).coerceAtLeast(0.0)
            val sceneDur = sceneHoldSec + transDur

            val cyclePos = postIntroWallSec / sceneDur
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
            val timeInScene = postIntroWallSec % sceneDur

            val transitionStart = sceneHoldSec // ALWAYS >= 30.0 full wall-clock seconds!
            val isTransitioning = !runningIntro && timeInScene >= transitionStart
            val baseBlend = if (isTransitioning) {
                ((timeInScene - transitionStart) / transDur).toFloat().coerceIn(0f, 1f)
            } else {
                0f
            }

            val sceneA = scenes[sceneIdx]
            val sceneB = scenes[nextIdx]

            sceneA.prepareFrame(cols, rows, animSec)
            if (!runningIntro && isTransitioning) {
                sceneB.prepareFrame(cols, rows, animSec)
            }

            val brightness = curSettings.brightness
            val buf = gridBytes
            var ptr = 0
            val baseRamp = AsciiMath.DEFAULT_RAMP
            val rampMax = baseRamp.length - 1

            if (runningIntro) {
                val iR = introR
                val iG = introG
                val iB = introB
                val iL = introLuma
                val iCh = introCharHints
                val iAp = introAppearAt
                val isNightIntro = introIsNight
                val tAnim = animSec * 0.38
                for (r in 0 until rows) {
                    val rowOff = r * cols
                    val ny = r.toDouble() / rows
                    for (c in 0 until cols) {
                        val idx = rowOff + c
                        val nx = c.toDouble() / cols
                        val appearAt = iAp[idx]
                        if (introSec < appearAt && morphBase <= 0f) {
                            buf[ptr++] = 0; buf[ptr++] = 0; buf[ptr++] = 0; buf[ptr++] = 255.toByte()
                            continue
                        }

                        val cellAge = ((introSec - appearAt) / 0.65).coerceIn(0.0, 1.0).toFloat()
                        val shimmer = 0.94f + 0.06f * sin(tAnim * 0.9 + nx * 5.0 + ny * 3.5).toFloat()
                        var iInt = iL[idx] * (0.38f + 0.62f * cellAge) * shimmer
                        var r0 = iR[idx]
                        var g0 = iG[idx]
                        var b0 = iB[idx]
                        var iChar = if (cellAge < 0.45f && iCh[idx] != ' ') {
                            var rIdx = (iL[idx].coerceIn(0f, 1f) * rampMax + 0.5f).toInt().coerceIn(0, rampMax)
                            val sh = ((introSec * 8.0 + c * 3 + r * 5).toInt() % 3) - 1
                            rIdx = (rIdx + sh).coerceIn(1, rampMax)
                            baseRamp[rIdx]
                        } else {
                            iCh[idx]
                        }

                        // Subtle living atmosphere while holding the CleanFrame wallpaper ASCII scene
                        if (cellAge >= 0.85f) {
                            if (isNightIntro && ny < 0.45 && iInt <= 0.04f) {
                                val sHash = AsciiMath.hash2D(c, r, 719)
                                if (sHash > 0.986f) {
                                    val tw = 0.45 + 0.55 * AsciiMath.waveSin(tAnim * 1.6 + sHash * 38.0)
                                    iInt = (0.36 + 0.46 * tw).toFloat()
                                    r0 = 218; g0 = 232; b0 = 255
                                    iChar = if (sHash > 0.995f) '+' else '.'
                                }
                            } else if (!isNightIntro && ny in 0.25..0.72) {
                                val mist = AsciiMath.fastFbm(nx * 1.1 - tAnim * 0.015, ny * 1.9 + 0.5)
                                if (mist > 0.64) {
                                    val mBoost = (mist - 0.64) * 0.42
                                    r0 = (r0 + (214 - r0) * mBoost).toInt()
                                    g0 = (g0 + (224 - g0) * mBoost).toInt()
                                    b0 = (b0 + (236 - b0) * mBoost).toInt()
                                    iInt = AsciiMath.clamp01(iInt + (mBoost * 0.14).toFloat())
                                }
                            }
                        }

                        val intensity: Float
                        val cr: Int
                        val cg: Int
                        val cb: Int
                        val ch: Char

                        if (morphBase <= 0.001f) {
                            intensity = iInt
                            cr = r0; cg = g0; cb = b0
                            ch = iChar
                        } else {
                            sceneA.sampleCell(c, r, cols, rows, animSec, sampleA)
                            val waveOffset = (c.toFloat() / cols) * 0.28f +
                                (r.toFloat() / rows) * 0.14f +
                                0.06f * sin(c * 0.15 + r * 0.12).toFloat() +
                                0.04f * cos(r * 0.21).toFloat()
                            val localT = AsciiMath.smoothstep(
                                ((morphBase * 1.48f) - waveOffset).coerceIn(0f, 1f)
                            )
                            intensity = AsciiMath.lerp(iInt, sampleA.intensity, localT)
                            cr = AsciiMath.lerp(r0.toFloat(), sampleA.r.toFloat(), localT).toInt()
                            cg = AsciiMath.lerp(g0.toFloat(), sampleA.g.toFloat(), localT).toInt()
                            cb = AsciiMath.lerp(b0.toFloat(), sampleA.b.toFloat(), localT).toInt()
                            ch = when {
                                localT < 0.22f -> iChar
                                localT > 0.78f && sampleA.charHint != '\u0000' -> sampleA.charHint
                                else -> AsciiMath.charFromRamp(intensity)
                            }
                        }

                        if (intensity <= 0.03f) {
                            buf[ptr++] = 0; buf[ptr++] = 0; buf[ptr++] = 0; buf[ptr++] = 255.toByte()
                            continue
                        }
                        val maskIdx = ch.code - 32
                        if (ch == ' ' || maskIdx !in 0 until 95) {
                            buf[ptr++] = 0; buf[ptr++] = 0; buf[ptr++] = 0; buf[ptr++] = 255.toByte()
                            continue
                        }
                        val lutIdx = (intensity * 255f).toInt().coerceIn(0, 255)
                        val alpha = (gammaLut[lutIdx] * brightness).toInt().coerceIn(0, 255)
                        if (alpha < 10) {
                            buf[ptr++] = 0; buf[ptr++] = 0; buf[ptr++] = 0; buf[ptr++] = 255.toByte()
                            continue
                        }
                        buf[ptr++] = ((cr * alpha) ushr 8).toByte()
                        buf[ptr++] = ((cg * alpha) ushr 8).toByte()
                        buf[ptr++] = ((cb * alpha) ushr 8).toByte()
                        buf[ptr++] = maskIdx.toByte()
                    }
                }
            } else for (r in 0 until rows) {
                for (c in 0 until cols) {
                    sceneA.sampleCell(c, r, cols, rows, animSec, sampleA)

                    var intensity: Float
                    var cr: Int
                    var cg: Int
                    var cb: Int
                    var ch: Char

                    if (!isTransitioning) {
                        intensity = sampleA.intensity
                        if (intensity <= 0.03f) {
                            buf[ptr++] = 0; buf[ptr++] = 0; buf[ptr++] = 0; buf[ptr++] = 255.toByte()
                            continue
                        }
                        cr = sampleA.r
                        cg = sampleA.g
                        cb = sampleA.b
                        ch = if (sampleA.charHint != '\u0000') {
                            sampleA.charHint
                        } else {
                            AsciiMath.charFromRamp(intensity)
                        }
                    } else {
                        sceneB.sampleCell(c, r, cols, rows, animSec, sampleB)

                        val waveOffset = (c.toFloat() / cols) * 0.28f +
                            (r.toFloat() / rows) * 0.14f +
                            0.06f * sin(c * 0.15 + r * 0.12).toFloat() +
                            0.04f * cos(r * 0.21).toFloat()
                        val localT = AsciiMath.smoothstep(
                            ((baseBlend * 1.48f) - waveOffset).coerceIn(0f, 1f)
                        )

                        intensity = AsciiMath.lerp(sampleA.intensity, sampleB.intensity, localT)
                        if (intensity <= 0.03f) {
                            buf[ptr++] = 0; buf[ptr++] = 0; buf[ptr++] = 0; buf[ptr++] = 255.toByte()
                            continue
                        }

                        cr = AsciiMath.lerp(sampleA.r.toFloat(), sampleB.r.toFloat(), localT).toInt()
                        cg = AsciiMath.lerp(sampleA.g.toFloat(), sampleB.g.toFloat(), localT).toInt()
                        cb = AsciiMath.lerp(sampleA.b.toFloat(), sampleB.b.toFloat(), localT).toInt()

                        ch = when {
                            localT < 0.22f && sampleA.charHint != '\u0000' -> sampleA.charHint
                            localT > 0.78f && sampleB.charHint != '\u0000' -> sampleB.charHint
                            else -> AsciiMath.charFromRamp(intensity)
                        }
                    }

                    val maskIdx = ch.code - 32
                    if (ch == ' ' || maskIdx !in 0 until 95) {
                        buf[ptr++] = 0; buf[ptr++] = 0; buf[ptr++] = 0; buf[ptr++] = 255.toByte()
                        continue
                    }

                    val lutIdx = (intensity * 255f).toInt().coerceIn(0, 255)
                    val alpha = (gammaLut[lutIdx] * brightness).toInt().coerceIn(0, 255)
                    if (alpha < 10) {
                        buf[ptr++] = 0; buf[ptr++] = 0; buf[ptr++] = 0; buf[ptr++] = 255.toByte()
                        continue
                    }

                    buf[ptr++] = ((cr * alpha) ushr 8).toByte()
                    buf[ptr++] = ((cg * alpha) ushr 8).toByte()
                    buf[ptr++] = ((cb * alpha) ushr 8).toByte()
                    buf[ptr++] = maskIdx.toByte()
                }
            }

            gridBuffer.clear()
            gridBuffer.put(buf)
            gridBuffer.position(0)

            GLES20.glUseProgram(programId)

            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, gridTexId)
            GLES20.glTexSubImage2D(
                GLES20.GL_TEXTURE_2D, 0, 0, 0,
                cols, rows, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, gridBuffer
            )
            GLES20.glUniform1i(uGridTexLoc, 0)

            GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, atlasTexId)
            GLES20.glUniform1i(uAtlasTexLoc, 1)

            GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, introTexId)
            GLES20.glUniform1i(uIntroTexLoc, 2)

            GLES20.glUniform1f(uIntroBgAlphaLoc, introBgAlpha)
            GLES20.glUniform2f(uGridSizeLoc, cols.toFloat(), rows.toFloat())
            GLES20.glUniform2f(uScreenOffsetLoc, startOffsetX / screenW, startOffsetY / screenH)
            GLES20.glUniform2f(uGridScaleLoc, (cols * glyphW).toFloat() / screenW, (rows * glyphH).toFloat() / screenH)

            quadBuffer.position(0)
            GLES20.glEnableVertexAttribArray(aPosLoc)
            GLES20.glVertexAttribPointer(aPosLoc, 2, GLES20.GL_FLOAT, false, 16, quadBuffer)

            quadBuffer.position(2)
            GLES20.glEnableVertexAttribArray(aTexLoc)
            GLES20.glVertexAttribPointer(aTexLoc, 2, GLES20.GL_FLOAT, false, 16, quadBuffer)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

            fpsFrames++
            val endMs = SystemClock.elapsedRealtime()
            if (endMs - fpsWindowStart >= 3000L) {
                val fps = fpsFrames * 1000f / (endMs - fpsWindowStart).coerceAtLeast(1L)
                Log.d("AsciiDreamFPS", String.format(Locale.US, "GLES20 FPS: %.1f (%dx%d grid %dx%d)", fps, screenW, screenH, cols, rows))
                fpsFrames = 0
                fpsWindowStart = endMs
            }
        }

        private fun setupTexture(texId: Int) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        }

        private fun setupLinearTexture(texId: Int) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        }

        private fun compileShader(type: Int, src: String): Int {
            val shader = GLES20.glCreateShader(type)
            GLES20.glShaderSource(shader, src)
            GLES20.glCompileShader(shader)
            return shader
        }
    }
}
