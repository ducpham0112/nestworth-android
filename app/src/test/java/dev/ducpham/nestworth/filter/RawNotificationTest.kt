package dev.ducpham.nestworth.filter

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class RawNotificationTest {
    @Test fun `converts nested maps lists and primitives`() {
        val json = RawNotification.toJson(
            mapOf(
                "flags" to 16, "when" to 123L, "ongoing" to false, "title" to StringBuilder("Biến động"),
                "lines" to arrayOf("a", "b"), "messages" to listOf(mapOf("text" to "+5,000 VND", "time" to 1L)),
                "icon" to Any(), "nothing" to null,
            )
        ) as JSONObject
        assertEquals(16, json.getInt("flags"))
        assertEquals("Biến động", json.getString("title"))
        assertEquals("b", json.getJSONArray("lines").getString(1))
        assertEquals("+5,000 VND", json.getJSONArray("messages").getJSONObject(0).getString("text"))
        assertEquals("<Object>", json.getString("icon"))
        assertTrue(json.isNull("nothing"))
    }

    @Test fun `long strings are capped`() {
        val json = RawNotification.toJson(mapOf("t" to "x".repeat(10_000))) as JSONObject
        assertEquals(RawNotification.MAX_STRING, json.getString("t").length)
    }

    @Test fun `oversized snapshots drop the biggest extras first`() {
        val extras = (1..30).associate { "k$it" to "y".repeat(3_900) } + ("android.text" to "+5,000 VND")
        val json = RawNotification.bounded(RawNotification.toJson(mapOf("extras" to extras, "flags" to 1)) as JSONObject)
        assertTrue(json.toString().toByteArray().size <= RawNotification.MAX_BYTES)
        assertTrue(json.getBoolean("truncated"))
        assertEquals("+5,000 VND", json.getJSONObject("extras").getString("android.text"))
        assertEquals(1, json.getInt("flags"))
    }
}
