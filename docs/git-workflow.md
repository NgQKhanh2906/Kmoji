# Quy trình Quản lý Mã nguồn (Git Workflow) — Kmoji

Tài liệu này quy định chiến lược phân nhánh, chuẩn Commit Message (Conventional Commits), quy trình đồng bộ bản vá từ upstream **HeliBoard**, quy tắc an toàn Git và yêu cầu tuân thủ giấy phép **GPL-3.0** cho dự án **Kmoji** (`com.kmoji.keyboard`).

---

## 1. Chiến lược Phân nhánh (Branching Strategy)

Phù hợp với mô hình **1 sinh viên phát triển độc lập (Solo Student Developer)** kế thừa fork từ `Helium314/HeliBoard`, kho lưu trữ duy trì 3 nhánh dài hạn và các nhánh tính năng ngắn hạn:

| Tên nhánh | Vai trò | Quy tắc bảo vệ |
| :--- | :--- | :--- |
| **`main`** | Nhánh ổn định, luôn biên dịch được APK Release và dùng để gắn tag phát hành (`v1.0.0-alpha`, `v1.0.0`). | Không commit trực tiếp; chỉ nhận merge từ `develop` sau khi đã chạy pass test và kiểm thử trên **Redmi Note 13 Pro 5G**. Cấm `push --force`. |
| **`develop`** | Nhánh tích hợp chính của các Task trong từng Phase thuộc `docs/roadmap.md`. | Chỉ merge nhánh `feature/*` hoặc `fix/*` khi `./gradlew testDebugUnitTest` và `assembleDebug` chạy thành công. Cấm `push --force`. |
| **`upstream-heliboard`** | Nhánh gương (mirror) theo dõi nguyên trạng mã nguồn gốc `Helium314/HeliBoard`. | Không bao giờ sửa code trực tiếp trên nhánh này; chỉ cập nhật bằng `git fetch upstream` và fast-forward. |

### Quy ước Đặt tên Nhánh Làm việc Ngắn hạn
- **`feature/<ten-tinh-nang>`**: Phát triển tính năng mới (ví dụ: `feature/telex-engine`, `feature/sticker-delivery-4-tier`, `feature/studio-outline`).
- **`fix/<ten-loi>`**: Sửa lỗi (ví dụ: `fix/hyperos-bottom-inset`, `fix/zip-slip-guard`, `fix/telex-backspace-uoi`).
- **`docs/<ten-tai-lieu>`**: Cập nhật tài liệu đặc tả (ví dụ: `docs/initial-spec-14-files`, `docs/update-api-error-codes`).
- **`refactor/<ten-module>`**: Tái cấu trúc mã nguồn không đổi hành vi nghiệp vụ (ví dụ: `refactor/sticker-repository-wal`).
- **`test/<ten-bo-test>`**: Bổ sung Unit Test hoặc Instrumentation Test (ví dụ: `test/tone-placement-edge-cases`).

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
- **`chore`**: Công việc bảo trì (cập nhật Gradle wrapper, `.gitignore`, version catalog).

### 2.2. Danh sách `scope` chuẩn của Kmoji
- `ime`: Điểm móc nối trong `helium314.keyboard.*` và vòng đời `LatinIME`.
- `telex`: Bộ gõ Tiếng Việt `TelexProcessor`, `VniProcessor`, `TonePlacementRules`, `EnglishWordFilter`.
- `toolbar`: Thanh tiện ích cố định 44dp và gợi ý sticker theo từ đang gõ.
- `drawer`: Ngăn Sticker, Emoji, Kaomoji, Clipboard, Quick Phrases.
- `delivery`: Pipeline gửi sticker 4 tầng (`commitContent`, GIF transcode, Clipboard, Share Intent).
- `studio`: Sticker Maker Studio (ML Kit, cọ sửa mask, bo viền, chèn chữ, xuất WebP).
- `catalog`: Static Catalog API, `PackDownloadWorker`, `CatalogScreen`.
- `db`: `KmojiDatabase`, DAO, FTS4, DataStore, `StickerFileStore`.
- `redmi`: Lớp tương thích HyperOS/MIUI (`HyperOsInsetsHelper`, `GestureExclusionHelper`, Onboarding Redmi).
- `docs`: Bộ tài liệu đặc tả.

### 2.3. Bảng Ví dụ Commit Đúng và Sai

| Đúng chuẩn | Sai chuẩn (tránh dùng) | Lý do |
| :--- | :--- | :--- |
| `feat(telex): add undo on repeated tone keys` | `update telex` | Thiếu type, scope và mô tả không rõ hành vi |
| `fix(redmi): read dynamic navigationBars inset on HyperOS` | `fix bug redmi` | Không nêu rõ nguyên nhân kỹ thuật đã sửa |
| `perf(drawer): downsample sticker thumbnails to 160px` | `faster scroll` | Thiếu tiền tố `perf` và phạm vi |
| `test(delivery): cover Zalo and WhatsApp fallback routing` | `add tests` | Không ghi rõ module và case kiểm thử |
| `feat(studio): render white outline via alpha dilation` | `done task 21` | Commit message phải mô tả thay đổi, không chỉ ghi số task |
| `docs(docs): add 14 initial Kmoji spec files` | `docs` | Thiếu mô tả nội dung |
| `ci(catalog): validate pack sha256 and webp size limit` | `yaml` | Không diễn giải mục đích workflow |
| `chore(ime): sync upstream HeliBoard security patch` | `merge stuff` | Khó truy vết khi quay lại lịch sử Git |

---

## 3. Quy trình Làm việc Cho Từng Task (`TASK-01` đến `TASK-24`)

1. Đồng bộ nhánh `develop` mới nhất:
   ```powershell
   git checkout develop
   git pull origin develop
   ```
2. Tạo nhánh làm việc theo chuẩn từ `develop`:
   ```powershell
   git checkout -b feature/task-06-telex-processor
   ```
3. Cập nhật dòng trạng thái tương ứng trong `docs/worklog.md` sang `IN_PROGRESS`.
4. Triển khai code đúng phạm vi file liệt kê trong `docs/roadmap.md` (không sửa lan sang file ngoài phạm vi).
5. Chạy kiểm thử tự động trước khi commit:
   ```powershell
   .\gradlew.bat testDebugUnitTest assembleDebug
   ```
6. Đánh dấu `DONE` và ghi chú kết quả kiểm thử thực tế vào `docs/worklog.md`.
7. Stage có chọn lọc, commit theo chuẩn Conventional Commits (ghi `Refs: TASK-06` ở thân commit nếu cần), push lên GitHub và mở Pull Request vào `develop` (Squash & Merge để giữ lịch sử gọn).

---

## 4. Quy trình Kéo Bản vá từ Upstream HeliBoard

Nhờ chỉ chèn 4 hook tối thiểu vào `helium314/keyboard/` (`LatinIME.java`, `InputLogic.java`, `KeyboardSwitcher.java`, `MainKeyboardView.java`), việc đồng bộ bản sửa lỗi từ HeliBoard thực hiện theo 4 bước an toàn:

```powershell
# 1. Cập nhật nhánh gương upstream-heliboard
git checkout upstream-heliboard
git fetch upstream
git merge --ff-only upstream/main

# 2. Tạo nhánh thử nghiệm từ develop để xử lý xung đột tách biệt
git checkout develop
git checkout -b chore/sync-heliboard-upstream
git merge upstream-heliboard

# 3. Kiểm tra 4 file hook, chạy lại toàn bộ unit test và test trên Redmi Note 13 Pro 5G
.\gradlew.bat testDebugUnitTest assembleDebug
```
Chỉ merge `chore/sync-heliboard-upstream` vào `develop` sau khi đã kiểm tra lại cảm giác gõ 2 ngón, bộ gõ Telex và insets HyperOS.

---

## 5. Quy tắc An toàn Git & Tuân thủ Giấy phép GPL-3.0

1. **Cấm tuyệt đối đưa tệp bí mật/cục bộ lên Git:** Không commit `*.jks`, `*.keystore`, `local.properties`, `.env`, hoặc ảnh cá nhân dùng test Studio.
2. **Thao tác Git nhạy cảm:** Cấm `git push --force` lên `main`/`develop`. Trước khi chạy `git reset --hard`, `git clean -fd` hoặc `git rebase` viết lại lịch sử nhánh đã đẩy lên remote, bắt buộc tạo nhánh sao lưu tạm (`backup/ten-nhanh`).
3. **Tuân thủ GPL-3.0:** Mọi tag phát hành (`v1.0.0`, `v1.0.1`...) có đính kèm file `.apk` trên GitHub Releases phải công khai tương ứng mã nguồn đầy đủ đúng commit tag đó, giữ nguyên file `LICENSE` (GPL-3.0) và `THIRD_PARTY_NOTICES.md`.
