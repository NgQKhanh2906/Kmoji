# Quy trình Quản lý Mã nguồn (Git Workflow) — Kmoji

Tài liệu này quy định chiến lược phân nhánh, chuẩn Commit Message (Conventional Commits), quy trình làm việc từng Task và quy tắc an toàn Git cho dự án **Kmoji** (`com.kmoji.keyboard`).

---

## 1. Chiến lược Phân nhánh (Branching Strategy)

Phù hợp với mô hình **1 người phát triển độc lập kết hợp Cloud Build trên GitHub Actions**, kho lưu trữ duy trì 2 nhánh dài hạn và các nhánh công việc ngắn hạn:

| Tên nhánh | Vai trò | Quy tắc bảo vệ |
| :--- | :--- | :--- |
| **`main`** | Nhánh ổn định, luôn biên dịch được APK và dùng để gắn tag phát hành (`v1.0.0-alpha`, `v1.0.0`). | Không commit trực tiếp; chỉ nhận merge từ `develop` qua Pull Request sau khi CI xanh và đã cài thử APK trên thiết bị Android. Cấm `push --force`. |
| **`develop`** | Nhánh tích hợp chính của các Task trong từng Phase thuộc `docs/roadmap.md`. | Chỉ merge nhánh `feature/*`, `fix/*`, `docs/*` qua Pull Request khi workflow `android-ci.yml` chạy thành công. Cấm `push --force`. |

### Quy ước Đặt tên Nhánh Làm việc Ngắn hạn
- **`feature/<ten-tinh-nang>`**: Phát triển tính năng mới (ví dụ: `feature/task-01-project-setup`, `feature/sticker-delivery-4-tier`, `feature/studio-outline`).
- **`fix/<ten-loi>`**: Sửa lỗi (ví dụ: `fix/hyperos-bottom-inset`, `fix/zip-slip-guard`).
- **`docs/<ten-tai-lieu>`**: Cập nhật tài liệu đặc tả (ví dụ: `docs/rearchitecture-kotlin-cloud`).
- **`refactor/<ten-module>`**: Tái cấu trúc mã nguồn không đổi hành vi nghiệp vụ.
- **`ci/<ten-workflow>`**: Thay đổi GitHub Actions workflow.
- **`test/<ten-bo-test>`**: Bổ sung Unit Test hoặc Instrumentation Test.

---

## 2. Chuẩn Commit Message (Conventional Commits)

Mọi commit tuân thủ cấu trúc:

```text
<type>(<scope>): <mô tả ngắn gọn bằng động từ nguyên thể>

[Phần thân tùy chọn: giải thích tại sao thay đổi, tham chiếu mã TASK-XX]
```

### 2.1. Danh sách `type` chuẩn
- **`feat`**: Thêm tính năng mới.
- **`fix`**: Sửa lỗi kỹ thuật hoặc hành vi sai.
- **`docs`**: Thay đổi tài liệu (`README.md`, `docs/*.md`).
- **`refactor`**: Chỉnh sửa cấu trúc code không thêm tính năng và không sửa bug.
- **`test`**: Thêm hoặc cập nhật Unit Test / Instrumentation Test.
- **`perf`**: Tối ưu hiệu năng (ví dụ giảm jank 120Hz, giảm RAM Coil cache).
- **`ci`**: Thay đổi GitHub Actions workflows hoặc script kiểm tra.
- **`chore`**: Công việc bảo trì (Gradle wrapper, `.gitignore`, version catalog).

### 2.2. Danh sách `scope` chuẩn của Kmoji
- `ime`: `KmojiStickerImeService` và vòng đời Compose trong `InputMethodService`.
- `drawer`: Ngăn Sticker, Emoji, Kaomoji, Clipboard, Quick Phrases.
- `delivery`: Pipeline gửi sticker 4 tầng (`commitContent`, GIF, PNG, Clipboard, Share Intent).
- `studio`: Sticker Maker Studio (ML Kit, cọ sửa mask, bo viền, chèn chữ, xuất WebP).
- `catalog`: Static Catalog API, `PackDownloadWorker`, `CatalogScreen`.
- `db`: `KmojiDatabase`, DAO, `stickers_fts`, DataStore, `StickerFileStore`.
- `redmi`: Lớp tương thích HyperOS/MIUI (`HyperOsInsetsHelper`, `GestureExclusionHelper`, Onboarding Redmi).
- `ci`: GitHub Actions workflows.
- `docs`: Bộ tài liệu đặc tả.

### 2.3. Bảng Ví dụ Commit Đúng và Sai

| Đúng chuẩn | Sai chuẩn (tránh dùng) | Lý do |
| :--- | :--- | :--- |
| `docs(docs): rewrite core architecture for 100% Kotlin and Cloud Build` | `update docs` | Thiếu scope và mô tả không rõ phạm vi |
| `fix(redmi): read dynamic navigationBars inset on HyperOS` | `fix bug redmi` | Không nêu rõ nguyên nhân kỹ thuật đã sửa |
| `perf(drawer): downsample sticker thumbnails to 160px` | `faster scroll` | Thiếu tiền tố `perf` và phạm vi |
| `test(delivery): cover Zalo and WhatsApp fallback routing` | `add tests` | Không ghi rõ module và case kiểm thử |
| `feat(studio): render white outline via alpha dilation` | `done task 11` | Commit message phải mô tả thay đổi, không chỉ ghi số task |
| `ci(android): build debug apk on pull request` | `yaml` | Không diễn giải mục đích workflow |

---

## 3. Quy trình Làm việc Cho Từng Task (`TASK-01` đến `TASK-16`)

1. Đồng bộ nhánh `develop` mới nhất:
   ```powershell
   git checkout develop
   git pull origin develop
   ```
2. Tạo nhánh làm việc theo chuẩn từ `develop`:
   ```powershell
   git checkout -b feature/task-01-project-setup
   ```
3. Cập nhật dòng trạng thái tương ứng trong `docs/worklog.md` sang `IN_PROGRESS`.
4. Triển khai code đúng phạm vi file liệt kê trong `docs/roadmap.md`.
5. Push nhánh lên GitHub, mở Pull Request vào `develop` và chờ **GitHub Actions (`android-ci.yml`)** chạy xanh (`testDebugUnitTest`, `lintDebug`, `assembleDebug`).
6. Tải artifact `kmoji-debug-apk` từ GitHub Actions cài thử lên điện thoại Android thật để kiểm chứng thực tế (với các task có UI/IME).
7. Đánh dấu `DONE` vào `docs/worklog.md`, cập nhật commit cuối và thực hiện **Squash & Merge** PR vào `develop`.

---

## 4. Quy tắc An toàn Git & Bản quyền

1. **Cấm tuyệt đối đưa tệp bí mật/cục bộ lên Git:** Không commit `*.jks`, `*.keystore`, `local.properties`, `.env`, hoặc ảnh cá nhân dùng test Studio.
2. **Thao tác Git nhạy cảm:** Cấm `git push --force` lên `main`/`develop`. Trước khi chạy `git reset --hard`, `git clean -fd` hoặc `git rebase` trên nhánh đã đẩy lên remote, bắt buộc tạo nhánh sao lưu tạm (`backup/ten-nhanh`).
3. **Tuân thủ bản quyền mở:** Mọi bản phát hành cần giữ nguyên `LICENSE` (MIT cho code Kmoji) và `THIRD_PARTY_NOTICES.md` (ghi công MIT / Apache 2.0 / CC-BY-SA 4.0 / CC0 cho tài nguyên sticker và font).
