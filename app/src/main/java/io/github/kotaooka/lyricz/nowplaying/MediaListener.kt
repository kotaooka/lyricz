package io.github.kotaooka.lyricz.nowplaying

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class MediaListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) = Unit
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = Unit

    override fun onListenerDisconnected() {
        (application as io.github.kotaooka.lyricz.LyriczApp).feed.refresh()
    }

    override fun onListenerConnected() {
        (application as io.github.kotaooka.lyricz.LyriczApp).feed.refresh()
    }
}
