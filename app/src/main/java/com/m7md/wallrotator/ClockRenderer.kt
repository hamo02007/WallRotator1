package com.m7md.wallrotator

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.Random
import java.util.TimeZone
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * بيرسم ساعة القفل على أي Canvas — نفس الكود بيتستخدم في الخلفية الحية وفي المعاينة.
 * كل المقاسات نسبة من عرض الشاشة (u = 1% من أصغر بُعد) علشان تظبط على أي جهاز.
 */
object ClockRenderer {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val clear = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    }
    private val bounds = Rect()
    private val rect = RectF()
    private val path = Path()
    private val sysMedium: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    private val arLocale = Locale("ar", "EG")
    private val fmtCache = HashMap<String, SimpleDateFormat>()

    /** الساعة محتاجة تتحدث كل ثانية؟ */
    fun needsSeconds(cfg: ClockConfig) = cfg.layout != ClockConfig.NONE && cfg.seconds

    fun draw(c: Canvas, ctx: Context, w: Int, h: Int, cfg: ClockConfig, now: Long, alpha: Float = 1f) {
        if (alpha <= 0.01f) return
        val layered = alpha < 0.99f
        val save = if (layered) c.saveLayerAlpha(0f, 0f, w.toFloat(), h.toFloat(), (alpha * 255).toInt())
        else c.save()

        val u = min(w, h) / 100f
        val s = cfg.sizePct / 100f
        val cx = w / 2f
        val top = h * cfg.posPct / 100f
        val cal = Calendar.getInstance().apply { timeInMillis = now }

        if (cfg.neon) neonFrame(c, w, h, u, cfg.accent)

        when (cfg.layout) {
            ClockConfig.H -> horizontal(c, ctx, cx, top, u, s, cfg, cal)
            ClockConfig.STACK -> stacked(c, ctx, cx, top, u, s, cfg, cal)
            ClockConfig.CLASSIC -> classic(c, ctx, cx, top, u, s, cfg, cal)
            ClockConfig.MINIMAL -> minimal(c, cx, top, u, s, cfg, cal)
            ClockConfig.CHRONO -> chrono(c, ctx, cx, top, u, s, cfg, cal)
            ClockConfig.LUXURY -> luxury(c, ctx, cx, top, u, s, cfg, cal)
            ClockConfig.DUAL -> dual(c, ctx, w, top, u, s, cfg, now)
        }
        c.restoreToCount(save)
    }

    // ───────────────────────── الأشكال الرقمية ─────────────────────────

    private fun horizontal(c: Canvas, ctx: Context, cx: Float, top: Float, u: Float, s: Float, cfg: ClockConfig, cal: Calendar) {
        val spec = ClockFonts.spec(ctx, cfg.font)
        var y = top
        if (cfg.date) {
            val ds = 4.4f * u * s
            y += ds
            plain(c, dateStr(cal, cfg, "EEEE، d MMMM", "EEEE, d MMMM"), cx, y, ds, sysMedium, cfg.color)
            y += ds * 0.45f
        }
        val ts = (if (cfg.seconds) 17f else 25f) * u * s
        y += ts * 0.74f * spec.scaleY
        styled(c, timeStr(cal, cfg, cfg.seconds), cx, y, ts, spec, cfg.color)
    }

    private fun stacked(c: Canvas, ctx: Context, cx: Float, top: Float, u: Float, s: Float, cfg: ClockConfig, cal: Calendar) {
        val spec = ClockFonts.spec(ctx, cfg.font)
        var y = top
        if (cfg.date) {
            val ds = 4.4f * u * s
            y += ds
            plain(c, dateStr(cal, cfg, "EEEE، d MMMM", "EEE, d MMM"), cx, y, ds, sysMedium, cfg.color)
            y += ds * 0.6f
        }
        val ts = 33f * u * s
        val cap = ts * 0.74f * spec.scaleY
        val hour = cal.get(if (cfg.h24) Calendar.HOUR_OF_DAY else Calendar.HOUR).let { if (!cfg.h24 && it == 0) 12 else it }
        y += cap
        styled(c, digits(String.format(Locale.US, "%02d", hour), cfg), cx, y, ts, spec, cfg.color)
        y += cap + ts * 0.1f
        styled(c, digits(String.format(Locale.US, "%02d", cal.get(Calendar.MINUTE)), cfg), cx, y, ts, spec, cfg.accent)
        if (cfg.seconds) {
            val ss = 7f * u * s
            y += ss * 1.4f
            plain(c, digits(String.format(Locale.US, "%02d", cal.get(Calendar.SECOND)), cfg), cx, y, ss, spec.tf, cfg.color)
        }
    }

    private fun dual(c: Canvas, ctx: Context, w: Int, top: Float, u: Float, s: Float, cfg: ClockConfig, now: Long) {
        val spec = ClockFonts.spec(ctx, cfg.font)
        val ts = 13f * u * s
        val ls = 3.8f * u * s
        val local = Calendar.getInstance().apply { timeInMillis = now }
        val other = Calendar.getInstance(TimeZone.getTimeZone(cfg.dualTz)).apply { timeInMillis = now }
        val city = ClockConfig.CITIES.firstOrNull { it.first == cfg.dualTz }?.second ?: cfg.dualTz
        var y = top
        if (cfg.date) {
            y += ls
            plain(c, dateStr(local, cfg, "EEEE، d MMMM", "EEEE, d MMMM"), w / 2f, y, ls * 1.1f, sysMedium, cfg.color)
            y += ls * 1.2f
        }
        val x1 = w * 0.28f
        val x2 = w * 0.72f
        y += ls
        plain(c, "هنا", x1, y, ls, sysMedium, cfg.accent)
        plain(c, city, x2, y, ls, sysMedium, cfg.accent)
        y += ts * 0.95f * spec.scaleY
        styled(c, timeStr(local, cfg, false), x1, y, ts, spec, cfg.color)
        styled(c, timeStr(other, cfg, false), x2, y, ts, spec, cfg.color)
        paint.reset(); paint.isAntiAlias = true
        paint.color = withAlpha(cfg.color, 0.35f); paint.strokeWidth = 0.3f * u
        c.drawLine(w / 2f, y - ts * 1.1f, w / 2f, y + ls * 0.3f, paint)
    }

    // ───────────────────────── الساعات بالعقارب ─────────────────────────

    private class T(val h: Int, val m: Int, val sec: Int) {
        val hourDeg get() = (h % 12 + m / 60f) * 30f
        val minDeg get() = (m + sec / 60f) * 6f
        val secDeg get() = sec * 6f
    }

    private fun t(cal: Calendar) = T(cal.get(Calendar.HOUR), cal.get(Calendar.MINUTE), cal.get(Calendar.SECOND))

    /** ستايل-7: أرقام + شَرط + عقرب ثواني أحمر + خانة تاريخ */
    private fun classic(c: Canvas, ctx: Context, cx: Float, top: Float, u: Float, s: Float, cfg: ClockConfig, cal: Calendar) {
        val r = 36f * u * s
        val cy = top + r
        val tm = t(cal)
        val spec = ClockFonts.spec(ctx, cfg.font)

        for (i in 0 until 60) {
            val major = i % 5 == 0
            radial(c, cx, cy, i * 6f, if (major) r * 0.89f else r * 0.95f, r,
                if (major) 0.9f * u else 0.4f * u, cfg.color, if (major) 1f else 0.7f)
        }
        val ns = r * 0.19f
        for (n in 1..12) {
            val p = polar(cx, cy, n * 30f, r * 0.72f)
            plain(c, digits(n.toString(), cfg), p.first, p.second + ns * 0.36f, ns, spec.tf, cfg.color, shadow = false)
        }
        if (cfg.date) {
            val bx = cx + r * 0.46f
            rect.set(bx - r * 0.09f, cy - r * 0.07f, bx + r * 0.09f, cy + r * 0.07f)
            paint.reset(); paint.isAntiAlias = true; paint.style = Paint.Style.STROKE
            paint.strokeWidth = 0.3f * u; paint.color = withAlpha(cfg.color, 0.75f)
            c.drawRect(rect, paint)
            plain(c, digits(cal.get(Calendar.DAY_OF_MONTH).toString(), cfg), bx, cy + r * 0.035f, r * 0.095f, sysMedium, cfg.color, shadow = false)
        }
        hand(c, cx, cy, tm.hourDeg, r * 0.5f, r * 0.06f, 1.7f * u, cfg.color)
        hand(c, cx, cy, tm.minDeg, r * 0.76f, r * 0.06f, 1.2f * u, cfg.color)
        if (cfg.seconds) hand(c, cx, cy, tm.secDeg, r * 0.88f, r * 0.22f, 0.5f * u, cfg.accent)
        dot(c, cx, cy, 1.1f * u, cfg.accent)
        dot(c, cx, cy, 0.45f * u, Color.WHITE)
    }

    /** عقارب بسيطة من غير أرقام */
    private fun minimal(c: Canvas, cx: Float, top: Float, u: Float, s: Float, cfg: ClockConfig, cal: Calendar) {
        val r = 30f * u * s
        val cy = top + r
        val tm = t(cal)
        for (i in 0 until 12) {
            val quarter = i % 3 == 0
            radial(c, cx, cy, i * 30f, if (quarter) r * 0.84f else r * 0.91f, r,
                if (quarter) 1.3f * u else 0.7f * u, cfg.color, 1f)
        }
        hand(c, cx, cy, tm.hourDeg, r * 0.5f, 0f, 1.6f * u, cfg.color)
        hand(c, cx, cy, tm.minDeg, r * 0.78f, 0f, 1.1f * u, cfg.color)
        if (cfg.seconds) hand(c, cx, cy, tm.secDeg, r * 0.86f, r * 0.15f, 0.45f * u, cfg.accent)
        dot(c, cx, cy, 1f * u, cfg.accent)
        if (cfg.date) {
            val ds = 4f * u * s
            plain(c, dateStr(cal, cfg, "EEEE، d MMMM", "EEEE, d MMMM"), cx, cy + r + ds * 2f, ds, sysMedium, cfg.color)
        }
    }

    /** كرونوغراف: عدّادين صغيرين + يوم وتاريخ + عقرب ثواني ملوّن */
    private fun chrono(c: Canvas, ctx: Context, cx: Float, top: Float, u: Float, s: Float, cfg: ClockConfig, cal: Calendar) {
        val r = 38f * u * s
        val cy = top + r
        val tm = t(cal)
        val spec = ClockFonts.spec(ctx, cfg.font)

        for (i in 0 until 240) {
            val major = i % 4 == 0
            radial(c, cx, cy, i * 1.5f, if (major) r * 0.94f else r * 0.97f, r,
                if (major) 0.35f * u else 0.2f * u, cfg.color, if (major) 0.85f else 0.45f)
        }
        val ns = r * 0.17f
        for (n in 1..12) {
            val p = polar(cx, cy, n * 30f, r * 0.79f)
            plain(c, digits(n.toString(), cfg), p.first, p.second + ns * 0.36f, ns, spec.tf, cfg.color, shadow = false)
        }
        // العداد اللي فوق (دقايق 30)
        subDial(c, cx, cy - r * 0.36f, r * 0.23f, u, cfg, listOf("30", "05", "10", "15", "20", "25"), 30)
        hand(c, cx, cy - r * 0.36f, (tm.m % 30) * 12f, r * 0.2f, 0f, 0.4f * u, cfg.accent)
        // العداد اللي تحت (ثواني)
        subDial(c, cx, cy + r * 0.36f, r * 0.23f, u, cfg, listOf("60", "15", "30", "45"), 60)
        hand(c, cx, cy + r * 0.36f, tm.secDeg, r * 0.2f, 0f, 0.4f * u, cfg.color)

        if (cfg.date) {
            val ds = r * 0.1f
            val day = dateStr(cal, cfg, "EEE", "EEE").uppercase(Locale.US)
            val num = digits(cal.get(Calendar.DAY_OF_MONTH).toString(), cfg)
            plain(c, day, cx + r * 0.38f, cy + ds * 0.36f, ds, sysMedium, cfg.color, Paint.Align.RIGHT, shadow = false)
            plain(c, num, cx + r * 0.41f, cy + ds * 0.36f, ds, sysMedium, cfg.accent, Paint.Align.LEFT, shadow = false)
        }
        skeletonHand(c, cx, cy, tm.hourDeg, r * 0.5f, 2.6f * u, cfg.color)
        skeletonHand(c, cx, cy, tm.minDeg, r * 0.8f, 2.2f * u, cfg.color)
        if (cfg.seconds) hand(c, cx, cy, tm.secDeg, r * 0.96f, r * 0.15f, 0.4f * u, cfg.accent)
        paint.reset(); paint.isAntiAlias = true; paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.5f * u; paint.color = cfg.accent
        c.drawCircle(cx, cy, 1.3f * u, paint)
        dot(c, cx, cy, 0.5f * u, Color.WHITE)
    }

    private fun subDial(c: Canvas, x: Float, y: Float, r: Float, u: Float, cfg: ClockConfig, labels: List<String>, ticks: Int) {
        paint.reset(); paint.isAntiAlias = true; paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.25f * u; paint.color = withAlpha(cfg.color, 0.4f)
        c.drawCircle(x, y, r, paint)
        for (i in 0 until ticks) radial(c, x, y, i * 360f / ticks, r * 0.9f, r, 0.15f * u, cfg.color, 0.6f)
        val ls = r * 0.24f
        labels.forEachIndexed { i, l ->
            val p = polar(x, y, i * 360f / labels.size, r * 0.66f)
            plain(c, digits(l, cfg), p.first, p.second + ls * 0.36f, ls, sysMedium, withAlpha(cfg.color, 0.85f), shadow = false)
        }
    }

    /** فاخرة (زي شاومي/فيفو): تاريخ ووقت رقمي فوق + قرص بشَرط مضيئة ونجوم */
    private fun luxury(c: Canvas, ctx: Context, cx: Float, top: Float, u: Float, s: Float, cfg: ClockConfig, cal: Calendar) {
        val spec = ClockFonts.spec(ctx, cfg.font)
        var y = top
        if (cfg.date) {
            val ds = 4f * u * s
            y += ds
            plain(c, dateStr(cal, cfg, "EEEE، d MMMM", "EEEE, d MMMM"), cx, y, ds, sysMedium, withAlpha(cfg.color, 0.85f))
            y += ds * 0.5f
        }
        val ts = 13f * u * s
        y += ts * 0.75f * spec.scaleY
        styled(c, timeStr(cal, cfg, cfg.seconds, pad = true), cx, y, ts, spec, cfg.color)

        val r = 35f * u * s
        val cy = y + ts * 0.35f + r
        val tm = t(cal)

        // نجوم خفيفة جوه القرص
        val rnd = Random(7)
        paint.reset(); paint.isAntiAlias = true
        repeat(46) {
            val a = rnd.nextFloat() * 360f
            val d = r * 0.65f * kotlin.math.sqrt(rnd.nextFloat())
            val p = polar(cx, cy, a, d)
            paint.color = withAlpha(Color.WHITE, 0.25f + rnd.nextFloat() * 0.55f)
            c.drawCircle(p.first, p.second, (0.12f + rnd.nextFloat() * 0.25f) * u, paint)
        }
        for (i in 0 until 60) radial(c, cx, cy, i * 6f, r * 0.965f, r, 0.25f * u, cfg.color, 0.6f)
        for (i in 0 until 12) {
            val deg = i * 30f
            if (i == 0) {
                for (off in listOf(-2.2f, 2.2f)) baton(c, cx, cy, deg + off, r, u, cfg.accent)
            } else baton(c, cx, cy, deg, r, u, cfg.accent)
        }
        val ns = r * 0.13f
        for (n in 1..12) {
            val p = polar(cx, cy, n * 30f, r * 0.67f)
            plain(c, digits(n.toString(), cfg), p.first, p.second + ns * 0.36f, ns, sysMedium, cfg.color, shadow = false)
        }
        if (cfg.date) {
            val bx = cx; val by = cy + r * 0.38f
            val txt = digits(cal.get(Calendar.DAY_OF_MONTH).toString(), cfg)
            rect.set(bx - r * 0.08f, by - r * 0.065f, bx + r * 0.08f, by + r * 0.065f)
            paint.reset(); paint.isAntiAlias = true; paint.style = Paint.Style.STROKE
            paint.strokeWidth = 0.25f * u; paint.color = withAlpha(cfg.accent, 0.9f)
            c.drawRoundRect(rect, 0.6f * u, 0.6f * u, paint)
            plain(c, txt, bx, by + r * 0.035f, r * 0.09f, sysMedium, cfg.color, shadow = false)
        }
        swordHand(c, cx, cy, tm.hourDeg, r * 0.52f, 2.6f * u, cfg.accent)
        swordHand(c, cx, cy, tm.minDeg, r * 0.82f, 2.2f * u, cfg.accent)
        if (cfg.seconds) {
            hand(c, cx, cy, tm.secDeg, r * 0.9f, r * 0.2f, 0.35f * u, cfg.color)
            val tail = polar(cx, cy, tm.secDeg + 180f, r * 0.17f)
            dot(c, tail.first, tail.second, 0.9f * u, cfg.color)
        }
        dot(c, cx, cy, 1.5f * u, Color.parseColor("#D9D9D9"))
        dot(c, cx, cy, 0.6f * u, cfg.accent)
    }

    private fun baton(c: Canvas, cx: Float, cy: Float, deg: Float, r: Float, u: Float, color: Int) {
        radial(c, cx, cy, deg, r * 0.8f, r * 0.93f, 3.2f * u, color, 0.18f) // توهج
        radial(c, cx, cy, deg, r * 0.8f, r * 0.93f, 1.5f * u, color, 1f)
    }

    // ───────────────────────── أدوات الرسم ─────────────────────────

    private fun polar(cx: Float, cy: Float, deg: Float, d: Float): Pair<Float, Float> {
        val a = Math.toRadians(deg.toDouble())
        return (cx + d * sin(a)).toFloat() to (cy - d * cos(a)).toFloat()
    }

    private fun radial(c: Canvas, cx: Float, cy: Float, deg: Float, r1: Float, r2: Float, width: Float, color: Int, a: Float) {
        val p1 = polar(cx, cy, deg, r1); val p2 = polar(cx, cy, deg, r2)
        paint.reset(); paint.isAntiAlias = true
        paint.strokeWidth = width; paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(color, a)
        c.drawLine(p1.first, p1.second, p2.first, p2.second, paint)
    }

    private fun hand(c: Canvas, cx: Float, cy: Float, deg: Float, len: Float, tail: Float, width: Float, color: Int) {
        val a = polar(cx, cy, deg + 180f, tail); val b = polar(cx, cy, deg, len)
        paint.reset(); paint.isAntiAlias = true
        paint.strokeWidth = width; paint.strokeCap = Paint.Cap.ROUND; paint.color = color
        paint.setShadowLayer(width, 0f, width * 0.4f, 0x66000000)
        c.drawLine(a.first, a.second, b.first, b.second, paint)
        paint.clearShadowLayer()
    }

    /** عقرب مفرّغ من النص */
    private fun skeletonHand(c: Canvas, cx: Float, cy: Float, deg: Float, len: Float, width: Float, color: Int) {
        hand(c, cx, cy, deg, len, 0f, width, color)
        val a = polar(cx, cy, deg, len * 0.22f); val b = polar(cx, cy, deg, len * 0.93f)
        paint.reset(); paint.isAntiAlias = true
        paint.strokeWidth = width * 0.5f; paint.strokeCap = Paint.Cap.ROUND
        paint.color = Color.parseColor("#E6111111")
        c.drawLine(a.first, a.second, b.first, b.second, paint)
    }

    /** عقرب سيف فضي مع خط ملوّن في النص */
    private fun swordHand(c: Canvas, cx: Float, cy: Float, deg: Float, len: Float, width: Float, accent: Int) {
        c.save()
        c.rotate(deg, cx, cy)
        path.reset()
        path.moveTo(cx, cy - len)
        path.lineTo(cx + width, cy - len * 0.3f)
        path.lineTo(cx + width * 0.35f, cy + len * 0.12f)
        path.lineTo(cx - width * 0.35f, cy + len * 0.12f)
        path.lineTo(cx - width, cy - len * 0.3f)
        path.close()
        paint.reset(); paint.isAntiAlias = true
        paint.shader = LinearGradient(cx - width, 0f, cx + width, 0f,
            intArrayOf(Color.parseColor("#F2F2F2"), Color.parseColor("#9A9A9A"), Color.parseColor("#E0E0E0")),
            null, Shader.TileMode.CLAMP)
        paint.setShadowLayer(width * 0.8f, 0f, width * 0.3f, 0x77000000)
        c.drawPath(path, paint)
        paint.shader = null; paint.clearShadowLayer()
        paint.color = accent; paint.strokeWidth = width * 0.22f; paint.strokeCap = Paint.Cap.ROUND
        c.drawLine(cx, cy - len * 0.33f, cx, cy - len * 0.86f, paint)
        c.restore()
    }

    private fun dot(c: Canvas, x: Float, y: Float, r: Float, color: Int) {
        paint.reset(); paint.isAntiAlias = true; paint.color = color
        c.drawCircle(x, y, r, paint)
    }

    private fun neonFrame(c: Canvas, w: Int, h: Int, u: Float, color: Int) {
        val inset = 1.4f * u
        rect.set(inset, inset, w - inset, h - inset)
        val rad = 7f * u
        paint.reset(); paint.isAntiAlias = true; paint.style = Paint.Style.STROKE
        for ((width, a) in listOf(3.6f to 0.10f, 2f to 0.22f, 0.8f to 1f)) {
            paint.strokeWidth = width * u; paint.color = withAlpha(color, a)
            c.drawRoundRect(rect, rad, rad, paint)
        }
    }

    // ───────────────────────── النصوص ─────────────────────────

    private fun plain(
        c: Canvas, text: String, x: Float, y: Float, size: Float, tf: Typeface, color: Int,
        align: Paint.Align = Paint.Align.CENTER, shadow: Boolean = true
    ) {
        paint.reset(); paint.isAntiAlias = true
        paint.typeface = tf; paint.textSize = size; paint.textAlign = align; paint.color = color
        if (shadow) paint.setShadowLayer(size * 0.08f, 0f, size * 0.03f, 0x55000000)
        c.drawText(text, x, y, paint)
        paint.clearShadowLayer()
    }

    /** نص الساعة بالخط المختار + تأثيرات Stencil / Rails / Stretch */
    private fun styled(c: Canvas, text: String, x: Float, y: Float, size: Float, spec: ClockFonts.Spec, color: Int) {
        val save = c.save()
        if (spec.scaleY != 1f) c.scale(1f, spec.scaleY, x, y)
        paint.reset(); paint.isAntiAlias = true
        paint.typeface = spec.tf; paint.textSize = size; paint.textAlign = Paint.Align.CENTER; paint.color = color
        when (spec.effect) {
            ClockFonts.Effect.NONE -> {
                paint.setShadowLayer(size * 0.05f, 0f, size * 0.02f, 0x55000000)
                c.drawText(text, x, y, paint)
            }
            ClockFonts.Effect.STENCIL -> {
                paint.getTextBounds(text, 0, text.length, bounds)
                val w = paint.measureText(text)
                val l = c.saveLayer(x - w, y - size * 1.2f, x + w, y + size * 0.4f, null)
                c.drawText(text, x, y, paint)
                val mid = y + bounds.exactCenterY()
                c.drawRect(x - w, mid - size * 0.03f, x + w, mid + size * 0.03f, clear)
                c.restoreToCount(l)
            }
            ClockFonts.Effect.RAILS -> {
                val w = paint.measureText(text)
                val l = c.saveLayer(x - w, y - size * 1.3f, x + w, y + size * 0.5f, null)
                paint.style = Paint.Style.STROKE
                paint.strokeJoin = Paint.Join.ROUND
                paint.strokeWidth = size * 0.085f
                c.drawText(text, x, y, paint)
                val cp = Paint(clear).apply {
                    typeface = spec.tf; textSize = size; textAlign = Paint.Align.CENTER
                    style = Paint.Style.STROKE; strokeWidth = size * 0.03f; strokeJoin = Paint.Join.ROUND
                }
                c.drawText(text, x, y, cp)
                c.restoreToCount(l)
            }
        }
        paint.clearShadowLayer()
        c.restoreToCount(save)
    }

    private fun timeStr(cal: Calendar, cfg: ClockConfig, sec: Boolean, pad: Boolean = false): String {
        var hr = cal.get(if (cfg.h24) Calendar.HOUR_OF_DAY else Calendar.HOUR)
        if (!cfg.h24 && hr == 0) hr = 12
        val hs = if (cfg.h24 || pad) String.format(Locale.US, "%02d", hr) else hr.toString()
        val base = hs + ":" + String.format(Locale.US, "%02d", cal.get(Calendar.MINUTE))
        val full = if (sec) base + ":" + String.format(Locale.US, "%02d", cal.get(Calendar.SECOND)) else base
        return digits(full, cfg)
    }

    private fun dateStr(cal: Calendar, cfg: ClockConfig, arPattern: String, enPattern: String): String {
        val key = (if (cfg.arabic) "ar|" else "en|") + (if (cfg.arabic) arPattern else enPattern)
        val f = fmtCache.getOrPut(key) {
            if (cfg.arabic) SimpleDateFormat(arPattern, arLocale)
            else SimpleDateFormat(enPattern, Locale.ENGLISH)
        }
        f.timeZone = cal.timeZone
        return digits(f.format(Date(cal.timeInMillis)), cfg)
    }

    /** أرقام عربية (١٢٣) لو الخيار متفعّل */
    private fun digits(s: String, cfg: ClockConfig): String {
        if (!cfg.arabic) return s
        val sb = StringBuilder(s.length)
        for (ch in s) sb.append(if (ch in '0'..'9') '٠' + (ch - '0') else ch)
        return sb.toString()
    }

    private fun withAlpha(color: Int, a: Float): Int =
        Color.argb((Color.alpha(color) * a).toInt().coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
}
