package dev.ducpham.nestworth.service

import android.app.Notification
import android.content.ComponentName
import android.os.Build
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.os.BundleCompat
import dev.ducpham.nestworth.data.LedgerRepository
import dev.ducpham.nestworth.data.SeenPackages
import dev.ducpham.nestworth.filter.BankSources
import dev.ducpham.nestworth.filter.MessagingItem
import dev.ducpham.nestworth.filter.NotificationContent
import dev.ducpham.nestworth.filter.NotificationFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class BankNotificationListener : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        scope.launch { handle(sbn) }
    }

    /** Catch notifications posted while the listener was not bound (process killed, reboot, update). */
    override fun onListenerConnected() {
        super.onListenerConnected()
        val active = try { activeNotifications } catch (e: SecurityException) { null } ?: return
        scope.launch { active.forEach { handle(it) } }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        requestRebind(ComponentName(this, BankNotificationListener::class.java))
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun handle(sbn: StatusBarNotification) {
        try {
            val pkg = sbn.packageName ?: return
            SeenPackages(applicationContext).record(pkg)

            val n = sbn.notification ?: return
            if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
            val extras = n.extras ?: return

            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
            val bank = BankSources.match(pkg, title) ?: return

            val messages = NotificationContent.build(
                title = title,
                text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty(),
                bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty(),
                lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.map { it.toString() }.orEmpty(),
                messages = readMessagingStyle(extras),
                whenMillis = n.`when`,
            )
            val repo = LedgerRepository(applicationContext)
            val raw = try { NotificationSnapshot.capture(sbn).toString() } catch (e: Exception) {
                Log.w(TAG, "Snapshot failed", e); null
            }
            for (msg in messages) {
                if (!NotificationFilter.shouldForward(msg.title, msg.content)) continue
                // For SMS apps, each message must itself come from a bank sender.
                val msgBank = if (msg.fromMessagingStyle) BankSources.match(pkg, msg.title) ?: bank else bank
                val postedAt = if (msg.fromMessagingStyle && msg.discriminator > 0) msg.discriminator else sbn.postTime
                repo.record(pkg, sbn.key, msgBank, msg, postedAt, raw)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to handle notification from ${sbn.packageName}", e)
        }
    }

    private fun readMessagingStyle(extras: Bundle): List<MessagingItem> {
        val arr = BundleCompat.getParcelableArray(extras, Notification.EXTRA_MESSAGES, Bundle::class.java)
            ?: return emptyList()
        return arr.mapNotNull { it as? Bundle }.mapNotNull { b ->
            val text = b.getCharSequence("text")?.toString() ?: return@mapNotNull null
            val sender = b.getCharSequence("sender")?.toString()
                ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    BundleCompat.getParcelable(b, "sender_person", android.app.Person::class.java)?.name?.toString()
                } else null
            MessagingItem(sender = sender, text = text, time = b.getLong("time"))
        }
    }

    private companion object {
        const val TAG = "NestWorthListener"
    }
}
