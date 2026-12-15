package dev.ducpham.nestworth

import org.junit.Assert.*
import org.junit.Test

class AppConfigTest {
    @Test fun `app url check is exact host not prefix`() {
        assertTrue(AppConfig.isAppUrl("https://nestworth.ducpham.dev/transactions"))
        assertFalse(AppConfig.isAppUrl("https://nestworth.ducpham.dev.evil.com/"))
        assertFalse(AppConfig.isAppUrl("https://evil.com/?r=https://nestworth.ducpham.dev"))
        assertFalse(AppConfig.isAppUrl("http://nestworth.ducpham.dev/"))
        assertFalse(AppConfig.isAppUrl("https://nestworth.ducpham.dev:8443/"))
    }

    @Test fun `webhook allowlist`() {
        assertTrue(AppConfig.isAllowedWebhookUrl(AppConfig.DEFAULT_WEBHOOK_URL))
        assertFalse(AppConfig.isAllowedWebhookUrl("https://attacker.example/hook"))
        assertFalse(AppConfig.isAllowedWebhookUrl("http://nestworth.ducpham.dev/api/webhooks/mobile-notification"))
        assertFalse(AppConfig.isAllowedWebhookUrl("https://x@nestworth.ducpham.dev/api"))
        assertFalse(AppConfig.isAllowedWebhookUrl("not a url"))
    }
}
