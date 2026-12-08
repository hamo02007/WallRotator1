package com.m7md.wallrotator

import android.app.WallpaperManager
import android.content.Context

/** الوضع العادي: بيحط صورة ثابتة على الشاشة (من غير Fade) */
object WallpaperChanger {
    private val lock = Any()

    fun changeNext(context: Context): Boolean = synchronized(lock) {
        val c = context.applicationContext
        val p = Prefs(c)
        val wm = WallpaperManager.getInstance(c)
        val (w, h) = BitmapUtils.wallpaperSize(c)

        if (p.syncMode) {
            apply(c, p, wm, ImageStore.SYNC, w, h,
                WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
        } else {
            val home = apply(c, p, wm, ImageStore.HOME, w, h, WallpaperManager.FLAG_SYSTEM)
            val lockOk = apply(c, p, wm, ImageStore.LOCK, w, h, WallpaperManager.FLAG_LOCK)
            home || lockOk
        }
    }

    private fun apply(
        c: Context, p: Prefs, wm: WallpaperManager,
        set: String, w: Int, h: Int, which: Int
    ): Boolean {
        val id = Rotation.next(c, p, set) ?: return false
        return try {
            val raw = BitmapUtils.decodeFileFor(ImageStore.imageFile(c, set, id), w, h) ?: return false
            val bmp = BitmapUtils.centerCrop(raw, w, h)
            if (bmp !== raw) raw.recycle()
            wm.setBitmap(bmp, null, true, which)
            bmp.recycle()
            true
        } catch (_: Throwable) {
            false
        }
    }
}
