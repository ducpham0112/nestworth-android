# Quy tắc làm việc trong repo NestWorth Android

## Bắt đầu phiên

1. Đọc toàn bộ [LEDGER.md](LEDGER.md) từ đĩa, và đọc lại sau mỗi lần compact context. Nếu nội dung bị cắt, đọc theo từng đoạn cho đến hết. Đọc thêm [README.md](README.md) và [docs/WEB_BRIDGE.md](docs/WEB_BRIDGE.md) nếu công việc liên quan tới bridge với web app.
2. Chạy `git status --short --branch`, `git log -3 --oneline`, `git worktree list`. Xem diff liên quan, kể cả tệp chưa được Git theo dõi. Không ghi đè công việc dở dang.
3. Đối chiếu yêu cầu mới nhất của người dùng với trạng thái nhánh, PR đang mở và spec/plan đã duyệt (nếu có). Không tự coi bản nháp là đã duyệt.

## Ledger

[LEDGER.md](LEDGER.md) là nhật ký quyết định. Ghi ngay mọi quyết định sản phẩm, kỹ thuật và quy trình, kể cả đổi ý, phương án bị loại và ngoại lệ. Không chờ đến cuối phiên.

- Mã quyết định không trùng giữa các nhánh. Trước khi đặt mã mới, lấy mã lớn nhất trên mọi nhánh remote rồi cộng một:
  `git fetch origin && for b in $(git branch -r --format='%(refname:short)' | grep -v HEAD); do git show $b:LEDGER.md 2>/dev/null; done | grep -o '^| D[0-9]*' | tr -dc '0-9\n' | sort -n | tail -1`
- Cập nhật Điểm tiếp tục sau mỗi mốc, kết quả kiểm thử quan trọng, thay đổi trạng thái duyệt và trước bàn giao.
- Khi commit thay đổi, đưa cả cập nhật LEDGER.md liên quan vào cùng commit.
- Chỉ ghi kết luận và lý do có thể kiểm chứng. Không lưu thông tin xác thực, keystore, mật khẩu hay dữ liệu cá nhân của người dùng.

## Quy trình làm tính năng

Mỗi tính năng hoặc thay đổi có ảnh hưởng hành vi đi theo thứ tự:

1. **Spec:** mô tả mục tiêu, phạm vi, ngoài phạm vi, hành vi người dùng, quyền hệ thống cần dùng và rủi ro. Trình người dùng review.
2. **Duyệt spec:** chỉ sang bước sau khi người dùng đồng ý. Nếu họ sửa, cập nhật spec và hỏi lại.
3. **Plan:** liệt kê các tệp đổi, thứ tự bước, cách kiểm thử. Trình người dùng duyệt trước khi sửa mã.
4. **Code:** làm trên nhánh riêng, theo plan đã duyệt. Thay đổi ngoài plan phải hỏi lại.
5. **Kiểm thử:** chạy các lệnh ở mục Kiểm thử dưới đây, ghi kết quả.
6. **PR:** push nhánh, mở PR vào `main` theo mẫu ở mục PR. Báo số PR cho người dùng.
7. **Merge:** chỉ merge khi CI của commit cuối đạt và người dùng đã duyệt PR hoặc yêu cầu merge. Dùng merge commit. Sau khi merge, xóa nhánh đã merge.

Thay đổi nhỏ không đổi hành vi (sửa chính tả, sửa tài liệu, chỉnh CI) có thể bỏ bước 1–3, nhưng vẫn làm trên nhánh và mở PR.

## Agent và skill

Tính năng chạy cùng web ở `/Users/admin/code/so-chi-tieu` (xem mục "Quy trình làm tính năng (nhiều agent)" trong AGENTS.md của repo đó). Agent ở `~/.claude/agents/`:

| Bước | Agent (model) | Skill nạp sẵn |
|---|---|---|
| Spec | `product-designer` (opus) | `brainstorming` |
| Thiết kế | `ux-ui` (sonnet) | `brainstorming` |
| Code Android | `dev-android` (sonnet) | `test-driven-development`, `verification-before-completion` |
| Kiểm thử | `qa` (haiku) | `verification-before-completion`, `systematic-debugging` |

- Agent chính dùng `writing-plans`, `executing-plans` hoặc `subagent-driven-development`, `dispatching-parallel-agents`, `receiving-code-review`. `dev-android` thêm `using-git-worktrees`, `systematic-debugging` (khi sửa bug), `finishing-a-development-branch` khi cần.
- Mọi agent dùng Caveman: output ngắn, đủ dữ kiện kỹ thuật, bằng chứng, bước tiếp theo.
- Đổi bridge ảnh hưởng web thì báo agent chính để giao `dev-web`. Cổng duyệt spec, plan và merge như mục Quy trình làm tính năng; người dùng tự merge PR.

## Nhánh và worktree

- **Không commit hay push thẳng `main` khi thay đổi có mã (Kotlin, XML, Gradle, CI).** Các thay đổi đó đi qua nhánh riêng và PR.
- **Thay đổi chỉ là tài liệu** (`*.md`, không đổi mã hay cấu hình build) được commit thẳng vào `main`, không cần PR. Ví dụ: AGENTS.md, LEDGER.md, README.md, docs/. Vẫn cập nhật LEDGER.md nếu có quyết định mới trong cùng commit.
- Tên nhánh: `claude/<chủ-đề>` cho việc của agent, `feat/<chủ-đề>` cho tính năng dài. Chữ thường không dấu, nối bằng gạch ngang, mô tả nội dung, ví dụ `feat/permission-reminder`. Không dùng tên tự sinh kiểu `claude/clever-mccarthy-3atdg9`.
- Mỗi phiên agent làm việc trong worktree riêng, không sửa trực tiếp checkout chính:
  ```bash
  git fetch origin && git worktree add /private/tmp/nw-<chủ-đề> -b feat/<chủ-đề> origin/main
  ```
  Chạy `git worktree list` trước để không dùng chung nhánh hoặc thư mục với phiên khác. Một nhánh chỉ checkout ở một worktree. Xong việc và PR đã merge hoặc đóng thì `git worktree remove <đường-dẫn>`.
- Yêu cầu mới liên quan tới nhánh chưa merge (sửa tiếp, review, bổ sung) thì làm tiếp trên chính nhánh đó, không tạo nhánh mới. Không rõ thì hỏi người dùng.
- Trước khi xin duyệt, merge `origin/main` vào nhánh nếu `main` đã đi tiếp. Không force-push `main`.

## Kiểm thử

Chạy trong worktree, cần JDK 17 và Android SDK 35:

```bash
./gradlew testDebugUnitTest   # unit test
./gradlew lintDebug           # lint, giống CI
./gradlew assembleDebug       # APK debug
```

Nếu máy không đủ JDK/SDK, ghi rõ trong PR là chưa chạy local và dựa vào CI. Không báo "đã kiểm thử" cho lệnh chưa chạy.

## Pull request

Mỗi nhánh push lên GitHub mở một PR mới vào `main`. Nhánh đã có PR mở thì chỉ push thêm commit. PR có các mục:

- **Tóm tắt:** thay đổi gì và vì sao, một đến vài gạch đầu dòng.
- **Ledger:** mã quyết định trong [LEDGER.md](LEDGER.md) và trạng thái duyệt (spec/plan đã duyệt, hoặc người dùng yêu cầu làm luôn). Mục này phải khớp với LEDGER.md trong cùng PR.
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

- Chưa commit hay push nếu người dùng chưa yêu cầu rõ.
- Báo đúng kết quả: lệnh nào fail thì nói rõ kèm output, bước nào bỏ qua thì nói rõ.
