package dev.ducpham.nestworth.filter

/** One forwardable piece of text taken from a notification. */
data class ExtractedMessage(
    val title: String,
    val content: String,
    /** Stable discriminator used in the event uid (message timestamp for MessagingStyle, `when` otherwise). */
    val discriminator: Long,
    /** True when taken from a MessagingStyle message (its own timestamp identifies it, not the notification key). */
    val fromMessagingStyle: Boolean = false,
    /** MessagingStyle leaves the sender empty for messages written by the phone's own user. */
    val senderMissing: Boolean = false,
)

data class MessagingItem(val sender: String?, val text: String, val time: Long)

object NotificationContent {
    /**
     * MessagingStyle notifications (SMS apps) accumulate messages in one notification; each message becomes its
     * own event so that a conversation update does not re-send older messages under a new uid.
     * Other styles become a single event: big text, else text, plus InboxStyle lines not already included.
     */
    fun build(
        title: String,
        text: String,
        bigText: String,
        lines: List<String>,
        messages: List<MessagingItem>,
        whenMillis: Long,
    ): List<ExtractedMessage> {
        if (messages.isNotEmpty()) {
            return messages.filter { it.text.isNotBlank() }.map {
                ExtractedMessage(
                    title = it.sender?.takeIf { s -> s.isNotBlank() } ?: title,
                    content = it.text.trim(),
                    discriminator = it.time,
                    fromMessagingStyle = true,
                    senderMissing = it.sender.isNullOrBlank(),
                )
            }
        }
        val base = bigText.ifBlank { text }.trim()
        val extra = lines.map { it.trim() }.filter { it.isNotBlank() && !base.contains(it) }
        val content = (listOf(base) + extra).filter { it.isNotBlank() }.joinToString("\n")
        if (content.isBlank()) return emptyList()
        return listOf(ExtractedMessage(title.trim(), content, whenMillis))
    }
}
