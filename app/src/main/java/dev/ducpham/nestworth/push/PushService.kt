package dev.ducpham.nestworth.push

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dev.ducpham.nestworth.MainActivity
import dev.ducpham.nestworth.R
import dev.ducpham.nestworth.data.SyncConfig
import dev.ducpham.nestworth.permission.AppPermissions

/** Shows the server's data messages `{body, url?}`, the same way in the foreground and the background. */
class PushService : FirebaseMessagingService() {
    /** Nothing to do here: the web app registers the current token each time it is opened. */
    override fun onNewToken(token: String) = Unit

    @SuppressLint("MissingPermission") // a denied POST_NOTIFICATIONS only makes notify() do nothing
    override fun onMessageReceived(message: RemoteMessage) {
        val body = message.data["body"]?.takeIf { it.isNotBlank() } ?: return
        val store = PushStore(this)
        if (!PushStatus.accepts(store.enabled, SyncConfig(this).isConfigured)) return

        AppPermissions.ensurePushChannel(this)
        val id = store.nextNotificationId()
        val open = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        message.data["url"]?.let { open.putExtra(MainActivity.EXTRA_PUSH_URL, it) }
        val notification = NotificationCompat.Builder(this, AppPermissions.PUSH_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_nestworth)
            .setContentTitle("NestWorth")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            // Extras do not tell PendingIntents apart, so each message needs its own request code.
            .setContentIntent(
                PendingIntent.getActivity(
                    this, id, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
            )
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(this).notify(id, notification)
    }
}
