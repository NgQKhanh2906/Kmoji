# Lộ trình & Kế hoạch Triển khai Chi tiết (Implementation Roadmap) — Kmoji

Tài liệu này chia dự án **Kmoji** (`com.kmoji.keyboard`, **100% Kotlin + Jetpack Compose + GitHub Actions Cloud Build**) thành **6 Giai đoạn / 36 Task nhỏ độc lập (`TASK-01` đến `TASK-36`)**, triển khai chặt chẽ từ gốc lên:

1. **Phase 1 (`TASK-01..TASK-06`):** Hạ tầng Nền tảng, Bảo mật Cốt lõi & Cloud CI Gate
2. **Phase 2 (`TASK-07..TASK-12`):** Database (Room WAL + FTS4) & Hạ tầng Lưu trữ Cục bộ
3. **Phase 3 (`TASK-13..TASK-22`):** Backend / Domain Logic, Mạng Tĩnh & Engine Xử lý Ảnh/Giao nhận
4. **Phase 4 (`TASK-23..TASK-26`):** Frontend Giai đoạn 1 — Design System, **Wireframe (Whiteframe)** & **APK Demo UI/UX**
5. **Phase 5 (`TASK-27..TASK-33`):** Frontend Giai đoạn 2 — Kết nối Giao diện Thực tế & `KmojiStickerImeService`
6. **Phase 6 (`TASK-34..TASK-36`):** Kiểm thử Bảo mật Chuyên sâu, Tối ưu Hiệu năng & Phát hành `v1.0.0`

*Nguyên tắc chống AI Slop:* Không có bước mơ hồ; mỗi Task khóa rõ **Files**, **Interfaces (`Consumes`/`Produces`)**, **từng Step tuần tự (Test Fail -> Code -> Test Pass -> Lint/Build)** và **Review Focus**. Mã task và tên task khớp 100% với [`docs/worklog.md`](worklog.md).

---

## Ràng buộc Toàn cục (Global Constraints)

- **Ngôn ngữ & SDK:** 100% Kotlin (`2.0.21`), **không C++, không Rust, không Android NDK**. `minSdk = 24`, `compileSdk = 35`, `targetSdk = 35`, JVM Target `17`.
- **Cloud Build trên GitHub Actions:** Dùng `gradle/actions/setup-gradle@v4` với `gradle-version: "8.10.2"` (chạy `gradle <task>` trực tiếp để không cần tạo file nhị phân `gradle-wrapper.jar` trên máy cá nhân).
- **DI & Mạng:** DI thủ công (`AppContainer`), OkHttp `4.12.0` + Kotlinx Serialization `1.7.3`.
- **Bảo mật mặc định (Secure by Default):**
  - `android:allowBackup="false"` kèm `backup_rules.xml` & `data_extraction_rules.xml`.
  - Mọi Activity phụ (`StickerStudioActivity`, `UiDemoActivity`) và `KmojiFileProvider` đặt `android:exported="false"`.
  - Mọi input từ bên ngoài (file ảnh, file zip, Intent extra, chuỗi tìm kiếm, URL catalog) bắt buộc đi qua lớp xác thực trước khi xử lý hoặc ghi DB.
  - Bản Release bật R8 Full Mode, gỡ bỏ `Log.d`/`Log.v`/`Log.i` và kích hoạt `AppIntegrityGuard`.

---

## Phase 1: Hạ tầng Nền tảng, Bảo mật Cốt lõi & Cloud CI Gate

### `TASK-01`: Khởi tạo Gradle Project Kotlin/Compose & Workflow `android-ci.yml`
- **Mục tiêu:** Dựng bộ khung Gradle Kotlin/Compose chạy xanh trên GitHub Actions và xuất `app-debug.apk` cài được lên Android.
- **Files:** `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/values/strings.xml`, `themes.xml`, `MainActivity.kt`, `.github/workflows/android-ci.yml`, `.gitignore`, `.env.example`, `LICENSE`, `THIRD_PARTY_NOTICES.md`.
- **Test:** `app/src/test/java/com/kmoji/keyboard/AppConfigTest.kt`.
- **Interfaces:** Produces `BuildConfig.APPLICATION_ID == "com.kmoji.keyboard"`, `BuildConfig.CATALOG_BASE_URL: String` (kết thúc bằng `/v1/`), `BuildConfig.EXPECTED_RELEASE_CERT_SHA256: String`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Khai báo `libs.versions.toml` (AGP `8.7.3`, Kotlin `2.0.21`, KSP `2.0.21-1.0.28`, Compose BOM `2024.12.01`, Room `2.6.1`, DataStore `1.1.1`, Coil `3.0.4`, OkHttp `4.12.0`, Kotlinx Serialization `1.7.3`, WorkManager `2.10.0`, ML Kit Subject Segmentation `16.0.0-beta1`, JUnit4 `4.13.2`, Robolectric `4.14.1`, Truth `1.4.4`), `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`.
  - [ ] **Step 2:** Cấu hình `app/build.gradle.kts` đọc `CATALOG_BASE_URL` và `KMOJI_RELEASE_CERT_SHA256` theo thứ tự `System.getenv` -> `local.properties` -> giá trị fallback an toàn.
  - [ ] **Step 3:** Tạo `MainActivity.kt` hiển thị `"Kmoji Bootstrap"`, `strings.xml`, `themes.xml`, `.gitignore`, `.env.example`, `LICENSE` (MIT), `THIRD_PARTY_NOTICES.md`.
  - [ ] **Step 4:** Viết `AppConfigTest.kt` khẳng định `BuildConfig.APPLICATION_ID == "com.kmoji.keyboard"` và `BuildConfig.CATALOG_BASE_URL.endsWith("/v1/")`.
  - [ ] **Step 5:** Tạo `.github/workflows/android-ci.yml` (`setup-gradle@v4` v`8.10.2`) chạy `gradle testDebugUnitTest --stacktrace`, `gradle lintDebug`, `gradle assembleDebug` và upload artifact `kmoji-debug-apk`.
  - [ ] **Step 6 (Kiểm chứng):** Push lên nhánh `feature/task-01-project-setup` -> CI xanh 100%, tải `app-debug.apk` cài mở thành công trên Android.

### `TASK-02`: Khóa Bảo mật `AndroidManifest.xml`, `network_security_config.xml`, `backup_rules` & `proguard-rules.pro`
- **Mục tiêu:** Đóng chặt bề mặt tấn công cấp hệ điều hành (chặn backup DB, chặn cleartext HTTP, khóa component exported, gỡ log ở bản Release).
- **Files:** `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/network_security_config.xml`, `res/xml/backup_rules.xml`, `res/xml/data_extraction_rules.xml`, `app/proguard-rules.pro`.
- **Test:** `app/src/test/java/com/kmoji/keyboard/security/ManifestSecurityTest.kt`.
- **Interfaces:** Produces cấu hình manifest chuẩn khóa `allowBackup="false"`, `usesCleartextTraffic="false"`, `<queries>` rõ ràng cho Telegram/Messenger/WhatsApp/Zalo/TikTok/Instagram/Camera/HyperOS Autostart.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `ManifestSecurityTest.kt` (Robolectric / XML parser đọc `AndroidManifest.xml` & `network_security_config.xml`) kiểm tra `allowBackup == false`, `usesCleartextTraffic == false`, không có Activity/Provider ngoài `MainActivity` đặt `exported="true"`, và `cleartextTrafficPermitted == false`.
  - [ ] **Step 2:** Chạy test -> FAIL -> viết `network_security_config.xml`, `backup_rules.xml`, `data_extraction_rules.xml`, cập nhật `AndroidManifest.xml` và `proguard-rules.pro` (thêm `-assumenosideeffects` xóa `android.util.Log.v/d/i` ở Release).
  - [ ] **Step 3:** Chạy `gradle testDebugUnitTest --tests "com.kmoji.keyboard.security.ManifestSecurityTest"` và `gradle lintDebug` -> PASS 100%.

### `TASK-03`: Triển khai `AppIntegrityGuard` (Chống Tamper APK, Kiểm tra Chữ ký & Debugger)
- **Mục tiêu:** Phát hiện khi có người đóng gói lại APK (repackage/mod APK), ký bằng chứng chỉ lạ hoặc gắn debugger ở bản Release.
- **Files:** `app/src/main/java/com/kmoji/keyboard/security/AppIntegrityGuard.kt`, `app/src/main/java/com/kmoji/keyboard/KmojiApplication.kt`.
- **Test:** `app/src/test/java/com/kmoji/keyboard/security/AppIntegrityGuardTest.kt`.
- **Interfaces:**
  - Produces: `sealed interface IntegrityStatus { data object Valid : IntegrityStatus; data class Tampered(val reasons: List<String>) : IntegrityStatus }`
  - `AppIntegrityGuard`: `fun verify(context: Context, isDebugBuild: Boolean, expectedCertSha256: String): IntegrityStatus`, `fun extractSigningCertSha256(context: Context): List<String>`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `AppIntegrityGuardTest.kt`: test (a) `isDebugBuild = true` luôn trả `Valid` để không cản quá trình dev; (b) `isDebugBuild = false` nhưng flag `FLAG_DEBUGGABLE` bật -> trả `Tampered(["DEBUGGABLE_FLAG"])`; (c) `isDebugBuild = false` với chữ ký chứng chỉ không khớp `expectedCertSha256` -> trả `Tampered(["SIGNATURE_MISMATCH"])`; (d) khớp chứng chỉ & không debugger -> `Valid`.
  - [ ] **Step 2:** Chạy test -> FAIL -> triển khai `AppIntegrityGuard.kt` (hỗ trợ cả `GET_SIGNING_CERTIFICATES` API 28+ và fallback `GET_SIGNATURES` API 24–27).
  - [ ] **Step 3:** Chạy lại test -> PASS 100%.

### `TASK-04`: Triển khai `InputSanitizer` & `ImageMagicBytesValidator` (Chống FTS Injection, Image Bomb & Giả mạo MIME)
- **Mục tiêu:** Tạo lá chắn xác thực dữ liệu đầu vào trước khi chạm tới SQLite FTS4, Bitmap Decoder hoặc Intent.
- **Files:** `app/src/main/java/com/kmoji/keyboard/security/InputSanitizer.kt`, `ImageMagicBytesValidator.kt`.
- **Test:** `app/src/test/java/com/kmoji/keyboard/security/InputSanitizerTest.kt`, `ImageMagicBytesValidatorTest.kt`.
- **Interfaces:**
  - Produces:
    - `InputSanitizer`: `fun sanitizeFtsToken(raw: String): String`, `fun validatePackId(packId: String): Boolean` (`^[a-z0-9_]{3,64}$`), `fun validateHttpsUrl(url: String): Boolean`, `fun sanitizeClipboardText(text: String): String?` (cắt `4000` ký tự, bỏ qua chuỗi rỗng).
    - `ImageMagicBytesValidator`: `enum class ImageFormat { JPEG, PNG, WEBP, UNKNOWN }`, `fun detectFormat(headerBytes: ByteArray): ImageFormat`, `fun validateImageBounds(width: Int, height: Int, maxDim: Int = 4096, maxBytes: Long = 15L * 1024 * 1024, actualBytes: Long): Result<Unit>`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết test kiểm tra: `validatePackId("../etc/passwd")` -> `false`; `validateHttpsUrl("http://evil.com")` -> `false`; `detectFormat` nhận đúng header `FF D8 FF` (JPEG), `89 50 4E 47` (PNG), `RIFF....WEBP` (WEBP), và file `.exe`/text đổi đuôi `.webp` -> `UNKNOWN`; `validateImageBounds(12000, 12000, ...)` bị chặn chống Image Bomb OOM.
  - [ ] **Step 2:** Chạy test -> FAIL -> triển khai 2 class -> chạy lại -> PASS 100%.

### `TASK-05`: Triển khai `KmojiPreferences` (DataStore) & `AppContainer` DI
- **Mục tiêu:** Quản lý tập trung toàn bộ cấu hình ứng dụng trong Jetpack DataStore có giới hạn biên và cung cấp `AppContainer` DI thủ công.
- **Files:** `data/local/KmojiPreferences.kt`, `di/AppContainer.kt`, `KmojiApplication.kt`, sửa `AndroidManifest.xml` (`android:name=".KmojiApplication"`).
- **Test:** `app/src/test/java/com/kmoji/keyboard/data/KmojiPreferencesTest.kt`.
- **Interfaces:**
  - Produces: `KmojiPreferencesData` (`themeMode`, `imeDrawerHeightDp = 300`, `horizontalMarginDp = 3`, `autoReturnPreviousIme = false`, `enableClipboardMonitor = true`, `onboardingCompleted = false`, `redmiChecklistAcknowledged = false`, `bundledSeedVersion = 0`), các setter có clamp biên (`260..340`, `0..12`), `AppContainer`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `KmojiPreferencesTest.kt` kiểm tra giá trị mặc định, clamp ngoài biên (`200 -> 260`, `500 -> 340`, `-1 -> 0`, `99 -> 12`) và lưu bền vững `onboardingCompleted`.
  - [ ] **Step 2:** Chạy test -> FAIL -> triển khai -> chạy lại -> PASS 100%.

### `TASK-06`: Thiết lập CI Security Gate (`.github/workflows/security-check.yml` & `detekt.yml`)
- **Mục tiêu:** Tự động quét lỗ hổng tĩnh Kotlin, rò rỉ secret/key và cấu hình bảo mật mỗi khi có PR vào `develop` hoặc `main`.
- **Files:** `.github/workflows/security-check.yml`, `config/detekt/detekt.yml`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Tạo `config/detekt/detekt.yml` bật rule kiểm tra ngoại lệ bị nuốt (`SwallowedException`), hardcode secret, sử dụng `Unsafe` / `TrustAll`.
  - [ ] **Step 2:** Tạo `.github/workflows/security-check.yml` chạy `gitleaks` (quét rò rỉ token/keystore trong lịch sử commit), `detekt` / `gradle lintDebug` (fail build nếu có lỗi Security/LintError).
  - [ ] **Step 3:** Push kiểm tra workflow `Security Gate` chạy xanh trên GitHub Actions.

---

## Phase 2: Database & Hạ tầng Lưu trữ Cục bộ

### `TASK-07`: Định nghĩa 8 Room Entities & Bảng ảo `stickers_fts` FTS4
- **Mục tiêu:** Khóa chính xác lược đồ dữ liệu Room khớp 100% với `docs/database.md` và bổ sung `attributionUrl`.
- **Files:** `data/local/entity/StickerPackEntity.kt`, `StickerEntity.kt`, `StickerFtsEntity.kt`, `RecentStickerEntity.kt`, `ClipboardItemEntity.kt`, `QuickPhraseEntity.kt`, `KaomojiRecentEntity.kt`, `CatalogCacheEntity.kt`.
- **Test:** `app/src/test/java/com/kmoji/keyboard/data/EntitiesCompilationTest.kt`.
- **Interfaces:** Produces 8 `@Entity` / `@Fts4` data classes với `ForeignKey.CASCADE`, `@Index` chuẩn (tránh partial index `WHERE` để Room schema không báo lỗi).
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Tạo đủ 8 file Entity với đầy đủ cột, kiểu dữ liệu, `@Index`, `@ForeignKey(onDelete = CASCADE)`.
  - [ ] **Step 2:** Viết `EntitiesCompilationTest.kt` kiểm tra giá trị mặc định và annotation khóa ngoại; chạy `gradle testDebugUnitTest` -> PASS.

### `TASK-08`: Triển khai 5 Room DAO Interfaces
- **Mục tiêu:** Định nghĩa đầy đủ truy vấn SQL tham số hóa (chống SQL injection) cho Sticker, CatalogCache, Clipboard, Kaomoji và QuickPhrases.
- **Files:** `data/local/dao/StickerDao.kt`, `CatalogCacheDao.kt`, `ClipboardDao.kt`, `KaomojiRecentDao.kt`, `QuickPhraseDao.kt`.
- **Interfaces:** Consumes 8 Entities ở `TASK-07`; Produces các `Flow<List<...>>` và `suspend` queries (kèm `UPSERT recent_stickers`, FIFO `trimUnpinnedClipboard`, FTS4 `MATCH`).
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Tạo đủ 5 DAO files với SQL tham số hóa (`:param`) 100%, không nối chuỗi SQL thô.
  - [ ] **Step 2:** Chạy `gradle compileDebugKotlin` -> PASS không lỗi KSP.

### `TASK-09`: Thiết lập `KmojiDatabase` (WAL + Foreign Keys + Export Schema) & Test Tích hợp DB
- **Mục tiêu:** Hoàn thiện lớp `KmojiDatabase`, xuất JSON schema và kiểm chứng toàn bộ hành vi FTS4, Cascade, Transaction.
- **Files:** `data/local/KmojiDatabase.kt`, sửa `app/build.gradle.kts` (`room.schemaLocation`), `di/AppContainer.kt`.
- **Test:** `app/src/test/java/com/kmoji/keyboard/data/KmojiDatabaseTest.kt`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `KmojiDatabaseTest.kt`: test (a) FTS4 tự đồng bộ khi insert/update/delete `StickerEntity`, (b) xóa pack tự cascade xóa `stickers` và `recent_stickers`, (c) `upsertRecentSticker` tăng `use_count`, (d) `trimUnpinnedClipboard(30)` giữ đúng 30 mục thường + toàn bộ mục ghim, (e) truy vấn FTS4 chạy `< 20ms` trên 200 sticker mẫu.
  - [ ] **Step 2:** Chạy test -> FAIL -> triển khai `KmojiDatabase.kt` (`JournalMode.WRITE_AHEAD_LOGGING`, `PRAGMA foreign_keys = ON`, `exportSchema = true`).
  - [ ] **Step 3:** Chạy `gradle testDebugUnitTest --tests "com.kmoji.keyboard.data.KmojiDatabaseTest"` -> PASS 100% và kiểm tra sinh file `app/schemas/.../1.json`.

### `TASK-10`: Thiết lập `KmojiFileProvider` (5 thư mục cô lập) & `StickerFileStore`
- **Mục tiêu:** Cô lập vùng chia sẻ URI qua `FileProvider` và bảo vệ lưu trữ bằng kiểm tra dung lượng trống `>= 50 MB` + SHA-256.
- **Files:** `app/src/main/res/xml/file_paths.xml`, `data/local/KmojiFileProvider.kt`, `data/local/StickerFileStore.kt`, sửa `AndroidManifest.xml` & `di/AppContainer.kt`.
- **Test:** `app/src/test/java/com/kmoji/keyboard/data/StickerFileStoreTest.kt`.
- **Interfaces:** Produces `hasEnoughStorage(minBytes = 50L * 1024 * 1024)`, `packDir`, `customPackDir`, `cameraTempFile`, `calculateSha256`, `resolveSafeSubpath` (chống path traversal).
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `StickerFileStoreTest.kt`: test `getUriForFile` pass với cả 5 thư mục (`packs/`, `custom_packs/`, `gif_cache/`, `png_cache/`, `camera_temp/`); ném `IllegalArgumentException` khi trỏ ra ngoài (như `files/db_secret.txt`); `resolveSafeSubpath(baseDir, "../evil")` ném `SecurityException`; `calculateSha256` khớp chuẩn SHA-256.
  - [ ] **Step 2:** Chạy test -> FAIL -> triển khai `file_paths.xml`, `KmojiFileProvider.kt`, `StickerFileStore.kt` -> PASS 100%.

### `TASK-11`: Triển khai `GifCacheStore` (`50 MB` LRU) & `PngCacheStore` (`30 MB` LRU)
- **Mục tiêu:** Giới hạn cứng dung lượng cache chuyển đổi ảnh tạm và tự động dọn theo LRU tránh đầy bộ nhớ điện thoại.
- **Files:** `data/local/GifCacheStore.kt`, `data/local/PngCacheStore.kt`, sửa `di/AppContainer.kt`.
- **Test:** `app/src/test/java/com/kmoji/keyboard/data/MediaCacheStoreTest.kt`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `MediaCacheStoreTest.kt`: với `maxBytes = 100`, ghi 3 file `40 bytes` với `lastModified` tăng dần -> file cũ nhất bị xóa, tổng dung lượng còn `80 <= 100 bytes`; test `deleteBySha256List` và `clearAll()`.
  - [ ] **Step 2:** Chạy test -> FAIL -> triển khai -> chạy lại -> PASS 100%.

### `TASK-12`: Chuẩn bị Tài nguyên Tĩnh (`assets/`, `res/`) & `BundledPackSeeder`
- **Mục tiêu:** Đóng gói 2 bộ sticker nhúng sẵn hợp pháp, Kaomoji, Quick Phrases, 4 font OFL và cơ chế seed 1 lần an toàn.
- **Files:** `assets/kaomoji.json` (45 mẫu), `assets/quick_phrases.json` (8 mẫu), `assets/bundled_packs/kmoji_fluent_reactions/` (16 WebP + `cover.webp` + `pack.json` + `LICENSE_FLUENT.txt`), `assets/bundled_packs/kmoji_vn_daily/` (14 WebP + `cover.webp` + `pack.json`), `res/font/` (4 font OFL), `res/drawable/ic_kmoji_*.xml` + `ill_onboarding_*.xml`, `data/local/BundledPackSeeder.kt`, sửa `KmojiApplication.kt`.
- **Test:** `app/src/test/java/com/kmoji/keyboard/data/BundledPackSeederTest.kt`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Chuẩn bị đủ tài nguyên ảnh/font/JSON trong `assets/` và `res/`, kiểm tra tổng 2 bộ WebP `< 1.8 MB`.
  - [ ] **Step 2:** Viết `BundledPackSeederTest.kt`: test lần chạy 1 nạp đủ 2 pack (30 sticker), 8 quick phrases, file vật lý nằm trong `files/packs/` và `bundled_seed_version == 1`; lần chạy 2 không tạo bản ghi trùng.
  - [ ] **Step 3:** Chạy test -> FAIL -> triển khai `BundledPackSeeder.kt` -> PASS 100% -> chạy `gradle assembleDebug`.

---

## Phase 3: Backend / Domain Logic, Mạng Tĩnh & Engine Xử lý

### `TASK-13`: Triển khai `VietnameseTagNormalizer` & `StickerRepository` (Read/Search/Favorite/Recent)
- **Mục tiêu:** Cung cấp tìm kiếm Tiếng Việt có/không dấu qua `stickers_fts` và luồng dữ liệu phản ứng tức thời (`Flow`) cho App và IME.
- **Files:** `data/repository/VietnameseTagNormalizer.kt`, `data/repository/StickerRepository.kt`, sửa `di/AppContainer.kt`.
- **Test:** `app/src/test/java/com/kmoji/keyboard/data/VietnameseTagNormalizerTest.kt`, `StickerRepositoryReadTest.kt`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết test: `"hết cứu, đi đâu, đùa"` -> `"het cuu di dau dua"`; đầu vào độc hại FTS4 `"\"*) OR 1=1--"` bị `InputSanitizer` làm sạch an toàn; `searchStickersFts("het cuu")` khớp sticker có tag `"hết cứu"`; `toggleFavorite` và `recordStickerUsage` cập nhật ngay `Flow`.
  - [ ] **Step 2:** Chạy test -> FAIL -> triển khai -> chạy lại -> PASS 100%.

### `TASK-14`: Hoàn thiện CRUD Bộ cá nhân & Giao dịch Nguyên tử (`@Transaction`) trong `StickerRepository`
- **Mục tiêu:** Bổ sung đầy đủ các thao tác tạo/đổi tên bộ, sửa tag, chuyển sticker, đổi thứ tự tab, ẩn/hiện và xóa sạch DB + file + cache.
- **Files:** Sửa `data/repository/StickerRepository.kt`.
- **Test:** `app/src/test/java/com/kmoji/keyboard/data/StickerRepositoryCrudTest.kt`.
- **Interfaces:** Produces `saveCustomSticker`, `createCustomPack`, `renamePack`, `updateStickerTags`, `moveStickerToPack`, `updatePackOrder`, `setPackVisibility`, `deletePack`, `deleteSticker`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `StickerRepositoryCrudTest.kt`: kiểm tra từ chối tên bộ rỗng / `> 40` ký tự; `moveStickerToPack` cập nhật đúng `sticker_count` cả bộ nguồn và bộ đích; `deletePack` xóa bản ghi DB + thư mục file + file GIF liên quan trong `GifCacheStore`.
  - [ ] **Step 2:** Chạy test -> FAIL -> triển khai -> chạy lại -> PASS 100%.

### `TASK-15`: Triển khai `UtilityRepository` & `ClipboardMonitor` (Chống lộ dữ liệu nhạy cảm)
- **Mục tiêu:** Quản lý lịch sử Clipboard, Kaomoji và Quick Phrases mà không bao giờ lưu mật khẩu, OTP hay dữ liệu nhạy cảm.
- **Files:** `data/repository/UtilityRepository.kt`, `ime/clipboard/ClipboardMonitor.kt`, sửa `di/AppContainer.kt`.
- **Test:** `app/src/test/java/com/kmoji/keyboard/data/UtilityRepositoryTest.kt`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `UtilityRepositoryTest.kt`: test chống trùng `content_hash`, giới hạn `4000` ký tự, FIFO `30` mục thường, chặn ghim mục thứ `21`, `ClipboardMonitor` bỏ qua `EXTRA_IS_SENSITIVE = true`, và giới hạn `24` kaomoji gần đây.
  - [ ] **Step 2:** Chạy test -> FAIL -> triển khai -> chạy lại -> PASS 100%.

### `TASK-16`: Xây dựng `catalog-static/` (5 bộ mẫu mở), `build_catalog.py` & `catalog-validate.yml`
- **Mục tiêu:** Chuẩn bị dữ liệu Kho Sticker tĩnh hợp pháp và pipeline kiểm định schema + SHA-256 tự động trên GitHub Actions.
- **Files:** `catalog-static/scripts/build_catalog.py`, `test_build_catalog.py`, 5 thư mục trong `catalog-static/packs/`, `catalog-static/catalog.json`, `.github/workflows/catalog-validate.yml`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `build_catalog.py` & `test_build_catalog.py` (không dấu `/` ở đầu URL, kiểm tra `<= 250 KB/webp`, tạo `previews/` `160x160`, sinh `sha256`).
  - [ ] **Step 2:** Chạy `python -m unittest catalog-static/scripts/test_build_catalog.py` -> PASS.
  - [ ] **Step 3:** Tạo đủ 5 bộ mẫu và `.github/workflows/catalog-validate.yml` -> push kiểm tra workflow xanh trên GitHub.

### `TASK-17`: Triển khai `CatalogApiService` (HTTPS-only + `ETag` + Response Cap) & `CatalogRepository`
- **Mục tiêu:** Tải danh mục Kho Sticker an toàn qua OkHttp với cache `ETag`/`304`, giới hạn kích thước JSON chống DoS và chuẩn hóa URL `/v1/`.
- **Files:** `data/remote/dto/CatalogDto.kt`, `PackManifestDto.kt`, `CatalogApiService.kt`, `data/repository/CatalogRepository.kt`, sửa `di/AppContainer.kt`.
- **Test:** `app/src/test/java/com/kmoji/keyboard/data/CatalogApiServiceTest.kt` (dùng OkHttp `MockWebServer`).
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `CatalogApiServiceTest.kt`: test `resolveCatalogUrl` giữ `/v1/`, từ chối URL `http://`, từ chối payload JSON vượt ngưỡng (`1 MB` cho catalog), `200 OK` lưu `catalog_cache`, `304` trả cache, mất mạng fallback `OfflineCached`, HTTP `404` -> `KMOJI_ERR_PACK_NOT_FOUND`.
  - [ ] **Step 2:** Chạy test -> FAIL -> triển khai -> chạy lại -> PASS 100%.

### `TASK-18`: Triển khai `PackDownloadWorker` (Resume `Range`, SHA-256, Zip Slip & Zip Bomb Guard)
- **Mục tiêu:** Tải và giải nén gói `.zip` an toàn tuyệt đối chống Zip Slip, Zip Bomb, giả mạo checksum và lỗi đầy bộ nhớ.
- **Files:** `features/catalog/PackDownloadWorker.kt`.
- **Test:** `app/src/test/java/com/kmoji/keyboard/catalog/PackDownloadWorkerTest.kt`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `PackDownloadWorkerTest.kt` phủ 5 ca: (a) dung lượng trống `< 50 MB` -> `KMOJI_ERR_STORAGE_LOW`; (b) `ZipEntry` `../evil.webp` -> `KMOJI_ERR_ZIP_SLIP`; (c) **Zip Bomb** (file zip nhỏ nhưng giải nén vượt ngưỡng `30 MB` hoặc `> 100` entries) -> hủy giải nén, xóa tạm, trả lỗi an toàn; (d) sai SHA-256 -> `KMOJI_ERR_CHECKSUM_MISMATCH`; (e) zip hợp lệ giải nén & chèn DB thành công.
  - [ ] **Step 2:** Chạy test -> FAIL -> triển khai -> chạy lại -> PASS 100%.

### `TASK-19`: Triển khai `PngTranscoder`, `GifTranscoder` & `MimeNegotiator`
- **Mục tiêu:** Định tuyến chính xác định dạng theo từng ứng dụng chat và chuyển đổi WebP -> GIF (`3s` timeout) / PNG có cache.
- **Files:** `ime/delivery/StickerDeliveryResult.kt`, `MimeNegotiator.kt`, `GifTranscoder.kt`, `PngTranscoder.kt`.
- **Test:** `app/src/test/java/com/kmoji/keyboard/delivery/MimeNegotiatorTest.kt`, `TranscoderTest.kt`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết test cho 6 profile app (Telegram, Messenger, Instagram, Zalo, WhatsApp, TikTok) + test cache hit & timeout GIF `3000ms`.
  - [ ] **Step 2:** Chạy test -> FAIL -> triển khai -> chạy lại -> PASS 100%.

### `TASK-20`: Triển khai `ClipboardFallbackHandler`, `ShareIntentFallbackHandler` & `StickerDeliveryManager`
- **Mục tiêu:** Hoàn thiện Pipeline 4 tầng dùng chung cho cả IME và Companion App.
- **Files:** `ime/delivery/ClipboardFallbackHandler.kt`, `ShareIntentFallbackHandler.kt`, `StickerDeliveryManager.kt`, sửa `di/AppContainer.kt`.
- **Test:** `app/src/test/java/com/kmoji/keyboard/delivery/StickerDeliveryManagerTest.kt`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết test cho cả 4 tầng + ca file WebP mất (`KMOJI_ERR_FILE_MISSING`) + `shareFromApp` phát `ACTION_SEND` `image/png` kèm `FLAG_GRANT_READ_URI_PERMISSION`.
  - [ ] **Step 2:** Chạy test -> FAIL -> triển khai -> chạy lại -> PASS 100%.

### `TASK-21`: Triển khai Studio Core (`ImageImportHelper`, `SubjectSegmenterHelper`, `MaskBrushEngine`)
- **Mục tiêu:** Xây dựng trọn bộ lõi xử lý ảnh Studio không UI: giải mã an toàn chống Image Bomb, tách nền ML Kit và cọ Undo/Redo 15 bước.
- **Files:** `features/studio/ImageImportHelper.kt`, `SubjectSegmenterHelper.kt`, `MaskBrushEngine.kt`.
- **Test:** `app/src/test/java/com/kmoji/keyboard/studio/ImageImportHelperTest.kt`, `MaskBrushEngineTest.kt`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết test dùng `ImageMagicBytesValidator` chặn file giả mạo/Image Bomb, thu nhỏ `3000x4000` -> `768x1024`, test `MaskBrushEngine` cọ `ERASE`/`RESTORE`, clamp `12f..80f`, tối đa `15` bước Undo/Redo.
  - [ ] **Step 2:** Chạy test -> FAIL -> triển khai -> chạy lại -> PASS 100%.

### `TASK-22`: Triển khai Studio Export (`StickerOutlineRenderer`, `TextOverlayState`, `WebpStickerExporter`)
- **Mục tiêu:** Tạo viền 8 màu (`0–24px`), quản lý tối đa 3 lớp chữ Tiếng Việt và xuất Static WebP `512x512` `<= 150 KB`.
- **Files:** `features/studio/StickerOutlineRenderer.kt`, `TextOverlayState.kt`, `WebpStickerExporter.kt`.
- **Test:** `app/src/test/java/com/kmoji/keyboard/studio/StickerOutlineRendererTest.kt`, `WebpStickerExporterTest.kt`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết test: viền `24px` không bị cắt cụt góc, max 3 lớp chữ, file WebP đầu ra đúng `512x512`, có kênh trong suốt và kích thước `<= 150 * 1024` bytes.
  - [ ] **Step 2:** Chạy test -> FAIL -> triển khai -> chạy lại -> PASS 100%.

---

## Phase 4: Frontend Giai đoạn 1 — Design System, Wireframe & Bản Demo UI/UX

*(Cổng bắt buộc trước khi viết UI thật: xây dựng bộ Design System, toàn bộ khung Wireframe với dữ liệu mẫu và đóng gói bản **APK Demo** cài lên điện thoại Android để kiểm chứng bố cục, vùng chạm và luồng thao tác thực tế.)*

### `TASK-23`: Thiết lập `KmojiTheme` (Light/Dark AMOLED) & Shared UI Component Kit
- **Mục tiêu:** Hiện thực hóa bảng màu Light/Dark AMOLED, thang Typography, 4 font Studio và bộ component nền tảng dùng chung.
- **Files:** `ui/theme/Color.kt`, `Type.kt`, `Theme.kt`, `ui/components/CatalogPackCard.kt`, `StickerAsyncImage.kt`, `StateViews.kt`.
- **Test:** `app/src/test/java/com/kmoji/keyboard/ui/ThemeAndComponentsTest.kt`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Cài đặt `Color.kt`, `Type.kt`, `Theme.kt`, `CatalogPackCard.kt`, `StickerAsyncImage.kt` (Coil 3 `20%` heap / `40 MB` disk cache, decode `160x160`), `StateViews.kt` (4 trạng thái Loading/Empty/Error/Offline).
  - [ ] **Step 2:** Viết `ThemeAndComponentsTest.kt` (Robolectric Compose UI test) kiểm tra render đủ 4 trạng thái `StateViews` và nhấn nút `Thử lại`.
  - [ ] **Step 3:** Chạy `gradle testDebugUnitTest lintDebug` -> PASS 100%.

### `TASK-24`: Xây dựng Wireframe (Whiteframe) cho Companion App (Kho Sticker, Chi tiết, Bộ của tôi, Cài đặt)
- **Mục tiêu:** Dựng khung giao diện Wireframe đầy đủ cho các màn hình Companion App dùng dữ liệu giả tĩnh (chưa gắn DB/Network) để kiểm tra bố cục và luồng điều hướng.
- **Files:** `ui/demo/WireframeCompanionScreens.kt`, `ui/demo/DemoFixtures.kt`.
- **Test:** `app/src/test/java/com/kmoji/keyboard/ui/WireframeCompanionTest.kt`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Thiết kế khung Wireframe cho `Catalog`, `PackDetail`, `MyPacks`, `PackEditor`, `Onboarding` (3 bước + Redmi Checklist), `Settings` đảm bảo vùng chạm tối thiểu `48dp`, thanh điều hướng không chồng lấp hệ thống.
  - [ ] **Step 2:** Viết `WireframeCompanionTest.kt` kiểm tra điều hướng qua lại giữa tất cả các màn hình Wireframe và chuyển đổi giả lập 4 trạng thái màn hình (Loading/Empty/Error/Offline).
  - [ ] **Step 3:** Chạy `gradle testDebugUnitTest` -> PASS 100%.

### `TASK-25`: Xây dựng Wireframe (Whiteframe) cho Sticker Studio & Bàn phím Phụ (`KmojiStickerImeService` Preview)
- **Mục tiêu:** Dựng khung Wireframe cho 5 bước Canvas của Sticker Studio và giao diện Ngăn Sticker/Kaomoji/Clipboard/Banner trên màn phím 120Hz.
- **Files:** `ui/demo/WireframeStudioAndImeScreens.kt`.
- **Test:** `app/src/test/java/com/kmoji/keyboard/ui/WireframeStudioImeTest.kt`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Xây dựng Wireframe Studio (chuyển qua lại bước Chọn ảnh -> Tách nền -> Cọ + Kính lúp -> Bo viền 8 màu + Chữ -> Sheet Lưu) và Wireframe Ngăn bàn phím phụ (chiều cao `300dp`, thanh đầu có nút `Quay lại Gboard` + tìm kiếm, lưới 4 cột, bottom pack bar, thanh `FallbackBanner`).
  - [ ] **Step 2:** Viết `WireframeStudioImeTest.kt` kiểm tra chuyển bước Studio, đổi tab Drawer (`Sticker` / `Kaomoji` / `Clipboard` / `Quick Phrases`) và bật/tắt preview `FallbackBanner`.
  - [ ] **Step 3:** Chạy `gradle testDebugUnitTest` -> PASS 100%.

### `TASK-26`: Đóng gói Interactive UI Demo APK (`UiDemoActivity`) & Nghiệm thu UI/UX trên Điện thoại Thật
- **Mục tiêu:** Gom toàn bộ Wireframe thành bản **Interactive Demo** để bạn cài trực tiếp APK từ GitHub Actions lên điện thoại Android bấm thử và duyệt UI/UX trước khi nối Backend.
- **Files:** `ui/demo/UiDemoActivity.kt` (đặt trong `src/debug/` hoặc gắn cờ `BuildConfig.DEBUG` để bản Release tự loại bỏ), sửa `MainActivity.kt` (nút chuyển nhanh vào Demo Hub ở bản Debug).
- **Test:** `app/src/test/java/com/kmoji/keyboard/ui/UiDemoNavigationTest.kt`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Tạo `UiDemoActivity.kt` với Menu Demo Hub cho phép chọn thử từng luồng (Companion App, Studio 5 bước, Mô phỏng Bàn phím Phụ, Onboarding Redmi, Chuyển Light/Dark AMOLED).
  - [ ] **Step 2:** Viết `UiDemoNavigationTest.kt` -> chạy `gradle testDebugUnitTest lintDebug assembleDebug` -> PASS.
  - [ ] **Step 3 (Cổng duyệt UI/UX):** Tải `app-debug.apk` từ GitHub Actions cài lên điện thoại Android, kiểm tra bằng tay độ dễ bấm 1 tay, cỡ chữ Tiếng Việt, Light/Dark AMOLED và chốt duyệt giao diện trước khi vào Phase 5.

---

## Phase 5: Frontend Giai đoạn 2 — Kết nối Frontend Thực tế với Backend & Database

### `TASK-27`: Kết nối `MainActivity`, `KmojiNavHost`, `CatalogScreen` & `PackDetailScreen`
- **Mục tiêu:** Nối giao diện Kho Sticker thật vào `CatalogRepository` và `PackDownloadWorker`.
- **Files:** `navigation/KmojiNavHost.kt`, `features/catalog/CatalogViewModel.kt`, `CatalogScreen.kt`, `PackDetailScreen.kt`, sửa `MainActivity.kt`.
- **Test:** `app/src/test/java/com/kmoji/keyboard/catalog/CatalogViewModelTest.kt`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `CatalogViewModelTest.kt` kiểm tra Loading -> danh sách thật, lọc danh mục, search, trạng thái Offline Banner từ `catalog_cache`, cập nhật nút `%` -> `Đã tải`.
  - [ ] **Step 2:** Triển khai ViewModel + Screens và gắn vào `KmojiNavHost.kt`.
  - [ ] **Step 3:** Chạy `gradle testDebugUnitTest lintDebug assembleDebug` -> PASS.

### `TASK-28`: Kết nối `MyPacksScreen`, `PackEditorScreen` & Chia sẻ Trực tiếp từ App
- **Mục tiêu:** Cho phép người dùng tạo/đổi tên bộ, sắp xếp tab, sửa tag sticker và gửi sticker thẳng sang Zalo/Messenger/WhatsApp từ App.
- **Files:** `features/packs/MyPacksViewModel.kt`, `MyPacksScreen.kt`, `PackEditorScreen.kt`, sửa `KmojiNavHost.kt`.
- **Test:** `app/src/test/java/com/kmoji/keyboard/packs/MyPacksViewModelTest.kt`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `MyPacksViewModelTest.kt` kiểm tra validation tên bộ, đổi thứ tự, ẩn/hiện tab, sửa tag, xóa pack và gọi `StickerDeliveryManager.shareFromApp`.
  - [ ] **Step 2:** Triển khai ViewModel + Screens -> chạy `gradle testDebugUnitTest lintDebug assembleDebug` -> PASS.

### `TASK-29`: Kết nối `StickerStudioActivity`, `StickerStudioScreen` & `StickerStudioViewModel`
- **Mục tiêu:** Nối trọn vẹn 5 bước Studio UI thật với `ImageImportHelper`, ML Kit, `MaskBrushEngine`, `StickerOutlineRenderer` và `WebpStickerExporter`.
- **Files:** `features/studio/StickerStudioActivity.kt` (`exported="false"`), `StickerStudioScreen.kt`, `StickerStudioViewModel.kt`, sửa `AndroidManifest.xml` & `KmojiNavHost.kt`.
- **Test:** `app/src/test/java/com/kmoji/keyboard/studio/StickerStudioViewModelTest.kt`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết `StickerStudioViewModelTest.kt` kiểm tra chuyển trạng thái 5 bước, xử lý lỗi `KMOJI_ERR_MLKIT_NO_GMS` mở chế độ cắt thủ công, Undo/Redo, lưu sticker cập nhật DB và đóng gọn khi `extra_source == "IME_DRAWER"`.
  - [ ] **Step 2:** Triển khai -> chạy `gradle testDebugUnitTest lintDebug assembleDebug` -> PASS.

### `TASK-30`: Triển khai `KmojiStickerImeService`, `ImeComposeLifecycleOwner` & Lớp Tương thích HyperOS
- **Mục tiêu:** Dựng dịch vụ bàn phím phụ chạy Compose an toàn không memory leak và tự động bù `navigationBars` + né cử chỉ HyperOS.
- **Files:** `res/xml/method.xml`, `ime/host/ImeComposeLifecycleOwner.kt`, `ime/redmi/XiaomiDeviceDetector.kt`, `HyperOsInsetsHelper.kt`, `GestureExclusionHelper.kt`, `ime/KmojiStickerImeService.kt`, sửa `AndroidManifest.xml`.
- **Test:** `app/src/test/java/com/kmoji/keyboard/ime/ImeComposeLifecycleOwnerTest.kt`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết test vòng đời 50 chu kỳ `onWindowShown`/`onWindowHidden` + `onDestroy` dọn `ViewModelStore` và test `XiaomiDeviceDetector`.
  - [ ] **Step 2:** Triển khai -> chạy `gradle testDebugUnitTest lintDebug assembleDebug` -> PASS.

### `TASK-31`: Kết nối `StickerDrawerScreen`, `StickerDrawerViewModel` & `FallbackBannerView`
- **Mục tiêu:** Nối bàn phím phụ với `StickerRepository` (FTS4 tìm kiếm) và `StickerDeliveryManager` 4 tầng + nút **`Quay lại Gboard`**.
- **Files:** `ime/drawer/StickerDrawerViewModel.kt`, `StickerDrawerScreen.kt`, `ime/delivery/FallbackBannerView.kt`, sửa `ime/KmojiStickerImeService.kt`.
- **Test:** `app/src/test/java/com/kmoji/keyboard/ime/StickerDrawerViewModelTest.kt`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết test search debounce 80ms, gửi sticker ghi `recordStickerUsage`, `CopiedToClipboard` hiện `FallbackBannerView` 5 giây có nút `Gửi nhanh`, và `autoReturnPreviousIme` phát tín hiệu quay lại Gboard.
  - [ ] **Step 2:** Triển khai -> chạy `gradle testDebugUnitTest lintDebug assembleDebug` -> PASS.

### `TASK-32`: Kết nối `EmojiKaomojiPanel`, `ClipboardPanel` & `QuickPhrasePanel`
- **Mục tiêu:** Hoàn thiện 3 panel tiện ích chèn văn bản 1 chạm và kết nối `ClipboardMonitor` trong `KmojiStickerImeService`.
- **Files:** `ime/drawer/EmojiKaomojiPanel.kt`, `ClipboardPanel.kt`, `QuickPhrasePanel.kt`, sửa `ime/KmojiStickerImeService.kt`.
- **Test:** `app/src/test/java/com/kmoji/keyboard/ime/UtilityPanelsTest.kt`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết test chèn Kaomoji/Quick Phrase gọi `commitText`, Ghim/Xóa/Xóa mục chưa ghim cập nhật `UtilityRepository`.
  - [ ] **Step 2:** Triển khai -> chạy `gradle testDebugUnitTest lintDebug assembleDebug` -> PASS.

### `TASK-33`: Kết nối `OnboardingScreen`, `RedmiOptimizationChecklist`, `SettingsScreen` & `QuickPhraseEditorScreen`
- **Mục tiêu:** Hoàn thiện luồng cài đặt lần đầu, checklist tối ưu HyperOS, dọn cache, sửa mẫu câu nhanh và hiển thị giấy phép mở.
- **Files:** `features/onboarding/OnboardingScreen.kt`, `RedmiOptimizationChecklist.kt`, `features/settings/SettingsViewModel.kt`, `SettingsScreen.kt`, `QuickPhraseEditorScreen.kt`, sửa `KmojiNavHost.kt`.
- **Test:** `app/src/test/java/com/kmoji/keyboard/settings/SettingsViewModelTest.kt`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết test thay đổi theme/chiều cao/lề ngang/auto-return, dọn cache `gif_cache + png_cache` đưa dung lượng về `0L`, CRUD `QuickPhrase`.
  - [ ] **Step 2:** Triển khai -> chạy `gradle testDebugUnitTest lintDebug assembleDebug` -> PASS.

---

## Phase 6: Kiểm thử Bảo mật Chuyên sâu, Tối ưu Hiệu năng & Phát hành `v1.0.0`

### `TASK-34`: Bộ Kiểm thử Bảo mật & Chống Phá hoại (`SecurityHardeningTest`)
- **Mục tiêu:** Chạy kịch bản kiểm thử tấn công mô phỏng nhằm chứng minh app không thể bị phá bởi file độc hại, repackage APK hay rò rỉ dữ liệu nhạy cảm.
- **Files:** `app/src/test/java/com/kmoji/keyboard/security/SecurityHardeningTest.kt`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Viết test tổng hợp các vector tấn công: (a) Zip Bomb & Zip Slip trong `PackDownloadWorker`, (b) Image Bomb `15000x15000` & file thực thi đổi đuôi `.webp` trong `ImageImportHelper`, (c) chuỗi SQL/FTS4 injection trong `StickerRepository.searchStickersFts`, (d) giả mạo chữ ký/bật `FLAG_DEBUGGABLE` trong `AppIntegrityGuard`, (e) URI ngoài `FileProvider` bị từ chối, (f) Clipboard gắn `EXTRA_IS_SENSITIVE` không được ghi DB.
  - [ ] **Step 2:** Chạy `gradle testDebugUnitTest --tests "com.kmoji.keyboard.security.*"` và `Security Gate` CI -> PASS 100%.

### `TASK-35`: Cấu hình R8 Full Mode, ABI Split (`arm64-v8a < 25 MB`) & Workflow `android-release.yml`
- **Mục tiêu:** Đóng gói APK Release tối ưu dung lượng, làm rối mã nguồn (obfuscation), ký số trên Cloud và xuất `SHA256SUMS.txt`.
- **Files:** `.github/workflows/android-release.yml`, `.github/ISSUE_TEMPLATE/bug_report.md`, `.github/ISSUE_TEMPLATE/pack_request.md`, sửa `app/build.gradle.kts` (`isMinifyEnabled = true`, `isShrinkResources = true`, `splits.abi`, signing config từ `System.getenv`).
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Hoàn thiện cấu hình R8, ABI Split và `android-release.yml` (kiểm tra bước xóa keystore tạm `if: always()`).
  - [ ] **Step 2:** Chạy thử build Release trên GitHub Actions -> kiểm tra `app-arm64-v8a-release.apk` `< 25 MB`, đã strip `Log.d`/`Log.v`, và tạo đúng `SHA256SUMS.txt`.

### `TASK-36`: Nghiệm thu Thiết bị Thật (Redmi Note 13 Pro 5G) & Phát hành `v1.0.0`
- **Mục tiêu:** Kiểm thử thực tế toàn bộ tính năng, hiệu năng 120Hz, RAM và độ tương thích trên điện thoại Android thật trước khi phát hành `v1.0.0`.
- **Files:** Cập nhật `docs/worklog.md`, gắn tag `v1.0.0` trên nhánh `main`.
- **Các bước thực hiện & Kiểm thử:**
  - [ ] **Step 1:** Cài APK Release `arm64-v8a` lên **Redmi Note 13 Pro 5G**, hoàn tất Onboarding + Autostart + Battery Saver No restrictions.
  - [ ] **Step 2:** Kiểm thử ma trận 4 app (Telegram Tầng 1, Messenger Tầng 2 GIF, Zalo & WhatsApp Tầng 3/4 từ cả IME lẫn Companion App) -> đạt `100%` không crash.
  - [ ] **Step 3:** Tạo 1 sticker từ ảnh thật -> lưu xong hiện ngay `< 1s`; kiểm tra chuyển đổi Gboard <-> Kmoji ở cả chế độ 3 nút và cử chỉ toàn màn hình HyperOS.
  - [ ] **Step 4:** Đo `adb shell dumpsys meminfo com.kmoji.keyboard` (`PSS < 150 MB`) và `adb shell dumpsys gfxinfo com.kmoji.keyboard` (`Janky frames < 3%`); khởi động lại máy xác nhận HyperOS giữ nguyên cấu hình; cập nhật `docs/worklog.md` và gắn tag `v1.0.0`.
