package dev.ducpham.nestworth.push

import org.junit.Assert.*
import org.junit.Test

class PushStatusTest {
    private fun permission(
        needsRuntime: Boolean = true,
        runtimeGranted: Boolean = true,
        asked: Boolean = false,
        rationale: Boolean = false,
        appEnabled: Boolean = true,
        channelBlocked: Boolean = false,
    ) = PushStatus.permission(needsRuntime, runtimeGranted, asked, rationale, appEnabled, channelBlocked)

    @Test fun `granted when allowed and not muted`() {
        assertEquals("granted", permission())
        assertEquals("granted", permission(needsRuntime = false, runtimeGranted = false))
    }

    @Test fun `prompt while Android 13 can still ask`() {
        assertEquals("prompt", permission(runtimeGranted = false, appEnabled = false))
        assertEquals("prompt", permission(runtimeGranted = false, asked = true, rationale = true, appEnabled = false))
    }

    @Test fun `blocked when Android no longer asks`() {
        assertEquals("blocked", permission(runtimeGranted = false, asked = true, appEnabled = false))
    }

    @Test fun `blocked when the app or the channel is muted`() {
        assertEquals("blocked", permission(appEnabled = false))
        assertEquals("blocked", permission(channelBlocked = true))
        assertEquals("blocked", permission(needsRuntime = false, appEnabled = false))
    }

    @Test fun `reason names what the phone or build lacks`() {
        assertEquals("noConfig", PushStatus.reason(hasConfig = false, hasPlayServices = false))
        assertEquals("noPlayServices", PushStatus.reason(hasConfig = true, hasPlayServices = false))
        assertNull(PushStatus.reason(hasConfig = true, hasPlayServices = true))
    }

    @Test fun `token only when supported, enabled and granted`() {
        assertEquals("t", PushStatus.token(null, true, "granted", "t"))
        assertNull(PushStatus.token("noConfig", true, "granted", "t"))
        assertNull(PushStatus.token(null, false, "granted", "t"))
        assertNull(PushStatus.token(null, true, "prompt", "t"))
        assertNull(PushStatus.token(null, true, "blocked", "t"))
    }

    @Test fun `message is dropped when turned off or logged out`() {
        assertTrue(PushStatus.accepts(enabled = true, hasSession = true))
        assertFalse(PushStatus.accepts(enabled = false, hasSession = true))
        assertFalse(PushStatus.accepts(enabled = true, hasSession = false))
    }

    @Test fun `old token is replaced after a pending delete or an owner change`() {
        assertFalse(PushStatus.needsNewToken(pendingDelete = false, owner = null, userId = "a"))
        assertFalse(PushStatus.needsNewToken(pendingDelete = false, owner = "a", userId = "a"))
        assertTrue(PushStatus.needsNewToken(pendingDelete = true, owner = null, userId = "a"))
        assertTrue(PushStatus.needsNewToken(pendingDelete = false, owner = "a", userId = "b"))
    }
}
