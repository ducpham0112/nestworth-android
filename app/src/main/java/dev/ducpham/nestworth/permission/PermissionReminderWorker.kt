package dev.ducpham.nestworth.permission

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.*
import dev.ducpham.nestworth.MainActivity
import dev.ducpham.nestworth.R
import java.util.concurrent.TimeUnit

/** Reminds the user with a system notification when a permission is missing and the app is not being opened. */
class PermissionReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    @SuppressLint("MissingPermission") // canPostReminder() covers POST_NOTIFICATIONS
    override suspend fun doWork(): Result {
        val context = applicationContext
        val store = ReminderStore(context)
        val missing = AppPermissions.missing(context)
        if (missing.isEmpty() || !store.isDue() || !AppPermissions.canPostReminder(context)) return Result.success()

        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(MainActivity.EXTRA_CHECK_PERMISSIONS, true),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val text = "Còn thiếu: " + missing.joinToString { it.label.lowercase() }
        val notification = NotificationCompat.Builder(context, AppPermissions.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_warning)
            .setContentTitle("NestWorth có thể bỏ sót giao dịch")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        store.markReminded()
        return Result.success()
    }

    companion object {
        private const val WORK = "permission_reminder"
        private const val NOTIFICATION_ID = 1001

        /**
         * Checks often and lets ReminderStore decide when to notify. The initial delay keeps a fresh install's
         * first reminder for the in-app dialog.
         */
        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<PermissionReminderWorker>(6, TimeUnit.HOURS)
                .setInitialDelay(6, TimeUnit.HOURS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}
