package dev.ducpham.nestworth.push

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import dev.ducpham.nestworth.permission.AppPermissions
import dev.ducpham.nestworth.permission.ReminderStore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * The push methods of the native bridge. FirebaseMessaging is only touched when [reason] is null: a build without
 * google-services.json has no FirebaseApp.
 */
class PushController(
    private val context: Context,
    /** Whether Android would still explain and show the notification prompt; needs the activity. */
    private val showsRationale: () -> Boolean,
    /** Shows the Android 13+ notification prompt and returns when the user has answered. */
    private val requestPermission: suspend () -> Unit,
) {
    private val store = PushStore(context)
    private val changes = Mutex()

    suspend fun status(): JSONObject {
        val reason = reason()
        val permission = permission()
        val enabled = store.enabled
        val token = if (reason == null && enabled && permission == PushStatus.GRANTED) {
            fetchToken(STATUS_TIMEOUT_MS)
        } else null
        return json(reason, permission, token)
    }

    /** A refused permission or an unsupported phone is reported in the status, not as an error. */
    suspend fun enable(userId: String): JSONObject = changes.withLock {
        require(userId.isNotBlank()) { "userId is required" }
        val reason = reason()
        if (reason != null) return@withLock json(reason, permission(), null)
        if (permission() == PushStatus.PROMPT) requestPermission()
        val permission = permission()
        if (permission != PushStatus.GRANTED) return@withLock json(null, permission, null)

        if (PushStatus.needsNewToken(store.pendingDelete, store.userId, userId)) {
            store.disable()
            check(deleteToken()) { TOKEN_FAILED }
            store.tokenDeleted()
        }
        val token = checkNotNull(fetchToken(ENABLE_TIMEOUT_MS)) { TOKEN_FAILED }
        store.enable(userId)
        json(null, permission, token)
    }

    /** Takes effect at once, also offline; deleting the token is retried on the next enable or disable. */
    suspend fun disable(): JSONObject = changes.withLock {
        val reason = reason()
        if (store.enabled || store.pendingDelete) {
            store.disable()
            if (reason == null && deleteToken()) store.tokenDeleted()
        }
        json(reason, permission(), null)
    }

    private fun json(reason: String?, permission: String, token: String?): JSONObject {
        val enabled = store.enabled
        return JSONObject()
            .put("supported", reason == null)
            .put("reason", reason ?: JSONObject.NULL)
            .put("permission", permission)
            .put("enabled", enabled)
            .put("userId", store.userId ?: JSONObject.NULL)
            .put("token", PushStatus.token(reason, enabled, permission, token) ?: JSONObject.NULL)
    }

    private fun reason(): String? {
        val hasConfig = FirebaseApp.getApps(context).isNotEmpty()
        val hasPlayServices =
            GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
        return PushStatus.reason(hasConfig, hasPlayServices)
    }

    private fun permission(): String {
        val needsRuntime = Build.VERSION.SDK_INT >= 33
        return PushStatus.permission(
            needsRuntime = needsRuntime,
            runtimeGranted = !needsRuntime ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED,
            asked = ReminderStore(context).askedPostNotifications,
            rationale = showsRationale(),
            appEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled(),
            channelBlocked = AppPermissions.isPushChannelBlocked(context),
        )
    }

    /** @return null when Firebase cannot give a token in time. */
    private suspend fun fetchToken(timeoutMs: Long): String? = try {
        withTimeoutOrNull(timeoutMs) { FirebaseMessaging.getInstance().token.await() }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    private suspend fun deleteToken(): Boolean = try {
        withTimeoutOrNull(DELETE_TIMEOUT_MS) {
            FirebaseMessaging.getInstance().deleteToken().await()
            true
        } ?: false
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        false
    }

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { waiting ->
        addOnCompleteListener { task ->
            if (task.isSuccessful) waiting.resume(task.result)
            else waiting.resumeWithException(task.exception ?: IllegalStateException(TOKEN_FAILED))
        }
    }

    private companion object {
        const val TOKEN_FAILED = "tokenFailed"
        /** The web page gives up on getPushStatus after 10 seconds. */
        const val STATUS_TIMEOUT_MS = 5_000L
        const val ENABLE_TIMEOUT_MS = 30_000L
        const val DELETE_TIMEOUT_MS = 5_000L
    }
}
