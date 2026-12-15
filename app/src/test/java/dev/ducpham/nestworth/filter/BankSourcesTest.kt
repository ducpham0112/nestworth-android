package dev.ducpham.nestworth.filter

import org.junit.Assert.*
import org.junit.Test

class BankSourcesTest {
    @Test fun `bank app package maps to bank`() {
        assertEquals(BankMatch("TCB", SourceKind.APP), BankSources.match("vn.com.techcombank.bb.app", "anything"))
    }

    @Test fun `sms from bank sender maps to bank`() {
        assertEquals(BankMatch("VCB", SourceKind.SMS), BankSources.match("com.google.android.apps.messaging", "Vietcombank"))
        assertEquals(BankMatch("UOB", SourceKind.SMS), BankSources.match("com.samsung.android.messaging", "UOB VN"))
    }

    @Test fun `sms from a person or unknown app is ignored`() {
        assertNull(BankSources.match("com.google.android.apps.messaging", "Mẹ"))
        assertNull(BankSources.match("com.facebook.orca", "Vietcombank"))
    }
}
