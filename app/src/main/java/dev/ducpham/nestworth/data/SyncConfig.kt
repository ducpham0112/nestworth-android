package dev.ducpham.nestworth.data

import android.content.Context
import dev.ducpham.nestworth.AppConfig

/** Webhook settings. The URL can only ever point at an allowlisted host (see AppConfig). */
class SyncConfig(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("nestworth_cfg", Context.MODE_PRIVATE)

    val webhookUrl: String
        get() = prefs.getString(KEY_URL, null)?.takeIf { AppConfig.isAllowedWebhookUrl(it) }
            ?: AppConfig.DEFAULT_WEBHOOK_URL

    val apiKey: String get() = prefs.getString(KEY_API, "").orEmpty()

    val isConfigured: Boolean get() = apiKey.isNotBlank()

    /** @return false (and stores nothing) when the URL is not allowlisted or the key is blank. */
    fun save(apiKey: String, webhookUrl: String?): Boolean {
        val url = webhookUrl?.takeIf { it.isNotBlank() } ?: AppConfig.DEFAULT_WEBHOOK_URL
        if (apiKey.isBlank() || !AppConfig.isAllowedWebhookUrl(url)) return false
        prefs.edit().putString(KEY_URL, url).putString(KEY_API, apiKey.trim()).apply()
        return true
    }

    fun clear() {
        prefs.edit().remove(KEY_URL).remove(KEY_API).apply()
    }

    private companion object {
        const val KEY_URL = "webhook_url"
        const val KEY_API = "api_key"
    }
}
