# Quy tắc làm việc trong repo NestWorth Android

## Bắt đầu phiên

1. Agent chính đọc từ đĩa mục Điểm tiếp tục của [LEDGER.md](LEDGER.md), đọc lại sau mỗi lần compact context. Trước khi viết tiêu chí nghiệm thu, spec, plan hoặc đổi hành vi: `grep` ledger theo từ khóa và mã `Dxxx` liên quan; chỉ đọc toàn bộ khi dọn ledger. Subagent chỉ đọc các mã ghi trong brief. Đọc thêm [README.md](README.md) và [docs/WEB_BRIDGE.md](docs/WEB_BRIDGE.md) nếu công việc liên quan tới bridge với web app.
2. Chạy `git status --short --branch`, `git log -3 --oneline`, `git worktree list`. Xem diff liên quan, kể cả tệp chưa được Git theo dõi. Không ghi đè công việc dở dang.
3. Đối chiếu yêu cầu mới nhất của người dùng với trạng thái nhánh, PR đang mở và spec/plan đã duyệt (nếu có). Không tự coi bản nháp là đã duyệt.

## Ledger

[LEDGER.md](LEDGER.md) là nhật ký quyết định. Agent chính ghi ngay mọi quyết định sản phẩm, kỹ thuật, kể cả đổi ý, phương án bị loại và ngoại lệ; subagent chỉ báo lại. Không ghi agents, workflow AI.

- Mã quyết định không trùng giữa các nhánh. Trước khi đặt mã mới, lấy mã lớn nhất trên mọi nhánh remote rồi cộng một:
  `git fetch origin && for b in $(git branch -r --format='%(refname:short)' | grep -v HEAD); do git show $b:LEDGER.md 2>/dev/null; done | grep -o '^| D[0-9]*' | tr -dc '0-9\n' | sort -n | tail -1`
- Cập nhật Điểm tiếp tục sau mỗi mốc, kết quả kiểm thử quan trọng, thay đổi trạng thái duyệt và trước bàn giao.
- Cập nhật ledger nằm cùng nhánh và PR với mã liên quan, ghi trước khi mở PR.
- Chỉ ghi kết luận và lý do có thể kiểm chứng. Không lưu thông tin xác thực, keystore, mật khẩu hay dữ liệu cá nhân của người dùng.

## Quy trình làm tính năng

Tầng Nhẹ/Vừa/Nặng, luồng từng tầng, cổng duyệt và giới hạn vòng sửa lỗi: `~/.claude/CLAUDE.md`, mục "Luồng phát triển". Định tuyến chung web và Android: mục "Quy trình làm việc (nhiều agent)" của AGENTS.md repo web. Phần riêng repo:

- Thay đổi bridge, dữ liệu hoặc quyền hệ thống là tầng Nặng: người dùng duyệt spec, rồi duyệt plan.
- Tiêu chí nghiệm thu, spec và plan nêu quyền hệ thống cần dùng. Thay đổi ngoài plan phải hỏi lại.
- Kiểm thử theo mục Kiểm thử, PR theo mục Pull request dưới đây.
- Có mã hoặc CI thì qua nhánh và PR; chỉ `.md` thì commit thẳng `main`.
- Người dùng tự merge, dùng merge commit. Sau khi merge, xóa nhánh đã merge.

## Agent và skill

Quy trình nhiều agent, thứ tự agent và skill theo từng bước nằm ở mục "Quy trình làm việc (nhiều agent)" và "Skill" trong AGENTS.md của repo web `/Users/admin/code/nestworth`; không lặp lại ở đây. Agent ở `~/.claude/agents/`. Riêng Android dùng `dev-android` thay `dev-web`.

- Agent chính dùng `executing-plans` hoặc `subagent-driven-development`, `dispatching-parallel-agents`, `receiving-code-review`. `product-designer` dùng `writing-plans` (plan). `dev-android` thêm `using-git-worktrees`, `systematic-debugging` (khi sửa bug), `finishing-a-development-branch` khi cần.
- Đổi bridge ảnh hưởng web thì báo agent chính để giao `dev-web`. Cổng duyệt và merge như mục Quy trình làm tính năng.

## Nhánh và worktree

- Quy tắc chung: `~/.claude/CLAUDE.md`. Dưới đây chỉ là phần riêng repo này.
- Checkout chính: `/Users/admin/code/nestworth-android`. Tạo và dọn worktree theo rule chung.
- **Không commit hay push thẳng `main`** khi có mã (Kotlin, XML, Gradle, CI); chỉ `.md` thì được. Không force-push `main`.
- Trước khi xin duyệt, merge `origin/main` vào nhánh nếu `main` đã đi tiếp.

## Kiểm thử

Chạy trong worktree, cần JDK 17 và Android SDK 35:

```bash
./gradlew testDebugUnitTest   # unit test
./gradlew lintDebug           # lint, giống CI
./gradlew assembleDebug       # APK debug
```

CI: GitHub Actions của repo này chạy được (người dùng xác nhận 2026-12-23), thay cho mục CI trong `~/.claude/CLAUDE.md`. Đọc kết quả CI của PR và báo kèm kết quả tại máy. Máy không đủ JDK/SDK thì ghi rõ trong PR là chưa build, chưa test và báo người dùng; PR đó chưa được coi là đã kiểm thử. Không báo "đã kiểm thử" cho lệnh chưa chạy.

## Pull request

Mỗi nhánh push lên GitHub mở một PR mới vào `main`. Nhánh đã có PR mở thì chỉ push thêm commit. PR có các mục:

- **Tóm tắt:** thay đổi gì và vì sao, một đến vài gạch đầu dòng.
- **Ledger:** mã quyết định trong [LEDGER.md](LEDGER.md) và trạng thái duyệt (tiêu chí nghiệm thu/spec/plan đã duyệt, bug không cần duyệt, hoặc người dùng yêu cầu làm luôn). Mục này phải khớp với LEDGER.md trong cùng PR.
- **Kiểm thử:** lệnh đã chạy và kết quả. Ghi rõ phần chưa kiểm tra.
- **Quyền và dữ liệu:** quyền Android mới, thay đổi manifest, thay đổi dữ liệu đã lưu. Ghi "Không có" nếu không.
- **Ảnh hưởng web bridge:** method mới hoặc đổi kết quả `getStatus`, kèm cập nhật [docs/WEB_BRIDGE.md](docs/WEB_BRIDGE.md). Ghi "Không có" nếu không.

## Tài liệu

- Đổi method bridge thì cập nhật `docs/WEB_BRIDGE.md` trong cùng PR.
- Đổi bước cài đặt cho người dùng thì cập nhật mục "First run on a phone" trong `README.md`.

## Phiên bản và phát hành

- `versionCode` và `versionName` lấy từ biến môi trường của CI. Không sửa số này tay trong code.
- Không commit keystore, `local.properties`, `.env` hoặc mật khẩu. Secret nằm trong GitHub Actions.
- Thay đổi chỉ có tài liệu hoặc CI không cần kiểm tra trên máy thiết bị.

## Ghi chú cho agent

- Báo đúng kết quả: lệnh nào fail thì nói rõ kèm output, bước nào bỏ qua thì nói rõ.
