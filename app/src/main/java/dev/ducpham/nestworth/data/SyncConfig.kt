package dev.ducpham.nestworth.data

import android.content.Context
import android.webkit.CookieManager
import dev.ducpham.nestworth.AppConfig

/**
 * Upload settings. The backend authenticates uploads with the web app's session cookie, so sync works as soon as
 * the user is logged in to the WebView. The URL can only ever point at an allowlisted host (see AppConfig).
 */
class SyncConfig(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("nestworth_cfg", Context.MODE_PRIVATE)

    val webhookUrl: String
        get() = prefs.getString(KEY_URL, null)?.takeIf { AppConfig.isAllowedWebhookUrl(it) }
            ?: AppConfig.DEFAULT_WEBHOOK_URL

    /** Cookie header for the app origin, or null when the user is not logged in. */
    val sessionCookie: String?
        get() = try {
            CookieManager.getInstance().getCookie(AppConfig.APP_URL)?.takeIf { hasSession(it) }
        } catch (_: Exception) {
            null // WebView provider unavailable (being updated); try again later
        }

    val isConfigured: Boolean get() = sessionCookie != null

    /** @return false (and stores nothing) when the URL is not allowlisted. */
    fun saveWebhookUrl(webhookUrl: String?): Boolean {
        val url = webhookUrl?.takeIf { it.isNotBlank() } ?: AppConfig.DEFAULT_WEBHOOK_URL
        if (!AppConfig.isAllowedWebhookUrl(url)) return false
        prefs.edit().putString(KEY_URL, url).apply()
        return true
    }

    fun clear() {
        prefs.edit().remove(KEY_URL).remove(LEGACY_KEY_API).apply()
    }

    companion object {
        private const val KEY_URL = "webhook_url"
        private const val LEGACY_KEY_API = "api_key"

        fun hasSession(cookieHeader: String): Boolean =
            cookieHeader.split(';').any { it.trim().startsWith("sid=") && it.trim().length > 4 }
    }
}
