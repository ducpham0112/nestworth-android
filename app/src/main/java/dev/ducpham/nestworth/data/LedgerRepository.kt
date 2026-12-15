package dev.ducpham.nestworth.data

import android.content.Context
import dev.ducpham.nestworth.filter.BankMatch
import dev.ducpham.nestworth.filter.ExtractedMessage
import dev.ducpham.nestworth.filter.NotificationFilter
import dev.ducpham.nestworth.sync.SyncScheduler
import java.security.MessageDigest

class LedgerRepository(private val context: Context) {
    private val dao = AppDatabase.getInstance(context).ledgerDao()

    /** Records the message once (by event uid) and schedules its upload when sync is configured. */
    suspend fun record(
        packageName: String,
        notificationKey: String,
        bank: BankMatch,
        msg: ExtractedMessage,
        postedAt: Long,
        rawJson: String? = null,
    ): Long? {
        val uid = eventUid(packageName, notificationKey, msg)
        val rowId = dao.insert(
            NotificationLedgerEntity(
                eventUid = uid,
                packageName = packageName,
                notificationKey = notificationKey,
                sourceKind = bank.kind.name,
                bankCode = bank.bankCode,
                title = msg.title,
                text = msg.content,
                hasAmount = NotificationFilter.hasAmount(msg.content),
                postedAt = postedAt,
                rawJson = rawJson,
            )
        )
        if (rowId == -1L) return null
        if (SyncConfig(context).isConfigured) SyncScheduler.enqueueOne(context, rowId)
        return rowId
    }

    companion object {
        /**
         * Same uid for re-posts and updates of an identical message (listener reconnect, app refreshing its
         * notification), different uid for a different message. postTime is deliberately not used: it changes
         * on every update of the same notification.
         */
        fun eventUid(packageName: String, notificationKey: String, msg: ExtractedMessage): String {
            val keyPart = if (msg.fromMessagingStyle) "" else notificationKey
            return MessageDigest.getInstance("SHA-256")
                .digest("$packageName|$keyPart|${msg.discriminator}|${msg.title}|${msg.content}".toByteArray())
                .joinToString("") { "%02x".format(it) }
        }
    }
}
