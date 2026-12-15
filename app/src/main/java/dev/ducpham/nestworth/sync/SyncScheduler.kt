package dev.ducpham.nestworth.sync

import android.content.Context
import androidx.work.*
import dev.ducpham.nestworth.data.AppDatabase
import dev.ducpham.nestworth.data.LedgerStatus
import java.util.concurrent.TimeUnit

object SyncScheduler {
    private const val SWEEP_WORK = "ledger_sweep"
    private fun uniqueName(id: Long) = "sync_ledger_$id"

    private val network = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun enqueueOne(context: Context, ledgerId: Long, policy: ExistingWorkPolicy = ExistingWorkPolicy.KEEP) {
        val req = OneTimeWorkRequestBuilder<SyncNotificationWorker>()
            .setInputData(workDataOf(SyncNotificationWorker.KEY_LEDGER_ID to ledgerId))
            .setConstraints(network)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(uniqueName(ledgerId), policy, req)
    }

    /**
     * Enqueue every entry in the given statuses. KEEP leaves an in-flight or backing-off job alone, so a sweep
     * never cancels a request that is mid-flight.
     */
    suspend fun enqueueByStatus(context: Context, statuses: List<String>): Int {
        val ids = AppDatabase.getInstance(context).ledgerDao().getIdsByStatus(statuses)
        ids.forEach { enqueueOne(context, it) }
        return ids.size
    }

    suspend fun enqueueAllUnsynced(context: Context): Int =
        enqueueByStatus(context, listOf(LedgerStatus.PENDING, LedgerStatus.RETRYING, LedgerStatus.FAILED))

    /** Hourly safety net: picks up PENDING/RETRYING entries whose job was lost (app data cleared, OEM kill...). */
    fun ensurePeriodicSweep(context: Context) {
        val req = PeriodicWorkRequestBuilder<SweepWorker>(1, TimeUnit.HOURS)
            .setConstraints(network)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(SWEEP_WORK, ExistingPeriodicWorkPolicy.KEEP, req)
    }
}
