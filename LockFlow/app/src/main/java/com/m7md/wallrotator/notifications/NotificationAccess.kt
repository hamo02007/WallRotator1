package com.m7md.wallrotator.notifications

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import androidx.core.app.NotificationManagerCompat

/**
 * Notification access must be enabled in Settings. Sideloaded APKs on Android 13+ also need
 * App info → ⋮ → "Allow restricted settings".
 */
object NotificationAccess {

    fun component(context: Context): ComponentName =
        ComponentName(context, LockNotificationListener::class.java)

    fun isGranted(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    fun openSettings(context: Context): Boolean {
        val candidates = ArrayList<Intent>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            candidates.add(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                    .putExtra(
                        Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                        component(context).flattenToString(),
                    ),
            )
        }
        candidates.add(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        candidates.add(appDetailsIntent(context))
        return candidates.any { intent -> tryStart(context, intent) }
    }

    fun openAppDetails(context: Context): Boolean = tryStart(context, appDetailsIntent(context))

    fun requestRebindIfGranted(context: Context) {
        if (isGranted(context)) {
            NotificationListenerService.requestRebind(component(context))
        }
    }

    private fun appDetailsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))

    private fun tryStart(context: Context, intent: Intent): Boolean = try {
        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
