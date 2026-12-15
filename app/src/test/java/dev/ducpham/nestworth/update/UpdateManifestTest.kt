package dev.ducpham.nestworth.update

import org.junit.Assert.*
import org.junit.Test

class UpdateManifestTest {
    private val sha = "a".repeat(64)

    @Test fun `parses a valid manifest`() {
        val m = UpdateManifest.parse(
            """{"versionCode":12,"versionName":"1.4.12","apkUrl":"https://nestworth.ducpham.dev/api/v1/android/apk/12",
               "sha256":"${sha.uppercase()}","size":123,"notes":"fix","mandatory":true}"""
        )!!
        assertEquals(12, m.versionCode)
        assertEquals(sha, m.sha256)
        assertTrue(m.mandatory)
    }

    @Test fun `rejects incomplete or malformed manifests`() {
        assertNull(UpdateManifest.parse("""{"versionCode":12,"versionName":"x","apkUrl":"u","sha256":"abc"}"""))
        assertNull(UpdateManifest.parse("""{"versionName":"x","apkUrl":"u","sha256":"$sha"}"""))
        assertNull(UpdateManifest.parse("not json"))
    }
}
