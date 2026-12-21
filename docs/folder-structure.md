# Cấu trúc Thư mục Dự án (Folder Structure & Skeleton) — Kmoji

Dự án **Kmoji** (`com.kmoji.keyboard`) được tổ chức dựa trên fork của **HeliBoard** (`Helium314/HeliBoard`), giữ nguyên phần nhân ổn định trong gói `helium314.keyboard` và **cô lập toàn bộ tính năng mở rộng** trong gói `com.kmoji.keyboard` để dễ bảo trì, dễ kiểm thử và dễ đồng bộ bản cập nhật từ HeliBoard.

---

## 1. Cây Thư mục Chi tiết (`d:\Khanh\Duan\Kmoji\`)

```text
Kmoji/
|-- README.md                                  # Tổng quan dự án, Tech Stack, hướng dẫn chạy & cài APK
|-- LICENSE                                    # Giấy phép GNU GPL-3.0 (bắt buộc kế thừa từ HeliBoard)
|-- THIRD_PARTY_NOTICES.md                     # Ghi công giấy phép sticker mở (MIT, Apache 2.0, CC-BY-SA)
|-- .gitignore                                 # Bỏ qua build/, local.properties, keystore, file nhạy cảm
|-- .env.example                               # Mẫu biến môi trường (CATALOG_BASE_URL, signing config keys)
|-- build.gradle.kts                           # Cấu hình Gradle gốc (AGP, Kotlin, KSP)
|-- settings.gradle.kts                        # Khai báo module dự án (:app)
|-- gradle.properties                          # Cờ tối ưu Gradle, Compose, nonTransitiveRClass
|-- gradle/
|   |-- libs.versions.toml                     # Quản lý tập trung phiên bản toàn bộ thư viện (Version Catalog)
|   `-- wrapper/
|       |-- gradle-wrapper.jar
|       `-- gradle-wrapper.properties
|
|-- .github/
|   |-- workflows/
|   |   |-- android-ci.yml                     # CI tự động chạy Unit Test + assembleDebug khi mở PR
|   |   `-- catalog-validate.yml               # Kiểm tra schema catalog.json & kích thước WebP khi cập nhật pack
|   `-- ISSUE_TEMPLATE/
|       |-- bug_report.md                      # Mẫu báo lỗi (kèm trường Model máy, HyperOS/MIUI, app chat)
|       `-- pack_request.md                    # Mẫu đề xuất bộ sticker mở mới
|
|-- docs/                                      # Trọn bộ 14 tài liệu đặc tả dự án
|   |-- product.md
|   |-- spec.md
|   |-- design-system.md
|   |-- assets.md
|   |-- folder-structure.md
|   |-- architecture.md                        # Đợt 2
|   |-- database.md                            # Đợt 2
|   |-- api.md                                 # Đợt 2
|   |-- git-workflow.md                        # Đợt 3
|   |-- github-setup.md                        # Đợt 3
|   |-- deploy.md                              # Đợt 3
|   |-- roadmap.md                             # Đợt 3
|   `-- worklog.md                             # Đợt 3
|
|-- catalog-static/                            # Thư mục nguồn host lên GitHub Pages / Cloudflare R2 (miễn phí)
|   |-- catalog.json                           # Danh mục chính các bộ sticker hệ thống + checksum SHA-256
|   |-- packs/
|   |   |-- pack_fluent_mood_extra/
|   |   |   |-- pack.json                      # Metadata + danh sách file & tag từng sticker
|   |   |   |-- cover.webp                     # Ảnh bìa bộ sticker
|   |   |   `-- pack_fluent_mood_extra.zip     # Gói nén toàn bộ WebP 512x512 để tải 1 lượt
|   |   |-- pack_fluent_animals/
|   |   |-- pack_noto_hand_gestures/
|   |   |-- pack_openmoji_food_vn/
|   |   `-- pack_kmoji_student_pack/
|   `-- scripts/
|       `-- build_catalog.py                   # Script đóng gói zip, tính SHA-256 và xuất catalog.json
|
`-- app/
    |-- build.gradle.kts                       # Dependencies (Compose, Room, Coil, ML Kit, WorkManager, NDK)
    |-- proguard-rules.pro                     # Quy tắc giữ class cho Room, Serialization, ML Kit, JNI
    `-- src/
        |-- main/
        |   |-- AndroidManifest.xml            # Khai báo InputMethodService, Activities, FileProvider, Queries
        |   |-- cpp/                           # Thư viện C++ JNI từ HeliBoard (Native Dictionary / AOSP LatinIME)
        |   |   `-- CMakeLists.txt
        |   |-- assets/
        |   |   |-- kaomoji.json               # 45 mẫu Kaomoji & ký tự trang trí chia 5 nhóm
        |   |   |-- quick_phrases.json         # 8 mẫu trả lời nhanh mặc định
        |   |   |-- english_allowlist.txt      # Danh sách từ tiếng Anh phổ biến cho bộ lọc Telex/VNI
        |   |   `-- bundled_packs/
        |   |       |-- kmoji_fluent_reactions/
        |   |       |   |-- pack.json
        |   |       |   |-- LICENSE_FLUENT.txt
        |   |       |   `-- 01_laugh.webp ... 16_sweat.webp
        |   |       `-- kmoji_vn_daily/
        |   |           |-- pack.json
        |   |           `-- 01_ok_la.webp ... 14_chot_don.webp
        |   |
        |   |-- res/
        |   |   |-- drawable/                  # Vector Drawable icons (Material Symbols) & minh họa Onboarding
        |   |   |-- font/                      # 4 font OFL cho Sticker Maker Studio
        |   |   |-- mipmap-*/                  # App launcher icon Kmoji
        |   |   |-- values/
        |   |   |   |-- strings.xml            # Chuỗi Tiếng Việt mặc định
        |   |   |   |-- colors.xml             # Token màu gốc cho XML View của HeliBoard
        |   |   |   `-- themes.xml
        |   |   |-- values-en/
        |   |   |   `-- strings.xml            # Chuỗi Tiếng Anh dự phòng
        |   |   `-- xml/
        |   |       |-- method.xml             # Khai báo InputMethod & subtype Tiếng Việt (Telex/VNI)
        |   |       `-- file_paths.xml         # Đường dẫn chia sẻ an toàn cho KmojiFileProvider
        |   |
        |   `-- java/
        |       |-- helium314/keyboard/        # Nhân HeliBoard gốc (giữ nguyên cấu trúc, sửa tối thiểu)
        |       |   `-- latin/
        |       |       |-- LatinIME.java              # [HOOK] Gắn LifecycleOwner, Insets HyperOS, KmojiToolbar
        |       |       |-- InputLogic.java            # [HOOK] Định tuyến phím qua VietnameseEngine khi gõ Việt
        |       |       |-- KeyboardSwitcher.java      # [HOOK] Chuyển đổi giữa lưới phím QWERTY và StickerDrawer
        |       |       `-- MainKeyboardView.java      # [HOOK] Áp dụng SystemGestureExclusionRects cho cạnh phím
        |       |
        |       `-- com/kmoji/keyboard/        # Toàn bộ mã nguồn mới của dự án Kmoji
        |           |-- KmojiApplication.kt            # Khởi tạo DI thủ công/Hilt, Seed DB, Coil ImageLoader
        |           |-- MainActivity.kt                # Host điều hướng Compose cho Companion App
        |           |
        |           |-- ime/
        |           |   |-- host/
        |           |   |   `-- ImeComposeLifecycleOwner.kt # Gắn Lifecycle/ViewModel/SavedState cho ComposeView trong IME
        |           |   |-- vietnamese/
        |           |   |   |-- VietnameseEngine.kt    # Điều phối chế độ Telex / VNI / Tắt theo EditorInfo
        |           |   |   |-- TelexProcessor.kt      # Máy trạng thái Telex chuẩn & hoàn tác gõ lặp
        |           |   |   |-- VniProcessor.kt        # Máy trạng thái VNI (1-9, 0)
        |           |   |   |-- TonePlacementRules.kt  # Quy tắc đặt dấu kiểu mới/cũ (gi/qu/nguyên âm 3)
        |           |   |   `-- EnglishWordFilter.kt   # Bộ lọc cấu trúc không phải Tiếng Việt & allowlist
        |           |   |-- toolbar/
        |           |   |   |-- KmojiToolbarView.kt    # Thanh tiện ích cố định 44dp gắn trên HeliBoard
        |           |   |   |-- StickerSuggestionBar.kt# Tra cứu FTS4 (debounce 80ms) hiển thị 1-2 gợi ý
        |           |   |   `-- FallbackBannerView.kt  # Banner dán 1 chạm / nút Gửi nhanh (Tầng 3-4)
        |           |   |-- drawer/
        |           |   |   |-- StickerDrawerComposeView.kt # Wrapper ComposeView thay thế vùng lưới phím
        |           |   |   |-- StickerDrawerScreen.kt # Tab Recent/Favorites/Cá nhân/Packs + Lưới 4 cột
        |           |   |   |-- EmojiKaomojiPanel.kt   # Ngăn chọn Emoji, Kaomoji & ký tự ASCII
        |           |   |   |-- ClipboardPanel.kt      # Hiển thị lịch sử Clipboard (lọc nhạy cảm) & Ghim
        |           |   |   `-- QuickPhrasePanel.kt    # Chọn nhanh mẫu câu trả lời
        |           |   |-- delivery/
        |           |   |   |-- StickerDeliveryManager.kt   # Điều phối Pipeline gửi sticker 4 tầng
        |           |   |   |-- MimeNegotiator.kt           # Đọc EditorInfo.contentMimeTypes & khớp app đích
        |           |   |   |-- GifTranscoder.kt            # Chuyển Static WebP -> GIF + LRU cache 50MB
        |           |   |   |-- ClipboardFallbackHandler.kt # Nạp FileProvider URI vào ClipboardManager
        |           |   |   `-- ShareIntentFallbackHandler.kt # Phát ACTION_SEND sang Zalo/WhatsApp
        |           |   |-- clipboard/
        |           |   |   `-- ClipboardMonitor.kt    # Lắng nghe thay đổi Clipboard (kiểm tra EXTRA_IS_SENSITIVE)
        |           |   `-- redmi/
        |           |       |-- XiaomiDeviceDetector.kt     # Nhận diện Xiaomi/Redmi/POCO & HyperOS/MIUI
        |           |       |-- HyperOsInsetsHelper.kt      # Bù động WindowInsetsCompat.Type.navigationBars()
        |           |       `-- GestureExclusionHelper.kt   # Đăng ký setSystemGestureExclusionRects cho phím mép
        |           |
        |           |-- data/
        |           |   |-- local/
        |           |   |   |-- KmojiDatabase.kt       # Cấu hình Room DB + FTS4 + callback seed dữ liệu
        |           |   |   |-- entity/
        |           |   |   |   |-- StickerPackEntity.kt
        |           |   |   |   |-- StickerEntity.kt
        |           |   |   |   |-- StickerFtsEntity.kt     # Bảng ảo FTS4 đánh chỉ mục tên & tag sticker
        |           |   |   |   |-- RecentStickerEntity.kt
        |           |   |   |   |-- ClipboardItemEntity.kt
        |           |   |   |   |-- QuickPhraseEntity.kt
        |           |   |   |   `-- KaomojiRecentEntity.kt
        |           |   |   |-- dao/
        |           |   |   |   |-- StickerDao.kt
        |           |   |   |   |-- ClipboardDao.kt
        |           |   |   |   `-- QuickPhraseDao.kt
        |           |   |   |-- StickerFileStore.kt    # Quản lý đọc/ghi/xóa WebP nội bộ & kiểm tra dung lượng
        |           |   |   |-- GifCacheStore.kt       # Quản lý LRU cache GIF (giới hạn 50MB)
        |           |   |   |-- BundledPackSeeder.kt   # Giải nén 2 bộ nhúng sẵn vào DB ở lần chạy đầu
        |           |   |   |-- KmojiPreferences.kt    # DataStore lưu cài đặt bàn phím & cờ onboarding
        |           |   |   `-- KmojiFileProvider.kt   # FileProvider xuất content:// URI an toàn cho app chat
        |           |   |-- remote/
        |           |   |   |-- CatalogApiService.kt   # Tải catalog.json và gói zip từ Static Host
        |           |   |   `-- dto/
        |           |   |       |-- CatalogDto.kt
        |           |   |       `-- PackManifestDto.kt
        |           |   `-- repository/
        |           |       |-- StickerRepository.kt   # Nguồn dữ liệu duy nhất cho cả IME và App
        |           |       |-- CatalogRepository.kt   # Đồng bộ catalog tĩnh + cache JSON ngoại tuyến
        |           |       `-- UtilityRepository.kt   # Quản lý Clipboard, Kaomoji, Quick Phrases
        |           |
        |           |-- features/
        |           |   |-- catalog/
        |           |   |   |-- CatalogScreen.kt       # Duyệt danh mục, tìm kiếm & xem trạng thái tải
        |           |   |   |-- PackDetailScreen.kt    # Xem trước lưới sticker trước khi tải
        |           |   |   |-- CatalogViewModel.kt
        |           |   |   `-- PackDownloadWorker.kt  # WorkManager tải nền, verify SHA-256, chống Zip Slip
        |           |   |-- studio/
        |           |   |   |-- StickerStudioActivity.kt    # Activity mở từ App hoặc nút "+" trên bàn phím
        |           |   |   |-- StickerStudioScreen.kt      # Giao diện Canvas + Cọ + Viền + Chữ + Sheet Lưu
        |           |   |   |-- StickerStudioViewModel.kt
        |           |   |   |-- SubjectSegmenterHelper.kt   # Wrapper Google ML Kit Subject Segmentation offline
        |           |   |   |-- MaskBrushEngine.kt          # Cọ tẩy/khôi phục + lịch sử Undo/Redo 15 bước
        |           |   |   |-- StickerOutlineRenderer.kt   # Tạo viền trắng/màu bằng alpha dilation/threshold
        |           |   |   |-- TextOverlayState.kt         # Trạng thái kéo/xoay/phóng to các lớp chữ
        |           |   |   `-- WebpStickerExporter.kt      # Render & xuất Static WebP 512x512 lossless
        |           |   |-- packs/
        |           |   |   |-- MyPacksScreen.kt       # Quản lý bộ đã tải/cá nhân, kéo thả thứ tự tab
        |           |   |   |-- PackEditorScreen.kt    # Tạo/đổi tên bộ, sửa tags, chuyển/xóa sticker
        |           |   |   `-- MyPacksViewModel.kt
        |           |   |-- onboarding/
        |           |   |   |-- OnboardingScreen.kt    # Luồng 3 bước bật bàn phím, chọn mặc định, gõ thử
        |           |   |   `-- RedmiOptimizationChecklist.kt # Hướng dẫn Autostart, Pin & lề ngang HyperOS
        |           |   `-- settings/
        |           |       |-- SettingsScreen.kt      # Chiều cao, lề, rung, hàng số, Telex/VNI, giấy phép
        |           |       `-- QuickPhraseEditorScreen.kt
        |           |
        |           |-- navigation/
        |           |   `-- KmojiNavHost.kt            # Biểu đồ điều hướng giữa các tab Companion App
        |           `-- ui/
        |               |-- theme/
        |               |   |-- Color.kt               # Token màu Light/Dark & 8 màu viền sticker
        |               |   |-- Type.kt                # Cấu hình Typography & 4 font Studio
        |               |   `-- Theme.kt               # KmojiTheme Material 3
        |               `-- components/
        |                   |-- CatalogPackCard.kt
        |                   |-- StickerAsyncImage.kt   # Wrapper Coil tối ưu hiển thị WebP trên 120Hz
        |                   `-- StateViews.kt          # Loading shimmer, Empty, Error, Offline view dùng chung
        |
        |-- test/java/com/kmoji/keyboard/              # Unit Tests chạy nhanh trên JVM
        |   |-- vietnamese/
        |   |   |-- TelexProcessorTest.kt              # Test quy tắc bỏ dấu, hoàn tác, Backspace, tiếng Anh
        |   |   |-- VniProcessorTest.kt
        |   |   `-- TonePlacementRulesTest.kt
        |   |-- delivery/
        |   |   `-- MimeNegotiatorTest.kt              # Test lựa chọn tầng fallback theo EditorInfo giả lập
        |   `-- studio/
        |       `-- StickerOutlineRendererTest.kt      # Test tính toán padding và mask viền
        |
        `-- androidTest/java/com/kmoji/keyboard/       # Instrumentation Tests chạy trên máy Redmi thật
            |-- data/
            |   `-- StickerFtsDaoTest.kt               # Test truy vấn tìm kiếm FTS4 tiếng Việt có/không dấu
            `-- catalog/
                `-- PackDownloadWorkerTest.kt          # Test giải nén an toàn & chống lỗi Zip Slip
```

---

## 2. Phân định Trách nhiệm Giữa 2 Phần Mã nguồn

| Vùng mã nguồn | Nguyên tắc sửa đổi | Lý do |
| :--- | :--- | :--- |
| **`helium314/keyboard/`** | Chỉ chèn 4 điểm móc nối (hooks) tối giản tại `LatinIME.java`, `InputLogic.java`, `KeyboardSwitcher.java`, `MainKeyboardView.java`. Không thay đổi cấu trúc gói hoặc thuật toán cảm ứng gốc của AOSP LatinIME. | Bảo toàn nguyên vẹn độ nhạy multi-touch rollover, proximity correction và hình học phím Gboard; giảm thiểu xung đột khi kéo bản vá lỗi từ upstream HeliBoard. |
| **`com/kmoji/keyboard/`** | Viết 100% bằng Kotlin hiện đại, phân lớp rõ `ime/`, `data/`, `features/`, `ui/`. | Dễ đọc, dễ viết Unit Test độc lập (như test Telex/VNI và `MimeNegotiator` mà không cần khởi động Android Emulator). |

---

## 3. Ranh giới Truy cập Dữ liệu giữa IME và Companion App

Cả `LatinIME` (dịch vụ bàn phím) và `MainActivity` / `StickerStudioActivity` (Companion App) cùng chạy chung package `com.kmoji.keyboard` nên chia sẻ trực tiếp:
- **`KmojiDatabase` (Room):** Dùng chế độ WAL (`Write-Ahead Logging`) để ngăn Sticker trên bàn phím đọc mượt đồng thời trong lúc `PackDownloadWorker` hoặc `StickerStudioActivity` đang ghi sticker mới.
- **Đồng bộ tức thời:** Mỗi khi thêm/xóa sticker hoặc đổi thứ tự bộ, `StickerRepository` phát thay đổi thông qua Room `Flow` / `InvalidationTracker`, đảm bảo ngăn Sticker trên bàn phím tự cập nhật trong dưới `1 giây`.
- **An toàn `FileProvider`:** Chỉ cấp quyền đọc tạm thời cho 2 thư mục con cụ thể trong `res/xml/file_paths.xml`: `filesDir/packs/` (sticker gốc) và `cacheDir/gif_cache/` (file GIF chuyển đổi tạm). Tuyệt đối không mở toàn bộ `filesDir`.
