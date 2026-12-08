package com.m7md.wallrotator

import android.content.Context

/** منطق اختيار الصورة الجاية (بالترتيب أو عشوائي من غير تكرار) — مشترك بين الوضعين */
object Rotation {
    private val lock = Any()

    /** الصورة المعروضة حاليًا في المجموعة */
    fun current(c: Context, set: String): String? {
        val ids = ImageStore.list(c, set)
        val last = Prefs(c).last(set)
        return if (last != null && last in ids) last else ids.firstOrNull()
    }

    /** ينقل كل المجموعات النشطة للصورة اللي بعدها */
    fun advanceAll(c: Context) {
        val p = Prefs(c)
        if (p.syncMode) next(c, p, ImageStore.SYNC)
        else {
            next(c, p, ImageStore.HOME)
            next(c, p, ImageStore.LOCK)
        }
    }

    /**
     * بالترتيب: الصورة اللي بعد آخر واحدة اتعرضت.
     * عشوائي: صورة لسه ماتعرضتش في الدورة دي، ولما الدورة تخلص تبدأ دورة جديدة
     * (ومن غير ما أول صورة فيها تبقى نفس آخر صورة في اللي قبلها).
     */
    fun next(c: Context, p: Prefs, set: String): String? {
        synchronized(lock) { return pick(c, p, set) }
    }

    private fun pick(c: Context, p: Prefs, set: String): String? {
        val ids = ImageStore.list(c, set)
        if (ids.isEmpty()) return null
        val last = p.last(set)

        val next = if (!p.shuffle) {
            val i = ids.indexOf(last)
            ids[(i + 1) % ids.size]
        } else {
            val shown = p.shown(set).filter { it in ids }.toMutableSet()
            var pool = ids.filter { it !in shown }
            if (pool.isEmpty()) {
                shown.clear()
                pool = ids.filter { it != last }.ifEmpty { ids }
            }
            val pick = pool.random()
            shown.add(pick)
            p.setShown(set, shown)
            pick
        }
        p.setLast(set, next)
        return next
    }
}
