package dev.ducpham.nestworth.data

import dev.ducpham.nestworth.filter.ExtractedMessage
import org.junit.Assert.*
import org.junit.Test

class EventUidTest {
    @Test fun `same message same uid, different message different uid`() {
        val m = ExtractedMessage("VCB", "+5,000 VND SD 10,000", 1000)
        val a = LedgerRepository.eventUid("com.VCB", "k1", m)
        assertEquals(a, LedgerRepository.eventUid("com.VCB", "k1", m))
        assertNotEquals(a, LedgerRepository.eventUid("com.VCB", "k1", m.copy(content = "+5,000 VND SD 15,000")))
    }

    @Test fun `messaging style uid ignores notification key`() {
        val m = ExtractedMessage("Vietcombank", "+5,000 VND", 1000, fromMessagingStyle = true)
        assertEquals(LedgerRepository.eventUid("sms", "k1", m), LedgerRepository.eventUid("sms", "k2", m))
    }
}
