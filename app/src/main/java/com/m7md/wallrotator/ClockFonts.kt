package com.m7md.wallrotator

import android.content.Context
import android.graphics.Typeface
import android.os.Build
import java.io.File

/**
 * خطوط الساعة. الأسماء زي أنماط الآيفون/سامسونج، لكن الخطوط نفسها بدائل مجانية
 * (Google Fonts) لأن خطوط آبل وسامسونج ترخيصها مايسمحش تتحط في تطبيق أندرويد.
 */
object ClockFonts {

    enum class Effect { NONE, STENCIL, RAILS }

    data class FontDef(
        val id: String,
        val label: String,
        val group: String,
        val asset: String?,
        val weight: Int?,
        val fallbackFamily: String,
        val fallbackStyle: Int = Typeface.NORMAL,
        val effect: Effect = Effect.NONE,
        val scaleY: Float = 1f,
        /** التأثير ده بيتعمل بالكود لو الخط مش موجود */
        val effectIfMissing: Effect = Effect.NONE
    )

    data class Spec(val tf: Typeface, val effect: Effect, val scaleY: Float)

    const val CUSTOM = "custom"

    val ALL = listOf(
        // ── أنماط الآيفون ──
        FontDef("bold", "Bold", "آيفون", null, null, "sans-serif-black"),
        FontDef("light", "Light", "آيفون", null, null, "sans-serif-thin"),
        FontDef("rounded", "Rounded", "آيفون", "rounded.ttf", 800, "sans-serif-medium"),
        FontDef("stencil", "Stencil", "آيفون", "stencil.ttf", null, "sans-serif-black",
            effectIfMissing = Effect.STENCIL),
        FontDef("serif", "Serif", "آيفون", "serif.ttf", 500, "serif"),
        FontDef("serifheavy", "Serif Heavy", "آيفون", "serif.ttf", 900, "serif", Typeface.BOLD),
        FontDef("slab", "Slab", "آيفون", "slab.ttf", 800, "serif", Typeface.BOLD),
        FontDef("rails", "Rails", "آيفون", null, null, "sans-serif-black", effect = Effect.RAILS),
        // ── أنماط سامسونج وغيرها ──
        FontDef("oneui", "One UI", "سامسونج", null, null, "sans-serif-medium"),
        FontDef("clock21", "Clock 2021", "سامسونج", null, null, "sans-serif-condensed-light"),
        FontDef("stretch", "Stretch", "سامسونج", "stretch.ttf", null, "sans-serif-condensed",
            Typeface.BOLD, scaleY = 1.35f),
        FontDef("samsans", "Samsung Sans", "سامسونج", "sans.ttf", 700, "sans-serif"),
        FontDef("digital", "Digital", "مميز", "digital.ttf", 700, "monospace", Typeface.BOLD),
        FontDef("neon", "Neon", "مميز", "neon.ttf", null, "sans-serif-black",
            effectIfMissing = Effect.RAILS),
        FontDef(CUSTOM, "خطك الخاص", "مميز", null, null, "sans-serif")
    )

    private val cache = HashMap<String, Spec>()

    fun def(id: String) = ALL.firstOrNull { it.id == id } ?: ALL.first()

    fun customFile(c: Context) = File(c.filesDir, "fonts/custom.ttf")

    fun hasCustom(c: Context) = customFile(c).exists()

    fun invalidate() = synchronized(cache) { cache.clear() }

    fun spec(c: Context, id: String): Spec = synchronized(cache) {
        cache.getOrPut(id) { build(c.applicationContext, def(id)) }
    }

    private fun build(c: Context, d: FontDef): Spec {
        if (d.id == CUSTOM) {
            val f = customFile(c)
            val tf = if (f.exists()) runCatching { Typeface.createFromFile(f) }.getOrNull() else null
            return Spec(tf ?: Typeface.DEFAULT_BOLD, Effect.NONE, 1f)
        }
        val fromAsset = d.asset?.let { loadAsset(c, it, d.weight) }
        return if (fromAsset != null) {
            Spec(fromAsset, d.effect, d.scaleY)
        } else {
            val tf = Typeface.create(d.fallbackFamily, d.fallbackStyle)
            val effect = if (d.effect != Effect.NONE) d.effect else d.effectIfMissing
            Spec(tf, effect, d.scaleY)
        }
    }

    private fun loadAsset(c: Context, name: String, weight: Int?): Typeface? {
        val path = "fonts/$name"
        val exists = runCatching { c.assets.open(path).use { true } }.getOrDefault(false)
        if (!exists) return null
        return runCatching {
            if (weight != null && Build.VERSION.SDK_INT >= 26) {
                Typeface.Builder(c.assets, path)
                    .setFontVariationSettings("'wght' $weight")
                    .build()
            } else {
                Typeface.createFromAsset(c.assets, path)
            }
        }.getOrNull()
    }
}
