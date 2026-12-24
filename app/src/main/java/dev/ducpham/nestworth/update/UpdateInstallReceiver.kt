package dev.ducpham.nestworth.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.util.Log
import androidx.core.content.IntentCompat

/**
 * Receives PackageInstaller session results; shows the system confirmation when Android asks for it.
 * Failures go to [UpdateAttemptStore], from which MainActivity tells the user.
 */
class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val sessionId = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
        val attempts = UpdateAttemptStore(context)
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                if (confirm == null) {
                    attempts.fail(sessionId, PackageInstaller.STATUS_FAILURE, null)
                    return
                }
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try { context.startActivity(confirm) } catch (e: Exception) {
                    Log.e(TAG, "Cannot show installer", e)
                    attempts.fail(sessionId, PackageInstaller.STATUS_FAILURE, e.message)
                }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                Log.i(TAG, "Update installed")
                attempts.clear()
            }
            else -> {
                val detail = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                Log.w(TAG, "Update failed: $status $detail")
                attempts.fail(sessionId, status, detail)
            }
        }
    }

    private companion object { const val TAG = "NestWorthUpdate" }
}
