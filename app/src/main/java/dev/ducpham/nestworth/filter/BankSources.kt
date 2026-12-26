package dev.ducpham.nestworth.filter

enum class SourceKind { APP, SMS, ZALO }

data class BankMatch(val bankCode: String, val kind: SourceKind)

object BankSources {
    /**
     * Bank app packages, checked against Google Play on 2026-12-24. Codes are the web app's bank codes in upper case
     * (`domain/banks.mjs`): the server matches a notice to a wallet by them. To check a package on a phone, use the
     * "seen packages" list (NativeBridge `getSeenPackages`) or `adb shell dumpsys notification --noredact`.
     */
    val APP_PACKAGES: Map<String, String> = mapOf(
        "mobile.acb.com.vn" to "ACB",
        "com.vnpay.Agribank3g" to "AGRIBANK",
        "com.vnpay.bidv" to "BIDV",
        "vn.cimbbank.octo" to "CIMB",
        "com.vnpay.EximBankOmni" to "EXIMBANK",
        "com.vnpay.hdbank" to "HDBANK",
        "vn.com.hongleongconnect.mobile" to "HONGLEONG",
        "vn.hsbc.hsbcvietnam" to "HSBC",
        "com.mbmobile" to "MB",
        "com.msb.digibank.retail" to "MSB",
        "vn.com.msb.smartBanking" to "MSB",
        "vn.com.ocb.awe" to "OCB",
        "com.sacombank.ewallet" to "SACOMBANK",
        "src.com.sacombank" to "SACOMBANK",
        "com.sc.mobilebanking.vn" to "SC",
        "com.vnpay.SCB" to "SCB",
        "vn.com.scb.one" to "SCB",
        "com.shinhan.global.vn.bank" to "SHINHAN",
        "vn.com.techcombank.bb.app" to "TCB",
        // TCInvest, a broker: not a bank of the web app, so its notices match no wallet and only wait for review (D017).
        "com.fss.tcbs.mobiletrading" to "TCBS",
        "com.tpb.mb.gprsandroid" to "TPBANK",
        "com.uob.mightyvn" to "UOB",
        "com.VCB" to "VCB",
        "com.vib.myvib2" to "VIB",
        "com.vietinbank.ipay" to "VIETINBANK",
        "com.vnpay.vpbankonline" to "VPBANK",
        "vn.com.woori.smart" to "WOORI",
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
