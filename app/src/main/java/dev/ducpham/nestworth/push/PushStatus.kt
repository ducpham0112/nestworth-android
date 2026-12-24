package dev.ducpham.nestworth.push

/** Push rules of the bridge contract (docs/WEB_BRIDGE.md), free of Android classes so they can be unit tested. */
object PushStatus {
    const val GRANTED = "granted"
    const val PROMPT = "prompt"
    const val BLOCKED = "blocked"

    fun reason(hasConfig: Boolean, hasPlayServices: Boolean): String? = when {
        !hasConfig -> "noConfig"
        !hasPlayServices -> "noPlayServices"
        else -> null
    }

    /**
     * @param needsRuntime Android 13+, where notifications need a runtime permission.
     * @param asked the system prompt was shown before; without [rationale] it will not appear again.
     */
    fun permission(
        needsRuntime: Boolean, runtimeGranted: Boolean, asked: Boolean, rationale: Boolean,
        appEnabled: Boolean, channelBlocked: Boolean,
    ): String = when {
        needsRuntime && !runtimeGranted -> if (!asked || rationale) PROMPT else BLOCKED
        !appEnabled || channelBlocked -> BLOCKED
        else -> GRANTED
    }

    fun token(reason: String?, enabled: Boolean, permission: String, token: String?): String? =
        token.takeIf { reason == null && enabled && permission == GRANTED }

    /** A message that arrives after push was turned off, or after logout, is not shown. */
    fun accepts(enabled: Boolean, hasSession: Boolean): Boolean = enabled && hasSession

    /** The token must change when its deletion is still pending or it belongs to another user. */
    fun needsNewToken(pendingDelete: Boolean, owner: String?, userId: String): Boolean =
        pendingDelete || (owner != null && owner != userId)
}
