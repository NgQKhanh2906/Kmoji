# Nhật ký Thực thi Dự án (Worklog) — Kmoji

Bảng theo dõi tiến độ triển khai thực tế của dự án **Kmoji** (`com.kmoji.keyboard`), đồng bộ 100% mã Task (`TASK-01` đến `TASK-24`) với [`docs/roadmap.md`](roadmap.md).

---

## Quy ước Trạng thái
- `TODO`: Chưa bắt đầu.
- `IN_PROGRESS`: Đang thực hiện trên nhánh `feature/*`.
- `DONE`: Đã hoàn thành tất cả các Step trong `docs/roadmap.md`, pass GitHub Actions CI (`testDebugUnitTest`, `lintDebug`, `assembleDebug`) và kiểm chứng đầu ra tương ứng.
- `BLOCKED`: Đang gặp vướng mắc cần xử lý.

---

## Bảng Theo dõi Tiến độ 24 Task

| Mã Task | Giai đoạn | Tên Task | Nhánh Git | Trạng thái | Ghi chú & Kết quả Kiểm thử |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `TASK-01` | Phase 1 | Khởi tạo Gradle Project Kotlin/Compose & Workflow `android-ci.yml` ra APK đầu tiên | `—` | `TODO` | — |
| `TASK-02` | Phase 1 | Thiết lập `KmojiPreferences` (DataStore) & `AppContainer` Skeleton | `—` | `TODO` | — |
| `TASK-03` | Phase 1 | Thiết lập `KmojiDatabase` (8 bảng Room WAL + `stickers_fts` FTS4) | `—` | `TODO` | — |
| `TASK-04` | Phase 1 | Thiết lập `KmojiFileProvider` (5 thư mục), `StickerFileStore`, `GifCacheStore` & `PngCacheStore` | `—` | `TODO` | — |
| `TASK-05` | Phase 1 | Chuẩn bị Tài nguyên Tĩnh (`assets/`, `res/`) & `BundledPackSeeder` | `—` | `TODO` | — |
| `TASK-06` | Phase 2 | Triển khai `VietnameseTagNormalizer` & `StickerRepository` (đầy đủ CRUD) | `—` | `TODO` | — |
| `TASK-07` | Phase 2 | Triển khai `UtilityRepository` & `ClipboardMonitor` (lọc `EXTRA_IS_SENSITIVE`) | `—` | `TODO` | — |
| `TASK-08` | Phase 2 | Triển khai `PngTranscoder`, `GifTranscoder` & `MimeNegotiator` | `—` | `TODO` | — |
| `TASK-09` | Phase 2 | Triển khai `ClipboardFallbackHandler`, `ShareIntentFallbackHandler` & `StickerDeliveryManager` | `—` | `TODO` | — |
| `TASK-10` | Phase 3 | Thiết lập `KmojiTheme` (Light/Dark AMOLED), `KmojiNavHost` & Shared UI Components | `—` | `TODO` | — |
| `TASK-11` | Phase 3 | Xây dựng `catalog-static/` (5 bộ mẫu mở), `build_catalog.py` & `catalog-validate.yml` | `—` | `TODO` | — |
| `TASK-12` | Phase 3 | Triển khai `CatalogApiService` (OkHttp + `ETag`) & `CatalogRepository` | `—` | `TODO` | — |
| `TASK-13` | Phase 3 | Triển khai `PackDownloadWorker` (Resume `Range`, SHA-256 & Zip Slip Guard) | `—` | `TODO` | — |
| `TASK-14` | Phase 3 | Triển khai `CatalogScreen`, `PackDetailScreen` & `CatalogViewModel` | `—` | `TODO` | — |
| `TASK-15` | Phase 3 | Triển khai `MyPacksScreen`, `PackEditorScreen` & Chia sẻ Trực tiếp từ App | `—` | `TODO` | — |
| `TASK-16` | Phase 4 | Triển khai `StickerStudioActivity` (Photo Picker / Camera) & `SubjectSegmenterHelper` | `—` | `TODO` | — |
| `TASK-17` | Phase 4 | Triển khai `MaskBrushEngine` (Cọ Tẩy/Khôi phục + Kính lúp + Undo/Redo 15 bước) | `—` | `TODO` | — |
| `TASK-18` | Phase 4 | Triển khai Crop, `StickerOutlineRenderer` & `TextOverlayState` | `—` | `TODO` | — |
| `TASK-19` | Phase 4 | Triển khai `WebpStickerExporter` (`512x512` `< 150 KB`) & Lưu Trực tiếp vào Thư viện | `—` | `TODO` | — |
| `TASK-20` | Phase 5 | Triển khai `KmojiStickerImeService`, `ImeComposeLifecycleOwner` & Lớp Tương thích HyperOS | `—` | `TODO` | — |
| `TASK-21` | Phase 5 | Triển khai `StickerDrawerScreen` (Tìm kiếm FTS4, Lưới 4 cột, Pack Bar & Banner 4 tầng) | `—` | `TODO` | — |
| `TASK-22` | Phase 5 | Triển khai `EmojiKaomojiPanel`, `ClipboardPanel` & `QuickPhrasePanel` | `—` | `TODO` | — |
| `TASK-23` | Phase 6 | Triển khai `OnboardingScreen`, `RedmiOptimizationChecklist`, `SettingsScreen` & `QuickPhraseEditorScreen` | `—` | `TODO` | — |
| `TASK-24` | Phase 6 | Thiết lập `android-release.yml`, Kiểm thử Tổng thể Redmi Note 13 Pro 5G & Phát hành `v1.0.0` | `—` | `TODO` | — |

---

## Nhật ký Mốc Quan trọng (Changelog)

### 2026-12-25 — Hoàn thiện Lộ trình Chi tiết 24 Task (Chống AI Slop)
- Chia lại toàn bộ lộ trình trong `docs/roadmap.md` thành **6 Phase / 24 Task độc lập** (`TASK-01..TASK-24`), mỗi task khóa rõ Files, Interfaces (`Consumes`/`Produces`), từng Step thực hiện kèm test case và lệnh kiểm chứng cụ thể.
- Bổ sung cơ chế dùng `gradle/actions/setup-gradle@v4` (`gradle-version: "8.10.2"`) ở `TASK-01` để Cloud CI build được ngay mà không cần máy cá nhân cài Gradle hay tạo `gradle-wrapper.jar` thủ công.
- Đồng bộ `docs/folder-structure.md` và `docs/worklog.md` khớp 100% với tên file và mã task mới.

### 2026-12-25 — Tái thiết kế kiến trúc sang 100% Kotlin + Cloud Build (Phương án A)
- Loại bỏ phương án fork HeliBoard (C++ NDK/JNI) + bộ gõ Telex/VNI để giữ Gboard gõ chữ và tập trung vào Studio + Kho Sticker + Bàn phím Sticker phụ.
