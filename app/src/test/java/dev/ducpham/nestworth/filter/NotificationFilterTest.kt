package dev.ducpham.nestworth.filter

import org.junit.Assert.*
import org.junit.Test

class NotificationFilterTest {
    @Test fun `transaction with ma giao dich is forwarded`() {
        val text = "TK 1903xxxx890 +5,000,000 VND luc 14:02 15/12/2026. SD: 12,345,678 VND. Mã giao dịch: FT26349ABC"
        assertTrue(NotificationFilter.shouldForward("Biến động số dư", text))
        assertTrue(NotificationFilter.hasAmount(text))
    }

    @Test fun `otp messages are dropped`() {
        assertFalse(NotificationFilter.shouldForward("VCB", "Ma OTP cua Quy khach la 123456. Khong chia se ma nay"))
        assertFalse(NotificationFilter.shouldForward("TCB", "Mã xác thực giao dịch của bạn là 889900"))
        assertFalse(NotificationFilter.shouldForward("UOB", "Your one-time password is 123456"))
        listOf("Your authentication code is 123456", "Security code: 123456", "Activation number 123456",
            "Verification code 123456", "Mã bảo mật của bạn là 123456", "Mã kích hoạt: 123456").forEach {
            assertFalse(it, NotificationFilter.shouldForward("Shinhan SOL", it))
        }
    }

    @Test fun `merchant name containing otp is not dropped`() {
        val text = "The 4321 chi tieu 450,000 VND tai HOTPOT STORY"
        assertTrue(NotificationFilter.shouldForward("VIB", text))
    }

    @Test fun `currency before amount is detected`() {
        assertTrue(NotificationFilter.hasAmount("Card *1234 spent USD 12.50 at NETFLIX"))
        assertTrue(NotificationFilter.hasAmount("Giao dich VND 1,234,000 tai GRAB"))
        assertTrue(NotificationFilter.hasAmount("-45.000đ"))
        assertFalse(NotificationFilter.hasAmount("Cap nhat ung dung phien ban moi"))
    }

    @Test fun `blank content is not forwarded`() {
        assertFalse(NotificationFilter.shouldForward("VCB", "  "))
    }
}
