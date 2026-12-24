# Quy trình Quản lý Mã nguồn & Workflow Làm việc (Git & Execution Workflow) — Kmoji

Tài liệu này quy định toàn bộ quy trình phát triển từ gốc lên (Bottom-Up), chiến lược phân nhánh, chuẩn Conventional Commits, cổng kiểm duyệt giữa các tầng (Layer Gates), quy trình làm việc 9 bước cho từng Task (`TASK-01..TASK-36`) và quy tắc bảo mật/an toàn Git cho dự án **Kmoji** (`com.kmoji.keyboard`).

---

## 1. Kiến trúc Luồng Xây dựng Từ Gốc lên (Bottom-Up Layer Gates)

Không nhảy cóc sang bước sau khi tầng trước chưa xanh CI và chưa pass kiểm thử. Mỗi Phase kết thúc bằng một **Cổng Kiểm duyệt (Gate)**:

```text
Phase 1: Hạ tầng & Bảo mật (TASK-01..06)
   |-- [Gate 1] android-ci.yml + security-check.yml xanh; Manifest/Integrity/Sanitizer pass 100%
   v
Phase 2: Database & Lưu trữ Cục bộ (TASK-07..12)
   |-- [Gate 2] Room Schema JSON sinh sạch; FTS4, Cascade, FileProvider 5 thư mục, LRU Cache, Seeder pass 100%
   v
Phase 3: Backend / Domain Logic (TASK-13..22)
   |-- [Gate 3] 100% nghiệp vụ (Search, Delivery 4 tầng, Catalog MockWebServer, ZipBomb, Studio Core) pass JVM test trước khi vẽ UI thật
   v
Phase 4: Frontend Giai đoạn 1 — Wireframe & Interactive Demo APK (TASK-23..26)
   |-- [Gate 4 - UX Sign-off] Cài APK Demo từ GitHub Actions lên điện thoại thật; duyệt bố cục, vùng chạm, Light/Dark AMOLED
   v
Phase 5: Frontend Giai đoạn 2 — Kết nối Frontend Thực tế & IME (TASK-27..33)
   |-- [Gate 5] Toàn bộ màn hình Companion App, Studio và KmojiStickerImeService chạy nối với Repository thật
   v
Phase 6: Security Hardening Audit, Release & Nghiệm thu Redmi (TASK-34..36)
   `-- [Gate 6 - Release] SecurityHardeningTest + R8 < 25MB + Kiểm thử thiết bị thật pass -> Merge main & Tag v1.0.0
```

---

## 2. Quy trình Làm việc 9 Bước Cho Từng Task (`TASK-01` đến `TASK-36`)

Áp dụng cho mọi lần AI Coding Agent hoặc lập trình viên thực hiện 1 Task:

1. **Đồng bộ `develop` & Mở nhánh mới:**
   ```powershell
   git checkout develop
   git pull origin develop
   git checkout -b feature/task-XX-ten-task
   ```
2. **Khóa phạm vi & Cập nhật trạng thái:**
   - Đọc đúng mục `TASK-XX` trong [`docs/roadmap.md`](roadmap.md) (Files, Interfaces `Consumes`/`Produces`, Steps, Review Focus).
   - Cập nhật dòng tương ứng trong [`docs/worklog.md`](worklog.md) thành `IN_PROGRESS` kèm tên nhánh.
   - Không sửa file ngoài phạm vi `TASK-XX` nếu không có lý do kỹ thuật rõ ràng.
3. **Viết Test Trước (Red Step — chống AI Slop):**
   - Với mọi Task có logic/ViewModel/Repository/Security, viết đúng các ca kiểm thử đã khóa trong `TASK-XX` (bao gồm cả ca lỗi và ca biên).
   - Xác nhận bài test thất bại đúng lý do chưa có code cài đặt (khi chạy trên CI hoặc máy có JDK).
4. **Triển khai Code Đúng Chữ ký (Green Step):**
   - Cài đặt đúng tên class, tên hàm, tham số và kiểu trả về đã ghi trong `Interfaces` để không phá vỡ Task kế tiếp.
   - Không giữ code mẫu thừa, không `TODO` bỏ ngỏ, không nuốt exception im lặng.
5. **Kiểm tra Tự động Cục bộ / Cloud CI Gate:**
   - Push nhánh lên `origin`, mở Pull Request vào `develop`.
   - Chờ cả 2 workflow trên GitHub Actions chạy xanh:
     - `Kmoji Android CI` (`gradle testDebugUnitTest --stacktrace`, `gradle lintDebug`, `gradle assembleDebug`)
     - `Kmoji Security Gate` (quét rò rỉ secret, `detekt`, kiểm tra lint bảo mật)
     - *(Nếu có đụng `catalog-static/**`)* `Validate Static Sticker Catalog`.
6. **Xử lý khi CI Đỏ (Troubleshooting Loop):**
   - Đọc log lỗi cụ thể từ GitHub Actions, xác định nguyên nhân gốc (root cause), sửa trên đúng nhánh `feature/task-XX-*`, commit sửa lỗi và push lại.
   - Nếu quá 3 lượt sửa chưa thông, dừng lại rà soát lại thiết kế của Task đó trước khi viết thêm code.
7. **Kiểm thử Thực tế trên Điện thoại Android (Bắt buộc ở Gate 1, Gate 4, Gate 5, Gate 6):**
   - Người dùng tải Artifact `kmoji-debug-apk` từ GitHub Actions (mục **Actions -> Summary -> Artifacts**), cài đè lên điện thoại Android.
   - Kiểm tra trực tiếp theo danh sách hành vi ở Step cuối của Task và phản hồi kết quả (đạt / lỗi cụ thể kèm ảnh chụp màn hình).
8. **Chốt `DONE` vào `docs/worklog.md`:**
   - Ghi lại kết quả kiểm thử thực tế (số test pass, tên workflow xanh, kết quả cài APK nếu có) và đổi trạng thái sang `DONE`.
9. **Merge vào `develop` & Dọn nhánh:**
   - Thực hiện **Squash & Merge** PR vào `develop` để lịch sử git gọn theo từng Task.
   - Xóa nhánh `feature/task-XX-*` đã merge và đồng bộ lại `develop` cục bộ.

---

## 3. Quy trình Phối hợp giữa Bạn & AI Agent (Mô hình Không Cài Android Studio)

| Vai trò | Trách nhiệm chính |
| :--- | :--- |
| **AI Coding Agent** | Đọc spec & task -> viết code + Unit Test/Robolectric Test chuẩn xác -> kiểm tra tính nhất quán giữa các module -> tạo nhánh, commit, push (hoặc chuẩn bị nhánh để mở PR) -> đọc log lỗi GitHub Actions nếu CI đỏ và sửa tới khi xanh. |
| **Bạn (Product Owner & Tester trên máy thật)** | Duyệt nhánh PR / merge trên GitHub (hoặc cấp quyền `gh`) -> tải `.apk` từ GitHub Actions về điện thoại Android cài thử ở các mốc UI/Demo/IME -> phản hồi trải nghiệm thật (bố cục, cảm giác bấm, HyperOS, Zalo/Messenger/WhatsApp). |

---

## 4. Chiến lược Phân nhánh (Branching Strategy)

| Tên nhánh | Vai trò | Quy tắc bảo vệ |
| :--- | :--- | :--- |
| **`main`** | Nhánh ổn định, luôn biên dịch được APK Release và dùng gắn tag phát hành (`v1.0.0`). | Không commit trực tiếp; chỉ nhận merge từ `develop` qua PR sau khi pass Gate 6 (`TASK-34..36`). Cấm `push --force`. |
| **`develop`** | Nhánh tích hợp chính của các Task (`TASK-01..TASK-36`). | Chỉ nhận merge từ `feature/*`, `fix/*`, `docs/*`, `security/*` qua PR khi CI xanh. Cấm `push --force`. |

### Quy ước Đặt tên Nhánh Ngắn hạn
- **`feature/task-XX-<ten>`**: Triển khai từng task tính năng (ví dụ: `feature/task-01-project-setup`, `feature/task-24-wireframe-companion`).
- **`security/<ten-bao-mat>`**: Các task hoặc bản vá bảo mật (ví dụ: `security/task-03-integrity-guard`, `security/zip-bomb-fix`).
- **`fix/<ten-loi>`**: Sửa lỗi kỹ thuật hoặc lỗi UI từ test máy thật.
- **`docs/<ten-tai-lieu>`**: Cập nhật tài liệu đặc tả.
- **`ci/<ten-workflow>`**: Thay đổi GitHub Actions workflows.

---

## 5. Chuẩn Commit Message (Conventional Commits)

```text
<type>(<scope>): <mô tả ngắn gọn bằng động từ nguyên thể>

[Phần thân tùy chọn: giải thích tại sao thay đổi, tham chiếu mã TASK-XX]
```

- **`type`:** `feat`, `fix`, `security`, `docs`, `refactor`, `test`, `perf`, `ci`, `chore`.
- **`scope`:** `infra`, `security`, `db`, `storage`, `domain`, `catalog`, `delivery`, `studio`, `demo`, `ui`, `ime`, `drawer`, `redmi`, `ci`, `docs`.

| Đúng chuẩn | Sai chuẩn |
| :--- | :--- |
| `security(infra): add APK signature and debugger verification guard` | `add security` |
| `feat(demo): build companion app whiteframe screens and demo fixtures` | `do task 24` |
| `test(delivery): cover zip bomb and zip slip rejection in worker` | `add tests` |
| `fix(redmi): apply dynamic navigationBars bottom padding on HyperOS` | `fix ui` |

---

## 6. Quy tắc An toàn Git & Bảo mật Tuyệt đối

1. **Cấm đưa thông tin nhạy cảm lên Git:** Không bao giờ commit `*.jks`, `*.keystore`, `local.properties`, `.env`, token, hoặc ảnh cá nhân.
2. **Bảo vệ mã nguồn nếu Repo ở chế độ Public:** Nếu bạn lo ngại người khác đọc code tìm cách phá, khuyến nghị chuyển repository GitHub sang **Private** trong quá trình phát triển và khi phân phối APK cho người dùng bên ngoài; nếu để Public dưới giấy phép MIT, không lưu bất kỳ khóa ký số, URL nội bộ nhạy cảm hay dữ liệu riêng tư nào trong repo.
3. **Thao tác Git nhạy cảm:** Cấm `git push --force` lên `main`/`develop`. Luôn kiểm tra `git status` trước khi commit để không đưa file tạm ngoài phạm vi lên kho.
