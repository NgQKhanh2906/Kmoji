# Nhật ký Tiến độ Thực thi (Worklog) — Kmoji

Tài liệu này theo dõi trạng thái thực thi của toàn bộ **24 Task (`TASK-01` đến `TASK-24`)** khớp chính xác 100% với [`docs/roadmap.md`](roadmap.md).

## Quy ước Trạng thái
- `TODO`: Chưa bắt đầu thực hiện.
- `IN_PROGRESS`: Đang triển khai trên nhánh `feature/*` hoặc `fix/*`.
- `DONE`: Đã hoàn tất code, chạy pass kiểm thử và merge vào `develop`.

---

## Bảng Theo dõi Tiến độ 24 Task

| Mã Task | Tên Task | Trạng thái | Ngày cập nhật | Ghi chú kỹ thuật / Lỗi phát sinh |
| :--- | :--- | :--- | :--- | :--- |
| `TASK-01` | Khởi tạo kho fork HeliBoard và xác minh build gốc | `TODO` | 2026-12-21 | Chờ khởi tạo mã nguồn tại `d:\Khanh\Duan\Kmoji\` |
| `TASK-02` | Thiết lập `KmojiDatabase` (Room WAL + FTS4) và `KmojiPreferences` | `TODO` | 2026-12-21 | Thiết kế chi tiết đã khóa tại `docs/database.md` |
| `TASK-03` | Chuẩn bị tài nguyên tĩnh và `BundledPackSeeder` | `TODO` | 2026-12-21 | Dùng 2 bộ mở hợp pháp (30 WebP) từ `docs/assets.md` |
| `TASK-04` | Thiết lập `KmojiFileProvider`, `StickerFileStore` và `KmojiApplication` | `TODO` | 2026-12-21 | Authority `com.kmoji.keyboard.fileprovider` |
| `TASK-05` | Triển khai `TonePlacementRules` và `EnglishWordFilter` | `TODO` | 2026-12-21 | Hỗ trợ kiểu dấu mới (mặc định) và kiểu cũ |
| `TASK-06` | Triển khai `TelexProcessor` và bộ Unit Test đầy đủ | `TODO` | 2026-12-21 | Mục tiêu tối thiểu 50 test case, độ trễ `< 1ms/phím` |
| `TASK-07` | Triển khai `VniProcessor`, `VietnameseEngine` và Hook #2 (`InputLogic.java`) | `TODO` | 2026-12-21 | Tự tắt trên ô mật khẩu, email, URI, số |
| `TASK-08` | Triển khai lớp tương thích Redmi HyperOS (Hook #1 & Hook #4) | `TODO` | 2026-12-21 | Kiểm tra trực tiếp 3 nút & cử chỉ trên Redmi Note 13 Pro 5G |
| `TASK-09` | Triển khai `ImeComposeLifecycleOwner`, `KmojiToolbarView` và `StickerSuggestionBar` | `TODO` | 2026-12-21 | Toolbar cố định `44dp`, debounce FTS4 `80ms` |
| `TASK-10` | Triển khai `StickerRepository` và `VietnameseTagNormalizer` | `TODO` | 2026-12-21 | Tìm kiếm có dấu/không dấu `< 5ms` |
| `TASK-11` | Triển khai Ngăn Sticker trên bàn phím (Hook #3 `KeyboardSwitcher.java`) | `TODO` | 2026-12-21 | Lưới 4 cột, Coil decode `160x160`, mở `< 150ms` |
| `TASK-12` | Triển khai Pipeline Gửi Sticker 4 Tầng (`StickerDeliveryManager`) | `TODO` | 2026-12-21 | `commitContent` -> GIF LRU `50MB` -> Clipboard -> `ACTION_SEND` |
| `TASK-13` | Triển khai Ngăn Emoji, Kaomoji, Clipboard Manager & Quick Phrases | `TODO` | 2026-12-21 | Bắt buộc bỏ qua `EXTRA_IS_SENSITIVE` trên API 33+ |
| `TASK-14` | Thiết lập `MainActivity`, `KmojiNavHost`, `KmojiTheme` và UI dùng chung | `TODO` | 2026-12-21 | Áp dụng token Light/Dark AMOLED tại `docs/design-system.md` |
| `TASK-15` | Xây dựng `catalog-static/` (5 bộ mẫu mở) và `build_catalog.py` | `TODO` | 2026-12-21 | Host miễn phí GitHub Pages hoặc Cloudflare R2 |
| `TASK-16` | Triển khai `CatalogApiService`, `CatalogRepository`, `CatalogScreen` & `PackDetailScreen` | `TODO` | 2026-12-21 | Hỗ trợ `ETag` (`304`) và cache ngoại tuyến `catalog_cache` |
| `TASK-17` | Triển khai `PackDownloadWorker` (Resume, SHA-256 & Chống Zip Slip) | `TODO` | 2026-12-21 | Kiểm tra ngưỡng trống `>= 50 MB` trước khi giải nén |
| `TASK-18` | Triển khai `MyPacksScreen` và `PackEditorScreen` | `TODO` | 2026-12-21 | Kéo thả thứ tự tab, đồng bộ `< 1s` lên IME |
| `TASK-19` | Triển khai `StickerStudioActivity` và `SubjectSegmenterHelper` (ML Kit) | `TODO` | 2026-12-21 | Scale cạnh dài `<= 1024px`, tách nền offline `~200 KB` APK |
| `TASK-20` | Triển khai `MaskBrushEngine` (Cọ Tẩy/Khôi phục + Kính lúp + Undo/Redo) | `TODO` | 2026-12-21 | Tối đa 15 bước Undo/Redo, zoom/pan 2 ngón |
| `TASK-21` | Triển khai Crop, `StickerOutlineRenderer` và `TextOverlayState` | `TODO` | 2026-12-21 | Viền `0-24px` (8 màu), 4 font OFL, tối đa 3 lớp chữ |
| `TASK-22` | Triển khai `WebpStickerExporter` và Đồng bộ Tức thời sang Bàn phím | `TODO` | 2026-12-21 | Xuất Static WebP `512x512` `< 150 KB`, quay lại app chat |
| `TASK-23` | Triển khai `OnboardingScreen`, `RedmiOptimizationChecklist` & `SettingsScreen` | `TODO` | 2026-12-21 | Autostart, Battery Saver No restrictions, GPL-3.0 notices |
| `TASK-24` | Kiểm thử Tổng thể trên Redmi Note 13 Pro 5G, CI & Build Release `v1.0.0` | `TODO` | 2026-12-21 | Xác minh KPI `meminfo`/`gfxinfo`, CI xanh, APK `< 25 MB` |

---

## Nhật ký Mốc Quan trọng (Milestone Log)

| Ngày | Mốc | Chi tiết |
| :--- | :--- | :--- |
| 2026-12-21 | Hoàn tất Nghiên cứu & Chốt thiết kế | Khảo sát `kibori.app` và App Store `id6746079579`, phân tích đối thủ, nguyên nhân Gboard gõ nhanh hơn Coolboard, chọn fork **HeliBoard** (GPL-3.0) + ML Kit offline cho **Redmi Note 13 Pro 5G**. |
| 2026-12-21 | Hoàn tất Đợt 1 (6 files) | Tạo `README.md`, `docs/product.md`, `docs/spec.md`, `docs/design-system.md`, `docs/assets.md`, `docs/folder-structure.md`. |
| 2026-12-21 | Hoàn tất Đợt 2 (3 files) | Tạo `docs/architecture.md`, `docs/database.md`, `docs/api.md` và xác nhận đồng bộ chéo DB - API. |
| 2026-12-21 | Hoàn tất Đợt 3 (5 files) | Tạo `docs/git-workflow.md`, `docs/github-setup.md`, `docs/deploy.md`, `docs/roadmap.md`, `docs/worklog.md`. Hoàn tất trọn bộ 14 file Spec sẵn sàng chuyển sang giai đoạn code `TASK-01`. |
