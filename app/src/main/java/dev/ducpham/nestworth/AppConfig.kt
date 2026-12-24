package dev.ducpham.nestworth

import java.net.URI

object AppConfig {
    const val APP_HOST = "nestworth.ducpham.dev"
    const val APP_ORIGIN = "https://$APP_HOST"
    const val APP_URL = "$APP_ORIGIN/"
    const val DEFAULT_WEBHOOK_URL = "$APP_ORIGIN/api/v1/android/notifications"
    const val UPDATE_MANIFEST_URL = "$APP_ORIGIN/api/v1/android/latest"

    /** Hosts the webhook may point to. Anything else is refused, even if the web page asks. */
    private val WEBHOOK_HOSTS = setOf(APP_HOST)

    /** The only paths a notification may open; the extra can come from any app (MainActivity is exported). */
    private val PUSH_PATH = Regex("/#go=[A-Za-z0-9*._+%&=-]{1,512}")

    /** @return the app page for a push path, or the app home for anything else. */
    fun pushTargetUrl(path: String?): String =
        if (path != null && PUSH_PATH.matches(path)) APP_ORIGIN + path else APP_URL

    fun isAppUrl(url: String?): Boolean {
        val uri = parse(url) ?: return false
        return uri.scheme.equals("https", ignoreCase = true) &&
            uri.host.equals(APP_HOST, ignoreCase = true) &&
            (uri.port == -1 || uri.port == 443)
    }

    fun isAllowedWebhookUrl(url: String?): Boolean {
        val uri = parse(url) ?: return false
        return uri.scheme.equals("https", ignoreCase = true) &&
            uri.host?.lowercase() in WEBHOOK_HOSTS &&
            (uri.port == -1 || uri.port == 443) &&
            uri.rawUserInfo == null
    }

    private fun parse(url: String?): URI? =
        try { url?.let { URI(it) }?.takeIf { it.host != null } } catch (_: Exception) { null }
}
