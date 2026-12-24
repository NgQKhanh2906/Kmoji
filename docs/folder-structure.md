# Cấu trúc Thư mục Dự án (Folder Structure) — Kmoji

Dự án **Kmoji** (`com.kmoji.keyboard`) áp dụng kiến trúc **100% Kotlin + Jetpack Compose** trên một module `:app` duy nhất (không C++/Rust, không Android NDK, không fork HeliBoard), tổ chức từ gốc lên theo 6 tầng: **Hạ tầng & Bảo mật -> Database -> Backend/Domain -> Frontend Wireframe & Demo -> Frontend Thực tế -> Hardening & Release**.

---

## 1. Cây Thư mục Chi tiết (`d:\Khanh\DuAn\Kmoji\`)

```text
Kmoji/
|-- README.md                                  # Tổng quan dự án, Tech Stack 100% Kotlin & hướng dẫn tải APK từ CI
|-- LICENSE                                    # Giấy phép MIT (cho mã nguồn Kmoji tự viết mới)
|-- THIRD_PARTY_NOTICES.md                     # Ghi công giấy phép sticker mở (MIT, Apache 2.0, CC-BY-SA, CC0)
|-- .gitignore                                 # Bỏ qua build/, local.properties, .env, keystore, file tạm
|-- .env.example                               # Mẫu biến môi trường (CATALOG_BASE_URL, signing config, cert SHA-256)
|-- build.gradle.kts                           # Cấu hình Gradle gốc (AGP, Kotlin, KSP, Serialization, Detekt)
|-- settings.gradle.kts                        # Khai báo module dự án (:app)
|-- gradle.properties                          # Cờ tối ưu Gradle, Compose, nonTransitiveRClass
|-- config/
|   `-- detekt/
|       `-- detekt.yml                         # Bộ rule phân tích tĩnh & bảo mật Kotlin cho CI
|-- gradle/
|   `-- libs.versions.toml                     # Quản lý tập trung phiên bản toàn bộ thư viện (Version Catalog)
|
|-- .github/
|   |-- workflows/
|   |   |-- android-ci.yml                     # CI chạy Unit Test, Lint, assembleDebug và xuất Artifact APK
|   |   |-- security-check.yml                 # Security Gate: Secret scan (gitleaks), Detekt & Lint Security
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
    |-- build.gradle.kts                       # Dependencies Kotlin thuần, R8 Full Mode, ABI Split & Signing config
    |-- proguard-rules.pro                     # Obfuscation, giữ class Room/Serialization/ML Kit & xóa Log Release
    |-- schemas/                               # JSON schema Room DB tự sinh khi biên dịch KSP
    `-- src/
        |-- debug/                             # Chỉ biên dịch ở bản Debug (tự động loại khỏi APK Release)
        |   |-- AndroidManifest.xml            # Khai báo UiDemoActivity (exported="false") cho bản Demo UI/UX
        |   `-- java/com/kmoji/keyboard/ui/demo/
        |       |-- UiDemoActivity.kt          # Demo Hub mở các màn hình Wireframe trên điện thoại thật
        |       |-- DemoFixtures.kt            # Dữ liệu mẫu tĩnh phục vụ bản Wireframe/Demo
        |       |-- WireframeCompanionScreens.kt # Wireframe cho Catalog, PackDetail, MyPacks, Onboarding, Settings
        |       `-- WireframeStudioAndImeScreens.kt # Wireframe cho Studio 5 bước & KmojiStickerImeService
        |
        |-- main/
        |   |-- AndroidManifest.xml            # allowBackup="false", exported="false", FileProvider, <queries>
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
        |   |   |-- drawable/                  # Vector Drawable icons & minh họa Onboarding
        |   |   |-- font/                      # 4 font OFL cho Sticker Maker Studio
        |   |   |-- mipmap-*/                  # App launcher icon Kmoji
        |   |   |-- values/
        |   |   |   |-- strings.xml
        |   |   |   `-- themes.xml
        |   |   |-- values-en/
        |   |   |   `-- strings.xml
        |   |   `-- xml/
        |   |       |-- method.xml             # Khai báo InputMethod cho KmojiStickerImeService
        |   |       |-- file_paths.xml         # Đúng 5 thư mục chia sẻ an toàn cho KmojiFileProvider
        |   |       |-- network_security_config.xml # Chặn cleartext HTTP, chỉ cho phép HTTPS
        |   |       |-- backup_rules.xml       # Chặn backup DB & DataStore (Android < 12)
        |   |       `-- data_extraction_rules.xml # Chặn trích xuất DB & DataStore (Android 12+)
        |   |
        |   `-- java/com/kmoji/keyboard/       # 100% mã nguồn Kotlin của dự án Kmoji
        |       |-- KmojiApplication.kt        # Khởi tạo AppContainer, AppIntegrityGuard, Seed DB, Coil ImageLoader
        |       |-- di/
        |       |   `-- AppContainer.kt        # Quản lý singleton Repository, Database, OkHttp, DeliveryManager
        |       |-- MainActivity.kt            # Host điều hướng Compose cho Companion App
        |       |
        |       |-- security/                  # Hạ tầng bảo mật & chống phá hoại (Phase 1)
        |       |   |-- AppIntegrityGuard.kt   # Kiểm tra chữ ký APK Release & phát hiện debugger/tamper
        |       |   |-- InputSanitizer.kt      # Làm sạch FTS query, pack_id regex, HTTPS URL, clipboard text
        |       |   `-- ImageMagicBytesValidator.kt # Kiểm tra header bytes JPEG/PNG/WEBP & chống Image Bomb
        |       |
        |       |-- data/                      # Tầng Database & Lưu trữ Cục bộ + Remote (Phase 2 & 3)
        |       |   |-- local/
        |       |   |   |-- KmojiDatabase.kt       # Room DB WAL + FTS4 (`stickers_fts`)
        |       |   |   |-- entity/
        |       |   |   |   |-- StickerPackEntity.kt
        |       |   |   |   |-- StickerEntity.kt
        |       |   |   |   |-- StickerFtsEntity.kt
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
        |       |   |   |-- StickerFileStore.kt    # Đọc/ghi/xóa WebP, check >= 50MB, chống path traversal
        |       |   |   |-- GifCacheStore.kt       # LRU cache GIF (giới hạn 50MB)
        |       |   |   |-- PngCacheStore.kt       # LRU cache PNG tạm (giới hạn 30MB)
        |       |   |   |-- BundledPackSeeder.kt   # Giải nén 2 bộ nhúng sẵn vào DB (idempotent)
        |       |   |   |-- KmojiPreferences.kt    # DataStore lưu cài đặt có clamp biên
        |       |   |   `-- KmojiFileProvider.kt   # FileProvider xuất content:// URI an toàn
        |       |   |-- remote/
        |       |   |   |-- CatalogApiService.kt   # OkHttp (ETag, HTTPS-only, response size cap, URL resolver)
        |       |   |   `-- dto/
        |       |   |       |-- CatalogDto.kt
        |       |   |       `-- PackManifestDto.kt
        |       |   `-- repository/
        |       |       |-- VietnameseTagNormalizer.kt # Chuẩn hóa từ khóa Việt có/không dấu
        |       |       |-- StickerRepository.kt   # Nguồn dữ liệu duy nhất cho IME và App (CRUD nguyên tử)
        |       |       |-- CatalogRepository.kt   # Đồng bộ catalog tĩnh + cache JSON ngoại tuyến
        |       |       `-- UtilityRepository.kt   # Quản lý Clipboard, Kaomoji, Quick Phrases
        |       |
        |       |-- ime/                       # Tầng Delivery & Bàn phím Sticker Phụ (Phase 3 & 5)
        |       |   |-- KmojiStickerImeService.kt      # InputMethodService phụ cho Sticker/Kaomoji/Clipboard
        |       |   |-- host/
        |       |   |   `-- ImeComposeLifecycleOwner.kt # Lifecycle/ViewModel/SavedState cho ComposeView trong IME
        |       |   |-- drawer/
        |       |   |   |-- StickerDrawerViewModel.kt   # State tìm kiếm FTS4, gửi sticker, banner 5s
        |       |   |   |-- StickerDrawerScreen.kt      # Tìm kiếm + nút Quay lại Gboard + Lưới 4 cột + Pack Bar
        |       |   |   |-- EmojiKaomojiPanel.kt
        |       |   |   |-- ClipboardPanel.kt
        |       |   |   `-- QuickPhrasePanel.kt
        |       |   |-- delivery/
        |       |   |   |-- StickerDeliveryResult.kt
        |       |   |   |-- StickerDeliveryManager.kt   # Điều phối Pipeline 4 tầng (IME & App)
        |       |   |   |-- MimeNegotiator.kt
        |       |   |   |-- GifTranscoder.kt            # WebP -> GIF (timeout 3s + LRU 50MB)
        |       |   |   |-- PngTranscoder.kt            # WebP -> PNG (LRU 30MB)
        |       |   |   |-- ClipboardFallbackHandler.kt
        |       |   |   |-- ShareIntentFallbackHandler.kt
        |       |   |   `-- FallbackBannerView.kt
        |       |   |-- clipboard/
        |       |   |   `-- ClipboardMonitor.kt         # Lắng nghe Clipboard (lọc EXTRA_IS_SENSITIVE)
        |       |   `-- redmi/
        |       |       |-- XiaomiDeviceDetector.kt
        |       |       |-- HyperOsInsetsHelper.kt
        |       |       `-- GestureExclusionHelper.kt
        |       |
        |       |-- features/                  # Tầng Nghiệp vụ & Màn hình Companion App (Phase 3, 4, 5, 6)
        |       |   |-- catalog/
        |       |   |   |-- CatalogScreen.kt
        |       |   |   |-- PackDetailScreen.kt
        |       |   |   |-- CatalogViewModel.kt
        |       |   |   `-- PackDownloadWorker.kt  # Resume Range, SHA-256, Zip Slip & Zip Bomb Guard
        |       |   |-- studio/
        |       |   |   |-- StickerStudioActivity.kt
        |       |   |   |-- StickerStudioScreen.kt
        |       |   |   |-- StickerStudioViewModel.kt
        |       |   |   |-- ImageImportHelper.kt        # Decode + EXIF + scale <= 1024px + MagicBytes check
        |       |   |   |-- SubjectSegmenterHelper.kt   # ML Kit Subject Segmentation offline + manual fallback
        |       |   |   |-- MaskBrushEngine.kt          # Cọ tẩy/khôi phục + Undo/Redo 15 bước
        |       |   |   |-- StickerOutlineRenderer.kt   # Viền 8 màu (0-24px)
        |       |   |   |-- TextOverlayState.kt         # Tối đa 3 lớp chữ Tiếng Việt
        |       |   |   `-- WebpStickerExporter.kt      # Xuất Static WebP 512x512 <= 150 KB
        |       |   |-- packs/
        |       |   |   |-- MyPacksScreen.kt
        |       |   |   |-- PackEditorScreen.kt
        |       |   |   `-- MyPacksViewModel.kt
        |       |   |-- onboarding/
        |       |   |   |-- OnboardingScreen.kt
        |       |   |   `-- RedmiOptimizationChecklist.kt
        |       |   `-- settings/
        |       |       |-- SettingsViewModel.kt
        |       |       |-- SettingsScreen.kt
        |       |       `-- QuickPhraseEditorScreen.kt
        |       |
        |       |-- navigation/
        |       |   `-- KmojiNavHost.kt
        |       `-- ui/
        |           |-- theme/
        |           |   |-- Color.kt
        |           |   |-- Type.kt
        |           |   `-- Theme.kt
        |           `-- components/
        |               |-- CatalogPackCard.kt
        |               |-- StickerAsyncImage.kt
        |               `-- StateViews.kt
        |
        `-- test/java/com/kmoji/keyboard/          # Unit Tests + Robolectric + Security Tests (JVM & CI)
            |-- AppConfigTest.kt
            |-- security/
            |   |-- ManifestSecurityTest.kt
            |   |-- AppIntegrityGuardTest.kt
            |   |-- InputSanitizerTest.kt
            |   |-- ImageMagicBytesValidatorTest.kt
            |   `-- SecurityHardeningTest.kt
            |-- data/
            |   |-- KmojiPreferencesTest.kt
            |   |-- EntitiesCompilationTest.kt
            |   |-- KmojiDatabaseTest.kt
            |   |-- StickerFileStoreTest.kt
            |   |-- MediaCacheStoreTest.kt
            |   |-- BundledPackSeederTest.kt
            |   |-- VietnameseTagNormalizerTest.kt
            |   |-- StickerRepositoryReadTest.kt
            |   |-- StickerRepositoryCrudTest.kt
            |   |-- UtilityRepositoryTest.kt
            |   `-- CatalogApiServiceTest.kt
            |-- delivery/
            |   |-- MimeNegotiatorTest.kt
            |   |-- TranscoderTest.kt
            |   `-- StickerDeliveryManagerTest.kt
            |-- ui/
            |   |-- ThemeAndComponentsTest.kt
            |   |-- WireframeCompanionTest.kt
            |   |-- WireframeStudioImeTest.kt
            |   `-- UiDemoNavigationTest.kt
            |-- catalog/
            |   |-- PackDownloadWorkerTest.kt
            |   `-- CatalogViewModelTest.kt
            |-- packs/
            |   `-- MyPacksViewModelTest.kt
            |-- studio/
            |   |-- ImageImportHelperTest.kt
            |   |-- MaskBrushEngineTest.kt
            |   |-- StickerOutlineRendererTest.kt
            |   |-- WebpStickerExporterTest.kt
            |   `-- StickerStudioViewModelTest.kt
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
