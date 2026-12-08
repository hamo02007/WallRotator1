package com.m7md.wallrotator

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** خاص بالوضع العادي بس — الوضع الناعم بيظبط توقيته بنفسه */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val p = Prefs(app)
        if (!p.running || p.liveMode) return
        val pending = goAsync()
        Thread {
            try {
                Scheduler.scheduleNext(app)
                WallpaperChanger.changeNext(app)
            } catch (_: Throwable) {
            } finally {
                pending.finish()
            }
        }.start()
    }
}
