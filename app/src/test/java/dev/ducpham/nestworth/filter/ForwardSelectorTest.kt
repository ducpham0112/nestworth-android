package dev.ducpham.nestworth.filter

import org.junit.Assert.*
import org.junit.Test

class ForwardSelectorTest {
    private val pkg = "com.zing.zalo"
    private val zalo = BankMatch("TCB", SourceKind.ZALO)
    private val sms = BankMatch("VCB", SourceKind.SMS)
    private val text = "- 121,000 VND Số tài khoản: **********1234 Nội dung: GD THE TREN INTERNET"

    private fun chat(sender: String, content: String, time: Long = 1) = ExtractedMessage(sender, content, time, true)

    @Test fun `zalo transactions are forwarded one by one`() {
        val msgs = listOf(chat("Techcombank", text, 1), chat("Techcombank", "+ 1,000 VND", 2))
        assertEquals(msgs.map { zalo to it }, ForwardSelector.select(pkg, zalo, msgs))
    }

    @Test fun `zalo notification without messaging style is forwarded whole`() {
        val msg = ExtractedMessage("Techcombank", text, 1)
        assertEquals(listOf(zalo to msg), ForwardSelector.select(pkg, zalo, listOf(msg)))
    }

    @Test fun `zalo messages from another sender and otp stay on the phone`() {
        val msgs = listOf(chat("Mẹ", "gửi 50,000 VND"), chat("Techcombank", "Mã xác thực 123456"))
        assertTrue(ForwardSelector.select(pkg, zalo, msgs).isEmpty())
    }

    @Test fun `sms keeps falling back to the conversation bank`() {
        val msg = chat("+84900000000", "+1,000 VND")
        assertEquals(listOf(sms to msg), ForwardSelector.select("com.android.mms", sms, listOf(msg)))
    }

    @Test fun `zalo raw is dropped when a message was held back`() {
        assertNull(ForwardSelector.safeRaw(zalo, "{}", 2, 1))
        assertEquals("{}", ForwardSelector.safeRaw(zalo, "{}", 2, 2))
        assertEquals("{}", ForwardSelector.safeRaw(sms, "{}", 2, 1))
    }

    @Test fun `zalo raw is dropped when a hidden field contains an otp`() {
        assertNull(ForwardSelector.safeRaw(zalo, """{"tickerText":"Techcombank\nOTP 123456"}""", 1, 1))
    }

    @Test fun `own replies in the zalo chat stay on the phone and drop the raw snapshot`() {
        val items = listOf(MessagingItem(null, "tài khoản của tôi", 1), MessagingItem("Techcombank", text, 2))
        val msgs = NotificationContent.build("Techcombank", "", "", emptyList(), items, 9)
        val selected = ForwardSelector.select(pkg, zalo, msgs)
        assertEquals(listOf(text), selected.map { it.second.content })
        assertNull(ForwardSelector.safeRaw(zalo, "{}", msgs.size, selected.size))
    }

    @Test fun `zalo otp split across lines stays on the phone`() {
        assertTrue(ForwardSelector.select(pkg, zalo, listOf(chat("Techcombank", "Mã xác\nthực 123456"))).isEmpty())
    }
}
