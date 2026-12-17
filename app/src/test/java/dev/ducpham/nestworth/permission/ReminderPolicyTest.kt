package dev.ducpham.nestworth.permission

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderPolicyTest {
    private val now = 1_800_000_000_000L

    @Test fun `due when never reminded`() = assertTrue(ReminderPolicy.isDue(0, now))

    @Test fun `quiet within two days`() {
        assertFalse(ReminderPolicy.isDue(now, now))
        assertFalse(ReminderPolicy.isDue(now - ReminderPolicy.INTERVAL_MS + 1, now))
    }

    @Test fun `due after two days`() = assertTrue(ReminderPolicy.isDue(now - ReminderPolicy.INTERVAL_MS, now))

    @Test fun `due when the clock moved back`() = assertTrue(ReminderPolicy.isDue(now + 1, now))
}
