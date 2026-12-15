package dev.ducpham.nestworth.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dev.ducpham.nestworth.data.LedgerStatus
import dev.ducpham.nestworth.data.SyncConfig

class SweepWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        if (!SyncConfig(applicationContext).isConfigured) return Result.success()
        // FAILED is permanent until the user retries it from the UI.
        SyncScheduler.enqueueByStatus(applicationContext, listOf(LedgerStatus.PENDING, LedgerStatus.RETRYING))
        return Result.success()
    }
}
