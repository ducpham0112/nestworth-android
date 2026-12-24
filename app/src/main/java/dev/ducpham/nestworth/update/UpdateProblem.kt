package dev.ducpham.nestworth.update

import android.content.pm.PackageInstaller

/** Explains why an update was not installed. Statuses are PackageInstaller's, plus the two below. */
object UpdateProblem {
    /** The system has not reported a result for the install session yet. */
    const val NO_RESPONSE = -100
    /** The user came back from "Install unknown apps" without the permission (Auto Blocker disables that switch). */
    const val NO_PERMISSION = -101

    /** How long the app stays in the foreground without a result before reporting [NO_RESPONSE]. */
    const val RESPONSE_TIMEOUT_MS = 20_000L

    /** Android does not say that Auto Blocker was the cause, so this is only a hint. */
    fun mayBeAutoBlocker(status: Int, manufacturer: String): Boolean =
        manufacturer.equals("samsung", ignoreCase = true) && when (status) {
            PackageInstaller.STATUS_FAILURE,
            PackageInstaller.STATUS_FAILURE_BLOCKED,
            PackageInstaller.STATUS_FAILURE_ABORTED,
            NO_RESPONSE, NO_PERMISSION -> true
            else -> false
        }

    fun message(status: Int, detail: String?, manufacturer: String): String = buildString {
        append(
            when (status) {
                PackageInstaller.STATUS_FAILURE_BLOCKED -> "Điện thoại đã chặn cài bản cập nhật."
                PackageInstaller.STATUS_FAILURE_ABORTED -> "Việc cài đặt đã bị hủy hoặc bị chặn."
                PackageInstaller.STATUS_FAILURE_STORAGE -> "Điện thoại không đủ bộ nhớ để cài bản cập nhật."
                PackageInstaller.STATUS_FAILURE_CONFLICT -> "Bản cập nhật xung đột với bản đang cài."
                PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> "Bản cập nhật không tương thích với điện thoại này."
                PackageInstaller.STATUS_FAILURE_INVALID -> "Tệp cập nhật không hợp lệ."
                NO_RESPONSE -> "Điện thoại chưa báo kết quả cài đặt. Nếu đang cài thì hãy đợi thêm."
                NO_PERMISSION -> "NestWorth chưa được phép cài ứng dụng."
                else -> "Điện thoại không cài được bản cập nhật."
            }
        )
        if (mayBeAutoBlocker(status, manufacturer)) {
            append("\n\nCó thể do Tự động chặn (Auto Blocker) của Samsung. Để cập nhật:\n")
            append("1. Mở Cài đặt → Bảo mật và quyền riêng tư → Tự động chặn (Auto Blocker) và tạm tắt.\n")
            append("2. Quay lại NestWorth, bấm Thử lại.\n")
            append("3. Cập nhật xong thì bật lại Auto Blocker.")
        }
        if (!detail.isNullOrBlank()) append("\n\nChi tiết: ").append(detail.take(200))
    }
}
