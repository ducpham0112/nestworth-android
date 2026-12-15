package dev.ducpham.nestworth.filter

import org.junit.Assert.*
import org.junit.Test

class NotificationContentTest {
    @Test fun `big text wins over text`() {
        val r = NotificationContent.build("T", "short…", "full text", emptyList(), emptyList(), 10)
        assertEquals(listOf(ExtractedMessage("T", "full text", 10)), r)
    }

    @Test fun `inbox lines are appended when not already in body`() {
        val r = NotificationContent.build("T", "line a", "", listOf("line a", "line b"), emptyList(), 1)
        assertEquals("line a\nline b", r.single().content)
    }

    @Test fun `messaging style yields one event per message`() {
        val msgs = listOf(MessagingItem("Vietcombank", "+1,000 VND", 100), MessagingItem(null, "-2,000 VND", 200))
        val r = NotificationContent.build("Vietcombank", "", "", emptyList(), msgs, 999)
        assertEquals(2, r.size)
        assertTrue(r.all { it.fromMessagingStyle })
        assertEquals(200, r[1].discriminator)
        assertEquals("Vietcombank", r[1].title)
    }

    @Test fun `empty notification yields nothing`() {
        assertTrue(NotificationContent.build("T", "", "", emptyList(), emptyList(), 1).isEmpty())
    }
}
