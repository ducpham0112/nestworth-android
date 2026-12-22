package dev.ducpham.nestworth.update

import android.content.pm.PackageInstaller
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateProblemTest {
    private val now = 1_800_000_000_000L

    @Test fun `possible Auto Blocker causes get the hint on Samsung`() {
        val statuses = listOf(
            PackageInstaller.STATUS_FAILURE, PackageInstaller.STATUS_FAILURE_BLOCKED,
            PackageInstaller.STATUS_FAILURE_ABORTED, UpdateProblem.NO_RESPONSE, UpdateProblem.NO_PERMISSION,
        )
        statuses.forEach { assertTrue("status $it", UpdateProblem.mayBeAutoBlocker(it, "samsung")) }
    }

    @Test fun `no Auto Blocker hint on other brands or for unrelated errors`() {
        assertFalse(UpdateProblem.mayBeAutoBlocker(PackageInstaller.STATUS_FAILURE_BLOCKED, "Xiaomi"))
        assertFalse(UpdateProblem.mayBeAutoBlocker(PackageInstaller.STATUS_FAILURE_STORAGE, "samsung"))
        assertFalse(UpdateProblem.mayBeAutoBlocker(PackageInstaller.STATUS_FAILURE_CONFLICT, "samsung"))
    }

    @Test fun `message names the cause, the hint and the system detail`() {
        val msg = UpdateProblem.message(PackageInstaller.STATUS_FAILURE_BLOCKED, "INSTALL_BLOCKED", "samsung")
        assertTrue(msg.contains("chặn"))
        assertTrue(msg.contains("Auto Blocker"))
        assertTrue(msg.contains("INSTALL_BLOCKED"))
    }

    @Test fun `every status has a message`() {
        (-10..10).forEach { assertTrue(UpdateProblem.message(it, null, "Google").isNotBlank()) }
    }

    @Test fun `waits for the system before reporting no response`() {
        assertEquals(20_000L, UpdateProblem.waitMs(startedAt = now, now = now))
        assertEquals(12_000L, UpdateProblem.waitMs(startedAt = now - 8_000, now = now))
        assertEquals(5_000L, UpdateProblem.waitMs(startedAt = now - 86_400_000, now = now))
        assertEquals("clock moved back", 20_000L, UpdateProblem.waitMs(startedAt = now + 86_400_000, now = now))
    }
}
