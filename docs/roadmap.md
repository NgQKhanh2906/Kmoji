# Lộ trình & Kế hoạch Triển khai Chi tiết (Implementation Roadmap) — Kmoji

Tài liệu này chia toàn bộ dự án **Kmoji** (`com.kmoji.keyboard`, **100% Kotlin + Jetpack Compose + GitHub Actions Cloud Build**) thành **6 Giai đoạn / 24 Task nhỏ độc lập (`TASK-01` đến `TASK-24`)**.

Mỗi Task được viết theo chuẩn **chống AI Slop**: khóa rõ danh sách file, chữ ký interface/hàm (`Consumes` / `Produces`), các bước thực hiện tuần tự kèm **lệnh kiểm thử & tiêu chí Pass/Fail cho từng bước**, và các ca biên bắt buộc kiểm tra.

*Đồng bộ:* Mã task và tên task khớp 100% với [`docs/worklog.md`](worklog.md) và cây thư mục [`docs/folder-structure.md`](folder-structure.md).

---

## Ràng buộc Toàn cục (Global Constraints)

- **Ngôn ngữ & SDK:** 100% Kotlin (`2.0.21`), **không C++, không Rust, không Android NDK**. `minSdk = 24`, `compileSdk = 35`, `targetSdk = 35`, JVM Target `17`.
- **Cloud Build trên GitHub Actions:** Dùng `gradle/actions/setup-gradle@v4` với `gradle-version: "8.10.2"` (chạy `gradle <task>` trực tiếp trên runner Linux để không bắt buộc người dùng phải tự sinh file nhị phân `gradle-wrapper.jar` khi chưa cài Gradle trên máy).
- **DI & Mạng:** DI thủ công (`AppContainer`), không Hilt/Dagger. Mạng dùng OkHttp `4.12.0` + Kotlinx Serialization `1.7.3`, không Retrofit/Ktor.
- **Lệnh kiểm thử chuẩn trên CI / máy có JDK:**
  - Unit Test: `gradle testDebugUnitTest --stacktrace` (hoặc `./gradlew testDebugUnitTest` nếu đã có wrapper)
  - Static Lint: `gradle lintDebug`
  - Build APK Debug: `gradle assembleDebug`

## Trọng tâm Kiểm soát Lỗi (Review Focus — Các ca biên dễ sót)

1. `KmojiFileProvider` phải mở đủ 5 thư mục con (`packs/`, `custom_packs/`, `gif_cache/`, `png_cache/`, `camera_temp/`) và từ chối URI nằm ngoài 5 thư mục này.
2. Ghép URL Static Catalog không được làm mất đoạn `/v1/` khi path trong JSON có hoặc không có dấu `/` ở đầu.
3. `StickerDeliveryManager` phải chuyển đổi Static WebP sang PNG thật (`PngTranscoder`) trước khi gán `type = "image/png"` cho Zalo/WhatsApp, và fallback an toàn khi thiếu file hoặc timeout GIF `3s`.
4. `ClipboardMonitor` phải bỏ qua tuyệt đối dữ liệu gắn cờ `ClipDescription.EXTRA_IS_SENSITIVE` (API 33+) và giữ đúng trần `30` mục chưa ghim + `20` mục ghim.
5. `PackDownloadWorker` phải kiểm tra dung lượng trống `>= 50 MB`, đối chiếu `SHA-256` trước khi giải nén và chặn mọi `ZipEntry` chứa `../` (`KMOJI_ERR_ZIP_SLIP`).

---

## Phase 1: Nền tảng Project Kotlin, Cloud Build & Lưu trữ Cục bộ

### `TASK-01`: Khởi tạo Gradle Project Kotlin/Compose & Workflow `android-ci.yml` ra APK đầu tiên
- **Mục tiêu:** Dựng bộ khung Android project tối thiểu chạy được CI trên GitHub Actions và xuất file `app-debug.apk` cài được lên điện thoại Android.
- **Files:**
  - Tạo: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `app/build.gradle.kts`, `app/proguard-rules.pro`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/network_security_config.xml`, `app/src/main/res/values/strings.xml`, `app/src/main/res/values/themes.xml`, `app/src/main/java/com/kmoji/keyboard/MainActivity.kt`, `.github/workflows/android-ci.yml`, `.gitignore`, `.env.example`, `LICENSE`, `THIRD_PARTY_NOTICES.md`.
  - Test: `app/src/test/java/com/kmoji/keyboard/AppConfigTest.kt`.
- **Interfaces:**
  - Produces: `BuildConfig.APPLICATION_ID == "com.kmoji.keyboard"`, `BuildConfig.CATALOG_BASE_URL: String` (mặc định `"https://example.invalid/v1/"`), `MainActivity` hiển thị màn hình Compose chào mừng `"Kmoji Ready"`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Khai báo `gradle/libs.versions.toml` (AGP `8.7.3`, Kotlin `2.0.21`, KSP `2.0.21-1.0.28`, Compose BOM `2024.12.01`, Room `2.6.1`, DataStore `1.1.1`, Coil `3.0.4`, OkHttp `4.12.0`, Kotlinx Serialization `1.7.3`, WorkManager `2.10.0`, ML Kit Subject Segmentation `16.0.0-beta1`, JUnit4 `4.13.2`, Robolectric `4.14.1`, Truth `1.4.4`), `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`.
  - [ ] **Step 2:** Cấu hình `app/build.gradle.kts` (`namespace = "com.kmoji.keyboard"`, `minSdk = 24`, `compileSdk = 35`, `targetSdk = 35`, bật `buildConfig = true`, `compose = true`, đọc `CATALOG_BASE_URL` theo thứ tự `System.getenv` -> `local.properties` -> fallback `"https://example.invalid/v1/"`), `proguard-rules.pro`, `network_security_config.xml` (`cleartextTrafficPermitted="false"`), `AndroidManifest.xml` (thêm `<queries>` cho Telegram, Messenger, WhatsApp, Zalo, TikTok, Instagram, Camera, HyperOS Autostart).
  - [ ] **Step 3:** Tạo `MainActivity.kt` tối giản bằng Jetpack Compose Material 3, `strings.xml`, `themes.xml`, `.gitignore`, `.env.example`, `LICENSE` (MIT), `THIRD_PARTY_NOTICES.md`.
  - [ ] **Step 4:** Viết `AppConfigTest.kt` kiểm tra `BuildConfig.APPLICATION_ID == "com.kmoji.keyboard"` và `BuildConfig.CATALOG_BASE_URL.endsWith("/v1/")`.
  - [ ] **Step 5:** Tạo `.github/workflows/android-ci.yml` dùng `actions/checkout@v4`, `actions/setup-java@v4` (JDK 17), `gradle/actions/setup-gradle@v4` (`gradle-version: "8.10.2"`), chạy `gradle testDebugUnitTest --stacktrace`, `gradle lintDebug`, `gradle assembleDebug` và upload artifact `kmoji-debug-apk`.
  - [ ] **Step 6 (Kiểm chứng):** Push lên GitHub -> xác nhận workflow `Kmoji Android CI` xanh 100%, tải `app-debug.apk` về điện thoại Android cài đặt và mở thấy `"Kmoji Ready"`.

### `TASK-02`: Thiết lập `KmojiPreferences` (DataStore) & `AppContainer` Skeleton
- **Mục tiêu:** Lưu và đọc toàn bộ cấu hình người dùng an toàn bằng Jetpack DataStore, có giới hạn biên giá trị hợp lệ.
- **Files:**
  - Tạo: `app/src/main/java/com/kmoji/keyboard/data/local/KmojiPreferences.kt`, `app/src/main/java/com/kmoji/keyboard/di/AppContainer.kt`, `app/src/main/java/com/kmoji/keyboard/KmojiApplication.kt`.
  - Sửa: `app/src/main/AndroidManifest.xml` (khai báo `android:name=".KmojiApplication"`).
  - Test: `app/src/test/java/com/kmoji/keyboard/data/KmojiPreferencesTest.kt`.
- **Interfaces:**
  - Produces: `KmojiPreferencesData` (8 trường: `themeMode: String = "SYSTEM"`, `imeDrawerHeightDp: Int = 300`, `horizontalMarginDp: Int = 3`, `autoReturnPreviousIme: Boolean = false`, `enableClipboardMonitor: Boolean = true`, `onboardingCompleted: Boolean = false`, `redmiChecklistAcknowledged: Boolean = false`, `bundledSeedVersion: Int = 0`); `KmojiPreferences.prefsFlow: Flow<KmojiPreferencesData>`, các hàm `suspend fun setDrawerHeightDp(dp: Int)` (clamp `260..340`), `setHorizontalMarginDp(dp: Int)` (clamp `0..12`), `setThemeMode(mode: String)`, `setAutoReturnPreviousIme(enabled: Boolean)`, `setClipboardMonitorEnabled(enabled: Boolean)`, `markOnboardingCompleted(done: Boolean)`, `markRedmiChecklistAcknowledged(done: Boolean)`, `setBundledSeedVersion(version: Int)`; `AppContainer(context: Context)`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `KmojiPreferencesTest.kt` kiểm tra 4 case: đọc giá trị mặc định ban đầu; gọi `setDrawerHeightDp(200)` -> đọc ra `260` và `setDrawerHeightDp(400)` -> `340`; gọi `setHorizontalMarginDp(-2)` -> `0` và `setHorizontalMarginDp(20)` -> `12`; cập nhật `onboardingCompleted = true`.
  - [ ] **Step 2:** Chạy `gradle testDebugUnitTest --tests "com.kmoji.keyboard.data.KmojiPreferencesTest"` -> xác nhận FAIL vì chưa có class.
  - [ ] **Step 3:** Cài đặt `KmojiPreferences.kt` (tệp `kmoji_prefs.preferences_pb`), `AppContainer.kt` và `KmojiApplication.kt`.
  - [ ] **Step 4:** Chạy lại `gradle testDebugUnitTest --tests "com.kmoji.keyboard.data.KmojiPreferencesTest"` -> xác nhận PASS 100%, tiếp theo chạy `gradle lintDebug`.

### `TASK-03`: Thiết lập `KmojiDatabase` (8 bảng Room WAL + `stickers_fts` FTS4)
- **Mục tiêu:** Xây dựng tầng CSDL Room SQLite WAL với 8 bảng, bảng ảo `stickers_fts`, khóa ngoại `CASCADE` và chỉ mục chuẩn không lệch schema.
- **Files:**
  - Tạo: `data/local/KmojiDatabase.kt`, `data/local/entity/StickerPackEntity.kt`, `StickerEntity.kt`, `StickerFtsEntity.kt`, `RecentStickerEntity.kt`, `ClipboardItemEntity.kt`, `QuickPhraseEntity.kt`, `KaomojiRecentEntity.kt`, `CatalogCacheEntity.kt`, `data/local/dao/StickerDao.kt`, `CatalogCacheDao.kt`, `ClipboardDao.kt`, `KaomojiRecentDao.kt`, `QuickPhraseDao.kt`.
  - Sửa: `app/build.gradle.kts` (cấu hình `ksp { arg("room.schemaLocation", "$projectDir/schemas") }`), `di/AppContainer.kt`.
  - Test: `app/src/test/java/com/kmoji/keyboard/data/KmojiDatabaseTest.kt`.
- **Interfaces:**
  - Consumes: `docs/database.md` (đủ 8 bảng + cột `attributionUrl: String = ""` trên `StickerPackEntity`).
  - Produces: `KmojiDatabase` (`version = 1`, `JournalMode.WRITE_AHEAD_LOGGING`, `exportSchema = true`, bật `PRAGMA foreign_keys = ON`), 5 DAO interfaces với đầy đủ `Flow` và `suspend` queries. *(Lưu ý kỹ thuật: dùng `@Index` chuẩn của Room trên `StickerEntity` thay vì partial index `WHERE` để Room schema validator pass 100%).*
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `KmojiDatabaseTest.kt` (Robolectric + Room `inMemoryDatabaseBuilder` với `allowMainThreadQueries` chỉ trong test): kiểm tra (a) insert pack + sticker -> tìm qua `stickers_fts MATCH 'ngu*'`, (b) xóa pack tự cascade xóa `stickers` và `recent_stickers`, (c) `upsertRecentSticker` tăng `use_count`, (d) `trimUnpinnedClipboard(30)` giữ đúng 30 mục mới nhất và bảo toàn mục `is_pinned = 1`.
  - [ ] **Step 2:** Chạy test -> xác nhận FAIL.
  - [ ] **Step 3:** Tạo 8 Entity, 5 DAO và `KmojiDatabase.kt`, gắn vào `AppContainer`.
  - [ ] **Step 4:** Chạy `gradle testDebugUnitTest --tests "com.kmoji.keyboard.data.KmojiDatabaseTest"` -> PASS 100%; kiểm tra sinh file schema `app/schemas/com.kmoji.keyboard.data.local.KmojiDatabase/1.json`.

### `TASK-04`: Thiết lập `KmojiFileProvider` (5 thư mục), `StickerFileStore`, `GifCacheStore` & `PngCacheStore`
- **Mục tiêu:** Quản lý an toàn toàn bộ tệp vật lý, kiểm tra dung lượng trống `>= 50 MB`, tính SHA-256, dọn cache LRU và chỉ xuất `content://` URI trong 5 thư mục được phép.
- **Files:**
  - Tạo: `app/src/main/res/xml/file_paths.xml`, `data/local/KmojiFileProvider.kt`, `data/local/StickerFileStore.kt`, `data/local/GifCacheStore.kt`, `data/local/PngCacheStore.kt`.
  - Sửa: `app/src/main/AndroidManifest.xml` (khai báo `<provider>` authority `com.kmoji.keyboard.fileprovider`, `exported="false"`, `grantUriPermissions="true"`), `di/AppContainer.kt`.
  - Test: `app/src/test/java/com/kmoji/keyboard/data/FileStorageTest.kt`.
- **Interfaces:**
  - Produces:
    - `StickerFileStore`: `hasEnoughStorage(minBytes: Long = 50L * 1024 * 1024): Boolean`, `packDir(packId: String): File`, `customPackDir(packId: String): File`, `cameraTempFile(): File`, `calculateSha256(file: File): String`, `deleteDirRecursively(dir: File)`.
    - `GifCacheStore(cacheDir: File, maxBytes: Long = 50L * 1024 * 1024)`: `getFileIfExists(sha256: String): File?`, `targetFile(sha256: String): File`, `enforceLru()`, `deleteBySha256List(hashes: List<String>)`, `currentSizeBytes(): Long`, `clearAll()`.
    - `PngCacheStore(cacheDir: File, maxBytes: Long = 30L * 1024 * 1024)`: cùng bộ hàm LRU cho `cache/png_cache/`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `FileStorageTest.kt`: kiểm tra `calculateSha256` khớp chuẩn; `GifCacheStore` giới hạn `100 bytes` tự xóa file cũ nhất khi ghi file vượt ngưỡng; `FileProvider.getUriForFile` thành công với cả 5 thư mục (`packs/`, `custom_packs/`, `gif_cache/`, `png_cache/`, `camera_temp/`) và ném `IllegalArgumentException` với `files/outside/test.txt`.
  - [ ] **Step 2:** Chạy test -> xác nhận FAIL.
  - [ ] **Step 3:** Tạo `file_paths.xml` (đủ 5 `<files-path>`/`<cache-path>`), `KmojiFileProvider.kt`, `StickerFileStore.kt`, `GifCacheStore.kt`, `PngCacheStore.kt` và cập nhật `AndroidManifest.xml`.
  - [ ] **Step 4:** Chạy `gradle testDebugUnitTest --tests "com.kmoji.keyboard.data.FileStorageTest"` -> PASS 100%.

### `TASK-05`: Chuẩn bị Tài nguyên Tĩnh (`assets/`, `res/`) & `BundledPackSeeder`
- **Mục tiêu:** Đưa đủ tài nguyên mở hợp pháp vào APK và viết bộ nạp dữ liệu lần đầu (`BundledPackSeeder`) an toàn, không nạp trùng.
- **Files:**
  - Tạo: `app/src/main/assets/kaomoji.json`, `app/src/main/assets/quick_phrases.json`, `app/src/main/assets/bundled_packs/kmoji_fluent_reactions/` (`pack.json`, `cover.webp`, `LICENSE_FLUENT.txt`, 16 `.webp`), `app/src/main/assets/bundled_packs/kmoji_vn_daily/` (`pack.json`, `cover.webp`, 14 `.webp`), `app/src/main/res/font/` (4 font OFL), `app/src/main/res/drawable/ic_kmoji_*.xml` (thêm các icon Studio/Camera/Gallery/Edit/Return), `ill_onboarding_*.xml`, `data/local/BundledPackSeeder.kt`.
  - Sửa: `KmojiApplication.kt` (gọi `seedIfNeeded()` trên `Dispatchers.IO`).
  - Test: `app/src/test/java/com/kmoji/keyboard/data/BundledPackSeederTest.kt`.
- **Interfaces:**
  - Consumes: `docs/assets.md`, `KmojiDatabase`, `KmojiPreferences`, `StickerFileStore`.
  - Produces: `BundledPackSeeder.seedIfNeeded(currentVersion: Int = 1)`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Chuẩn bị `kaomoji.json` (45 mẫu / 5 nhóm), `quick_phrases.json` (8 mẫu), 2 bộ WebP `512x512` (30 ảnh tổng `< 1.8 MB`, kèm `cover.webp` và `pack.json`), 4 font OFL và Vector Drawables.
  - [ ] **Step 2:** Viết `BundledPackSeederTest.kt`: kiểm tra (a) chạy lần 1 khi `bundled_seed_version == 0` -> DB có đúng 2 `sticker_packs`, 30 `stickers`, 8 `quick_phrases`, file `.webp` tồn tại trong `files/packs/` và `bundled_seed_version == 1`; (b) chạy lần 2 không ghi đè hoặc nhân đôi dữ liệu.
  - [ ] **Step 3:** Chạy test -> FAIL, cài đặt `BundledPackSeeder.kt`, chạy lại -> PASS 100%.
  - [ ] **Step 4:** Chạy `gradle assembleDebug` và kiểm tra kích thước APK Debug + chạy CI.

---

## Phase 2: Tầng Domain Chung — Tìm kiếm Tiếng Việt, Repository & Pipeline Chia sẻ

### `TASK-06`: Triển khai `VietnameseTagNormalizer` & `StickerRepository` (đầy đủ CRUD)
- **Mục tiêu:** Cài đặt bộ chuẩn hóa từ khóa Tiếng Việt có/không dấu cho FTS4 và lớp `StickerRepository` thống nhất cho cả App và IME.
- **Files:**
  - Tạo: `data/repository/VietnameseTagNormalizer.kt`, `data/repository/StickerRepository.kt`.
  - Sửa: `di/AppContainer.kt`.
  - Test: `app/src/test/java/com/kmoji/keyboard/data/VietnameseTagNormalizerTest.kt`, `StickerRepositoryTest.kt`.
- **Interfaces:**
  - Produces:
    - `VietnameseTagNormalizer`: `normalizeTags(raw: String): String`, `cleanTagsRaw(raw: String): String`, `buildFtsPrefixQuery(rawQuery: String): String?`.
    - `StickerRepository`: `observeVisiblePacks()`, `observeAllPacks()`, `observeStickersInPack(packId)`, `observeRecentStickers(limit = 48)`, `observeFavoriteStickers()`, `searchStickersFts(rawQuery, limit = 40)`, `saveCustomSticker(packId, sourceWebpFile, tagsRaw, width, height): Result<StickerEntity>`, `createCustomPack(name: String): Result<StickerPackEntity>`, `renamePack(packId: String, newName: String): Result<Unit>`, `updateStickerTags(stickerId: String, newTagsRaw: String): Result<Unit>`, `moveStickerToPack(stickerId: String, targetPackId: String): Result<Unit>`, `recordStickerUsage(stickerId: String)`, `toggleFavorite(stickerId: String): Boolean`, `updatePackOrder(orderedPackIds: List<String>)`, `setPackVisibility(packId: String, visible: Boolean)`, `deletePack(packId: String): Result<Unit>`, `deleteSticker(stickerId: String): Result<Unit>`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `VietnameseTagNormalizerTest.kt`: test `"hết cứu, đi đâu, đùa"` -> `"het cuu di dau dua"`; ký tự nguy hiểm FTS4 `"\"ngủ*:(test)-"` -> `"ngu* test*"`; chuỗi rỗng -> `null`.
  - [ ] **Step 2:** Viết `StickerRepositoryTest.kt`: test tạo bộ cá nhân (từ chối tên rỗng hoặc `> 40` ký tự), đổi tên bộ, lưu sticker tự tạo (`saveCustomSticker`), sửa tag cập nhật lại FTS4 tìm được ngay bằng từ khóa mới, chuyển sticker sang bộ khác cập nhật đúng `sticker_count` cả 2 bộ, và `deletePack` xóa sạch DB + thư mục file + cache GIF.
  - [ ] **Step 3:** Chạy test -> FAIL -> triển khai `VietnameseTagNormalizer.kt` & `StickerRepository.kt` -> chạy lại -> PASS 100%.

### `TASK-07`: Triển khai `UtilityRepository` & `ClipboardMonitor` (lọc `EXTRA_IS_SENSITIVE`)
- **Mục tiêu:** Quản lý an toàn lịch sử Clipboard (lọc nội dung nhạy cảm), Kaomoji dùng gần đây và Quick Phrases.
- **Files:**
  - Tạo: `data/repository/UtilityRepository.kt`, `ime/clipboard/ClipboardMonitor.kt`.
  - Sửa: `di/AppContainer.kt`.
  - Test: `app/src/test/java/com/kmoji/keyboard/data/UtilityRepositoryTest.kt`.
- **Interfaces:**
  - Produces:
    - `UtilityRepository`: `observeClipboardItems()`, `addClipboardText(text: String)`, `toggleClipboardPin(id: Long): Result<Boolean>` (chặn vượt quá `20` mục ghim), `deleteClipboardItem(id: Long)`, `clearUnpinnedClipboard()`, `observeQuickPhrases()`, `upsertQuickPhrase(id: Long?, label: String, content: String): Result<Unit>`, `deleteQuickPhrase(id: Long)`, `observeRecentKaomojis(limit = 24)`, `recordKaomojiUsage(text: String, category: String)`.
    - `ClipboardMonitor(context, utilityRepository, preferences)`: `start()`, `stop()`, `handlePrimaryClip(clipData: ClipData?, description: ClipDescription?)`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `UtilityRepositoryTest.kt`: test chống trùng `content_hash`, cắt text `> 4000` ký tự, FIFO `30` mục chưa ghim, chặn ghim mục thứ `21`, `ClipboardMonitor.handlePrimaryClip` bỏ qua khi `EXTRA_IS_SENSITIVE = true`, và giới hạn `24` kaomoji gần đây.
  - [ ] **Step 2:** Chạy test -> FAIL -> triển khai `UtilityRepository.kt` & `ClipboardMonitor.kt` -> chạy lại -> PASS 100%.

### `TASK-08`: Triển khai `PngTranscoder`, `GifTranscoder` & `MimeNegotiator`
- **Mục tiêu:** Xây dựng bộ chọn định dạng MIME chuẩn theo app chat và bộ chuyển đổi định dạng WebP -> GIF / PNG có cache LRU.
- **Files:**
  - Tạo: `ime/delivery/StickerDeliveryResult.kt`, `MimeNegotiator.kt`, `GifTranscoder.kt`, `PngTranscoder.kt`.
  - Test: `app/src/test/java/com/kmoji/keyboard/delivery/MimeNegotiatorTest.kt`, `TranscoderTest.kt`.
- **Interfaces:**
  - Produces:
    - `MimeNegotiator.resolveStrategy(editorInfo: EditorInfo?): DeliveryPlan` (với `Messenger` ưu tiên `image/gif -> image/png -> image/webp`; các app khác thử `image/webp -> image/png` trước, rồi `image/gif`, cuối cùng `ClipboardFallback`).
    - `GifTranscoder.getOrTranscode(sha256: String, webpFile: File): Result<File>` (timeout `3000L` ms, lưu vào `GifCacheStore`).
    - `PngTranscoder.getOrTranscode(sha256: String, webpFile: File): Result<File>` (lưu vào `PngCacheStore`).
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `MimeNegotiatorTest.kt` phủ đủ 6 profile (`org.telegram.messenger`, `com.facebook.orca`, `com.instagram.android`, `com.zing.zalo`, `com.whatsapp`, `com.ss.android.ugc.trill`) + `editorInfo = null`.
  - [ ] **Step 2:** Viết `TranscoderTest.kt` test xuất file `.png` và `.gif` từ bitmap `512x512` (kiểm tra cache hit ở lần gọi 2 không decode lại).
  - [ ] **Step 3:** Chạy test -> FAIL -> triển khai 4 file -> chạy lại -> PASS 100%.

### `TASK-09`: Triển khai `ClipboardFallbackHandler`, `ShareIntentFallbackHandler` & `StickerDeliveryManager`
- **Mục tiêu:** Hoàn thiện Pipeline gửi sticker 4 tầng dùng chung được cho cả bàn phím phụ và Companion App.
- **Files:**
  - Tạo: `ime/delivery/ClipboardFallbackHandler.kt`, `ShareIntentFallbackHandler.kt`, `StickerDeliveryManager.kt`.
  - Sửa: `di/AppContainer.kt`.
  - Test: `app/src/test/java/com/kmoji/keyboard/delivery/StickerDeliveryManagerTest.kt`.
- **Interfaces:**
  - Produces: `StickerDeliveryManager`:
    - `suspend fun sendFromIme(sticker: StickerEntity, editorInfo: EditorInfo?, inputConnection: InputConnection?): StickerDeliveryResult`
    - `suspend fun shareFromApp(sticker: StickerEntity, targetPackage: String? = null): StickerDeliveryResult`
    - `fun triggerShareIntent(uri: Uri, targetPackage: String?): StickerDeliveryResult`
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `StickerDeliveryManagerTest.kt`: test file WebP không tồn tại trả `Failed("KMOJI_ERR_FILE_MISSING")`; `commitContent` trả `false` với app hỗ trợ GIF rơi xuống Tầng 2; app không hỗ trợ `commitContent` (Zalo/WhatsApp) gọi `PngTranscoder` -> copy URI PNG vào `ClipboardManager` -> trả `CopiedToClipboard`; `triggerShareIntent` tạo `Intent.ACTION_SEND` có `type = "image/png"` và cờ `FLAG_GRANT_READ_URI_PERMISSION`.
  - [ ] **Step 2:** Chạy test -> FAIL -> triển khai -> chạy lại -> PASS 100%.

---

## Phase 3: Companion App — Khung Giao diện, Kho Sticker & Quản lý Pack

### `TASK-10`: Thiết lập `KmojiTheme` (Light/Dark AMOLED), `KmojiNavHost` & Shared UI Components
- **Mục tiêu:** Dựng bộ Design System Material 3, Coil `ImageLoader` chuẩn 120Hz và bộ khung điều hướng 4 tab của Companion App.
- **Files:**
  - Tạo: `ui/theme/Color.kt`, `Type.kt`, `Theme.kt`, `ui/components/CatalogPackCard.kt`, `StickerAsyncImage.kt`, `StateViews.kt`, `navigation/KmojiNavHost.kt`.
  - Sửa: `KmojiApplication.kt` (cấu hình Coil 3 memory cache `20%` heap, disk cache `40 MB`), `MainActivity.kt`.
  - Test: `app/src/test/java/com/kmoji/keyboard/ui/ThemeAndNavTest.kt`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Định nghĩa toàn bộ token màu Light (`#F6F8FB`) & Dark AMOLED (`#0F1115`), 8 màu viền sticker và 4 font Studio trong `Color.kt`, `Type.kt`, `Theme.kt`.
  - [ ] **Step 2:** Tạo `StickerAsyncImage` (decode tối đa `160x160` cho lưới), `CatalogPackCard`, `StateViews` (Loading/Empty/Error/Offline) và `KmojiNavHost` (4 tab: **Kho Sticker**, **Bộ của tôi**, **Tạo Sticker**, **Cài đặt**).
  - [ ] **Step 3:** Viết `ThemeAndNavTest.kt` (Robolectric Compose test) xác nhận chuyển đổi được giữa các route và hiển thị đúng nút `Thử lại` ở `ErrorStateView`.
  - [ ] **Step 4:** Chạy `gradle testDebugUnitTest lintDebug assembleDebug` -> PASS 100%.

### `TASK-11`: Xây dựng `catalog-static/` (5 bộ mẫu mở), `build_catalog.py` & `catalog-validate.yml`
- **Mục tiêu:** Tạo bộ dữ liệu tĩnh hợp pháp cho Kho Sticker và workflow CI tự động kiểm định định dạng, dung lượng và checksum SHA-256.
- **Files:**
  - Tạo: `catalog-static/scripts/build_catalog.py`, `catalog-static/scripts/test_build_catalog.py`, 5 thư mục bộ mẫu trong `catalog-static/packs/` (`pack.json`, `cover.webp`, `previews/*.webp`, `.zip`), `catalog-static/catalog.json`, `.github/workflows/catalog-validate.yml`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `build_catalog.py` và `test_build_catalog.py`: kiểm tra tạo `previews/` (`160x160`), sinh `.zip`, tính `sha256` & `size_bytes`, kiểm tra mọi sticker WebP `<= 250 KB`, sinh `catalog.json` có URL tương đối **không có dấu `/` ở đầu** (`packs/...`).
  - [ ] **Step 2:** Chạy `python -m unittest catalog-static/scripts/test_build_catalog.py` -> PASS.
  - [ ] **Step 3:** Sinh đủ 5 bộ mẫu hợp pháp (`pack_fluent_mood_extra`, `pack_fluent_animals`, `pack_noto_hand_gestures`, `pack_openmoji_food_vn`, `pack_kmoji_student_pack`) và tạo `.github/workflows/catalog-validate.yml`.
  - [ ] **Step 4:** Push kiểm tra GitHub Actions workflow `Validate Static Sticker Catalog` xanh 100%.

### `TASK-12`: Triển khai `CatalogApiService` (OkHttp + `ETag`) & `CatalogRepository`
- **Mục tiêu:** Tải danh mục và manifest bộ sticker qua HTTPS với `ETag`/`If-None-Match` (`304`), cache ngoại tuyến và chuẩn hóa URL an toàn.
- **Files:**
  - Tạo: `data/remote/dto/CatalogDto.kt`, `PackManifestDto.kt`, `CatalogApiService.kt`, `data/repository/CatalogRepository.kt`.
  - Sửa: `di/AppContainer.kt`.
  - Test: `app/src/test/java/com/kmoji/keyboard/data/CatalogApiServiceTest.kt` (OkHttp `MockWebServer`).
- **Interfaces:**
  - Produces:
    - `CatalogApiService.resolveCatalogUrl(baseUrl: String, relativePath: String): String`
    - `CatalogRepository`: `suspend fun fetchCatalog(forceRefresh: Boolean = false): CatalogLoadResult` (`Success`, `OfflineCached`, `Error(errorCode, message)`), `suspend fun fetchPackManifest(packId: String, manifestUrl: String): Result<PackManifestDto>`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `CatalogApiServiceTest.kt` dùng `MockWebServer`: test (a) `resolveCatalogUrl("https://host/v1", "/packs/a.webp")` và `resolveCatalogUrl("https://host/v1/", "packs/a.webp")` đều ra `"https://host/v1/packs/a.webp"`; (b) `200 OK` lưu `etag` + JSON vào `catalog_cache`; (c) lần 2 server trả `304 Not Modified` khi nhận `If-None-Match` -> trả danh sách từ cache; (d) server mất kết nối khi đã có cache -> trả `OfflineCached`; (e) HTTP `404` -> lỗi `KMOJI_ERR_PACK_NOT_FOUND`.
  - [ ] **Step 2:** Chạy test -> FAIL -> triển khai DTO, `CatalogApiService`, `CatalogRepository` -> chạy lại -> PASS 100%.

### `TASK-13`: Triển khai `PackDownloadWorker` (Resume `Range`, SHA-256 & Zip Slip Guard)
- **Mục tiêu:** Tải gói `.zip` nền qua WorkManager có hỗ trợ nối tiếp (`Range`), xác thực toàn vẹn và giải nén an toàn vào `StickerRepository`.
- **Files:**
  - Tạo: `features/catalog/PackDownloadWorker.kt`.
  - Test: `app/src/test/java/com/kmoji/keyboard/catalog/PackDownloadWorkerTest.kt`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `PackDownloadWorkerTest.kt`: test (a) bộ nhớ trống `< 50 MB` dừng với `KMOJI_ERR_STORAGE_LOW`; (b) zip chứa entry `../evil.webp` bị từ chối với `KMOJI_ERR_ZIP_SLIP` và không tạo file ngoài thư mục đích; (c) sai `sha256` xóa `.zip.part` và trả `KMOJI_ERR_CHECKSUM_MISMATCH`; (d) zip hợp lệ giải nén đủ file, ghi Room DB trong `@Transaction` và xóa `.zip.part`.
  - [ ] **Step 2:** Chạy test -> FAIL -> triển khai `PackDownloadWorker.kt` -> chạy lại -> PASS 100%.

### `TASK-14`: Triển khai `CatalogScreen`, `PackDetailScreen` & `CatalogViewModel`
- **Mục tiêu:** Cho phép người dùng duyệt danh mục, lọc/tìm kiếm, xem trước lưới sticker, tải về có thanh `%` và hoạt động được khi ngoại tuyến.
- **Files:**
  - Tạo: `features/catalog/CatalogViewModel.kt`, `CatalogScreen.kt`, `PackDetailScreen.kt`.
  - Sửa: `navigation/KmojiNavHost.kt`.
  - Test: `app/src/test/java/com/kmoji/keyboard/catalog/CatalogViewModelTest.kt`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `CatalogViewModelTest.kt`: test Loading -> hiển thị danh sách, lọc theo danh mục `vn_meme`, tìm kiếm theo từ khóa tag, trạng thái ngoại tuyến giữ nguyên dữ liệu cache + bật cờ `isOfflineBannerVisible = true`, và cập nhật badge thành `Đã tải` khi DB phát pack mới.
  - [ ] **Step 2:** Triển khai `CatalogViewModel.kt`, `CatalogScreen.kt`, `PackDetailScreen.kt` và gắn vào `KmojiNavHost.kt`.
  - [ ] **Step 3:** Chạy `gradle testDebugUnitTest lintDebug assembleDebug` -> PASS 100%.

### `TASK-15`: Triển khai `MyPacksScreen`, `PackEditorScreen` & Chia sẻ Trực tiếp từ App
- **Mục tiêu:** Cho phép quản lý toàn bộ bộ đã tải/cá nhân và gửi sticker trực tiếp sang Zalo/Messenger/WhatsApp ngay từ Companion App.
- **Files:**
  - Tạo: `features/packs/MyPacksViewModel.kt`, `MyPacksScreen.kt`, `PackEditorScreen.kt`.
  - Sửa: `navigation/KmojiNavHost.kt`.
  - Test: `app/src/test/java/com/kmoji/keyboard/packs/MyPacksViewModelTest.kt`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `MyPacksViewModelTest.kt`: test tạo bộ mới (tên rỗng/`> 40` ký tự báo lỗi validation), đổi tên bộ, đảo vị trí tab (`sort_order`), bật/tắt `is_visible_on_keyboard`, sửa tags, chuyển sticker sang bộ khác, xóa bộ.
  - [ ] **Step 2:** Triển khai `MyPacksViewModel.kt`, `MyPacksScreen.kt`, `PackEditorScreen.kt` (tích hợp `StickerDeliveryManager.shareFromApp()` khi nhấn sticker).
  - [ ] **Step 3:** Chạy `gradle testDebugUnitTest lintDebug assembleDebug` -> PASS 100%.

---

## Phase 4: Sticker Maker Studio Offline (Static WebP 512x512)

### `TASK-16`: Triển khai `StickerStudioActivity` (Photo Picker / Camera) & `SubjectSegmenterHelper`
- **Mục tiêu:** Chọn/chụp ảnh an toàn không OOM và tự động tách nền offline bằng Google ML Kit Subject Segmentation (có phương án cắt thủ công nếu chưa có GMS).
- **Files:**
  - Tạo: `features/studio/ImageImportHelper.kt`, `SubjectSegmenterHelper.kt`, `StickerStudioViewModel.kt`, `StickerStudioActivity.kt`, `StickerStudioScreen.kt`.
  - Sửa: `AndroidManifest.xml` (khai báo `StickerStudioActivity`), `navigation/KmojiNavHost.kt`.
  - Test: `app/src/test/java/com/kmoji/keyboard/studio/ImageImportHelperTest.kt`.
- **Interfaces:**
  - Produces: `ImageImportHelper.decodeAndScale(uri: Uri, maxEdge: Int = 1024): Result<Bitmap>`, `SubjectSegmenterHelper.segmentForeground(bitmap: Bitmap): SegmentationResult` (`Success(mask, foreground)`, `ManualFallback(errorCode, message)`).
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `ImageImportHelperTest.kt`: ảnh đầu vào `3000x4000` được thu về đúng `768x1024` (`maxEdge <= 1024`), stream hỏng trả `KMOJI_ERR_IMAGE_DECODE`.
  - [ ] **Step 2:** Triển khai `ImageImportHelper.kt` (lưu ảnh Camera tạm vào `StickerFileStore.cameraTempFile()`), `SubjectSegmenterHelper.kt`, `StickerStudioViewModel.kt`, `StickerStudioActivity.kt`, `StickerStudioScreen.kt`.
  - [ ] **Step 3:** Chạy `gradle testDebugUnitTest lintDebug assembleDebug` -> PASS 100%.

### `TASK-17`: Triển khai `MaskBrushEngine` (Cọ Tẩy/Khôi phục + Kính lúp + Undo/Redo 15 bước)
- **Mục tiêu:** Cho phép người dùng tô sửa lại viền chủ thể chính xác bằng ngón tay với lịch sử Undo/Redo giới hạn RAM.
- **Files:**
  - Tạo: `features/studio/MaskBrushEngine.kt`.
  - Sửa: `features/studio/StickerStudioViewModel.kt`, `StickerStudioScreen.kt`.
  - Test: `app/src/test/java/com/kmoji/keyboard/studio/MaskBrushEngineTest.kt`.
- **Interfaces:**
  - Produces: `MaskBrushEngine(width: Int, height: Int, initialAlphaMask: ByteArray)`: `applyStroke(points, radiusPx, mode: BrushMode)`, `undo(): Boolean`, `redo(): Boolean`, `canUndo(): Boolean`, `canRedo(): Boolean`, `currentMask(): ByteArray` (tối đa `15` bước lịch sử).
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `MaskBrushEngineTest.kt`: test nét `ERASE` đặt alpha = `0`, nét `RESTORE` đặt lại `255`, kích thước cọ clamp `12f..80f`, thực hiện `20` bước liên tiếp chỉ giữ `15` bước Undo gần nhất, nét mới sau Undo xóa sạch stack Redo.
  - [ ] **Step 2:** Chạy test -> FAIL -> triển khai `MaskBrushEngine.kt` + gắn `Magnifier` (API 28+) & pinch-to-zoom vào `StickerStudioScreen.kt`.
  - [ ] **Step 3:** Chạy `gradle testDebugUnitTest --tests "com.kmoji.keyboard.studio.MaskBrushEngineTest"` -> PASS 100%.

### `TASK-18`: Triển khai Crop, `StickerOutlineRenderer` & `TextOverlayState`
- **Mục tiêu:** Thêm chức năng cắt sát biên, bo viền 8 màu (`0–24px`) không bị cắt cụt và chèn tối đa 3 lớp chữ Tiếng Việt với 4 font OFL.
- **Files:**
  - Tạo: `features/studio/StickerOutlineRenderer.kt`, `TextOverlayState.kt`.
  - Sửa: `features/studio/StickerStudioViewModel.kt`, `StickerStudioScreen.kt`.
  - Test: `app/src/test/java/com/kmoji/keyboard/studio/StickerOutlineRendererTest.kt`.
- **Interfaces:**
  - Produces: `StickerOutlineRenderer.renderWithOutline(foreground: Bitmap, borderPx: Int, colorArgb: Int): Bitmap`, `TextOverlayState` (max 3 items, font index `0..3`, color, stroke toggle, offset/scale/rotation).
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `StickerOutlineRendererTest.kt`: test `borderPx = 0` giữ nguyên kích thước; `borderPx = 24` mở rộng biên đủ `24px` mỗi cạnh không cắt cụt pixel viền; clamp `borderPx` trong `0..24`; từ chối thêm lớp chữ thứ 4.
  - [ ] **Step 2:** Chạy test -> FAIL -> triển khai `StickerOutlineRenderer.kt`, `TextOverlayState.kt` và UI Tab Viền + Tab Chữ trong `StickerStudioScreen.kt`.
  - [ ] **Step 3:** Chạy `gradle testDebugUnitTest lintDebug` -> PASS 100%.

### `TASK-19`: Triển khai `WebpStickerExporter` (`512x512` `< 150 KB`) & Lưu Trực tiếp vào Thư viện
- **Mục tiêu:** Xuất thành phẩm Sticker thành file Static WebP `512x512` nền trong suốt dưới `150 KB` và lưu vào Room DB để dùng ngay.
- **Files:**
  - Tạo: `features/studio/WebpStickerExporter.kt`.
  - Sửa: `features/studio/StickerStudioViewModel.kt`, `StickerStudioScreen.kt` (Sheet Lưu + xử lý `extra_source == "IME_DRAWER"`).
  - Test: `app/src/test/java/com/kmoji/keyboard/studio/WebpStickerExporterTest.kt`.
- **Interfaces:**
  - Produces: `WebpStickerExporter.export512(bitmap: Bitmap, textOverlays: List<TextOverlayItem>, outputFile: File): Result<ExportedStickerInfo>` (`width = 512`, `height = 512`, `sizeBytes <= 150 * 1024`, `sha256`).
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `WebpStickerExporterTest.kt`: test bitmap đầu ra có kích thước `512x512`, file tồn tại, dung lượng `<= 150 * 1024` bytes, giữ kênh trong suốt (góc ảnh có alpha = `0`), và `StickerRepository.saveCustomSticker` lưu xong truy vấn lại được ngay bằng tag vừa nhập.
  - [ ] **Step 2:** Chạy test -> FAIL -> triển khai `WebpStickerExporter.kt` & Sheet Lưu.
  - [ ] **Step 3:** Chạy `gradle testDebugUnitTest lintDebug assembleDebug` -> PASS 100%.

---

## Phase 5: Bàn phím Sticker & Tiện ích Phụ (`KmojiStickerImeService`)

### `TASK-20`: Triển khai `KmojiStickerImeService`, `ImeComposeLifecycleOwner` & Lớp Tương thích HyperOS
- **Mục tiêu:** Dựng dịch vụ bàn phím phụ chạy Jetpack Compose ổn định không crash/leak khi ẩn hiện liên tục và tương thích HyperOS.
- **Files:**
  - Tạo: `app/src/main/res/xml/method.xml`, `ime/host/ImeComposeLifecycleOwner.kt`, `ime/redmi/XiaomiDeviceDetector.kt`, `HyperOsInsetsHelper.kt`, `GestureExclusionHelper.kt`, `ime/KmojiStickerImeService.kt`.
  - Sửa: `AndroidManifest.xml` (khai báo `<service>` với `BIND_INPUT_METHOD` và `method.xml`).
  - Test: `app/src/test/java/com/kmoji/keyboard/ime/ImeComposeLifecycleOwnerTest.kt`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `ImeComposeLifecycleOwnerTest.kt`: lặp 50 lần chuỗi `onCreate -> (onWindowShown -> onWindowHidden) x50 -> onDestroy`, xác nhận trạng thái `Lifecycle.State` chuyển đúng `CREATED -> RESUMED -> CREATED -> DESTROYED` và `ViewModelStore` được dọn sạch khi `onDestroy`. Test `XiaomiDeviceDetector` nhận diện `Xiaomi`/`Redmi`/`POCO` không phân biệt hoa thường.
  - [ ] **Step 2:** Triển khai `ImeComposeLifecycleOwner.kt`, `XiaomiDeviceDetector.kt`, `HyperOsInsetsHelper.kt`, `GestureExclusionHelper.kt`, `KmojiStickerImeService.kt` (hỗ trợ `switchToPreviousInputMethod()` fallback `showInputMethodPicker()`).
  - [ ] **Step 3:** Chạy `gradle testDebugUnitTest lintDebug assembleDebug` -> PASS 100%.

### `TASK-21`: Triển khai `StickerDrawerScreen` (Tìm kiếm FTS4, Lưới 4 cột, Pack Bar & Banner 4 tầng)
- **Mục tiêu:** Hoàn thiện giao diện chính của bàn phím phụ gồm tìm kiếm sticker tức thời, nút quay lại Gboard và banner dán/gửi nhanh.
- **Files:**
  - Tạo: `ime/drawer/StickerDrawerViewModel.kt`, `StickerDrawerScreen.kt`, `ime/delivery/FallbackBannerView.kt`.
  - Sửa: `ime/KmojiStickerImeService.kt`.
  - Test: `app/src/test/java/com/kmoji/keyboard/ime/StickerDrawerViewModelTest.kt`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `StickerDrawerViewModelTest.kt`: test gõ query tìm kiếm cập nhật danh sách từ FTS4; chạm 1 sticker gọi `StickerDeliveryManager.sendFromIme` + `recordStickerUsage`; kết quả `CopiedToClipboard` bật `FallbackBannerState` và tự ẩn sau `5000ms`; bật cờ `autoReturnPreviousIme` phát sự kiện quay lại Gboard sau khi gửi thành công.
  - [ ] **Step 2:** Triển khai `StickerDrawerViewModel.kt`, `StickerDrawerScreen.kt` (lưới 4 cột `160x160`, menu nhấn giữ Yêu thích/Xem lớn/Share/Xóa, bottom pack bar, nút `+` mở `StickerStudioActivity` với `extra_source = "IME_DRAWER"`) và `FallbackBannerView.kt`.
  - [ ] **Step 3:** Chạy `gradle testDebugUnitTest lintDebug assembleDebug` -> PASS 100%.

### `TASK-22`: Triển khai `EmojiKaomojiPanel`, `ClipboardPanel` & `QuickPhrasePanel`
- **Mục tiêu:** Tích hợp 3 tab tiện ích chèn văn bản 1 chạm trực tiếp vào `InputConnection` ngay trong bàn phím phụ.
- **Files:**
  - Tạo: `ime/drawer/EmojiKaomojiPanel.kt`, `ClipboardPanel.kt`, `QuickPhrasePanel.kt`.
  - Sửa: `ime/KmojiStickerImeService.kt` (gắn `ClipboardMonitor` và chuyển tab Emoji/Kaomoji/Clipboard/Quick Phrases).
  - Test: `app/src/test/java/com/kmoji/keyboard/ime/UtilityPanelsTest.kt`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `UtilityPanelsTest.kt`: test chèn Kaomoji gọi `commitText(kaomoji, 1)` và ghi vào `kaomoji_recents`; chèn Quick Phrase gọi `commitText(phrase.content, 1)`; nút Ghim / Xóa / Xóa tất cả mục chưa ghim cập nhật đúng `UtilityRepository`.
  - [ ] **Step 2:** Triển khai 3 panel và kết nối vào `KmojiStickerImeService.kt`.
  - [ ] **Step 3:** Chạy `gradle testDebugUnitTest lintDebug assembleDebug` -> PASS 100%.

---

## Phase 6: Onboarding Redmi HyperOS, Cài đặt, Cloud Release & Nghiệm thu

### `TASK-23`: Triển khai `OnboardingScreen`, `RedmiOptimizationChecklist`, `SettingsScreen` & `QuickPhraseEditorScreen`
- **Mục tiêu:** Hướng dẫn người dùng bật bàn phím phụ, tối ưu pin/Autostart trên HyperOS và cung cấp đầy đủ tùy chỉnh trong Cài đặt.
- **Files:**
  - Tạo: `features/onboarding/OnboardingScreen.kt`, `RedmiOptimizationChecklist.kt`, `features/settings/SettingsViewModel.kt`, `SettingsScreen.kt`, `QuickPhraseEditorScreen.kt`.
  - Sửa: `navigation/KmojiNavHost.kt`.
  - Test: `app/src/test/java/com/kmoji/keyboard/settings/SettingsViewModelTest.kt`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `SettingsViewModelTest.kt`: test đọc tổng dung lượng `GifCacheStore + PngCacheStore`, gọi `clearMediaCache()` đưa dung lượng về `0L`, cập nhật `imeDrawerHeightDp`, `horizontalMarginDp`, `autoReturnPreviousIme`.
  - [ ] **Step 2:** Triển khai `OnboardingScreen.kt` (3 bước + cảnh báo khi bàn phím Kmoji chưa được bật trong hệ thống), `RedmiOptimizationChecklist.kt` (`miui.intent.action.OP_AUTO_START` fallback App Info), `SettingsScreen.kt` (giao diện, chiều cao, lề, xóa cache, xem giấy phép MIT & ghi công tài nguyên mở), `QuickPhraseEditorScreen.kt`.
  - [ ] **Step 3:** Chạy `gradle testDebugUnitTest lintDebug assembleDebug` -> PASS 100%.

### `TASK-24`: Thiết lập `android-release.yml`, Kiểm thử Tổng thể Redmi Note 13 Pro 5G & Phát hành `v1.0.0`
- **Mục tiêu:** Đóng gói hoàn chỉnh quy trình phát hành APK Release ký số trên GitHub Actions và nghiệm thu toàn bộ KPI trên thiết bị thật.
- **Files:**
  - Tạo: `.github/workflows/android-release.yml`, `.github/ISSUE_TEMPLATE/bug_report.md`, `.github/ISSUE_TEMPLATE/pack_request.md`.
  - Sửa: `app/build.gradle.kts` (bật `isMinifyEnabled = true`, `isShrinkResources = true`, `splits.abi` tạo bản `arm64-v8a` `< 25 MB` và đọc signing config từ `System.getenv`), `docs/worklog.md`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Thiết lập `android-release.yml`, `bug_report.md`, `pack_request.md` và cấu hình signing + R8 trong `app/build.gradle.kts`.
  - [ ] **Step 2:** Chạy toàn bộ test + lint + build Release trên GitHub Actions -> xác nhận file `app-arm64-v8a-release.apk` `< 25 MB` và có `SHA256SUMS.txt`.
  - [ ] **Step 3 (Kiểm thử trên Redmi Note 13 Pro 5G):**
    - Cài APK lên máy thật, hoàn tất Onboarding + Autostart + Battery Saver No restrictions.
    - Chuyển đổi qua lại Gboard <-> Kmoji mượt, nút `Quay lại Gboard` hoạt động đúng; thử cả điều hướng 3 nút và cử chỉ toàn màn hình HyperOS.
    - Gửi sticker thành công trên Telegram (Tầng 1), Messenger (Tầng 2 GIF), Zalo & WhatsApp (Tầng 3 Clipboard + Tầng 4 `Gửi nhanh` từ cả IME và Companion App).
    - Tạo 1 sticker từ ảnh thật trong Studio -> lưu xong thấy ngay trên bàn phím `< 1s`.
    - Đo `adb shell dumpsys meminfo com.kmoji.keyboard` (`PSS < 150 MB`) và `adb shell dumpsys gfxinfo com.kmoji.keyboard` (`Janky frames < 3%`); khởi động lại máy xác nhận không bị HyperOS reset cài đặt.
