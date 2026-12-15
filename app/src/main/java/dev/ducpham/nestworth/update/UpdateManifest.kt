package dev.ducpham.nestworth.update

import org.json.JSONObject

/** Response of GET /api/v1/android/latest (see docs/BACKEND_CONTRACT.md). */
data class UpdateManifest(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val sha256: String,
    val size: Long,
    val notes: String,
    val mandatory: Boolean,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("versionCode", versionCode).put("versionName", versionName)
        .put("size", size).put("notes", notes).put("mandatory", mandatory)

    companion object {
        private val SHA256_HEX = Regex("^[0-9a-f]{64}$")

        /** Returns null for anything incomplete or malformed. */
        fun parse(json: String): UpdateManifest? = try {
            val o = JSONObject(json)
            UpdateManifest(
                versionCode = o.getInt("versionCode"),
                versionName = o.getString("versionName"),
                apkUrl = o.getString("apkUrl"),
                sha256 = o.getString("sha256").lowercase(),
                size = o.optLong("size", -1),
                notes = o.optString("notes"),
                mandatory = o.optBoolean("mandatory", false),
            ).takeIf { it.versionCode > 0 && SHA256_HEX.matches(it.sha256) && it.apkUrl.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }
}
