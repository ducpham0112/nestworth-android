package dev.ducpham.nestworth.permission

/** How often the user is reminded about missing permissions. */
object ReminderPolicy {
    const val INTERVAL_MS = 2L * 24 * 60 * 60 * 1000

    /** A timestamp in the future means the clock was moved back: remind rather than stay silent. */
    fun isDue(lastAt: Long, now: Long): Boolean = lastAt <= 0 || now < lastAt || now - lastAt >= INTERVAL_MS
}
