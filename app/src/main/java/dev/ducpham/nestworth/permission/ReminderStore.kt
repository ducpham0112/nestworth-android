package dev.ducpham.nestworth.permission

import android.content.Context

/** The dialog and the system notification share one timestamp, so together they remind once per interval. */
class ReminderStore(context: Context) {
    private val prefs = context.getSharedPreferences("permission_reminder", Context.MODE_PRIVATE)

    fun isDue(now: Long = System.currentTimeMillis()) = ReminderPolicy.isDue(prefs.getLong("lastAt", 0), now)

    fun markReminded(now: Long = System.currentTimeMillis()) = prefs.edit().putLong("lastAt", now).apply()

    var askedPostNotifications: Boolean
        get() = prefs.getBoolean("askedPostNotifications", false)
        set(value) = prefs.edit().putBoolean("askedPostNotifications", value).apply()
}
