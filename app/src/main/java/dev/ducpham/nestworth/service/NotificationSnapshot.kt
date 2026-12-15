package dev.ducpham.nestworth.service

import android.app.Notification
import android.app.Person
import android.os.Build
import android.os.Bundle
import android.service.notification.StatusBarNotification
import dev.ducpham.nestworth.filter.RawNotification
import org.json.JSONObject

/** Everything readable about a notification, as JSON, for the backend's parser-analysis log. */
object NotificationSnapshot {
    fun capture(sbn: StatusBarNotification): JSONObject {
        val n = sbn.notification
        val map = linkedMapOf<String, Any?>(
            "key" to sbn.key,
            "id" to sbn.id,
            "tag" to sbn.tag,
            "postTime" to sbn.postTime,
            "groupKey" to sbn.groupKey,
            "isOngoing" to sbn.isOngoing,
            "isClearable" to sbn.isClearable,
            "isGroup" to sbn.isGroup,
        )
        if (n != null) {
            map += linkedMapOf(
                "when" to n.`when`,
                "category" to n.category,
                "channelId" to n.channelId,
                "group" to n.group,
                "sortKey" to n.sortKey,
                "flags" to n.flags,
                "visibility" to n.visibility,
                "number" to n.number,
                "color" to n.color,
                "tickerText" to n.tickerText,
                "hasPublicVersion" to (n.publicVersion != null),
                "actions" to n.actions?.map { it.title },
                "extras" to n.extras?.let { flatten(it) },
            )
        }
        return RawNotification.bounded(RawNotification.toJson(map) as JSONObject)
    }

    /** Bundle → map of primitives/strings; nested Bundles (MessagingStyle messages) recursed; binaries named only. */
    private fun flatten(b: Bundle, depth: Int = 0): Map<String, Any?> {
        val out = linkedMapOf<String, Any?>()
        for (key in b.keySet().sorted()) {
            @Suppress("DEPRECATION")
            val v = try { b.get(key) } catch (e: Exception) { "<unreadable>" }
            out[key] = convert(v, depth)
        }
        return out
    }

    private fun convert(v: Any?, depth: Int): Any? = when {
        v is Bundle -> if (depth < 3) flatten(v, depth + 1) else "<Bundle>"
        v is Array<*> -> v.map { convert(it, depth) }
        v is List<*> -> v.map { convert(it, depth) }
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && v is Person -> mapOf("person" to v.name?.toString())
        v is Notification -> "<Notification>"
        else -> v // primitives and CharSequence are handled by RawNotification; others become "<Type>"
    }
}
