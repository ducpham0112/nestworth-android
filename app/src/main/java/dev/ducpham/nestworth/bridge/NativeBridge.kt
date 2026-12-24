package dev.ducpham.nestworth.bridge

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import dev.ducpham.nestworth.BuildConfig
import dev.ducpham.nestworth.data.AppDatabase
import dev.ducpham.nestworth.data.SeenPackages
import dev.ducpham.nestworth.data.SyncConfig
import dev.ducpham.nestworth.permission.AppPermissions
import dev.ducpham.nestworth.push.PushController
import dev.ducpham.nestworth.sync.SyncScheduler
import dev.ducpham.nestworth.update.AppUpdater
import org.json.JSONArray
import org.json.JSONObject

/**
 * Methods the web app can call. Exposed only through WebMessageListener restricted to the app origin
 * (see MainActivity), never through addJavascriptInterface.
 *
 * Request:  {"id": <any>, "method": "<name>", "params": {...}}
 * Response: {"id": <same>, "ok": true, "result": ...} | {"id": <same>, "ok": false, "error": "..."}
 */
class NativeBridge(
    private val context: Context,
    private val push: PushController,
    /** Shows the native update flow (confirm, progress, install). Returns false when no update is available. */
    private val startUpdate: suspend (force: Boolean) -> Boolean = { false },
) {
    private val updater = AppUpdater(context)

    suspend fun handle(raw: String): String {
        val req = try { JSONObject(raw) } catch (e: Exception) { return error(null, "Invalid JSON") }
        val id = req.opt("id")
        val params = req.optJSONObject("params") ?: JSONObject()
        return try {
            val result: Any? = when (req.optString("method")) {
                "getStatus" -> status()
                "openNotificationAccessSettings" -> open(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                "openAppDetailsSettings" -> open(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                )
                "openBatteryOptimizationSettings" -> open(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                "configureSync" -> configure(params)
                "clearSync" -> { SyncConfig(context).clear(); true }
                "getLedger" -> ledger(params.optInt("limit", 50))
                "retryUnsynced" -> SyncScheduler.enqueueAllUnsynced(context)
                "getSeenPackages" -> JSONArray(SeenPackages(context).all())
                "getUpdateStatus" -> JSONObject()
                    .put("enabled", updater.isEnabled)
                    .put("versionCode", BuildConfig.VERSION_CODE)
                    .put("versionName", BuildConfig.VERSION_NAME)
                    .put("lastCheckAt", updater.lastCheckAt)
                "checkForUpdate" -> if (updater.isEnabled) updater.checkForUpdate()?.toJson() else null
                "installUpdate" -> startUpdate(true)
                "getPushStatus" -> push.status()
                "enablePush" -> push.enable(params.optString("userId"))
                "disablePush" -> push.disable()
                else -> return error(id, "Unknown method")
            }
            JSONObject().put("id", id).put("ok", true).put("result", result ?: JSONObject.NULL).toString()
        } catch (e: Exception) {
            error(id, e.message ?: e.javaClass.simpleName)
        }
    }

    private fun error(id: Any?, msg: String) =
        JSONObject().put("id", id ?: JSONObject.NULL).put("ok", false).put("error", msg).toString()

    private suspend fun status(): JSONObject {
        val counts = JSONObject()
        AppDatabase.getInstance(context).ledgerDao().countByStatus().forEach { counts.put(it.status, it.count) }
        val cfg = SyncConfig(context)
        return JSONObject()
            .put("notificationAccessGranted", AppPermissions.hasNotificationAccess(context))
            .put("batteryUnrestricted", AppPermissions.isBatteryUnrestricted(context))
            .put("notificationsEnabled", AppPermissions.canPostReminder(context))
            .put("loggedIn", cfg.isConfigured)
            .put("webhookUrl", cfg.webhookUrl)
            .put("ledgerCounts", counts)
            .put("appVersion", BuildConfig.VERSION_NAME)
            .put("sdkInt", android.os.Build.VERSION.SDK_INT)
    }

    private fun open(intent: Intent): Boolean {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return true
    }

    private suspend fun configure(params: JSONObject): Int {
        val url = params.optString("webhookUrl").takeIf { it.isNotBlank() }
        require(SyncConfig(context).saveWebhookUrl(url)) { "webhookUrl is not allowed" }
        // Anything recorded before the key existed is sent now.
        return SyncScheduler.enqueueAllUnsynced(context)
    }

    private suspend fun ledger(limit: Int): JSONArray {
        val rows = AppDatabase.getInstance(context).ledgerDao().getRecent(limit.coerceIn(1, 200))
        return JSONArray().apply {
            rows.forEach {
                put(JSONObject().apply {
                    put("id", it.id); put("eventUid", it.eventUid); put("bankCode", it.bankCode)
                    put("channel", it.sourceKind); put("packageName", it.packageName)
                    put("title", it.title); put("text", it.text); put("hasAmount", it.hasAmount)
                    put("postedAt", it.postedAt); put("status", it.status); put("attemptCount", it.attemptCount)
                    put("lastHttpCode", it.lastHttpCode ?: JSONObject.NULL)
                    put("lastError", it.lastError ?: JSONObject.NULL)
                    put("syncedAt", it.syncedAt ?: JSONObject.NULL)
                })
            }
        }
    }
}
