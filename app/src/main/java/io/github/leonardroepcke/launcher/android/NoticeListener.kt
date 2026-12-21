package io.github.leonardroepcke.launcher.android

import android.app.Notification
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import io.github.leonardroepcke.launcher.core.Notice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object NoticeHub {
    private val current = MutableStateFlow(emptyList<StatusBarNotification>())
    val notifications: StateFlow<List<StatusBarNotification>> = current.asStateFlow()

    fun publish(notifications: List<StatusBarNotification>) {
        current.value = notifications
    }
}

class NoticeListener : NotificationListenerService() {
    override fun onListenerConnected() = refresh()
    override fun onListenerDisconnected() = NoticeHub.publish(emptyList())
    override fun onNotificationPosted(notification: StatusBarNotification?) = refresh()
    override fun onNotificationRemoved(notification: StatusBarNotification?) = refresh()

    private fun refresh() {
        val active = runCatching { activeNotifications.orEmpty().toList() }.getOrDefault(emptyList())
        NoticeHub.publish(active.filter { isUserFacing(it, packageName) }.sortedByDescending { it.postTime })
    }
}

private fun isUserFacing(notification: StatusBarNotification, ownPackage: String): Boolean {
    val flags = notification.notification.flags
    val summary = flags and Notification.FLAG_GROUP_SUMMARY != 0
    return notification.packageName != ownPackage && !notification.isOngoing && !summary
}

fun hasNoticeAccess(context: Context): Boolean =
    context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

fun noticeAccessIntent(): Intent =
    Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

fun toNotice(context: Context, notification: StatusBarNotification): Notice {
    val extras = notification.notification.extras
    return Notice(
        key = notification.key,
        app = appLabel(context.packageManager, notification.packageName),
        title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty(),
        text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty(),
    )
}

private fun appLabel(packageManager: PackageManager, packageName: String): String =
    runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString() }
        .getOrDefault(packageName)
        .lowercase()
        .replace(' ', '-')
