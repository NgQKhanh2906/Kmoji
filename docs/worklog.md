# Nhật ký Thực thi Dự án (Worklog) — Kmoji

Bảng theo dõi tiến độ triển khai thực tế của dự án **Kmoji** (`com.kmoji.keyboard`), đồng bộ 100% mã Task (`TASK-01` đến `TASK-16`) với [`docs/roadmap.md`](roadmap.md).

---

## Quy ước Trạng thái
- `TODO`: Chưa bắt đầu.
- `IN_PROGRESS`: Đang thực hiện trên nhánh `feature/*`.
- `DONE`: Đã hoàn thành, pass GitHub Actions CI (`testDebugUnitTest`, `lintDebug`, `assembleDebug`) và kiểm tra APK trên máy thật (nếu là task giao diện/IME).
- `BLOCKED`: Đang gặp vướng mắc cần xử lý.

---

## Bảng Theo dõi Tiến độ 16 Task

| Mã Task | Giai đoạn | Tên Task | Nhánh Git | Trạng thái | Ghi chú & Kết quả Kiểm thử |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `TASK-01` | Phase 1 | Khởi tạo Project Kotlin/Compose và GitHub Actions Build APK đầu tiên | `—` | `TODO` | — |
| `TASK-02` | Phase 1 | Thiết lập `AppContainer`, `KmojiDatabase` (Room WAL + FTS4), `KmojiPreferences` & `KmojiFileProvider` | `—` | `TODO` | — |
| `TASK-03` | Phase 1 | Chuẩn bị Tài nguyên Tĩnh & `BundledPackSeeder` | `—` | `TODO` | — |
| `TASK-04` | Phase 2 | Thiết lập `KmojiNavHost`, `KmojiTheme` & Bộ Component Dùng chung | `—` | `TODO` | — |
| `TASK-05` | Phase 2 | Xây dựng `catalog-static/` (5 bộ mẫu mở), `build_catalog.py` & `catalog-validate.yml` | `—` | `TODO` | — |
| `TASK-06` | Phase 2 | Triển khai `CatalogApiService`, `CatalogRepository`, `CatalogScreen` & `PackDetailScreen` | `—` | `TODO` | — |
| `TASK-07` | Phase 2 | Triển khai `PackDownloadWorker` (Resume, SHA-256 & Chống Zip Slip) | `—` | `TODO` | — |
| `TASK-08` | Phase 2 | Triển khai `MyPacksScreen`, `PackEditorScreen` & Chia sẻ Trực tiếp từ App | `—` | `TODO` | — |
| `TASK-09` | Phase 3 | Triển khai `StickerStudioActivity` & `SubjectSegmenterHelper` (ML Kit) | `—` | `TODO` | — |
| `TASK-10` | Phase 3 | Triển khai `MaskBrushEngine` (Cọ Tẩy/Khôi phục + Kính lúp + Undo/Redo 15 bước) | `—` | `TODO` | — |
| `TASK-11` | Phase 3 | Triển khai Crop, `StickerOutlineRenderer` & `TextOverlayState` | `—` | `TODO` | — |
| `TASK-12` | Phase 3 | Triển khai `WebpStickerExporter` & Lưu Trực tiếp vào Thư viện | `—` | `TODO` | — |
| `TASK-13` | Phase 4 | Triển khai `KmojiStickerImeService`, `ImeComposeLifecycleOwner` & `StickerDrawerScreen` | `—` | `TODO` | — |
| `TASK-14` | Phase 4 | Triển khai Pipeline Gửi Sticker 4 Tầng (`StickerDeliveryManager`) | `—` | `TODO` | — |
| `TASK-15` | Phase 4 | Triển khai Ngăn Emoji, Kaomoji, Clipboard Manager & Quick Phrases | `—` | `TODO` | — |
| `TASK-16` | Phase 5 | Triển khai `OnboardingScreen`, `SettingsScreen`, `android-release.yml` & Kiểm thử Redmi | `—` | `TODO` | — |

---

## Nhật ký Mốc Quan trọng (Changelog)

### 2026-12-25 — Tái thiết kế kiến trúc sang 100% Kotlin + Cloud Build (Phương án A)
- Rà soát kiến trúc ban đầu và loại bỏ phương án fork HeliBoard (C++ NDK/JNI) + bộ gõ Telex/VNI để phù hợp hơn với quy trình phát triển gọn nhẹ, giữ nguyên Gboard để gõ chữ và tập trung vào Studio + Kho Sticker + Bàn phím Sticker phụ.
- Cập nhật đồng bộ các tài liệu cốt lõi: `README.md`, `docs/product.md`, `docs/architecture.md`, `docs/folder-structure.md`, `docs/roadmap.md`, `docs/worklog.md`, `docs/git-workflow.md`, `docs/github-setup.md` (tinh gọn thành 5 Phase / 16 Task, build APK qua GitHub Actions).
- Việc tiếp theo: Đồng bộ nốt các tài liệu đặc tả chi tiết (`spec.md`, `design-system.md`, `assets.md`, `database.md`, `api.md`, `deploy.md`) và bắt đầu `TASK-01`.
