package com.m7md.wallrotator

import android.content.Context
import android.content.SharedPreferences

/** كل الإعدادات وحالة الدورة محفوظة هنا علشان تفضل بعد قفل التطبيق أو إعادة التشغيل */
class Prefs(context: Context) {
    val sp: SharedPreferences = context.applicationContext
        .getSharedPreferences("wall_prefs", Context.MODE_PRIVATE)

    var intervalMinutes: Int
        get() = sp.getInt("interval", 15)
        set(v) { sp.edit().putInt("interval", v).apply() }

    var syncMode: Boolean
        get() = sp.getBoolean("sync", true)
        set(v) { sp.edit().putBoolean("sync", v).apply() }

    var shuffle: Boolean
        get() = sp.getBoolean("shuffle", false)
        set(v) { sp.edit().putBoolean("shuffle", v).apply() }

    var running: Boolean
        get() = sp.getBoolean("running", false)
        set(v) { sp.edit().putBoolean("running", v).commit() }

    var nextChange: Long
        get() = sp.getLong("next", 0L)
        set(v) { sp.edit().putLong("next", v).apply() }

    /** الوضع الناعم = خلفية حية (Fade + ساعة القفل). العادي = خلفية ثابتة */
    var liveMode: Boolean
        get() = sp.getBoolean("live", true)
        set(v) { sp.edit().putBoolean("live", v).apply() }

    /** مدة الـ Fade بالمللي ثانية */
    var fadeMs: Int
        get() = sp.getInt("fade", 900)
        set(v) { sp.edit().putInt("fade", v).apply() }

    /** أي تغيير هنا بيقول للخلفية الحية: غيّر الصورة دلوقتي */
    fun bumpForce() {
        sp.edit().putLong("force", System.nanoTime()).apply()
    }

    fun order(set: String): MutableList<String> =
        split(sp.getString("order_$set", "")).toMutableList()

    fun setOrder(set: String, ids: List<String>) {
        sp.edit().putString("order_$set", ids.joinToString(",")).commit()
    }

    fun last(set: String): String? = sp.getString("last_$set", null)

    fun setLast(set: String, id: String) {
        sp.edit().putString("last_$set", id).commit()
    }

    fun shown(set: String): MutableSet<String> =
        split(sp.getString("shown_$set", "")).toMutableSet()

    fun setShown(set: String, ids: Set<String>) {
        sp.edit().putString("shown_$set", ids.joinToString(",")).commit()
    }

    fun resetCycles() {
        val e = sp.edit()
        for (s in ImageStore.ALL_SETS) e.remove("shown_$s")
        e.commit()
    }

    fun resetSet(set: String) {
        sp.edit().remove("shown_$set").remove("last_$set").commit()
    }

    // ───────── ساعة القفل ─────────
    fun clock(): ClockConfig = ClockConfig(
        layout = sp.getString("clk_layout", ClockConfig.H) ?: ClockConfig.H,
        font = sp.getString("clk_font", "bold") ?: "bold",
        color = sp.getInt("clk_color", 0xFFFFFFFF.toInt()),
        accent = sp.getInt("clk_accent", 0xFFD4AF37.toInt()),
        sizePct = sp.getInt("clk_size", 100),
        posPct = sp.getInt("clk_pos", 12),
        seconds = sp.getBoolean("clk_sec", false),
        date = sp.getBoolean("clk_date", true),
        h24 = sp.getBoolean("clk_24", false),
        arabic = sp.getBoolean("clk_ar", false),
        neon = sp.getBoolean("clk_neon", false),
        dualTz = sp.getString("clk_tz", "Asia/Riyadh") ?: "Asia/Riyadh"
    )

    fun editClock(block: SharedPreferences.Editor.() -> Unit) {
        sp.edit().apply(block).apply()
    }

    private fun split(s: String?): List<String> =
        s.orEmpty().split(',').filter { it.isNotBlank() }
}

data class ClockConfig(
    val layout: String,
    val font: String,
    val color: Int,
    val accent: Int,
    val sizePct: Int,
    val posPct: Int,
    val seconds: Boolean,
    val date: Boolean,
    val h24: Boolean,
    val arabic: Boolean,
    val neon: Boolean,
    val dualTz: String
) {
    companion object {
        const val H = "horizontal"
        const val STACK = "stacked"
        const val CLASSIC = "classic"
        const val MINIMAL = "minimal"
        const val CHRONO = "chrono"
        const val LUXURY = "luxury"
        const val DUAL = "dual"
        const val NONE = "none"

        val LAYOUTS = listOf(
            H to "أفقي", STACK to "رأسي", CLASSIC to "عقارب كلاسيك",
            MINIMAL to "عقارب بسيطة", CHRONO to "كرونوغراف", LUXURY to "فاخرة",
            DUAL to "ساعتين", NONE to "بدون ساعة"
        )

        val CITIES = listOf(
            "Asia/Riyadh" to "مكة", "Asia/Dubai" to "دبي", "Europe/Istanbul" to "إسطنبول",
            "Europe/London" to "لندن", "Europe/Paris" to "باريس", "America/New_York" to "نيويورك",
            "America/Los_Angeles" to "لوس أنجلوس", "Asia/Tokyo" to "طوكيو", "Africa/Cairo" to "القاهرة"
        )

        val COLORS = listOf(
            0xFFFFFFFF, 0xFFF5F5F0, 0xFFD4AF37, 0xFF00F0FF, 0xFF4F8BFF, 0xFFB18CFF,
            0xFFFF6FAE, 0xFFFF3B30, 0xFFFF9500, 0xFFFFDE00, 0xFF4ADE80, 0xFF0B0B0D
        ).map { it.toInt() }
    }
}
