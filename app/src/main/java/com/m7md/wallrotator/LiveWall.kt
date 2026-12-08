package com.m7md.wallrotator

import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.content.Context
import android.os.Build

object LiveWall {
    fun isActive(c: Context): Boolean {
        val info = runCatching { WallpaperManager.getInstance(c).wallpaperInfo }.getOrNull() ?: return false
        return info.packageName == c.packageName &&
            info.serviceName == SlideshowWallpaperService::class.java.name
    }

    /** بيفتح شاشة النظام علشان تختار الخلفية الحية بتاعتنا */
    fun openPicker(a: Activity): Boolean {
        // نشيل أي صورة قفل ثابتة قديمة علشان الخلفية الحية تظهر على القفل كمان
        if (Build.VERSION.SDK_INT >= 24) {
            runCatching { WallpaperManager.getInstance(a).clear(WallpaperManager.FLAG_LOCK) }
        }
        val direct = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(
            WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
            ComponentName(a, SlideshowWallpaperService::class.java)
        )
        return runCatching { a.startActivity(direct); true }.getOrElse {
            runCatching { a.startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)); true }
                .getOrDefault(false)
        }
    }
}
