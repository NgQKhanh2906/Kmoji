# Lộ trình Phát triển (Implementation Roadmap) — Kmoji

Lộ trình mới được tinh gọn cho **100% Kotlin + Jetpack Compose + Cloud Build trên GitHub Actions** (bỏ fork HeliBoard/C++ NDK và bộ gõ Telex/VNI), gồm **5 Giai đoạn (Phases)** chia thành **16 Task độc lập (`TASK-01` đến `TASK-16`)**.

*Ưu tiên thực chiến:* Ngay từ cuối `TASK-01` (Tuần 1), GitHub Actions sẽ xuất được file `app-debug.apk` đầu tiên để cài và kiểm tra trực tiếp trên điện thoại Android của bạn.

*Đồng bộ:* Mã task và tên task khớp 100% với bảng theo dõi tiến độ trong [`docs/worklog.md`](worklog.md).

---

## Phase 1: Khởi tạo Project Kotlin Thuần, Cloud Build & Nền tảng Dữ liệu (Tuần 1)

### `TASK-01`: Khởi tạo Project Kotlin/Compose và GitHub Actions Build APK đầu tiên
- **File cần tạo/sửa:** `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `gradle.properties`, `app/build.gradle.kts`, `app/proguard-rules.pro`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/network_security_config.xml`, `app/src/main/java/com/kmoji/keyboard/MainActivity.kt`, `.github/workflows/android-ci.yml`, `.gitignore`, `.env.example`, `LICENSE`, `THIRD_PARTY_NOTICES.md`.
- **Yêu cầu kỹ thuật:** Khởi tạo project Android Kotlin thuần (`com.kmoji.keyboard`, `minSdk = 24`, `compileSdk = 35`, `targetSdk = 35`), bật Jetpack Compose Material 3 và KSP; không C++/NDK. Khai báo đầy đủ `<queries>` cho các app chat và Intent Camera/HyperOS. Thiết lập `android-ci.yml` chạy `./gradlew testDebugUnitTest lintDebug assembleDebug` và upload Artifact `kmoji-debug-apk`.
- **Tiêu chí nghiệm thu:** Push lên nhánh và nhận dấu xanh từ GitHub Actions; tải file `app-debug.apk` từ Artifact về điện thoại Android cài đặt và mở được màn hình chào mừng Kmoji.

### `TASK-02`: Thiết lập `AppContainer`, `KmojiDatabase` (Room WAL + FTS4), `KmojiPreferences` & `KmojiFileProvider`
- **File cần tạo/sửa:** `di/AppContainer.kt`, `KmojiApplication.kt`, `data/local/KmojiDatabase.kt`, các entity (`StickerPackEntity.kt`, `StickerEntity.kt`, `StickerFtsEntity.kt`, `RecentStickerEntity.kt`, `ClipboardItemEntity.kt`, `QuickPhraseEntity.kt`, `KaomojiRecentEntity.kt`, `CatalogCacheEntity.kt`), các DAO (`StickerDao.kt`, `CatalogCacheDao.kt`, `ClipboardDao.kt`, `KaomojiRecentDao.kt`, `QuickPhraseDao.kt`), `KmojiPreferences.kt`, `StickerFileStore.kt`, `GifCacheStore.kt`, `PngCacheStore.kt`, `KmojiFileProvider.kt`, `res/xml/file_paths.xml`.
- **Yêu cầu kỹ thuật:** Triển khai Room DB chế độ WAL, bảng ảo `stickers_fts`, `exportSchema = true`. Cấu hình `KmojiFileProvider` với đúng 5 thư mục con (`packs/`, `custom_packs/`, `gif_cache/`, `png_cache/`, `camera_temp/`). `KmojiApplication` cấu hình Coil 3 memory cache tối đa 20% heap, disk cache `40 MB`.
- **Tiêu chí nghiệm thu:** Unit/Instrumented test đọc ghi DB và `getUriForFile()` cho cả 5 thư mục con pass; CI xanh.

### `TASK-03`: Chuẩn bị Tài nguyên Tĩnh & `BundledPackSeeder`
- **File cần tạo/sửa:** `app/src/main/assets/kaomoji.json`, `app/src/main/assets/quick_phrases.json`, `app/src/main/assets/bundled_packs/kmoji_fluent_reactions/*` (gồm `cover.webp` & `LICENSE_FLUENT.txt`), `app/src/main/assets/bundled_packs/kmoji_vn_daily/*` (gồm `cover.webp`), `app/src/main/res/font/*`, `app/src/main/res/drawable/ic_kmoji_*.xml`, `data/local/BundledPackSeeder.kt`.
- **Yêu cầu kỹ thuật:** Đưa đủ 2 bộ sticker nhúng sẵn hợp pháp (30 WebP `512x512`, tổng `< 1.8 MB`), 45 mẫu Kaomoji, 8 Quick Phrases, 4 font OFL. `BundledPackSeeder` giải nén vào `filesDir/packs/` và chèn DB + `stickers_fts` đúng 1 lần theo `bundled_seed_version`.
- **Tiêu chí nghiệm thu:** Chạy app lần đầu (tắt mạng) nạp đủ 2 bộ (30 sticker), 45 Kaomoji và 8 Quick Phrases; mở lại lần 2 không seed trùng.

---

## Phase 2: Companion App — Kho Sticker Hệ thống & Quản lý Pack (Tuần 2)

### `TASK-04`: Thiết lập `KmojiNavHost`, `KmojiTheme` & Bộ Component Dùng chung
- **File cần tạo/sửa:** `MainActivity.kt`, `navigation/KmojiNavHost.kt`, `ui/theme/Color.kt`, `Type.kt`, `Theme.kt`, `ui/components/CatalogPackCard.kt`, `StickerAsyncImage.kt`, `StateViews.kt`.
- **Yêu cầu kỹ thuật:** Áp dụng bảng màu Light/Dark AMOLED và Typography. Bottom Navigation gồm 4 tab: **Kho Sticker**, **Bộ của tôi**, **Tạo Sticker** (mở Studio), **Cài đặt**.
- **Tiêu chí nghiệm thu:** Hiển thị đúng trên Light/Dark mode tại màn hình Redmi Note 13 Pro 5G, không tràn chữ.

### `TASK-05`: Xây dựng `catalog-static/` (5 bộ mẫu mở), `build_catalog.py` & `catalog-validate.yml`
- **File cần tạo/sửa:** `catalog-static/scripts/build_catalog.py`, `catalog-static/catalog.json`, `catalog-static/packs/{pack_id}/pack.json`, `cover.webp`, `previews/*.webp`, `{pack_id}.zip`, `.github/workflows/catalog-validate.yml`.
- **Yêu cầu kỹ thuật:** Chỉ dùng tài nguyên mở hợp pháp (MIT, Apache 2.0, CC-BY-SA 4.0, CC0). Path tương đối trong JSON không bắt đầu bằng `/`. Workflow kiểm tra đủ `sha256`, `previews/`, kích thước `<= 250 KB/sticker` và Zip Slip.
- **Tiêu chí nghiệm thu:** Workflow `catalog-validate.yml` pass 100% và truy cập được `catalog.json` qua HTTPS trên GitHub Pages hoặc Cloudflare R2.

### `TASK-06`: Triển khai `CatalogApiService`, `CatalogRepository`, `CatalogScreen` & `PackDetailScreen`
- **File cần tạo/sửa:** `data/remote/CatalogApiService.kt`, `data/remote/dto/CatalogDto.kt`, `PackManifestDto.kt`, `data/repository/CatalogRepository.kt`, `data/repository/StickerRepository.kt`, `features/catalog/CatalogScreen.kt`, `PackDetailScreen.kt`, `CatalogViewModel.kt`.
- **Yêu cầu kỹ thuật:** OkHttp HTTPS-only, `ETag`/`If-None-Match` (`304 Not Modified`), cache JSON vào `catalog_cache`. Chuẩn hóa URL ghép với `CATALOG_BASE_URL` không bị mất `/v1`. `StickerRepository` cài đặt đầy đủ các method CRUD cho bộ cá nhân (`createCustomPack`, `renamePack`, `updateStickerTags`, `moveStickerToPack`) và `VietnameseTagNormalizer`.
- **Tiêu chí nghiệm thu:** Tắt mạng vẫn xem được danh sách từ `catalog_cache` kèm banner ngoại tuyến; tìm kiếm `stickers_fts` tiếng Việt có/không dấu trả kết quả chính xác.

### `TASK-07`: Triển khai `PackDownloadWorker` (Resume, SHA-256 & Chống Zip Slip)
- **File cần tạo/sửa:** `features/catalog/PackDownloadWorker.kt`, `androidTest/java/com/kmoji/keyboard/catalog/PackDownloadWorkerTest.kt`.
- **Yêu cầu kỹ thuật:** Tải nền bằng `WorkManager`, hỗ trợ `Range`, kiểm tra trống `>= 50 MB`, xác minh `sha256`, chặn Zip Slip qua `canonicalPath`, giải nén và chèn DB trong `@Transaction`.
- **Tiêu chí nghiệm thu:** Entry `../evil.webp` bị chặn với `KMOJI_ERR_ZIP_SLIP`, sai checksum trả `KMOJI_ERR_CHECKSUM_MISMATCH`; tải thành công 1 bộ từ Kho hiển thị ngay trong `Bộ của tôi`.

### `TASK-08`: Triển khai `MyPacksScreen`, `PackEditorScreen` & Chia sẻ Trực tiếp từ App
- **File cần tạo/sửa:** `features/packs/MyPacksScreen.kt`, `PackEditorScreen.kt`, `MyPacksViewModel.kt`, `ime/delivery/PngTranscoder.kt`, `ShareIntentFallbackHandler.kt`.
- **Yêu cầu kỹ thuật:** Quản lý bộ cá nhân & đã tải (tạo/đổi tên bộ, kéo thả sắp xếp `sort_order`, bật/tắt `is_visible_on_keyboard`, sửa tag, chuyển/xóa sticker). Cho phép chạm/nhấn giữ sticker ngay trong `PackEditorScreen` để gửi thẳng sang Zalo/Messenger/WhatsApp qua `PngTranscoder` + `ACTION_SEND`.
- **Tiêu chí nghiệm thu:** Sắp xếp, sửa tag hoặc gửi sticker trực tiếp sang Zalo/WhatsApp ngay từ Companion App hoạt động trơn tru không crash.

---

## Phase 3: Sticker Maker Studio Offline kiểu Messenger (Tuần 3)

### `TASK-09`: Triển khai `StickerStudioActivity` & `SubjectSegmenterHelper` (ML Kit)
- **File cần tạo/sửa:** `features/studio/StickerStudioActivity.kt`, `StickerStudioScreen.kt`, `StickerStudioViewModel.kt`, `SubjectSegmenterHelper.kt`.
- **Yêu cầu kỹ thuật:** Chọn ảnh qua Photo Picker hoặc Camera (lưu file tạm vào `cache/camera_temp/`), đọc EXIF và thu nhỏ cạnh dài `<= 1024px`; tách nền offline bằng ML Kit Subject Segmentation; fallback sang cắt thủ công nếu chưa tải model hoặc thiếu GMS.
- **Tiêu chí nghiệm thu:** Ảnh 12MP tách nền dưới `1.5 giây` không crash OOM.

### `TASK-10`: Triển khai `MaskBrushEngine` (Cọ Tẩy/Khôi phục + Kính lúp + Undo/Redo 15 bước)
- **File cần tạo/sửa:** `features/studio/MaskBrushEngine.kt`, cập nhật `StickerStudioScreen.kt` và `StickerStudioViewModel.kt`.
- **Yêu cầu kỹ thuật:** 2 chế độ cọ (Tẩy & Khôi phục), cỡ cọ `12px–80px`, nền checkerboard, zoom/pan 2 ngón, kính lúp (`Magnifier`), Undo/Redo tối đa 15 bước tiết kiệm RAM.
- **Tiêu chí nghiệm thu:** Tô sửa nét mượt trên màn 120Hz; Undo/Redo 15 bước liên tiếp chính xác.

### `TASK-11`: Triển khai Crop, `StickerOutlineRenderer` & `TextOverlayState`
- **File cần tạo/sửa:** `features/studio/StickerOutlineRenderer.kt`, `TextOverlayState.kt`, `test/java/com/kmoji/keyboard/studio/StickerOutlineRendererTest.kt`, cập nhật `StickerStudioScreen.kt`.
- **Yêu cầu kỹ thuật:** Crop tự động sát biên / 1:1 / tự do; viền alpha dilation (`0–24px`, 8 màu); tối đa 3 lớp chữ Tiếng Việt với 4 font OFL (kéo/xoay/phóng 2 ngón).
- **Tiêu chí nghiệm thu:** `StickerOutlineRendererTest` pass; sticker có viền mịn không cắt cụt góc ở `24px` và chữ Tiếng Việt rõ dấu.

### `TASK-12`: Triển khai `WebpStickerExporter` & Lưu Trực tiếp vào Thư viện
- **File cần tạo/sửa:** `features/studio/WebpStickerExporter.kt`, Sheet Lưu trong `StickerStudioScreen.kt`.
- **Yêu cầu kỹ thuật:** Xuất Static WebP `512x512` nền trong suốt (`< 150 KB/ảnh`), tính `file_sha256`, nhập tags Tiếng Việt, chọn/tạo bộ đích trong `files/custom_packs/` và gọi `StickerRepository.saveCustomSticker()`.
- **Tiêu chí nghiệm thu:** Sticker lưu xong hiển thị ngay ở đầu tab `Bộ của tôi` dưới `1 giây` và tìm thấy ngay bằng tag vừa nhập.

---

## Phase 4: Bàn phím Sticker Phụ (`KmojiStickerImeService`) & Pipeline 4 Tầng (Tuần 4)

### `TASK-13`: Triển khai `KmojiStickerImeService`, `ImeComposeLifecycleOwner` & `StickerDrawerScreen`
- **File cần tạo/sửa:** `ime/KmojiStickerImeService.kt`, `ime/host/ImeComposeLifecycleOwner.kt`, `ime/drawer/StickerDrawerScreen.kt`, `ime/redmi/XiaomiDeviceDetector.kt`, `HyperOsInsetsHelper.kt`, `GestureExclusionHelper.kt`, `app/src/main/res/xml/method.xml`.
- **Yêu cầu kỹ thuật:** Khởi tạo Compose an toàn trong `InputMethodService`; đọc động `WindowInsetsCompat.Type.navigationBars()` và đặt `setSystemGestureExclusionRects`; thanh tìm kiếm FTS4 + nút **`Quay lại Gboard`** (`switchToPreviousInputMethod()`) + lưới 4 cột `160x160` + bottom pack bar + nút `+` mở `StickerStudioActivity`.
- **Tiêu chí nghiệm thu:** Chuyển từ Gboard sang Kmoji mượt dưới `150ms`, bấm `Quay lại Gboard` về đúng Gboard, ẩn/hiện 50 lần không rò rỉ bộ nhớ, không lệch đáy trên HyperOS.

### `TASK-14`: Triển khai Pipeline Gửi Sticker 4 Tầng (`StickerDeliveryManager`)
- **File cần tạo/sửa:** `ime/delivery/StickerDeliveryManager.kt`, `MimeNegotiator.kt`, `GifTranscoder.kt`, `ClipboardFallbackHandler.kt`, `FallbackBannerView.kt`, `test/java/com/kmoji/keyboard/delivery/MimeNegotiatorTest.kt`.
- **Yêu cầu kỹ thuật:** Hoàn thiện Tầng 1 (`commitContent` WebP/PNG), Tầng 2 (`GifTranscoder` LRU `50 MB`, ưu tiên GIF cho Messenger), Tầng 3 (`PngTranscoder` + Clipboard URI + banner `Gửi nhanh` 5 giây) và Tầng 4 (`ACTION_SEND`).
- **Tiêu chí nghiệm thu:** `MimeNegotiatorTest` pass 100%; gửi không crash trên Telegram, Messenger, Zalo, WhatsApp.

### `TASK-15`: Triển khai Ngăn Emoji, Kaomoji, Clipboard Manager & Quick Phrases
- **File cần tạo/sửa:** `ime/drawer/EmojiKaomojiPanel.kt`, `ClipboardPanel.kt`, `QuickPhrasePanel.kt`, `ime/clipboard/ClipboardMonitor.kt`, `data/repository/UtilityRepository.kt`.
- **Yêu cầu kỹ thuật:** `ClipboardMonitor` lọc bỏ `EXTRA_IS_SENSITIVE == true`; giới hạn 30 mục thường + 20 mục ghim; chèn 1 chạm qua `currentInputConnection.commitText()`.
- **Tiêu chí nghiệm thu:** Mục nhạy cảm từ password manager không bị lưu; ghim/xóa/chèn Kaomoji và Quick Phrases chính xác.

---

## Phase 5: Onboarding Redmi HyperOS, Cài đặt & Phát hành `v1.0.0` (Tuần 5)

### `TASK-16`: Triển khai `OnboardingScreen`, `SettingsScreen`, `android-release.yml` & Kiểm thử Redmi
- **File cần tạo/sửa:** `features/onboarding/OnboardingScreen.kt`, `RedmiOptimizationChecklist.kt`, `features/settings/SettingsScreen.kt`, `QuickPhraseEditorScreen.kt`, `.github/workflows/android-release.yml`, cập nhật `docs/worklog.md`.
- **Yêu cầu kỹ thuật:** Onboarding 3 bước (Bật bàn phím phụ Kmoji -> Thử chuyển đổi qua lại với Gboard -> Checklist Autostart & Battery Saver `No restrictions`); `SettingsScreen` (theme, chiều cao ngăn sticker, lề ngang, tự quay lại Gboard sau khi gửi, dọn cache GIF/PNG, giấy phép MIT & ghi công mở). Thiết lập workflow Release tự động ký số APK (đọc Keystore Secrets trên GitHub) và đính kèm `SHA256SUMS.txt` khi push tag `v*`.
- **Tiêu chí nghiệm thu:** Cài APK Release `arm64-v8a` (`< 25 MB`) từ GitHub Releases lên **Redmi Note 13 Pro 5G**, đạt tất cả KPI trong `docs/product.md` và CI/Release workflow xanh 100%.
