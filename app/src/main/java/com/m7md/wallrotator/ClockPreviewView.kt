package com.m7md.wallrotator

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import kotlin.math.max

/** معاينة حية لشاشة القفل: الصورة + الساعة بنفس رسمة الخلفية الحية بالظبط */
class ClockPreviewView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    var config: ClockConfig = Prefs(context).clock()
        set(v) { field = v; invalidate() }

    private var bg: Bitmap? = null
    private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = 0x66D4AF37; strokeWidth = 2f * resources.displayMetrics.density
    }
    private val clip = Path()
    private val rect = RectF()
    private val m = Matrix()
    private val tick = Runnable { invalidate() }

    fun setBackgroundBitmap(b: Bitmap?) {
        bg = b
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width; val h = height
        if (w == 0 || h == 0) return
        val r = w * 0.09f
        rect.set(0f, 0f, w.toFloat(), h.toFloat())
        clip.reset(); clip.addRoundRect(rect, r, r, Path.Direction.CW)
        val save = canvas.save()
        canvas.clipPath(clip)

        val b = bg
        if (b != null) {
            val s = max(w.toFloat() / b.width, h.toFloat() / b.height)
            m.setScale(s, s)
            m.postTranslate((w - b.width * s) / 2f, (h - b.height * s) / 2f)
            canvas.drawBitmap(b, m, bmpPaint)
        } else {
            fill.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(Color.parseColor("#2A2410"), Color.parseColor("#0B0B0D"), Color.parseColor("#14141A")),
                null, Shader.TileMode.CLAMP)
            canvas.drawRect(rect, fill)
        }
        ClockRenderer.draw(canvas, context, w, h, config, System.currentTimeMillis())
        canvas.restoreToCount(save)
        rect.inset(border.strokeWidth / 2, border.strokeWidth / 2)
        canvas.drawRoundRect(rect, r, r, border)

        removeCallbacks(tick)
        if (isAttachedToWindow) {
            val now = System.currentTimeMillis()
            postDelayed(tick, if (ClockRenderer.needsSeconds(config)) 1000 - now % 1000 + 10 else 60_000 - now % 60_000 + 10)
        }
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(tick)
        super.onDetachedFromWindow()
    }
}
