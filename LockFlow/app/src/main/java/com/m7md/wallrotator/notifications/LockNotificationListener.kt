package com.m7md.wallrotator.notifications

import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.m7md.wallrotator.data.notifications.NotificationFilter
import com.m7md.wallrotator.data.notifications.NotificationRepository
import com.m7md.wallrotator.data.notifications.NotificationSnapshot
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** Publishes how many notifications the lock screen shows. Reads no content. */
@AndroidEntryPoint
class LockNotificationListener : NotificationListenerService() {

    @Inject lateinit var repository: NotificationRepository

    private val handler = Handler(Looper.getMainLooper())
    private val reusableRanking = NotificationListenerService.Ranking()
    private var connected = false

    private val recount = Runnable {
        if (connected) repository.publishCount(countVisible())
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        connected = true
        repository.onListenerConnected(countVisible())
    }

    override fun onListenerDisconnected() {
        connected = false
        handler.removeCallbacks(recount)
        repository.onListenerDisconnected()
        super.onListenerDisconnected()
        NotificationListenerService.requestRebind(ComponentName(this, LockNotificationListener::class.java))
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?, rankingMap: NotificationListenerService.RankingMap?) {
        scheduleRecount()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?, rankingMap: NotificationListenerService.RankingMap?) {
        scheduleRecount()
    }

    override fun onNotificationRankingUpdate(rankingMap: NotificationListenerService.RankingMap?) {
        scheduleRecount()
    }

    override fun onDestroy() {
        connected = false
        handler.removeCallbacks(recount)
        repository.onListenerDisconnected()
        super.onDestroy()
    }

    private fun scheduleRecount() {
        handler.removeCallbacks(recount)
        handler.postDelayed(recount, RECOUNT_DELAY_MS)
    }

    private fun countVisible(): Int {
        val active: Array<StatusBarNotification> = try {
            activeNotifications ?: return 0
        } catch (error: SecurityException) {
            Log.w(TAG, "Listener not connected yet", error)
            return 0
        } catch (error: RuntimeException) {
            Log.w(TAG, "activeNotifications failed", error)
            return 0
        }
        val rankingMap: NotificationListenerService.RankingMap? = try {
            currentRanking
        } catch (_: RuntimeException) {
            null
        }
        return active.count { sbn ->
            NotificationFilter.isShownOnLockScreen(snapshotOf(sbn, rankingMap), packageName)
        }
    }

    private fun snapshotOf(
        sbn: StatusBarNotification,
        rankingMap: NotificationListenerService.RankingMap?,
    ): NotificationSnapshot {
        val notification = sbn.notification
        val hasRanking = rankingMap?.getRanking(sbn.key, reusableRanking) == true
        return NotificationSnapshot(
            packageName = sbn.packageName,
            isOngoing = sbn.isOngoing,
            isForegroundService = notification.flags and Notification.FLAG_FOREGROUND_SERVICE != 0,
            isGroupSummary = notification.flags and Notification.FLAG_GROUP_SUMMARY != 0,
            visibility = notification.visibility,
            importance = if (hasRanking) reusableRanking.importance else NotificationManager.IMPORTANCE_DEFAULT,
            isAmbient = hasRanking && reusableRanking.isAmbient,
            category = notification.category,
        )
    }

    private companion object {
        const val TAG = "LockNotificationListener"
        const val RECOUNT_DELAY_MS = 150L
    }
}
