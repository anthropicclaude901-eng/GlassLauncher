package com.glasslauncher.system

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow

data class NotifItem(
    val key: String,
    val pkg: String,
    val title: String,
    val text: String,
    val time: Long,
    val category: String? = null,
    val ongoing: Boolean = false,
    /** progress bar or chronometer: used by the Dynamic Island for downloads, rides, deliveries... */
    val hasProgress: Boolean = false
)

/** Process-wide holder so the UI can read notifications and show badges. */
object NotificationHub {
    val items = MutableStateFlow<List<NotifItem>>(emptyList())
    @Volatile var service: NotificationService? = null
}

class NotificationService : NotificationListenerService() {
    override fun onListenerConnected() { NotificationHub.service = this; refresh() }
    override fun onListenerDisconnected() { NotificationHub.service = null }
    override fun onNotificationPosted(sbn: StatusBarNotification?) = refresh()
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = refresh()

    private fun refresh() {
        val list = runCatching { activeNotifications.orEmpty().toList() }.getOrDefault(emptyList())
        NotificationHub.items.value = list
            .filter { it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0 }
            .map {
                val e = it.notification.extras
                NotifItem(
                    key = it.key, pkg = it.packageName,
                    title = e.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty(),
                    text = e.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty(),
                    time = it.postTime,
                    category = it.notification.category,
                    ongoing = it.notification.flags and Notification.FLAG_ONGOING_EVENT != 0,
                    hasProgress = e.getInt(Notification.EXTRA_PROGRESS_MAX, 0) > 0 ||
                        e.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false)
                )
            }
            .sortedByDescending { it.time }
    }
}
