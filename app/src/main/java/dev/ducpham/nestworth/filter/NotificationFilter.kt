package dev.ducpham.nestworth.filter

import java.text.Normalizer

/**
 * On-device filtering is deliberately minimal: drop OTP / authentication messages (never leave the phone),
 * forward everything else from a known bank source as raw text. Parsing and classification happen on the
 * server, so a bank changing its message template only needs a backend fix, not a new APK.
 */
object NotificationFilter {
    private val OTP_PATTERNS = listOf(
        Regex("""\botp\b"""),
        Regex("""\bma xac thuc\b"""),
        Regex("""\bma xac nhan\b"""),
        Regex("""\bmat khau (mot lan|giao dich)\b"""),
        Regex("""\bsmart ?otp\b"""),
        Regex("""\b(verification|authentication|security|activation) (code|number)\b"""),
        Regex("""\bma (bao mat|kich hoat)\b"""),
        Regex("""\bone[- ]time (password|code|pin)\b"""),
        Regex("""\bkhong (cung cap|chia se) ma\b"""),
    )

    private val AMOUNT_REGEX = Regex(
        """(?:(?:VND|USD|KRW|JPY|EUR|SGD)\s*[+-]?\s*\d[\d.,]*)|(?:[+-]?\s*\d[\d.,]*\s*(?:VND|USD|KRW|JPY|EUR|SGD|đ|d)(?![a-z]))""",
        RegexOption.IGNORE_CASE
    )

    fun normalize(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace('đ', 'd').replace('Đ', 'D')
            .lowercase()

    fun isOtp(title: String, content: String): Boolean {
        val norm = normalize("$title $content")
        return OTP_PATTERNS.any { it.containsMatchIn(norm) }
    }

    /** Hint for the server and the ledger UI; it does NOT decide whether a message is forwarded. */
    fun hasAmount(content: String): Boolean = AMOUNT_REGEX.containsMatchIn(content)

    fun shouldForward(title: String, content: String): Boolean =
        content.isNotBlank() && !isOtp(title, content)
}
