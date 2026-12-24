package dev.ducpham.nestworth.permission

import android.app.ActivityManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat

/** What the app needs from the system to keep recording bank notifications. */
enum class MissingPermission(val label: String) {
    NOTIFICATION_ACCESS("Quyền đọc thông báo"),
    BATTERY("Chạy nền không bị giới hạn pin"),
    POST_NOTIFICATIONS("Cho phép NestWorth gửi thông báo"),
}

object AppPermissions {
    const val CHANNEL_ID = "permission_reminder"
    const val PUSH_CHANNEL_ID = "nestworth_push"

    fun hasNotificationAccess(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    /** Exempt from battery optimisation, and not set to "Restricted" in the app's battery settings. */
    fun isBatteryUnrestricted(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName) &&
            !isBackgroundRestricted(context)

    fun isBackgroundRestricted(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            context.getSystemService(ActivityManager::class.java).isBackgroundRestricted

    /** False when the permission is denied, or the app or the reminder channel is muted. */
    fun canPostReminder(context: Context): Boolean {
        ensureChannel(context)
        val manager = NotificationManagerCompat.from(context)
        return manager.areNotificationsEnabled() &&
            manager.getNotificationChannel(CHANNEL_ID)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun missing(context: Context): List<MissingPermission> = buildList {
        if (!hasNotificationAccess(context)) add(MissingPermission.NOTIFICATION_ACCESS)
        if (!isBatteryUnrestricted(context)) add(MissingPermission.BATTERY)
        if (!canPostReminder(context)) add(MissingPermission.POST_NOTIFICATIONS)
    }

    fun ensureChannel(context: Context) {
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Nhắc cấp quyền", NotificationManager.IMPORTANCE_DEFAULT)
        )
    }

    fun ensurePushChannel(context: Context) {
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(PUSH_CHANNEL_ID, "Thông báo NestWorth", NotificationManager.IMPORTANCE_DEFAULT)
        )
    }

    fun isPushChannelBlocked(context: Context): Boolean {
        ensurePushChannel(context)
        return NotificationManagerCompat.from(context).getNotificationChannel(PUSH_CHANNEL_ID)?.importance ==
            NotificationManager.IMPORTANCE_NONE
    }
}
