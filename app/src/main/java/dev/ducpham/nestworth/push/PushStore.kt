package dev.ducpham.nestworth.push

import android.content.Context

/** Whether push is on for this phone and for whom. The token itself stays in Firebase. */
class PushStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("nestworth_push", Context.MODE_PRIVATE)

    val enabled: Boolean get() = prefs.getBoolean("enabled", false)
    val userId: String? get() = prefs.getString("userId", null)

    /** Push was turned off but Firebase has not confirmed that the token is gone. */
    val pendingDelete: Boolean get() = prefs.getBoolean("pendingDelete", false)

    fun enable(userId: String) =
        prefs.edit().putBoolean("enabled", true).putString("userId", userId).apply()

    fun disable() =
        prefs.edit().putBoolean("enabled", false).remove("userId").putBoolean("pendingDelete", true).apply()

    fun tokenDeleted() = prefs.edit().putBoolean("pendingDelete", false).apply()

    /** A new id for every message, so notifications do not replace each other or share a PendingIntent. */
    @Synchronized
    fun nextNotificationId(): Int {
        val id = prefs.getInt("nextId", FIRST_ID)
        prefs.edit().putInt("nextId", if (id == Int.MAX_VALUE) FIRST_ID else id + 1).apply()
        return id
    }

    private companion object {
        /** Above the fixed ids used elsewhere (the permission reminder). */
        const val FIRST_ID = 2000
    }
}
