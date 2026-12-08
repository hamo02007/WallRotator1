package com.m7md.wallrotator

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** بعد إعادة التشغيل: الوضع العادي محتاج نرجّع المنبّه، والوضع الناعم بيرجع لوحده */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val p = Prefs(context)
        if (p.running && !p.liveMode) Scheduler.scheduleNext(context)
    }
}
