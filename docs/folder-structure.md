# Cấu trúc Thư mục Dự án (Folder Structure) — Kmoji

Dự án **Kmoji** (`com.kmoji.keyboard`) áp dụng kiến trúc **100% Kotlin + Jetpack Compose** trên một module `:app` duy nhất (không có mã nguồn C++/Rust, không Android NDK, không fork HeliBoard). Toàn bộ mã nguồn được tổ chức theo tầng (`ime/`, `data/`, `features/`, `ui/`, `navigation/`) để dễ đọc, dễ viết Unit Test trên JVM và biên dịch tự động trên GitHub Actions.

---

## 1. Cây Thư mục Chi tiết (`d:\Khanh\DuAn\Kmoji\`)

```text
Kmoji/
|-- README.md                                  # Tổng quan dự án, Tech Stack 100% Kotlin & hướng dẫn tải APK từ CI
|-- LICENSE                                    # Giấy phép MIT (cho mã nguồn Kmoji tự viết mới)
|-- THIRD_PARTY_NOTICES.md                     # Ghi công giấy phép sticker mở (MIT, Apache 2.0, CC-BY-SA, CC0)
|-- .gitignore                                 # Bỏ qua build/, local.properties, .env, keystore, file tạm
|-- .env.example                               # Mẫu biến môi trường (CATALOG_BASE_URL, signing config keys)
|-- build.gradle.kts                           # Cấu hình Gradle gốc (AGP, Kotlin, KSP, Serialization)
|-- settings.gradle.kts                        # Khai báo module dự án (:app)
|-- gradle.properties                          # Cờ tối ưu Gradle, Compose, nonTransitiveRClass
|-- gradle/
|   `-- libs.versions.toml                     # Quản lý tập trung phiên bản toàn bộ thư viện (Version Catalog)
|
|-- .github/
|   |-- workflows/
|   |   |-- android-ci.yml                     # CI chạy Unit Test, Lint, assembleDebug và xuất Artifact APK
|   |   |-- android-release.yml                # Workflow ký & phát hành APK Release khi đẩy tag v*
|   |   `-- catalog-validate.yml               # Kiểm tra schema catalog.json, SHA-256 và kích thước WebP
|   `-- ISSUE_TEMPLATE/
|       |-- bug_report.md                      # Mẫu báo lỗi (Model máy, HyperOS/MIUI, app chat)
|       `-- pack_request.md                    # Mẫu đề xuất bộ sticker mở mới
|
|-- docs/                                      # Bộ tài liệu đặc tả & lộ trình dự án
|   |-- product.md
|   |-- spec.md
|   |-- design-system.md
|   |-- assets.md
|   |-- folder-structure.md
|   |-- architecture.md
|   |-- database.md
|   |-- api.md
|   |-- git-workflow.md
|   |-- github-setup.md
|   |-- deploy.md
|   |-- roadmap.md
|   `-- worklog.md
|
|-- catalog-static/                            # Thư mục nguồn host lên GitHub Pages / Cloudflare R2 (v1/)
|   |-- catalog.json                           # Danh mục chính các bộ sticker hệ thống + checksum SHA-256
|   |-- packs/
|   |   |-- pack_fluent_mood_extra/
|   |   |   |-- pack.json                      # Metadata + danh sách file & tag từng sticker
|   |   |   |-- cover.webp                     # Ảnh bìa bộ sticker
|   |   |   |-- previews/                      # Ảnh preview thu nhỏ 160x160 hiển thị trước khi tải
|   |   |   `-- pack_fluent_mood_extra.zip     # Gói nén toàn bộ WebP 512x512 để tải 1 lượt
|   |   |-- pack_fluent_animals/
|   |   |-- pack_noto_hand_gestures/
|   |   |-- pack_openmoji_food_vn/
|   |   `-- pack_kmoji_student_pack/
|   `-- scripts/
|       |-- build_catalog.py                   # Script đóng gói zip, tạo previews, tính SHA-256 và xuất catalog.json
|       `-- test_build_catalog.py              # Unit test cho script build_catalog.py
|
`-- app/
    |-- build.gradle.kts                       # Dependencies Kotlin thuần (Compose, Room, Coil, ML Kit, WorkManager, OkHttp)
    |-- proguard-rules.pro                     # Quy tắc giữ class cho Room, Serialization, ML Kit & gỡ Log Release
    |-- schemas/                               # JSON schema Room DB tự sinh khi biên dịch KSP
    `-- src/
        |-- main/
        |   |-- AndroidManifest.xml            # Khai báo KmojiStickerImeService, Activities, FileProvider, <queries>
        |   |-- assets/
        |   |   |-- kaomoji.json               # 45 mẫu Kaomoji & ký tự trang trí chia 5 nhóm
        |   |   |-- quick_phrases.json         # 8 mẫu trả lời nhanh mặc định
        |   |   `-- bundled_packs/
        |   |       |-- kmoji_fluent_reactions/
        |   |       |   |-- pack.json
        |   |       |   |-- cover.webp
        |   |       |   |-- LICENSE_FLUENT.txt
        |   |       |   `-- 01_laugh.webp ... 16_sweat.webp
        |   |       `-- kmoji_vn_daily/
        |   |           |-- pack.json
        |   |           |-- cover.webp
        |   |           `-- 01_ok_la.webp ... 14_chot_don.webp
        |   |
        |   |-- res/
        |   |   |-- drawable/                  # Vector Drawable icons (Material Symbols) & minh họa Onboarding
        |   |   |-- font/                      # 4 font OFL cho Sticker Maker Studio
        |   |   |-- mipmap-*/                  # App launcher icon Kmoji
        |   |   |-- values/
        |   |   |   |-- strings.xml            # Chuỗi Tiếng Việt mặc định
        |   |   |   `-- themes.xml
        |   |   |-- values-en/
        |   |   |   `-- strings.xml            # Chuỗi Tiếng Anh dự phòng
        |   |   `-- xml/
        |   |       |-- method.xml             # Khai báo InputMethod cho KmojiStickerImeService
        |   |       |-- file_paths.xml         # Đúng 5 thư mục chia sẻ an toàn cho KmojiFileProvider
        |   |       `-- network_security_config.xml # Chặn cleartext HTTP, chỉ cho phép HTTPS
        |   |
        |   `-- java/com/kmoji/keyboard/       # 100% mã nguồn Kotlin của dự án Kmoji
        |       |-- KmojiApplication.kt        # Khởi tạo AppContainer (DI thủ công), Seed DB, Coil ImageLoader
        |       |-- di/
        |       |   `-- AppContainer.kt        # Quản lý singleton Repository, Database, OkHttp, DeliveryManager
        |       |-- MainActivity.kt            # Host điều hướng Compose cho Companion App
        |       |
        |       |-- ime/
        |       |   |-- KmojiStickerImeService.kt      # InputMethodService phụ cho Sticker/Kaomoji/Clipboard
        |       |   |-- host/
        |       |   |   `-- ImeComposeLifecycleOwner.kt # Gắn Lifecycle/ViewModel/SavedState cho ComposeView trong IME
        |       |   |-- drawer/
        |       |   |   |-- StickerDrawerViewModel.kt   # State tìm kiếm FTS4, gửi sticker, banner 5s
        |       |   |   |-- StickerDrawerScreen.kt      # Header tìm kiếm + nút Quay lại Gboard + Lưới 4 cột + Pack Bar
        |       |   |   |-- EmojiKaomojiPanel.kt        # Ngăn chọn Emoji, Kaomoji & ký tự trang trí
        |       |   |   |-- ClipboardPanel.kt           # Hiển thị lịch sử Clipboard (lọc nhạy cảm) & Ghim
        |       |   |   `-- QuickPhrasePanel.kt         # Chọn nhanh mẫu câu trả lời
        |       |   |-- delivery/
        |       |   |   |-- StickerDeliveryResult.kt    # Sealed interface kết quả gửi 4 tầng
        |       |   |   |-- StickerDeliveryManager.kt   # Điều phối Pipeline gửi sticker 4 tầng (từ IME & App)
        |       |   |   |-- MimeNegotiator.kt           # Đọc EditorInfo.contentMimeTypes & rule theo app đích
        |       |   |   |-- GifTranscoder.kt            # Chuyển Static WebP -> GIF + LRU cache 50MB
        |       |   |   |-- PngTranscoder.kt            # Chuyển Static WebP -> PNG tạm cho Tầng 3/4 (Zalo/WhatsApp)
        |       |   |   |-- ClipboardFallbackHandler.kt # Nạp FileProvider URI vào ClipboardManager
        |       |   |   |-- ShareIntentFallbackHandler.kt # Phát ACTION_SEND sang Zalo/WhatsApp
        |       |   |   `-- FallbackBannerView.kt       # Banner dán 1 chạm / nút Gửi nhanh (5 giây)
        |       |   |-- clipboard/
        |       |   |   `-- ClipboardMonitor.kt         # Lắng nghe thay đổi Clipboard (kiểm tra EXTRA_IS_SENSITIVE)
        |       |   `-- redmi/
        |       |       |-- XiaomiDeviceDetector.kt     # Nhận diện Xiaomi/Redmi/POCO & HyperOS/MIUI
        |       |       |-- HyperOsInsetsHelper.kt      # Bù động WindowInsetsCompat.Type.navigationBars()
        |       |       `-- GestureExclusionHelper.kt   # Đăng ký setSystemGestureExclusionRects cho cạnh ngăn sticker
        |       |
        |       |-- data/
        |       |   |-- local/
        |       |   |   |-- KmojiDatabase.kt       # Cấu hình Room DB WAL + FTS4 (`stickers_fts`)
        |       |   |   |-- entity/
        |       |   |   |   |-- StickerPackEntity.kt
        |       |   |   |   |-- StickerEntity.kt
        |       |   |   |   |-- StickerFtsEntity.kt     # Bảng ảo FTS4 `stickers_fts`
        |       |   |   |   |-- RecentStickerEntity.kt
        |       |   |   |   |-- ClipboardItemEntity.kt
        |       |   |   |   |-- QuickPhraseEntity.kt
        |       |   |   |   |-- KaomojiRecentEntity.kt
        |       |   |   |   `-- CatalogCacheEntity.kt
        |       |   |   |-- dao/
        |       |   |   |   |-- StickerDao.kt
        |       |   |   |   |-- CatalogCacheDao.kt
        |       |   |   |   |-- ClipboardDao.kt
        |       |   |   |   |-- KaomojiRecentDao.kt
        |       |   |   |   `-- QuickPhraseDao.kt
        |       |   |   |-- StickerFileStore.kt    # Quản lý đọc/ghi/xóa WebP nội bộ & kiểm tra dung lượng >= 50MB
        |       |   |   |-- GifCacheStore.kt       # Quản lý LRU cache GIF (giới hạn 50MB)
        |       |   |   |-- PngCacheStore.kt       # Quản lý cache PNG tạm (giới hạn 30MB)
        |       |   |   |-- BundledPackSeeder.kt   # Giải nén 2 bộ nhúng sẵn vào DB ở lần chạy đầu
        |       |   |   |-- KmojiPreferences.kt    # DataStore lưu cài đặt & cờ onboarding
        |       |   |   `-- KmojiFileProvider.kt   # FileProvider xuất content:// URI an toàn
        |       |   |-- remote/
        |       |   |   |-- CatalogApiService.kt   # Tải catalog.json và zip qua OkHttp (ETag, HTTPS-only)
        |       |   |   `-- dto/
        |       |   |       |-- CatalogDto.kt
        |       |   |       `-- PackManifestDto.kt
        |       |   `-- repository/
        |       |       |-- VietnameseTagNormalizer.kt # Chuẩn hóa từ khóa Việt có/không dấu & làm sạch truy vấn FTS4
        |       |       |-- StickerRepository.kt   # Nguồn dữ liệu duy nhất cho cả IME và App (kèm CRUD bộ cá nhân)
        |       |       |-- CatalogRepository.kt   # Đồng bộ catalog tĩnh + cache JSON ngoại tuyến
        |       |       `-- UtilityRepository.kt   # Quản lý Clipboard, Kaomoji, Quick Phrases
        |       |
        |       |-- features/
        |       |   |-- catalog/
        |       |   |   |-- CatalogScreen.kt       # Duyệt danh mục, tìm kiếm & xem trạng thái tải
        |       |   |   |-- PackDetailScreen.kt    # Xem trước lưới sticker trước khi tải
        |       |   |   |-- CatalogViewModel.kt
        |       |   |   `-- PackDownloadWorker.kt  # WorkManager tải nền, verify SHA-256, chống Zip Slip
        |       |   |-- studio/
        |       |   |   |-- StickerStudioActivity.kt    # Activity mở từ App hoặc nút "+" trên bàn phím
        |       |   |   |-- StickerStudioScreen.kt      # Giao diện Canvas + Cọ + Viền + Chữ + Sheet Lưu
        |       |   |   |-- StickerStudioViewModel.kt
        |       |   |   |-- ImageImportHelper.kt        # Decode an toàn, xoay EXIF, scale cạnh dài <= 1024px
        |       |   |   |-- SubjectSegmenterHelper.kt   # Wrapper Google ML Kit Subject Segmentation offline
        |       |   |   |-- MaskBrushEngine.kt          # Cọ tẩy/khôi phục + lịch sử Undo/Redo 15 bước
        |       |   |   |-- StickerOutlineRenderer.kt   # Tạo viền trắng/màu bằng alpha dilation/threshold
        |       |   |   |-- TextOverlayState.kt         # Trạng thái kéo/xoay/phóng to tối đa 3 lớp chữ
        |       |   |   `-- WebpStickerExporter.kt      # Render & xuất Static WebP 512x512 lossless/<=150KB
        |       |   |-- packs/
        |       |   |   |-- MyPacksScreen.kt       # Quản lý bộ đã tải/cá nhân, kéo thả thứ tự tab, gửi trực tiếp
        |       |   |   |-- PackEditorScreen.kt    # Tạo/đổi tên bộ, sửa tags, chuyển/xóa sticker
        |       |   |   `-- MyPacksViewModel.kt
        |       |   |-- onboarding/
        |       |   |   |-- OnboardingScreen.kt    # Bật bàn phím Sticker phụ, hướng dẫn chuyển với Gboard
        |       |   |   `-- RedmiOptimizationChecklist.kt # Hướng dẫn Autostart, Pin & lề ngang HyperOS
        |       |   `-- settings/
        |       |       |-- SettingsViewModel.kt   # Quản lý cài đặt DataStore & dọn cache GIF/PNG
        |       |       |-- SettingsScreen.kt      # Giao diện, chiều cao ngăn sticker, lề, xóa cache, giấy phép
        |       |       `-- QuickPhraseEditorScreen.kt
        |       |
        |       |-- navigation/
        |       |   `-- KmojiNavHost.kt            # Biểu đồ điều hướng giữa các tab Companion App
        |       `-- ui/
        |           |-- theme/
        |           |   |-- Color.kt               # Token màu Light/Dark & 8 màu viền sticker
        |           |   |-- Type.kt                # Cấu hình Typography & 4 font Studio
        |           |   `-- Theme.kt               # KmojiTheme Material 3
        |           `-- components/
        |               |-- CatalogPackCard.kt
        |               |-- StickerAsyncImage.kt   # Wrapper Coil tối ưu hiển thị WebP trên 120Hz
        |               `-- StateViews.kt          # Loading shimmer, Empty, Error, Offline view dùng chung
        |
        `-- test/java/com/kmoji/keyboard/          # Unit Tests + Robolectric chạy nhanh trên JVM & GitHub Actions
            |-- AppConfigTest.kt
            |-- data/
            |   |-- KmojiPreferencesTest.kt
            |   |-- KmojiDatabaseTest.kt
            |   |-- FileStorageTest.kt
            |   |-- BundledPackSeederTest.kt
            |   |-- VietnameseTagNormalizerTest.kt
            |   |-- StickerRepositoryTest.kt
            |   |-- UtilityRepositoryTest.kt
            |   `-- CatalogApiServiceTest.kt
            |-- delivery/
            |   |-- MimeNegotiatorTest.kt
            |   |-- TranscoderTest.kt
            |   `-- StickerDeliveryManagerTest.kt
            |-- ui/
            |   `-- ThemeAndNavTest.kt
            |-- catalog/
            |   |-- PackDownloadWorkerTest.kt
            |   `-- CatalogViewModelTest.kt
            |-- packs/
            |   `-- MyPacksViewModelTest.kt
            |-- studio/
            |   |-- ImageImportHelperTest.kt
            |   |-- MaskBrushEngineTest.kt
            |   |-- StickerOutlineRendererTest.kt
            |   `-- WebpStickerExporterTest.kt
            |-- ime/
            |   |-- ImeComposeLifecycleOwnerTest.kt
            |   |-- StickerDrawerViewModelTest.kt
            |   `-- UtilityPanelsTest.kt
            `-- settings/
                `-- SettingsViewModelTest.kt
```

---

## 2. Ranh giới Truy cập Dữ liệu & `KmojiFileProvider`

Cả `KmojiStickerImeService` và `MainActivity` / `StickerStudioActivity` cùng nằm trong package `com.kmoji.keyboard` nên chia sẻ trực tiếp:
- **`KmojiDatabase` (Room WAL):** Cho phép bàn phím phụ đọc danh sách sticker mượt mà trong khi `PackDownloadWorker` hoặc `StickerStudioActivity` đang ghi dữ liệu mới, đồng bộ qua Room `Flow` dưới `1 giây`.
- **`KmojiFileProvider` (`res/xml/file_paths.xml`):** Chỉ mở đúng **5 thư mục con** sau (tuyệt đối không mở toàn bộ `filesDir` hay `cacheDir`):
  1. `filesDir/packs/` (sticker tải từ Kho hoặc giải nén từ 2 bộ nhúng sẵn)
  2. `filesDir/custom_packs/` (sticker tự tạo từ Studio)
  3. `cacheDir/gif_cache/` (file GIF chuyển đổi tạm cho Messenger)
  4. `cacheDir/png_cache/` (file PNG chuyển đổi tạm cho Zalo/WhatsApp Tầng 3–4)
  5. `cacheDir/camera_temp/` (file ảnh tạm khi chụp bằng Camera trong Studio)
