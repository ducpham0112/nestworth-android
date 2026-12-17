# NestWorth Android · Nhật ký quyết định dự án

Đọc toàn bộ khi bắt đầu và sau mỗi lần compact context. Quy trình ở [AGENTS.md](AGENTS.md).

## Điểm tiếp tục · 2026-12-17

- **D003 · Nhắc quyền thiếu đã viết xong, chưa build và chưa kiểm thử.** Commit `62a1295` nằm trên local `main`, chưa push. Commit này vi phạm quy tắc “không commit thẳng main” ở D004. Chờ người dùng duyệt cách sửa: chuyển commit sang nhánh `feat/permission-reminder`, đặt lại local `main` về `origin/main` (4068b06), push nhánh và mở PR.
- Máy hiện không có JDK 17 và Android SDK nên chưa chạy `testDebugUnitTest`, `lintDebug`, `assembleDebug`. Cần CI hoặc máy có Android Studio.
- `AGENTS.md` mới viết, chưa commit.

Việc tiếp theo được phép: sửa lỗi commit theo lựa chọn của người dùng, rồi chạy kiểm thử (qua CI nếu máy không đủ công cụ).

## Lịch sử quyết định

Mã giữ theo thứ tự thời gian. Thay đổi quyết định cũ thì ghi mã mới và tham chiếu mã cũ.

| Mã | Trạng thái | Quyết định, lý do và hệ quả |
|---|---|---|
| D001 | Mục tiêu | App Android đọc thông báo ngân hàng bằng `NotificationListenerService`, lọc theo ngân hàng, rồi gửi giao dịch lên backend so-chi-tieu qua WebView. OTP không rời máy. Mã đọc từ README và `BankSources`. |
| D002 | Chốt | Icon launcher dùng logo NestWorth của web. Đã merge qua PR #3 (`4068b06` trên `origin/main`). |
| D003 | Chốt, chưa kiểm thử | Kiểm tra đủ quyền: đọc thông báo, không bị giới hạn pin (`isIgnoringBatteryOptimizations` và `isBackgroundRestricted`), quyền gửi thông báo trên Android 13+. Thiếu thì hiện hộp thoại hướng dẫn từng bước và gửi thông báo hệ thống từ `PermissionReminderWorker` (6 giờ/lần). Nhắc tối đa 2 ngày/lần, hộp thoại và thông báo dùng chung một mốc (`ReminderStore`). Autostart trên Xiaomi/Oppo/Vivo không kiểm tra được, chỉ ghi chú. Bổ sung `getStatus` (`batteryUnrestricted`, `notificationsEnabled`). Trạng thái: code ở `62a1295`, chưa build, chưa test, chưa push. Phương án bị loại: chỉ nhắc khi mở app, vì người dùng có thể không mở app trong nhiều ngày. |
| D004 | Chốt | Quy trình làm việc theo `so-chi-tieu`: spec → người dùng duyệt → plan → người dùng duyệt → code trên nhánh `feat/` hoặc `claude/` → PR vào `main` → merge khi CI đạt và người dùng duyệt. Không commit thẳng `main`. Ghi ở [AGENTS.md](AGENTS.md). Lưu ý: D003 đã commit thẳng `main` ở `62a1295` trước khi có quy tắc này. |
| D005 | Chốt | Repo có ledger riêng, theo mẫu của so-chi-tieu. Mục Ledger trong PR ghi mã quyết định và trạng thái duyệt. Mã không trùng với so-chi-tieu. |

## Mẫu ghi tiếp

Thêm mục mới theo thứ tự, dùng mã duy nhất. Giữ mã và nội dung các quyết định còn giá trị. Cập nhật Điểm tiếp tục khi trạng thái thay đổi.

- Dxxx · Ngày · Task hoặc mục spec · Nguồn quyết định và trạng thái duyệt
- Quyết định, lý do, phương án bị loại nếu có, mã quyết định bị thay thế
- Ảnh hưởng đến nghiệp vụ, dữ liệu, file, API hoặc vận hành
- Bằng chứng, lệnh kiểm tra, kết quả thực tế và phần chưa kiểm tra
- Việc còn dở, vướng mắc và bước tiếp theo được phép
