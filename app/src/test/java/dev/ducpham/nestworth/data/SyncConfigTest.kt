package dev.ducpham.nestworth.data

import org.junit.Assert.*
import org.junit.Test

class SyncConfigTest {
    @Test fun `detects the session cookie`() {
        assertTrue(SyncConfig.hasSession("theme=dark; sid=" + "a".repeat(64)))
        assertTrue(SyncConfig.hasSession("sid=abc"))
        assertFalse(SyncConfig.hasSession("theme=dark"))
        assertFalse(SyncConfig.hasSession("sid="))
        assertFalse(SyncConfig.hasSession("xsid=abc"))
    }
}
