package dev.ducpham.nestworth.filter

import org.junit.Assert.*
import org.junit.Test

class BankSourcesTest {
    @Test fun `bank app package maps to bank`() {
        assertEquals(BankMatch("TCB", SourceKind.APP), BankSources.match("vn.com.techcombank.bb.app", "anything"))
        assertEquals(BankMatch("SHINHAN", SourceKind.APP), BankSources.match("com.shinhan.global.vn.bank", "anything"))
        assertEquals(BankMatch("UOB", SourceKind.APP), BankSources.match("com.uob.mightyvn", "anything"))
        assertEquals(BankMatch("TCBS", SourceKind.APP), BankSources.match("com.fss.tcbs.mobiletrading", "anything"))
    }

    @Test fun `bank codes fit the server limit`() {
        BankSources.APP_PACKAGES.values.forEach { assertTrue(it, Regex("[A-Z0-9_]{1,10}").matches(it)) }
    }

    @Test fun `sms from bank sender maps to bank`() {
        assertEquals(BankMatch("VCB", SourceKind.SMS), BankSources.match("com.google.android.apps.messaging", "Vietcombank"))
        assertEquals(BankMatch("UOB", SourceKind.SMS), BankSources.match("com.samsung.android.messaging", "UOB VN"))
    }

    @Test fun `sms from a person or unknown app is ignored`() {
        assertNull(BankSources.match("com.google.android.apps.messaging", "Mẹ"))
        assertNull(BankSources.match("com.facebook.orca", "Vietcombank"))
    }

    @Test fun `zalo matches only the exact bank name`() {
        assertEquals(BankMatch("TCB", SourceKind.ZALO), BankSources.match("com.zing.zalo", " Techcombank "))
        listOf("Mẹ", "Zalo", "Group: Techcombank", "Techcombank Hỗ trợ", "Téchcombank", "Vietcombank", "").forEach {
            assertNull(it, BankSources.match("com.zing.zalo", it))
        }
    }
}
