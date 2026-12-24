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

    @Test fun `push path opens the matching page of the app`() {
        assertEquals(
            "https://nestworth.ducpham.dev/#go=transactions&book=a1&tx=b-2",
            AppConfig.pushTargetUrl("/#go=transactions&book=a1&tx=b-2"),
        )
        assertEquals("https://nestworth.ducpham.dev/#go=%2A*._+", AppConfig.pushTargetUrl("/#go=%2A*._+"))
        val longest = "/#go=" + "a".repeat(512)
        assertEquals(AppConfig.APP_ORIGIN + longest, AppConfig.pushTargetUrl(longest))
    }

    @Test fun `any other push path opens the app home`() {
        listOf(
            null, "", "/", "/#go=", "/#notifications", "/transactions", "#go=a",
            "https://evil.example/#go=a", "https://nestworth.ducpham.dev/#go=a", "//evil.example/#go=a",
            "javascript:alert(1)", "intent://x#Intent;end", "/#go=a/b", "/#go=a?b", "/#go=a#b",
            "/#go=a b", "/#go=a\n", "/#go=" + "a".repeat(513),
        ).forEach { assertEquals("$it", AppConfig.APP_URL, AppConfig.pushTargetUrl(it)) }
    }
}
