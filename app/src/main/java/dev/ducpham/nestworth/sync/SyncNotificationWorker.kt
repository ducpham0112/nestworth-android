package dev.ducpham.nestworth.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dev.ducpham.nestworth.BuildConfig
import dev.ducpham.nestworth.data.AppDatabase
import dev.ducpham.nestworth.data.LedgerStatus
import dev.ducpham.nestworth.data.NotificationLedgerEntity
import dev.ducpham.nestworth.data.SyncConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.time.Instant
import java.util.concurrent.TimeUnit

class SyncNotificationWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    companion object {
        const val KEY_LEDGER_ID = "ledgerId"
        private const val MAX_ATTEMPTS = 25
        private val JSON_TYPE = "application/json; charset=utf-8".toMediaType()
        private val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
            .build()

        fun payload(e: NotificationLedgerEntity): JSONObject = JSONObject().apply {
            put("source", "ANDROID_NOTIFICATION")
            put("eventUid", e.eventUid)
            put("bank", e.bankCode)
            put("channel", e.sourceKind)
            put("packageName", e.packageName)
            put("title", e.title.take(1000))
            put("text", e.text.take(8000))
            put("raw", e.rawJson?.let { runCatching { JSONObject(it) }.getOrNull() } ?: JSONObject())
            put("hasAmount", e.hasAmount)
            put("postedAt", Instant.ofEpochMilli(e.postedAt).toString())
            put("appVersion", BuildConfig.VERSION_NAME)
        }

        /** 401/403 = session expired (retried until the user logs in again); 408/425/429/5xx = temporary. */
        fun isRetryable(code: Int): Boolean =
            code == 401 || code == 403 || code == 408 || code == 425 || code == 429 || code in 500..599
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val ledgerId = inputData.getLong(KEY_LEDGER_ID, -1L)
        if (ledgerId <= 0) return@withContext Result.failure()

        val dao = AppDatabase.getInstance(applicationContext).ledgerDao()
        val entry = dao.getById(ledgerId) ?: return@withContext Result.failure()
        if (entry.status == LedgerStatus.SYNCED) return@withContext Result.success()

        val cfg = SyncConfig(applicationContext)
        // Not logged in: leave it PENDING; the next app page load or the hourly sweep enqueues it again.
        val cookie = cfg.sessionCookie ?: return@withContext Result.success()

        try {
            val req = Request.Builder()
                .url(cfg.webhookUrl)
                .header("Cookie", cookie)
                .header("Idempotency-Key", entry.eventUid)
                .post(payload(entry).toString().toRequestBody(JSON_TYPE))
                .build()

            client.newCall(req).execute().use { res ->
                val code = res.code
                when {
                    res.isSuccessful -> {
                        dao.markSynced(ledgerId, code); Result.success()
                    }
                    isRetryable(code) -> {
                        val giveUp = runAttemptCount + 1 >= MAX_ATTEMPTS
                        dao.markError(ledgerId, if (giveUp) LedgerStatus.FAILED else LedgerStatus.RETRYING,
                            code, res.body?.string().orEmpty().take(300))
                        if (giveUp) Result.failure() else Result.retry()
                    }
                    else -> {
                        dao.markError(ledgerId, LedgerStatus.FAILED, code, res.body?.string().orEmpty().take(300))
                        Result.failure()
                    }
                }
            }
        } catch (e: Exception) {
            val giveUp = runAttemptCount + 1 >= MAX_ATTEMPTS
            dao.markError(ledgerId, if (giveUp) LedgerStatus.FAILED else LedgerStatus.RETRYING,
                null, (e.message ?: e.javaClass.simpleName).take(300))
            if (giveUp) Result.failure() else Result.retry()
        }
    }
}
