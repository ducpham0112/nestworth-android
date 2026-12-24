package dev.ducpham.nestworth.filter

enum class SourceKind { APP, SMS, ZALO }

data class BankMatch(val bankCode: String, val kind: SourceKind)

object BankSources {
    /**
     * Bank app packages. Verify on a real phone with the "seen packages" list in the app
     * (NativeBridge `getSeenPackages`) or `adb shell dumpsys notification --noredact`.
     */
    val APP_PACKAGES: Map<String, String> = mapOf(
        "com.VCB" to "VCB",
        "vn.com.techcombank.bb.app" to "TCB",
        "com.vib.myvib2" to "VIB",
        "com.shinhan.global.vn.bank" to "SHINHAN",
        "com.uob.mighty.vn" to "UOB", // TODO: confirm the UOB Vietnam (TMRW) package on device
    )

    /** SMS apps whose notifications are checked for a bank sender name in the title. */
    val SMS_PACKAGES: Set<String> = setOf(
        "com.google.android.apps.messaging",
        "com.samsung.android.messaging",
        "com.android.mms",
        "com.android.messaging",
    )

    const val ZALO_PACKAGE = "com.zing.zalo"

    /**
     * Zalo conversation title -> bank code. Exact match only: Zalo also carries private chats and groups. A display
     * name can be faked, so the server must not treat a Zalo message as proof of a transaction.
     */
    private val ZALO_SENDERS: Map<String, String> = mapOf("Techcombank" to "TCB")

    /** SMS sender name (notification title) -> bank code. Matched on the normalized, space-free title. */
    private val SMS_SENDERS: List<Pair<Regex, String>> = listOf(
        Regex("""^vietcombank$|^vcb""") to "VCB",
        Regex("""^techcombank$|^tcb""") to "TCB",
        Regex("""^vib$|^vibank""") to "VIB",
        Regex("""^uob""") to "UOB",
    )

    fun match(packageName: String, title: String): BankMatch? {
        APP_PACKAGES[packageName]?.let { return BankMatch(it, SourceKind.APP) }
        if (packageName in SMS_PACKAGES) {
            val sender = NotificationFilter.normalize(title).replace(Regex("\\s+"), "")
            SMS_SENDERS.firstOrNull { it.first.containsMatchIn(sender) }?.let {
                return BankMatch(it.second, SourceKind.SMS)
            }
        }
        if (packageName == ZALO_PACKAGE) {
            ZALO_SENDERS.entries.firstOrNull { it.key.equals(title.trim(), ignoreCase = true) }
                ?.let { return BankMatch(it.value, SourceKind.ZALO) }
        }
        return null
    }
}
