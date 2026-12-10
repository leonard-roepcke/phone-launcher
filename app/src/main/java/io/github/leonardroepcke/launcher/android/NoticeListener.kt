package io.github.leonardroepcke.launcher.android

import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.media.MediaMetadata
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import io.github.leonardroepcke.launcher.core.MediaAction
import io.github.leonardroepcke.launcher.core.Notice
import io.github.leonardroepcke.launcher.core.NowPlaying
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

fun openNotification(notification: StatusBarNotification): Boolean =
    runCatching { notification.notification.contentIntent?.send() != null }
        .recover { if (it is PendingIntent.CanceledException) false else throw it }
        .getOrDefault(false)

private fun mediaController(context: Context): MediaController? {
    if (!hasNoticeAccess(context)) return null
    val manager = context.getSystemService(MediaSessionManager::class.java) ?: return null
    val component = ComponentName(context, NoticeListener::class.java)
    val sessions = runCatching { manager.getActiveSessions(component) }.getOrDefault(emptyList())
    return sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: sessions.firstOrNull()
}

fun nowPlaying(context: Context): NowPlaying? {
    val controller = mediaController(context) ?: return null
    val metadata = controller.metadata ?: return null
    return NowPlaying(
        title = metadata.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty(),
        artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty(),
        playing = controller.playbackState?.state == PlaybackState.STATE_PLAYING,
    )
}

fun controlMedia(context: Context, action: MediaAction) {
    val controller = mediaController(context) ?: return
    val controls = controller.transportControls
    when (action) {
        MediaAction.Previous -> controls.skipToPrevious()
        MediaAction.Next -> controls.skipToNext()
        MediaAction.Toggle ->
            if (controller.playbackState?.state == PlaybackState.STATE_PLAYING) controls.pause() else controls.play()
    }
}
