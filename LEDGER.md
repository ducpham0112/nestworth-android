# NestWorth Android · Nhật ký quyết định dự án

Đọc toàn bộ khi bắt đầu và sau mỗi lần compact context. Quy trình ở [AGENTS.md](AGENTS.md).

## Điểm tiếp tục · 2026-12-24

- **D014 · Mọi ngân hàng:** PR #8 đã merge. Còn: người dùng cập nhật app và có tin biến động thật của Shinhan (`bank=SHINHAN`), rồi viết parser ở repo web.
- **D013 · Zalo Techcombank:** chờ người dùng merge và cập nhật app, xem mẫu `channel=ZALO` trên server (dạng thông báo, có `APPCODE` không), rồi viết parser và ghép trùng ở repo web.
- **D012 · Báo lỗi khi cập nhật bị chặn:** mã ở nhánh `claude/bao-loi-cap-nhat`; build và test bằng CI vì máy thiếu Android SDK 35. Còn: người dùng merge PR, rồi thử trên máy Samsung bật Auto Blocker.
- **D011 · Pull to refresh:** PR #5 đã merge. Còn: người dùng thử APK trên điện thoại (chưa build và test local vì máy không có JDK).
- **D003 · Nhắc quyền thiếu:** PR #4 đã merge. Còn: thử APK trên điện thoại (hộp thoại hướng dẫn và nhắc 2 ngày/lần), người dùng xác nhận.

## Lịch sử quyết định

Mã giữ theo thứ tự thời gian. Thay đổi quyết định cũ thì ghi mã mới và tham chiếu mã cũ.

| Mã | Trạng thái | Quyết định, lý do và hệ quả |
|---|---|---|
| D001 | Mục tiêu | App Android đọc thông báo ngân hàng bằng `NotificationListenerService`, lọc theo ngân hàng, rồi gửi giao dịch lên backend so-chi-tieu qua WebView. OTP không rời máy. Mã đọc từ README và `BankSources`. |
| D002 | Chốt | Icon launcher dùng logo NestWorth của web. Đã merge qua PR #3 (`4068b06` trên `origin/main`). |
| D003 | Chốt, chưa kiểm thử | Kiểm tra đủ quyền: đọc thông báo, không bị giới hạn pin (`isIgnoringBatteryOptimizations` và `isBackgroundRestricted`), quyền gửi thông báo trên Android 13+. Thiếu thì hiện hộp thoại hướng dẫn từng bước và gửi thông báo hệ thống từ `PermissionReminderWorker` (6 giờ/lần). Nhắc tối đa 2 ngày/lần, hộp thoại và thông báo dùng chung một mốc (`ReminderStore`). Autostart trên Xiaomi/Oppo/Vivo không kiểm tra được, chỉ ghi chú. Bổ sung `getStatus` (`batteryUnrestricted`, `notificationsEnabled`). Trạng thái: code ở `39037e0`, chưa build và test local; chờ CI. Phương án bị loại: chỉ nhắc khi mở app, vì người dùng có thể không mở app trong nhiều ngày. |
| D004 | Chốt; phần merge thay bởi D009 | Quy trình làm việc theo `so-chi-tieu`: spec → người dùng duyệt → plan → người dùng duyệt → code trên nhánh `feat/` hoặc `claude/` → PR vào `main` → merge khi CI đạt và người dùng duyệt. Không commit thẳng `main`. Ghi ở [AGENTS.md](AGENTS.md). Ngoại lệ: D003 ban đầu commit trên local `main` (chưa push), đã chuyển sang nhánh. Commit tài liệu `1b92d83` tạo trên local `main` theo yêu cầu người dùng, lên GitHub qua PR, không push thẳng `main`. |
| D005 | Chốt | Repo có ledger riêng, theo mẫu của so-chi-tieu. Mục Ledger trong PR ghi mã quyết định và trạng thái duyệt. Mã không trùng với so-chi-tieu. |
| D006 | Hoãn (2026-12-17, người dùng: “làm sau”) | Nút “Kết nối Push trên máy này” của web không chạy trong app Android vì WebView không hỗ trợ Web Push; thông báo lỗi nằm ở khung phía trên nên dễ không thấy (kết luận từ `apps/web/Settings.tsx` của so-chi-tieu, chưa thử trên máy thật). Hai hướng đã nêu, chưa chọn: (1) sửa web: trong app thay nút bằng hướng dẫn dùng Chrome hoặc Telegram và đưa lỗi xuống cạnh nút; (2) push thật trong app bằng FCM, cần spec. Dùng tạm: Push qua Chrome hoặc Telegram. |
| D007 | 2026-12-18 · Agent và skill | Người dùng tạo 5 agent cấp user dùng chung web và Android, gán Caveman và Superpowers theo chức năng. AGENTS.md thêm mục Agent và skill, trỏ về quy trình nhiều agent ở repo so-chi-tieu (D391). Chỉ đổi tài liệu, commit thẳng `main`. |
| D008 | 2026-12-18 · Gỡ trùng lặp AGENTS.md với repo web | Người dùng yêu cầu rà tài liệu để không trùng thông tin. Bảng agent và skill lặp lại AGENTS.md của repo web nên thay bằng liên kết, giữ phần riêng Android (`dev-android`, báo agent chính khi đổi bridge). Sửa đường dẫn cũ `so-chi-tieu` thành `nestworth` (D392 của repo web). Chỉ đổi tài liệu, commit thẳng `main`. |
| D009 | 2026-12-18 · Rule workflow chung | Rule workflow dùng chung chuyển sang `~/.claude/CLAUDE.md` (D400 của repo web). AGENTS.md chỉ giữ phần riêng Android và trỏ tới. Hai chỗ đổi theo rule chung: người dùng tự merge PR (trước đây cho merge khi người dùng yêu cầu), và bỏ dòng "chưa commit hay push nếu chưa được yêu cầu" vì rule chung là push sau khi xong. Chỉ đổi tài liệu, commit thẳng `main`. |
| D010 | 2026-12-18 · Sửa tài liệu lỗi thời sau kiểm tra | README và BACKEND_CONTRACT ghi backend chỉ ghi log và chưa tạo giao dịch, trái với web (tự ghi, parser Techcombank; D362–D367 của repo web). Đã sửa theo apps/api/NOTIFICATIONS.md của web. Điểm tiếp tục D003 thu hẹp sau khi PR #4 merge: chỉ còn thử APK trên điện thoại. Chỉ đổi tài liệu, commit thẳng `main`. |
| D011 | 2026-12-18 · Pull to refresh | Người dùng báo app “mất” pull to refresh, đã duyệt spec và plan, yêu cầu làm luôn. Kiểm tra: wrapper `WebView` chưa từng có, repo web cũng không có; thao tác này trước đó là của Chrome/PWA. Quyết định: bọc `WebView` trong `SwipeRefreshLayout` (`swiperefreshlayout:1.1.0`), chỉ kích hoạt khi `webView.scrollY == 0`, `reload()` trang hiện tại, tắt vòng xoay ở `onPageFinished` và lỗi trang chính (màn hình “Không kết nối được” cũng kéo để thử lại). Không có quyền mới, không đổi bridge. Chưa chạy local (thiếu JDK), chờ CI; chưa thử trên máy thật. Cùng lúc dọn nhánh cũ đã merge (`feat/logo-launcher`, `feat/permission-reminder`, `claude/raw-notification-logging`). |
| D012 | 2026-12-22 · Bug, không cần duyệt | Người dùng báo bản cập nhật bị Auto Blocker chặn mà app không hiện gì. Nguyên nhân trong mã: `UpdateInstallReceiver` chỉ ghi log khi cài thất bại; quay lại từ cài đặt mà vẫn thiếu quyền cài thì app không làm gì. Quyết định: lưu lần cài vào `UpdateAttemptStore`, hiện hộp thoại lý do và nút Thử lại khi thất bại, thiếu quyền, hoặc hệ thống không trả kết quả sau 20 giây app ở foreground (vẫn nhận và báo kết quả đến sau); lỗi tải hoặc chuẩn bị tệp vẫn báo bằng toast như cũ; máy Samsung thêm hướng dẫn tạm tắt Auto Blocker và nút mở cài đặt. App không tự vượt Auto Blocker; Android không báo đích danh Auto Blocker nên chỉ ghi "có thể". Không có quyền mới, không đổi bridge. Chưa xác minh mã lỗi thật trên máy Samsung. |
| D013 | 2026-12-23 · Thu mẫu thông báo Techcombank qua Zalo | Người dùng duyệt: Android gửi trước, viết parser web sau khi có mẫu thô. Nhận `com.zing.zalo` khi tên hội thoại đúng "Techcombank", từng tin cũng phải đúng người gửi; gửi `bank=TCB`, `channel=ZALO`. Bỏ `raw` nếu có tin bị giữ lại hoặc trường nào giống OTP. Không đổi quyền, schema hay bridge. Chưa tự ghi giao dịch: tên Zalo có thể giả mạo và khoản có thể trùng với app Techcombank; khoản tiền vào không có mã giao dịch nên parser phải ghép theo 4 số cuối, chiều, số tiền, thời gian. |
| D014 | 2026-12-24 · Gửi thông báo mọi ngân hàng | Người dùng yêu cầu Shinhan (app Shinhan SOL Viet Nam), rồi yêu cầu bật sẵn tất cả. Nhận app của 23 ngân hàng có trong danh sách ngân hàng của web (trừ Citibank: không thấy app Việt Nam), tên gói đối chiếu Google Play; mã gửi lên là mã ngân hàng của web viết hoa để khớp ví. Gói UOB cũ `com.uob.mighty.vn` không tồn tại, thay bằng `com.uob.mightyvn`. Ngân hàng chưa có parser: tin có số tiền chờ ở Cần làm, không tự ghi; đang bật AI đọc thông báo thì AI đọc thành bản nháp. Bộ lọc OTP thêm authentication/security/activation code, mã bảo mật, mã kích hoạt, áp dụng mọi ngân hàng. Loại: ngân hàng ngoài danh sách của web (không gắn được ví); SMS ngân hàng mới (chưa có tên người gửi thật). Không đổi quyền, schema hay bridge. |

## Mẫu ghi tiếp

Thêm mục mới theo thứ tự, dùng mã duy nhất. Giữ mã và nội dung các quyết định còn giá trị. Cập nhật Điểm tiếp tục khi trạng thái thay đổi.

- Dxxx · Ngày · Task hoặc mục spec · Nguồn quyết định và trạng thái duyệt
- Quyết định, lý do, phương án bị loại nếu có, mã quyết định bị thay thế
- Ảnh hưởng đến nghiệp vụ, dữ liệu, file, API hoặc vận hành
- Bằng chứng, lệnh kiểm tra, kết quả thực tế và phần chưa kiểm tra
- Việc còn dở, vướng mắc và bước tiếp theo được phép
