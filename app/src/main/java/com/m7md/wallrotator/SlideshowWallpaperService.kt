package com.m7md.wallrotator

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.Choreographer
import android.view.SurfaceHolder
import androidx.core.content.ContextCompat

/**
 * الوضع الناعم: خلفية حية بترسم الصور بنفسها، فبنقدر نعمل:
 *  - Fade ناعم بين الصور
 *  - صورة مختلفة لشاشة القفل والرئيسية مع Fade وقت فتح القفل
 *  - ساعة قفل مرسومة بالشكل والخط واللون اللي تختاره
 */
class SlideshowWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = SlideEngine()

    inner class SlideEngine : Engine(), SharedPreferences.OnSharedPreferenceChangeListener {

        private val ctx: Context get() = this@SlideshowWallpaperService
        private val main = Handler(Looper.getMainLooper())
        private val worker = HandlerThread("wall-decode").apply { start() }
        private val bg = Handler(worker.looper)
        private val p = Prefs(this@SlideshowWallpaperService)
        private val km = getSystemService(KeyguardManager::class.java)

        private var w = 0
        private var h = 0
        private var visible = false
        private var locked = false
        private var cfg = p.clock()

        // ── حالة الرسم ──
        private val cache = LinkedHashMap<String, Bitmap>()
        private val loading = HashSet<String>()
        private var shownKey: String? = null
        private var fromKey: String? = null
        private var fading = false
        private var fadeStart = 0L
        private var fadeDur = 900L
        private var clockFrom = 0f
        private var clockTo = 0f
        private var clockAlpha = 0f
        private var fadeOnVisible = false

        private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

        private val frameCb = Choreographer.FrameCallback { drawFrame() }
        private val tick = Runnable { drawFrame() }
        private val timer = Runnable { onTimer() }

        private val screenReceiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                when (i.action) {
                    Intent.ACTION_SCREEN_OFF -> {
                        locked = true
                        showTarget(animated = false) // نجهّز صورة القفل قبل ما الشاشة تنور
                    }
                    Intent.ACTION_SCREEN_ON -> {
                        locked = km?.isKeyguardLocked ?: locked
                        showTarget(animated = false)
                    }
                    Intent.ACTION_USER_PRESENT -> {
                        locked = false
                        showTarget(animated = true) // Fade من صورة القفل للرئيسية
                    }
                }
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(false)
            locked = km?.isKeyguardLocked ?: false
            p.sp.registerOnSharedPreferenceChangeListener(this)
            val f = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            ContextCompat.registerReceiver(ctx, screenReceiver, f, ContextCompat.RECEIVER_EXPORTED)
            scheduleTimer()
        }

        override fun onDestroy() {
            p.sp.unregisterOnSharedPreferenceChangeListener(this)
            runCatching { ctx.unregisterReceiver(screenReceiver) }
            stopCallbacks()
            main.removeCallbacks(timer)
            worker.quitSafely()
            cache.clear()
            super.onDestroy()
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            if (width != w || height != h) {
                w = width; h = height
                cache.clear(); loading.clear()
                shownKey = null; fading = false
            }
            showTarget(animated = false)
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visible = false
            stopCallbacks()
            super.onSurfaceDestroyed(holder)
        }

        override fun onVisibilityChanged(v: Boolean) {
            visible = v
            if (v) {
                km?.let { locked = it.isKeyguardLocked }
                if (isDue()) advance()
                else {
                    showTarget(animated = fadeOnVisible)
                    fadeOnVisible = false
                }
            } else {
                stopCallbacks()
                if (fading) finishFade()
            }
        }

        // ───────────────────────── التوقيت ─────────────────────────

        private fun canRotate() = !isPreview && p.running && p.liveMode

        private fun isDue(): Boolean {
            if (!canRotate()) return false
            val next = p.nextChange
            return next > 0 && System.currentTimeMillis() >= next - 500
        }

        private fun scheduleTimer() {
            main.removeCallbacks(timer)
            if (!canRotate()) return
            val now = System.currentTimeMillis()
            val interval = p.intervalMinutes * 60_000L
            var next = p.nextChange
            if (next <= 0 || next > now + interval) {
                next = now + interval
                p.nextChange = next
            }
            main.postDelayed(timer, (next - now).coerceAtLeast(500L))
        }

        private fun onTimer() {
            if (isDue()) advance() else scheduleTimer()
        }

        private fun advance() {
            if (!canRotate()) return
            p.nextChange = System.currentTimeMillis() + p.intervalMinutes * 60_000L
            Rotation.advanceAll(ctx)
            scheduleTimer()
            if (visible) showTarget(animated = true) else fadeOnVisible = true
        }

        // ───────────────────────── الإعدادات ─────────────────────────

        override fun onSharedPreferenceChanged(sp: SharedPreferences?, key: String?) {
            val k = key ?: return
            when {
                k == "force" -> {
                    if (canRotate()) advance()
                }
                k == "running" || k == "interval" || k == "live" -> scheduleTimer()
                k.startsWith("clk_") -> {
                    cfg = p.clock()
                    drawFrame()
                }
                k == "sync" || k.startsWith("order_") || k.startsWith("last_") ->
                    main.post { showTarget(animated = true) }
            }
        }

        // ───────────────────────── الصور ─────────────────────────

        private fun activeSet(): String = when {
            p.syncMode -> ImageStore.SYNC
            locked || isPreview -> ImageStore.LOCK
            else -> ImageStore.HOME
        }

        private fun clockTarget(): Float = if (locked || isPreview) 1f else 0f

        private fun showTarget(animated: Boolean) {
            if (w == 0 || h == 0) return
            val set = activeSet()
            val id = Rotation.current(ctx, set)
            val key = id?.let { "$set/$it" }
            val target = clockTarget()

            if (fading && key == shownKey && clockTo == target) return // رايحين لها أصلًا
            if (key != null && !cache.containsKey(key)) {
                load(set, id, key) { showTarget(animated) }
                return
            }
            if (key == shownKey && !fading) {
                if (clockAlpha != target && animated && visible) startFade(shownKey, key, target)
                else { clockAlpha = target; drawFrame() }
                return
            }
            if (animated && visible && shownKey != null) startFade(shownKey, key, target)
            else {
                if (fading) finishFade()
                shownKey = key
                clockAlpha = target
                trim()
                drawFrame()
            }
        }

        private fun startFade(from: String?, to: String?, clockTargetAlpha: Float) {
            fromKey = if (fading) shownKey else from
            shownKey = to
            clockFrom = clockAlpha
            clockTo = clockTargetAlpha
            fadeDur = p.fadeMs.toLong().coerceIn(150L, 4000L)
            fadeStart = SystemClock.uptimeMillis()
            fading = true
            drawFrame()
        }

        private fun finishFade() {
            fading = false
            fromKey = null
            clockAlpha = clockTo
            trim()
        }

        private fun load(set: String, id: String, key: String, then: () -> Unit) {
            if (!loading.add(key)) return
            val tw = w; val th = h
            bg.post {
                val bmp = runCatching {
                    BitmapUtils.loadCropped(ImageStore.imageFile(ctx, set, id), tw, th)
                }.getOrNull()
                main.post {
                    loading.remove(key)
                    if (bmp != null && tw == w && th == h) {
                        cache[key] = bmp
                        then()
                    }
                }
            }
        }

        /** نحتفظ بأقل عدد صور في الذاكرة */
        private fun trim() {
            val keep = setOfNotNull(shownKey, fromKey)
            val extra = cache.keys.filter { it !in keep }
            val drop = extra.size - 1 // نسيب صورة واحدة زيادة جاهزة
            if (drop > 0) extra.take(drop).forEach { cache.remove(it) }
        }

        // ───────────────────────── الرسم ─────────────────────────

        private fun stopCallbacks() {
            main.removeCallbacks(tick)
            Choreographer.getInstance().removeFrameCallback(frameCb)
        }

        private fun drawFrame() {
            if (!visible || w == 0 || h == 0) return
            main.removeCallbacks(tick)
            val holder = surfaceHolder
            val now = System.currentTimeMillis()

            var t = 1f
            if (fading) {
                t = ((SystemClock.uptimeMillis() - fadeStart).toFloat() / fadeDur).coerceIn(0f, 1f)
                t = t * t * (3f - 2f * t) // smoothstep — بداية ونهاية ناعمة
            }

            val canvas: Canvas? = try {
                if (Build.VERSION.SDK_INT >= 26) holder.lockHardwareCanvas() else holder.lockCanvas()
            } catch (_: Throwable) {
                runCatching { holder.lockCanvas() }.getOrNull()
            }
            if (canvas != null) {
                try {
                    canvas.drawColor(Color.BLACK)
                    val toBmp = shownKey?.let { cache[it] }
                    if (fading) {
                        fromKey?.let { cache[it] }?.let {
                            bmpPaint.alpha = 255
                            canvas.drawBitmap(it, 0f, 0f, bmpPaint)
                        }
                        toBmp?.let {
                            bmpPaint.alpha = (t * 255).toInt()
                            canvas.drawBitmap(it, 0f, 0f, bmpPaint)
                        }
                        bmpPaint.alpha = 255
                    } else {
                        toBmp?.let { canvas.drawBitmap(it, 0f, 0f, bmpPaint) }
                    }
                    val ca = if (fading) clockFrom + (clockTo - clockFrom) * t else clockAlpha
                    if (ca > 0.01f && (cfg.layout != ClockConfig.NONE || cfg.neon)) {
                        ClockRenderer.draw(canvas, ctx, w, h, cfg, now, ca)
                    }
                } finally {
                    runCatching { holder.unlockCanvasAndPost(canvas) }
                }
            }

            if (fading) {
                if (t >= 1f) finishFade()
                else {
                    Choreographer.getInstance().postFrameCallback(frameCb)
                    return
                }
            }
            // تحديث الساعة: كل ثانية أو أول كل دقيقة
            if (clockAlpha > 0.01f && cfg.layout != ClockConfig.NONE) {
                val delay = if (ClockRenderer.needsSeconds(cfg)) 1000 - now % 1000
                else 60_000 - now % 60_000
                main.postDelayed(tick, delay + 15)
            }
        }
    }
}
