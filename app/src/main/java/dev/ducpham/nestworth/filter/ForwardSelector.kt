package dev.ducpham.nestworth.filter

/** Decides which messages of a bank notification leave the phone, and whether its raw snapshot may go with them. */
object ForwardSelector {
    fun select(
        packageName: String,
        bank: BankMatch,
        messages: List<ExtractedMessage>,
    ): List<Pair<BankMatch, ExtractedMessage>> = messages.mapNotNull { msg ->
        if (!NotificationFilter.shouldForward(msg.title, msg.content)) return@mapNotNull null
        if (bank.kind == SourceKind.ZALO) {
            // The user's own replies carry no sender; line breaks must not hide an OTP phrase.
            if (msg.senderMissing) return@mapNotNull null
            if (NotificationFilter.isOtp(msg.title, msg.content.replace(Regex("\\s+"), " "))) return@mapNotNull null
        }
        val own = if (msg.fromMessagingStyle) BankSources.match(packageName, msg.title) else bank
        // In Zalo every message must itself come from the bank; SMS falls back to the conversation's bank.
        val source = own ?: bank.takeIf { it.kind != SourceKind.ZALO } ?: return@mapNotNull null
        source to msg
    }

    /**
     * The snapshot covers the whole notification, so for Zalo it is dropped when any message was held back or
     * when any other field looks like an OTP.
     */
    fun safeRaw(bank: BankMatch, raw: String?, total: Int, selected: Int): String? {
        if (raw == null || bank.kind != SourceKind.ZALO) return raw
        if (selected < total) return null
        // JSON escapes would glue a letter to the next word ("\nOTP") and defeat word boundaries.
        val plain = raw.replace(Regex("""\\[nrt]"""), " ")
        return raw.takeUnless { NotificationFilter.isOtp("", plain) }
    }
}
