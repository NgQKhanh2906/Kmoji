# Lộ trình Phát triển (Implementation Roadmap) — Kmoji

Lộ trình gồm **6 Giai đoạn (Phases — dự kiến 6 tuần cho 1 sinh viên phát triển độc lập)** chia thành **24 Task độc lập (`TASK-01` đến `TASK-24`)**. Mỗi task nêu rõ file cần tạo/sửa, yêu cầu kỹ thuật và tiêu chí nghiệm thu đo lường được để lập trình viên hoặc AI Coding Agent thực thi tuần tự không cần đoán.

*Đồng bộ:* Mã task và tên task khớp 100% với bảng theo dõi tiến độ trong [`docs/worklog.md`](worklog.md).

---

## Phase 1: Khởi tạo Fork HeliBoard & Cấu hình Nền tảng (Tuần 1)

### `TASK-01`: Khởi tạo kho fork HeliBoard và xác minh build gốc
- **File cần tạo/sửa:** `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/method.xml`, `LICENSE`, `THIRD_PARTY_NOTICES.md`.
- **Yêu cầu kỹ thuật:** Fork `Helium314/HeliBoard`, đổi `applicationId` sang `com.kmoji.keyboard`, giữ nguyên license GPL-3.0, khai báo `minSdk = 24`, `compileSdk = 35`, `targetSdk = 35`, bật Jetpack Compose và KSP; bổ sung dependencies Room 2.6.x, Coil 3, DataStore, WorkManager, OkHttp, Kotlinx Serialization, ML Kit Subject Segmentation (`16.0.0-beta1`). Khai báo subtype Tiếng Việt trong `method.xml`.
- **Tiêu chí nghiệm thu (Acceptance Criteria):** Chạy `.\gradlew.bat assembleDebug` thành công không lỗi; cài APK gốc lên máy Redmi Note 13 Pro 5G hoặc Emulator, bật được bàn phím `Kmoji` trong Cài đặt và gõ được chữ cái tiếng Anh mượt.

### `TASK-02`: Thiết lập `KmojiDatabase` (Room WAL + FTS4) và `KmojiPreferences`
- **File cần tạo/sửa:** `app/src/main/java/com/kmoji/keyboard/data/local/KmojiDatabase.kt`, các entity trong `data/local/entity/` (`StickerPackEntity.kt`, `StickerEntity.kt`, `StickerFtsEntity.kt`, `RecentStickerEntity.kt`, `ClipboardItemEntity.kt`, `QuickPhraseEntity.kt`, `KaomojiRecentEntity.kt`), các DAO trong `data/local/dao/` (`StickerDao.kt`, `ClipboardDao.kt`, `QuickPhraseDao.kt`), và `data/local/KmojiPreferences.kt`.
- **Yêu cầu kỹ thuật:** Triển khai đúng 8 bảng (kể cả `catalog_cache` entity/DAO), 8 câu lệnh `CREATE INDEX`, bật `JournalMode.WRITE_AHEAD_LOGGING`, `PRAGMA foreign_keys = ON`, `exportSchema = true`. Cấu hình đủ 12 key DataStore theo `docs/database.md`.
- **Tiêu chí nghiệm thu:** Biên dịch KSP sinh schema JSON tại `app/schemas/com.kmoji.keyboard.data.local.KmojiDatabase/1.json` không cảnh báo; Unit/Instrumented test tạo và đọc/ghi đủ 8 bảng pass 100%.

### `TASK-03`: Chuẩn bị tài nguyên tĩnh và `BundledPackSeeder`
- **File cần tạo/sửa:** `app/src/main/assets/kaomoji.json`, `app/src/main/assets/quick_phrases.json`, `app/src/main/assets/english_allowlist.txt`, `app/src/main/assets/bundled_packs/kmoji_fluent_reactions/*`, `app/src/main/assets/bundled_packs/kmoji_vn_daily/*`, `app/src/main/res/font/*`, `app/src/main/res/drawable/ic_kmoji_*.xml`, `app/src/main/java/com/kmoji/keyboard/data/local/BundledPackSeeder.kt`.
- **Yêu cầu kỹ thuật:** Đưa đủ 2 bộ sticker nhúng sẵn hợp pháp (30 WebP `512x512`, tổng `< 1.8 MB`, kèm `LICENSE_FLUENT.txt`), 45 mẫu Kaomoji, 8 Quick Phrases, 4 font OFL và 28 icon Vector Drawable theo `docs/assets.md`. Viết `BundledPackSeeder` giải nén vào `filesDir/packs/` và chèn DB + FTS4 đúng 1 lần theo `bundled_seed_version`.
- **Tiêu chí nghiệm thu:** Khởi chạy app lần đầu (khi tắt mạng) tự động nạp đủ 2 bộ (30 sticker), 45 Kaomoji và 8 Quick Phrases; mở lại lần 2 không seed lặp lại.

### `TASK-04`: Thiết lập `KmojiFileProvider`, `StickerFileStore` và `KmojiApplication`
- **File cần tạo/sửa:** `app/src/main/res/xml/file_paths.xml`, `app/src/main/java/com/kmoji/keyboard/data/local/KmojiFileProvider.kt`, `data/local/StickerFileStore.kt`, `data/local/GifCacheStore.kt`, `KmojiApplication.kt`, `AndroidManifest.xml`.
- **Yêu cầu kỹ thuật:** Khai báo provider authority `com.kmoji.keyboard.fileprovider` (`exported="false"`, `grantUriPermissions="true"`), chỉ mở 3 thư mục con (`packs/`, `custom_packs/`, `gif_cache/`). `StickerFileStore` kiểm tra ngưỡng dung lượng trống `>= 50 MB` qua `StatFs`. `KmojiApplication` cấu hình Coil 3 memory cache tối đa 20% heap, disk cache `40 MB`.
- **Tiêu chí nghiệm thu:** `getUriForFile()` tạo đúng URI dạng `content://com.kmoji.keyboard.fileprovider/...` cho cả 3 thư mục con và từ chối đường dẫn ngoài vùng cho phép.

---

## Phase 2: Bộ gõ Tiếng Việt Telex/VNI & Tối ưu HyperOS Redmi (Tuần 2)

### `TASK-05`: Triển khai `TonePlacementRules` và `EnglishWordFilter`
- **File cần tạo/sửa:** `app/src/main/java/com/kmoji/keyboard/ime/vietnamese/TonePlacementRules.kt`, `EnglishWordFilter.kt`, `app/src/test/java/com/kmoji/keyboard/vietnamese/TonePlacementRulesTest.kt`.
- **Yêu cầu kỹ thuật:** Cài đặt đầy đủ quy tắc đặt dấu Tiếng Việt kiểu mới (`hòa`, `thủy`, `khỏe`) và kiểu cũ (`hoà`, `thuỷ`, `khoẻ`), xử lý cụm nguyên âm 3 (`iêu`, `uôi`, `ươi`, `uya`, `uây`), xử lý đúng `gi`/`qu`. `EnglishWordFilter` kiểm tra cấu trúc âm tiết không hợp lệ Tiếng Việt và đối chiếu `english_allowlist.txt`.
- **Tiêu chí nghiệm thu:** `TonePlacementRulesTest` có tối thiểu 40 test case (cả ca biên `quá`, `giá`, `gì`, `khuya`, `thuở`, `app`, `server`, `pass`, `review`) chạy pass 100%.

### `TASK-06`: Triển khai `TelexProcessor` và bộ Unit Test đầy đủ
- **File cần tạo/sửa:** `app/src/main/java/com/kmoji/keyboard/ime/vietnamese/TelexProcessor.kt`, `app/src/test/java/com/kmoji/keyboard/vietnamese/TelexProcessorTest.kt`.
- **Yêu cầu kỹ thuật:** Máy trạng thái Telex chuẩn hỗ trợ bỏ dấu tự do (`toois -> tôi` / `tiengs -> tiếng`), biến đổi `aa, aw, ee, oo, ow, uw, dd, w`, hoàn tác khi gõ lặp (`aaa -> aa`, `ddd -> dd`, `ass -> as`), xử lý Backspace khi đang composing giữ nguyên dấu phần còn lại hợp lý và khôi phục chuỗi ASCII thô khi gặp từ tiếng Anh.
- **Tiêu chí nghiệm thu:** `TelexProcessorTest` có tối thiểu 50 test case (bao gồm chuỗi `"toi buon ngu qua"`, hoàn tác, Backspace giữa từ, từ tiếng Anh xen kẽ) chạy pass 100% với thời gian xử lý trung bình `< 1ms/phím`.

### `TASK-07`: Triển khai `VniProcessor`, `VietnameseEngine` và Hook #2 (`InputLogic.java`)
- **File cần tạo/sửa:** `app/src/main/java/com/kmoji/keyboard/ime/vietnamese/VniProcessor.kt`, `VietnameseEngine.kt`, `app/src/main/java/helium314/keyboard/latin/InputLogic.java` (Hook #2), `app/src/test/java/com/kmoji/keyboard/vietnamese/VniProcessorTest.kt`.
- **Yêu cầu kỹ thuật:** Hỗ trợ VNI (`6, 7, 8, 9, 1-5, 0`). `VietnameseEngine` điều phối theo DataStore `vn_input_mode` và tự động trả `false` khi `EditorInfo.inputType` thuộc nhóm mật khẩu/email/URI/số. Gắn Hook #2 vào `InputLogic.java` để định tuyến ký tự qua `VietnameseEngine`.
- **Tiêu chí nghiệm thu:** `VniProcessorTest` pass 100%; kiểm tra gõ trong ô mật khẩu giữ nguyên ký tự thô và không composing.

### `TASK-08`: Triển khai lớp tương thích Redmi HyperOS (Hook #1 & Hook #4)
- **File cần tạo/sửa:** `app/src/main/java/com/kmoji/keyboard/ime/redmi/XiaomiDeviceDetector.kt`, `HyperOsInsetsHelper.kt`, `GestureExclusionHelper.kt`, `app/src/main/java/helium314/keyboard/latin/LatinIME.java` (Hook #1), `app/src/main/java/helium314/keyboard/latin/MainKeyboardView.java` (Hook #4).
- **Yêu cầu kỹ thuật:** Đọc động `WindowInsetsCompat.Type.navigationBars().bottom` cho đáy bàn phím; gọi `setSystemGestureExclusionRects` (rộng `24dp`, cao tối đa `200dp` 2 cạnh) trong `MainKeyboardView.onLayout()`; áp dụng `horizontal_margin_dp` từ DataStore (`0dp - 12dp`).
- **Tiêu chí nghiệm thu:** Test trên **Redmi Note 13 Pro 5G** ở cả chế độ **Cử chỉ toàn màn hình** và **3 nút điều hướng**: không lệch tọa độ đáy, không xuất hiện khoảng đen dư thừa, phím `Q/A/P/L` phản hồi ngay lập tức ở lần chạm đầu.

---

## Phase 3: Thanh Toolbar 44dp, Ngăn Sticker/Tiện ích & Pipeline 4 Tầng (Tuần 3)

### `TASK-09`: Triển khai `ImeComposeLifecycleOwner`, `KmojiToolbarView` và `StickerSuggestionBar`
- **File cần tạo/sửa:** `app/src/main/java/com/kmoji/keyboard/ime/host/ImeComposeLifecycleOwner.kt`, `ime/toolbar/KmojiToolbarView.kt`, `ime/toolbar/StickerSuggestionBar.kt`, cập nhật Hook #1 trong `LatinIME.java`.
- **Yêu cầu kỹ thuật:** Gắn đầy đủ `LifecycleOwner`, `ViewModelStoreOwner`, `SavedStateRegistryOwner` lên `decorView` và `ComposeView` với `DisposeOnViewTreeLifecycleDestroyed`. Thanh toolbar cố định cao `44dp`. `StickerSuggestionBar` debounce `80ms`, chạy truy vấn gợi ý trên `Dispatchers.IO`, hiển thị tối đa 2 thumbnail `32x32dp` (fade-in `120ms`).
- **Tiêu chí nghiệm thu:** Bàn phím ẩn/hiện 50 lần liên tục không crash và không tăng bất thường PSS RAM; gõ `"ngủ"` hoặc `"ngu"` hiển thị 1-2 gợi ý sticker mà không làm xê dịch chiều cao lưới phím QWERTY.

### `TASK-10`: Triển khai `StickerRepository` và `VietnameseTagNormalizer`
- **File cần tạo/sửa:** `app/src/main/java/com/kmoji/keyboard/data/repository/StickerRepository.kt`, `app/src/androidTest/java/com/kmoji/keyboard/data/StickerFtsDaoTest.kt`.
- **Yêu cầu kỹ thuật:** Triển khai đầy đủ interface `StickerRepository` theo `docs/api.md`. `VietnameseTagNormalizer` tách NFD bỏ dấu và chuyển `đ -> d`, làm sạch ký tự đặc biệt trước khi đưa vào `MATCH` FTS4. Sử dụng `@Transaction` khi lưu sticker mới hoặc xóa bộ.
- **Tiêu chí nghiệm thu:** `StickerFtsDaoTest` xác nhận gõ `"ngu"`, `"ngủ"`, `"het cuu"`, `"hết cứu"` đều trả đúng kết quả trong thời gian `< 5ms`; xóa bộ cascade sạch `recent_stickers` và `stickers_fts`.

### `TASK-11`: Triển khai Ngăn Sticker trên bàn phím (Hook #3 `KeyboardSwitcher.java`)
- **File cần tạo/sửa:** `app/src/main/java/com/kmoji/keyboard/ime/drawer/StickerDrawerComposeView.kt`, `StickerDrawerScreen.kt`, `app/src/main/java/helium314/keyboard/latin/KeyboardSwitcher.java` (Hook #3).
- **Yêu cầu kỹ thuật:** Thay thế khít đúng vùng chiều cao lưới phím QWERTY (không làm nhảy layout app chat). Có thanh tìm kiếm FTS4 trên đầu, lưới 4 cột `1:1` (decode `160x160` bằng Coil 3), menu nhấn giữ (Yêu thích / Xem lớn / Share / Xóa sticker cá nhân), bottom pack bar cao `44dp` (`ABC`, `Recent`, `Favorites`, `My Stickers`, tab các bộ đã tải, nút `+` mở `StickerStudioActivity`).
- **Tiêu chí nghiệm thu:** Mở ngăn Sticker dưới `150ms` (warm) / `300ms` (cold); cuộn lưới 4 cột trên màn 120Hz mượt dưới `3%` jank; hiển thị đúng 4 trạng thái Loading/Empty/Error/Offline theo `docs/design-system.md`.

### `TASK-12`: Triển khai Pipeline Gửi Sticker 4 Tầng (`StickerDeliveryManager`)
- **File cần tạo/sửa:** `app/src/main/java/com/kmoji/keyboard/ime/delivery/StickerDeliveryManager.kt`, `MimeNegotiator.kt`, `GifTranscoder.kt`, `ClipboardFallbackHandler.kt`, `ShareIntentFallbackHandler.kt`, `ime/toolbar/FallbackBannerView.kt`, `app/src/test/java/com/kmoji/keyboard/delivery/MimeNegotiatorTest.kt`.
- **Yêu cầu kỹ thuật:** Triển khai đúng luồng 4 tầng trong `docs/api.md` (Direct `commitContent` -> `GifTranscoder` timeout `3s` + `GifCacheStore` LRU `50 MB` -> `ClipboardManager` URI + banner 5 giây có nút **`Gửi nhanh`** -> `Intent.ACTION_SEND` hướng tới package đích).
- **Tiêu chí nghiệm thu:** `MimeNegotiatorTest` pass 100% cho các profile Telegram/Messenger/Instagram/Zalo/WhatsApp/TikTok. Kiểm thử thực tế không crash trên cả 4 app chat và file GIF cache tự dọn khi vượt `50 MB`.

### `TASK-13`: Triển khai Ngăn Emoji, Kaomoji, Clipboard Manager & Quick Phrases
- **File cần tạo/sửa:** `app/src/main/java/com/kmoji/keyboard/ime/drawer/EmojiKaomojiPanel.kt`, `ClipboardPanel.kt`, `QuickPhrasePanel.kt`, `ime/clipboard/ClipboardMonitor.kt`, `data/repository/UtilityRepository.kt`.
- **Yêu cầu kỹ thuật:** `ClipboardMonitor` lắng nghe khi IME hoạt động, bắt buộc bỏ qua mục có `ClipDescription.EXTRA_IS_SENSITIVE == true` trên API 33+; giới hạn FIFO 30 mục chưa ghim + 20 mục ghim. `EmojiKaomojiPanel` nạp 45 mẫu từ `kaomoji.json`, lưu 24 mục gần đây. `QuickPhrasePanel` chèn 1 chạm.
- **Tiêu chí nghiệm thu:** Dán mật khẩu từ trình quản lý mật khẩu (gắn `EXTRA_IS_SENSITIVE`) không xuất hiện trong `ClipboardPanel`; các nút Ghim/Xóa/Chèn hoạt động đúng.

---

## Phase 4: Companion App — Kho Sticker Hệ thống & Quản lý Pack (Tuần 4)

### `TASK-14`: Thiết lập `MainActivity`, `KmojiNavHost`, `KmojiTheme` và UI dùng chung
- **File cần tạo/sửa:** `app/src/main/java/com/kmoji/keyboard/MainActivity.kt`, `navigation/KmojiNavHost.kt`, `ui/theme/Color.kt`, `Type.kt`, `Theme.kt`, `ui/components/CatalogPackCard.kt`, `StickerAsyncImage.kt`, `StateViews.kt`.
- **Yêu cầu kỹ thuật:** Áp dụng chính xác bảng mã màu Light/Dark AMOLED và thang Typography từ `docs/design-system.md`. Tạo Bottom Navigation gồm 4 tab chính: **Kho Sticker**, **Bộ của tôi**, **Tạo Sticker** (mở Studio), **Cài đặt**.
- **Tiêu chí nghiệm thu:** Giao diện hiển thị sạch sẽ trên cả Light Mode và Dark Mode tại độ phân giải của Redmi Note 13 Pro 5G, không cắt chữ hay tràn bố cục.

### `TASK-15`: Xây dựng `catalog-static/` (5 bộ mẫu mở) và `build_catalog.py`
- **File cần tạo/sửa:** `catalog-static/scripts/build_catalog.py`, `catalog-static/catalog.json`, `catalog-static/packs/{pack_id}/pack.json`, `cover.webp`, `previews/*.webp`, `{pack_id}.zip` cho đủ 5 bộ mẫu từ `docs/assets.md`.
- **Yêu cầu kỹ thuật:** Chỉ dùng tài nguyên mở hợp pháp (Microsoft Fluent Emoji 3D MIT, Google Noto Emoji Apache 2.0, OpenMoji CC-BY-SA 4.0, Kmoji Original CC0). Script tự động tạo zip, kiểm tra mỗi WebP `<= 250 KB`, sinh `sha256` và xuất `catalog.json` khớp schema `docs/api.md`.
- **Tiêu chí nghiệm thu:** Chạy workflow kiểm định (`.github/workflows/catalog-validate.yml` logic) pass 100% cho đủ 5 bộ và truy cập được `catalog.json` qua HTTPS trên GitHub Pages hoặc Cloudflare R2.

### `TASK-16`: Triển khai `CatalogApiService`, `CatalogRepository`, `CatalogScreen` & `PackDetailScreen`
- **File cần tạo/sửa:** `app/src/main/java/com/kmoji/keyboard/data/remote/CatalogApiService.kt`, `data/remote/dto/CatalogDto.kt`, `PackManifestDto.kt`, `data/repository/CatalogRepository.kt`, `features/catalog/CatalogScreen.kt`, `PackDetailScreen.kt`, `CatalogViewModel.kt`.
- **Yêu cầu kỹ thuật:** OkHttp HTTPS-only, `ETag` / `If-None-Match` (`304 Not Modified`), timeout 10s/20s, lưu cache vào bảng `catalog_cache`. Hỗ trợ lọc danh mục, tìm kiếm tên/tag và xem trước lưới sticker `PackDetailScreen` trước khi tải.
- **Tiêu chí nghiệm thu:** Tắt mạng sau lần tải đầu vẫn hiển thị đủ danh sách 5 bộ từ `catalog_cache` kèm banner ngoại tuyến; khi có mạng quay lại và bấm Thử lại cập nhật đúng.

### `TASK-17`: Triển khai `PackDownloadWorker` (Resume, SHA-256 & Chống Zip Slip)
- **File cần tạo/sửa:** `app/src/main/java/com/kmoji/keyboard/features/catalog/PackDownloadWorker.kt`, `app/src/androidTest/java/com/kmoji/keyboard/catalog/PackDownloadWorkerTest.kt`.
- **Yêu cầu kỹ thuật:** Tải nền bằng `WorkManager`, hỗ trợ `Range` header khi có file `.zip.part`, kiểm tra dung lượng trống `>= 50 MB`, kiểm tra `sha256`, kiểm tra `canonicalPath` chặn Zip Slip, giải nén và nạp DB nguyên tử trong `@Transaction`, phát tiến trình `%` lên `CatalogScreen` / `PackDetailScreen`.
- **Tiêu chí nghiệm thu:** `PackDownloadWorkerTest` chứng minh file zip có entry `../evil.webp` bị từ chối với mã `KMOJI_ERR_ZIP_SLIP` và file sai SHA-256 bị từ chối với `KMOJI_ERR_CHECKSUM_MISMATCH`. Tải thành công 1 bộ từ Kho xong hiện ngay tab mới trên bàn phím.

### `TASK-18`: Triển khai `MyPacksScreen` và `PackEditorScreen`
- **File cần tạo/sửa:** `app/src/main/java/com/kmoji/keyboard/features/packs/MyPacksScreen.kt`, `PackEditorScreen.kt`, `MyPacksViewModel.kt`.
- **Yêu cầu kỹ thuật:** Hiển thị danh sách bộ cá nhân & đã tải; kéo thả (drag-and-drop) cập nhật `sort_order`; bật/tắt `is_visible_on_keyboard`; xóa bộ (dọn sạch DB + thư mục file + cache GIF); tạo/đổi tên bộ cá nhân; sửa tags hoặc xóa/chuyển từng sticker cá nhân.
- **Tiêu chí nghiệm thu:** Thay đổi thứ tự hoặc ẩn/hiện một bộ trong `MyPacksScreen` phản ánh ngay lập tức trên bottom bar của ngăn Sticker bàn phím dưới `1 giây`.

---

## Phase 5: Sticker Maker Studio Offline kiểu Messenger (Tuần 5)

### `TASK-19`: Triển khai `StickerStudioActivity` và `SubjectSegmenterHelper` (ML Kit)
- **File cần tạo/sửa:** `app/src/main/java/com/kmoji/keyboard/features/studio/StickerStudioActivity.kt`, `StickerStudioScreen.kt`, `StickerStudioViewModel.kt`, `SubjectSegmenterHelper.kt`.
- **Yêu cầu kỹ thuật:** Chọn ảnh qua Android Photo Picker (`PickVisualMedia`) hoặc Camera; đọc đúng hướng EXIF và thu nhỏ cạnh dài `<= 1024px` chống OOM; gọi Google ML Kit Subject Segmentation offline trả foreground alpha mask. Xử lý an toàn lỗi `KMOJI_ERR_IMAGE_DECODE`, `KMOJI_ERR_MLKIT_NO_GMS` và `KMOJI_ERR_MLKIT_MODEL_PENDING` (cho phép chuyển sang cắt thủ công ngay).
- **Tiêu chí nghiệm thu:** Ảnh chụp 12MP từ Redmi Note 13 Pro 5G được tách nền dưới `1.5 giây` (khi đã có model GMS) mà không crash OOM.

### `TASK-20`: Triển khai `MaskBrushEngine` (Cọ Tẩy/Khôi phục + Kính lúp + Undo/Redo)
- **File cần tạo/sửa:** `app/src/main/java/com/kmoji/keyboard/features/studio/MaskBrushEngine.kt`, cập nhật `StickerStudioScreen.kt` và `StickerStudioViewModel.kt`.
- **Yêu cầu kỹ thuật:** Hỗ trợ 2 chế độ cọ (Tẩy & Khôi phục), chỉnh cỡ cọ `12px - 80px`, nền checkerboard xám nhạt, phóng to/kéo 2 ngón (pinch-to-zoom & pan), kính lúp (`Magnifier`) lệch phía trên ngón tay khi tô, và ngăn xếp Undo/Redo tối đa **15 bước** tiết kiệm RAM (chỉ lưu delta hoặc bitmap mask alpha 1 byte/pixel).
- **Tiêu chí nghiệm thu:** Tô sửa mép mượt ở 60/120Hz; thực hiện Undo/Redo 15 bước liên tiếp chính xác và không gây rò rỉ bộ nhớ.

### `TASK-21`: Triển khai Crop, `StickerOutlineRenderer` và `TextOverlayState`
- **File cần tạo/sửa:** `app/src/main/java/com/kmoji/keyboard/features/studio/StickerOutlineRenderer.kt`, `TextOverlayState.kt`, `app/src/test/java/com/kmoji/keyboard/studio/StickerOutlineRendererTest.kt`, cập nhật `StickerStudioScreen.kt`.
- **Yêu cầu kỹ thuật:** Crop tự động sát biên chủ thể hoặc cắt 1:1 / tự do. `StickerOutlineRenderer` tạo viền bằng alpha dilation/blur + threshold trên background thread (độ dày `0px - 24px`, mặc định `10px`, 8 màu từ `docs/design-system.md`). `TextOverlayState` hỗ trợ tối đa 3 lớp chữ Tiếng Việt với 4 font OFL, bật/tắt stroke viền tương phản và cử chỉ kéo/xoay/phóng 2 ngón.
- **Tiêu chí nghiệm thu:** `StickerOutlineRendererTest` xác nhận padding không cắt cụt viền ở độ dày `24px`; tạo được sticker có viền trắng rõ nét và chữ Tiếng Việt sắc nét không lỗi dấu.

### `TASK-22`: Triển khai `WebpStickerExporter` và Đồng bộ Tức thời sang Bàn phím
- **File cần tạo/sửa:** `app/src/main/java/com/kmoji/keyboard/features/studio/WebpStickerExporter.kt`, Sheet Lưu trong `StickerStudioScreen.kt`.
- **Yêu cầu kỹ thuật:** Render toàn bộ layer thành Static WebP `512x512` nền trong suốt (`WEBP_LOSSLESS` chất lượng `90`, mục tiêu `< 150 KB/ảnh`), tính `file_sha256`, cho phép nhập tags Tiếng Việt và chọn/tạo bộ đích. Gọi `StickerRepository.saveCustomSticker()`. Nếu mở từ bàn phím (`extra_source == "IME_DRAWER"`), cho phép đóng gọn quay lại đúng app chat đang mở.
- **Tiêu chí nghiệm thu:** Sticker mới sau khi bấm Lưu xuất hiện ngay ở đầu tab `Sticker của tôi` trên bàn phím trong thời gian `< 1 giây`, dung lượng `< 150 KB` và tìm thấy ngay bằng tag vừa nhập.

---

## Phase 6: Onboarding Redmi, Cài đặt, Kiểm thử Tổng thể & Phát hành (Tuần 6)

### `TASK-23`: Triển khai `OnboardingScreen`, `RedmiOptimizationChecklist` & `SettingsScreen`
- **File cần tạo/sửa:** `app/src/main/java/com/kmoji/keyboard/features/onboarding/OnboardingScreen.kt`, `RedmiOptimizationChecklist.kt`, `features/settings/SettingsScreen.kt`, `QuickPhraseEditorScreen.kt`.
- **Yêu cầu kỹ thuật:** Onboarding 3 bước (Bật IME -> Chọn mặc định kèm ô gõ thử -> Checklist HyperOS Autostart + Battery Saver No restrictions + gợi ý chỉnh lề ngang). `SettingsScreen` đủ tùy chọn `FR-12` (giao diện, Telex/VNI, kiểu dấu, chiều cao `90-120%`, lề ngang `0-12dp`, hàng số, rung, gợi ý sticker, Clipboard, dọn cache GIF, màn hình giấy phép GPL-3.0 và ghi công sticker mở).
- **Tiêu chí nghiệm thu:** Thay đổi bất kỳ thiết lập nào trong `SettingsScreen` có hiệu lực ngay trên bàn phím; trên máy Redmi hiển thị đúng Checklist HyperOS và các nút mở đúng màn hình Cài đặt hệ thống (hoặc fallback về App Info).

### `TASK-24`: Kiểm thử Tổng thể trên Redmi Note 13 Pro 5G, CI & Build Release `v1.0.0`
- **File cần tạo/sửa:** `.github/workflows/android-ci.yml`, `.github/workflows/catalog-validate.yml`, `.github/ISSUE_TEMPLATE/bug_report.md`, `.github/ISSUE_TEMPLATE/pack_request.md`, `.env.example`, `.gitignore`, cập nhật `docs/worklog.md`.
- **Yêu cầu kỹ thuật:** Hoàn thiện toàn bộ file CI/mẫu theo `docs/github-setup.md`; chạy toàn bộ bộ kiểm thử tự động và checklist thủ công trên **Redmi Note 13 Pro 5G** theo `docs/deploy.md`; đo `meminfo`, `gfxinfo`, kiểm tra APK Release `arm64-v8a` `< 25 MB`; tạo file `SHA256SUMS.txt`.
- **Tiêu chí nghiệm thu:** Tất cả KPI trong `docs/product.md` đạt ngưỡng (`ACTION_DOWN < 16ms`, jank `< 3%`, mở drawer `< 150ms`, RAM `< 80 MB` / `< 150 MB`, APK `< 25 MB`, gửi sticker an toàn trên Telegram/Messenger/Zalo/WhatsApp), GitHub Actions CI xanh 100% và sẵn sàng gắn tag `v1.0.0`.
