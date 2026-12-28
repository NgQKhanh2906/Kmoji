# Nhật ký Thực thi Dự án (Worklog) — Kmoji

Bảng theo dõi tiến độ triển khai thực tế của dự án **Kmoji** (`com.kmoji.keyboard`), đồng bộ 100% mã Task (`TASK-01` đến `TASK-36`) với [`docs/roadmap.md`](roadmap.md).

---

## Quy ước Trạng thái
- `TODO`: Chưa bắt đầu.
- `IN_PROGRESS`: Đang thực hiện trên nhánh theo quy trình trong [`docs/git-workflow.md`](git-workflow.md).
- `DONE`: Đã hoàn thành tất cả các Step trong `docs/roadmap.md`, pass toàn bộ CI (`android-ci.yml`, `security-check.yml`) và kiểm chứng đầu ra tương ứng.
- `BLOCKED`: Đang gặp vướng mắc cần xử lý.

---

## Bảng Theo dõi Tiến độ 36 Task

| Mã Task | Giai đoạn | Tên Task | Nhánh Git | Trạng thái | Ghi chú & Kết quả Kiểm thử |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `TASK-01` | Phase 1 | Khởi tạo Gradle Project Kotlin/Compose & Workflow `android-ci.yml` | `feature/task-01-project-setup` | `DONE` | PR #3 đã merge vào `main`; `Kmoji Android CI` run `51652061607` pass (`testDebugUnitTest`, `lintDebug`, `assembleDebug`), đã xuất artifact `kmoji-debug-apk` |
| `TASK-02` | Phase 1 | Khóa Bảo mật `AndroidManifest.xml`, `network_security_config.xml`, `backup_rules` & `proguard-rules.pro` | `security/task-02-manifest-hardening` | `DONE` | CI run `51771933616` pass (`ManifestSecurityTest`, `lintDebug`, `assembleDebug`); PR #5 |
| `TASK-03` | Phase 1 | Triển khai `AppIntegrityGuard` (Chống Tamper APK, Kiểm tra Chữ ký & Debugger) | `security/task-03-integrity-guard` | `DONE` | CI run `51772419880` pass (`AppIntegrityGuardTest`, `lintDebug`, `assembleDebug`); PR #6 |
| `TASK-04` | Phase 1 | Triển khai `InputSanitizer` & `ImageMagicBytesValidator` (Chống FTS Injection, Image Bomb & Giả mạo MIME) | `security/task-04-input-sanitizer` | `DONE` | CI run `51773195160` pass (`InputSanitizerTest`, `ImageMagicBytesValidatorTest`, `lintDebug`); PR #7 |
| `TASK-05` | Phase 1 | Triển khai `KmojiPreferences` (DataStore) & `AppContainer` DI | `feature/task-05-preferences-di` | `DONE` | CI run `51774549642` pass (`KmojiPreferencesTest`, `lintDebug`, `assembleDebug`); PR #8 |
| `TASK-06` | Phase 1 | Thiết lập CI Security Gate (`.github/workflows/security-check.yml` & `detekt.yml`) | `ci/task-06-security-gate` | `DONE` | CI runs `51776926789` (`secret-scan`, `detekt`, `lintDebug`, `security.*`) & `51776926792` pass; PR #9 |
| `TASK-07` | Phase 2 | Định nghĩa 8 Room Entities & Bảng ảo `stickers_fts` FTS4 | `feature/task-07-room-entities` | `DONE` | CI runs `51782533204` & `51782533140` pass (`EntitiesCompilationTest`, `detekt`, `lintDebug`, `assembleDebug`); PR #12 |
| `TASK-08` | Phase 2 | Triển khai 5 Room DAO Interfaces | `feature/task-08-room-daos` | `DONE` | CI runs `51793476555`, `51793470095` & `51793476632` pass (`compileDebugKotlin`, `detekt`, `lintDebug`, `assembleDebug`); PR #17 |
| `TASK-09` | Phase 2 | Thiết lập `KmojiDatabase` (WAL + Foreign Keys + Export Schema) & Test Tích hợp DB | `feature/task-09-kmoji-database` | `DONE` | CI runs `51796545461`, `51796541322` & `51796545477` pass (`KmojiDatabaseTest`, KSP schema, `detekt`, `lintDebug`, `assembleDebug`); PR #18 |
| `TASK-10` | Phase 2 | Thiết lập `KmojiFileProvider` (5 thư mục cô lập) & `StickerFileStore` | `feature/task-10-file-provider-store` | `DONE` | CI run `51780801131` pass (`StickerFileStoreTest`, `lintDebug`, `assembleDebug`); PR #10 |
| `TASK-11` | Phase 2 | Triển khai `GifCacheStore` (`50 MB` LRU) & `PngCacheStore` (`30 MB` LRU) | `feature/task-11-media-cache-stores` | `DONE` | CI runs `51780895645` & `51780903931` pass (`MediaCacheStoreTest`, `lintDebug`, `assembleDebug`); PR #11 |
| `TASK-12` | Phase 2 | Chuẩn bị Tài nguyên Tĩnh (`assets/`, `res/`) & `BundledPackSeeder` | `feature/task-12-bundled-assets-seeder` | `DONE` | CI runs `51801484146`, `51801484118` & `51801476296` pass (`BundledPackSeederTest`, `detekt`, `lintDebug`, `assembleDebug`); PR #20 |
| `TASK-13` | Phase 3 | Triển khai `VietnameseTagNormalizer` & `StickerRepository` (Read/Search/Favorite/Recent) | `feature/task-13-sticker-repository-read` | `DONE` | CI runs `51815402384` & `51815402386` pass (`VietnameseTagNormalizerTest`, `StickerRepositoryReadTest`, `detekt`, `lintDebug`, `assembleDebug`); PR #22 |
| `TASK-14` | Phase 3 | Hoàn thiện CRUD Bộ cá nhân & Giao dịch Nguyên tử (`@Transaction`) trong `StickerRepository` | `feature/task-14-sticker-repository-crud` | `DONE` | CI runs `51816648026` & `51816648052` pass (`StickerRepositoryCrudTest`, `detekt`, `lintDebug`, `assembleDebug`); PR #23 |
| `TASK-15` | Phase 3 | Triển khai `UtilityRepository` & `ClipboardMonitor` (Chống lộ dữ liệu nhạy cảm) | `feature/task-15-utility-clipboard` | `DONE` | CI runs `51818680668` & `51818680682` pass (`UtilityRepositoryTest`, `detekt`, `lintDebug`, `assembleDebug`); PR #24 |
| `TASK-16` | Phase 3 | Xây dựng `catalog-static/` (5 bộ mẫu mở), `build_catalog.py` & `catalog-validate.yml` | `feature/task-16-catalog-static` | `DONE` | CI runs `51783875882`, `51783875994` & `51783875953` (`Kmoji Catalog Validate`) pass (`test_build_catalog.py`, 5 bộ mẫu + `catalog.json`); PR #15 |
| `TASK-17` | Phase 3 | Triển khai `CatalogApiService` (HTTPS-only + `ETag` + Response Cap) & `CatalogRepository` | `feature/task-17-catalog-api-repository` | `DONE` | CI runs `51819779470` & `51819779533` pass (`CatalogApiServiceTest`, `detekt`, `lintDebug`, `assembleDebug`); PR #25 |
| `TASK-18` | Phase 3 | Triển khai `PackDownloadWorker` (Resume `Range`, SHA-256, Zip Slip & Zip Bomb Guard) | `feature/task-18-pack-download-worker` | `DONE` | CI runs `51830108766` & `51830108707` pass (`PackDownloadWorkerTest`: low storage, Zip Slip, Zip Bomb size/entries, SHA-256, Range 206 resume, Room FTS4, HTTPS/404, `detekt`, `lintDebug`, `assembleDebug`); PR #26 |
| `TASK-19` | Phase 3 | Triển khai `PngTranscoder`, `GifTranscoder` & `MimeNegotiator` | `feature/task-19-transcoders-negotiator` | `DONE` | CI runs `51795005326` & `51795005381` pass (`MimeNegotiatorTest`, `TranscoderTest`, `detekt`, `lintDebug`, `assembleDebug`); PR #16 |
| `TASK-20` | Phase 3 | Triển khai `ClipboardFallbackHandler`, `ShareIntentFallbackHandler` & `StickerDeliveryManager` | `feature/task-20-delivery-manager` | `DONE` | CI runs `51813284514` & `51813284524` pass (`StickerDeliveryManagerTest`, `detekt`, `lintDebug`, `assembleDebug`); PR #19 |
| `TASK-21` | Phase 3 | Triển khai Studio Core (`ImageImportHelper`, `SubjectSegmenterHelper`, `MaskBrushEngine`) | `feature/task-21-studio-core` | `DONE` | CI runs `51783250280` & `51783250296` pass (`ImageImportHelperTest`, `SubjectSegmenterHelperTest`, `MaskBrushEngineTest`, `detekt`, `lintDebug`); PR #14 |
| `TASK-22` | Phase 3 | Triển khai Studio Export (`StickerOutlineRenderer`, `TextOverlayState`, `WebpStickerExporter`) | `feature/task-22-studio-export` | `DONE` | CI runs `51783150308` & `51783150408` pass (`StickerOutlineRendererTest`, `WebpStickerExporterTest`, `detekt`, `lintDebug`, `assembleDebug`); PR #13 |
| `TASK-23` | Phase 4 | Thiết lập `KmojiTheme` (Light/Dark AMOLED) & Shared UI Component Kit | `feature/task-23-theme-components` | `DONE` | PR #28 đã merge vào `develop` (`82be076`); CI runs `51918133929` & `51918133955` pass (`ThemeAndComponentsTest`, `detekt`, `lintDebug`, `assembleDebug`) |
| `TASK-24` | Phase 4 | Xây dựng Wireframe (Whiteframe) cho Companion App (Kho Sticker, Chi tiết, Bộ của tôi, Cài đặt) | `feature/task-24-wireframe-companion` | `DONE` | PR #29 đã merge vào `develop` (`b6f2498`); CI runs `51928717149` & `51928717111` pass (`WireframeCompanionTest`, `detekt`, `lintDebug`, `assembleDebug`) |
| `TASK-25` | Phase 4 | Xây dựng Wireframe (Whiteframe) cho Sticker Studio & Bàn phím Phụ (`KmojiStickerImeService` Preview) | `feature/task-25-wireframe-studio-ime` | `DONE` | PR #30 đã merge vào `develop` (`bdf490a`); CI runs `51930350067` & `51930350014` pass (`WireframeStudioImeTest`, `detekt`, `lintDebug`, `assembleDebug`) |
| `TASK-26` | Phase 4 | Đóng gói Interactive UI Demo APK (`UiDemoActivity`) & Nghiệm thu UI/UX trên Điện thoại Thật | `feature/task-26-ui-demo-apk` | `DONE` | PR #31 đã merge vào `develop` (`e92526e`); CI runs `51932379826`, `51932379799` & post-merge `develop` `51933343625` pass (`UiDemoNavigationTest`, `detekt`, `lintDebug`, `assembleDebug`, artifact `kmoji-debug-apk`); người dùng xác nhận đạt nghiệm thu UX Gate 4 |
| `TASK-27` | Phase 5 | Kết nối `MainActivity`, `KmojiNavHost`, `CatalogScreen` & `PackDetailScreen` | `feature/task-27-catalog-navigation` | `DONE` | PR #35 đã merge vào `develop` (`54d1869`); `Kmoji Android CI` & `Kmoji Security Gate` pass (`CatalogViewModelTest`, `UiDemoNavigationTest`, `detekt`, `lintDebug`, `assembleDebug`), verifier approved |
| `TASK-28` | Phase 5 | Kết nối `MyPacksScreen`, `PackEditorScreen` & Chia sẻ Trực tiếp từ App | `feature/task-28-my-packs` | `DONE` | PR #39 đã merge vào `develop` (`4aa444d`); giải conflict `KmojiNavHost.kt`, sửa race condition xóa `errorMessage` đồng bộ trước mutation async; CI runs `52232740517`, `52232740519` & post-merge `develop` `52240877094`, `52240877130` pass |
| `TASK-29` | Phase 5 | Kết nối `StickerStudioActivity`, `StickerStudioScreen` & `StickerStudioViewModel` | `feature/task-29-sticker-studio` | `DONE` | PR #40 đã merge vào `develop` (`fabacf0`); hợp nhất `KmojiNavHost.kt`, tách `rememberOpenStudioAction` đạt Detekt `LongMethod`, xác nhận `exported="false"`; CI runs `52254805411`, `52254805517` & post-merge `develop` `52261855673`, `52261855634` pass |
| `TASK-30` | Phase 5 | Triển khai `KmojiStickerImeService`, `ImeComposeLifecycleOwner` & Lớp Tương thích HyperOS | `feature/task-30-ime-service-hyperos` | `DONE` | PR #34 đã merge vào `develop` (`10fa9d4`); `Kmoji Android CI` & `Kmoji Security Gate` pass (`ImeComposeLifecycleOwnerTest`, `ManifestSecurityTest`, `detekt`, `lintDebug`, `assembleDebug`), verifier approved |
| `TASK-31` | Phase 5 | Kết nối `StickerDrawerScreen`, `StickerDrawerViewModel` & `FallbackBannerView` | `feature/task-31-sticker-drawer` | `DONE` | PR #37 đã merge vào `develop` (`0a7d5c6`); sửa flaky `UtilityRepositoryTest` chờ Room transaction commit; CI runs `52164408229`, `52164408273` & post-merge Security Gate `52232560542` pass |
| `TASK-32` | Phase 5 | Kết nối `EmojiKaomojiPanel`, `ClipboardPanel` & `QuickPhrasePanel` | `feature/task-32-ime-utility-panels` | `DONE` | PR #41 đã merge vào `develop` (`18a7423`); thêm `UtilityPanelsViewModel`, 3 panel UI, nối `ClipboardMonitor` + `commitUtilityText` an toàn vào `KmojiStickerImeService` và `UtilityPanelsTest`; CI runs `52275715402`, `52275715408` pass |
| `TASK-33` | Phase 5 | Kết nối `OnboardingScreen`, `RedmiOptimizationChecklist`, `SettingsScreen` & `QuickPhraseEditorScreen` | `feature/task-33-onboarding-settings` | `DONE` | PR #38 đã merge vào `develop` (`a05b9af`); CI runs `52124829238`, `52124822887`, `52124829226` & post-merge `develop` `52126345198`, `52126345121` pass (`SettingsViewModelTest`, `detekt`, `lintDebug`, `assembleDebug`) |
| `TASK-34` | Phase 6 | Bộ Kiểm thử Bảo mật & Chống Phá hoại (`SecurityHardeningTest`) | `—` | `TODO` | — |
| `TASK-35` | Phase 6 | Cấu hình R8 Full Mode, ABI Split (`arm64-v8a < 25 MB`) & Workflow `android-release.yml` | `—` | `TODO` | — |
| `TASK-36` | Phase 6 | Nghiệm thu Thiết bị Thật (Redmi Note 13 Pro 5G) & Phát hành `v1.0.0` | `—` | `TODO` | — |

---

## Nhật ký Mốc Quan trọng (Changelog)

### 2026-12-28 — Hoàn tất Mã nguồn Phase 5 (100% `TASK-27` đến `TASK-33`), Sẵn sàng Kiểm thử Gate 5
- Hoàn thành và merge toàn bộ các task còn lại của Phase 5 vào `develop`: `TASK-33` (PR #38, `a05b9af`), `TASK-31` (PR #37, `0a7d5c6`), `TASK-28` (PR #39, `4aa444d`), `TASK-29` (PR #40, `fabacf0`) và `TASK-32` (PR #41, `18a7423`).
- Hợp nhất trọn vẹn `KmojiNavHost` cho toàn bộ Companion App (`Catalog`, `PackDetail`, `MyPacks`, `PackEditor`, `Onboarding`, `Settings`, `QuickPhraseEditor`, mở `StickerStudioActivity` với `android:exported="false"`) và `KmojiStickerImeService` (4 tab `Sticker`/`Kaomoji`/`Clipboard`/`Mẫu câu`, `FallbackBannerView`, `ClipboardMonitor` lọc `EXTRA_IS_SENSITIVE` và ô nhập nhạy cảm).
- Khắc phục 2 nguyên nhân flaky/race condition (`UtilityRepositoryTest` chờ Room transaction commit; `MyPacksViewModel` xóa `errorMessage` đồng bộ trước khi chạy coroutine mutation) và tách `rememberOpenStudioAction` để đạt chuẩn Detekt `LongMethod`. Ghi nhận cần theo dõi thêm `MyPacksViewModelTest.editStickerTagsMoveAndDeleteStickerUpdateRepositoryAndFts` có thể timeout ngẫu nhiên trên runner song song khi rà soát ổn định CI ở Phase 6.
- Tổng tiến độ hiện tại: **33 / 36 task `DONE`**, sẵn sàng tải artifact `kmoji-debug-apk` từ `develop` kiểm thử thực tế Gate 5 trên điện thoại Android/HyperOS trước khi bắt đầu Phase 6 (`TASK-34..TASK-36`).

### 2026-12-27 — Hoàn thành Phase 5 Wave 5A (`TASK-27` & `TASK-30`)
- Hoàn thành và merge 2 PR mở đầu Phase 5 vào `develop`: `TASK-30` (PR #34, commit `10fa9d4`: `KmojiStickerImeService`, `ImeComposeLifecycleOwner`, `XiaomiDeviceDetector`, `HyperOsInsetsHelper`, `GestureExclusionHelper`, `method.xml`) và `TASK-27` (PR #35, commit `54d1869`: `MainActivity`, `KmojiNavHost`, `CatalogViewModel`, `CatalogScreen`, `PackDetailScreen`).
- Cả PR #34 và PR #35 đều vượt qua 100% `Kmoji Android CI` và `Kmoji Security Gate`, được verifier phê duyệt; đồng bộ `TASK-27` và `TASK-30` sang `DONE`, mở khóa các task tiếp theo của Phase 5 (`TASK-28`, `TASK-29`, `TASK-31`, `TASK-32`, `TASK-33`).

### 2026-12-26 — Hoàn thành Gate 4 (100% Phase 4: `TASK-23` đến `TASK-26`)
- Hoàn thành và merge tuần tự 4 PR Phase 4 vào `develop`: `TASK-23` (PR #28, `KmojiTheme` Light/Dark AMOLED, Shared Component Kit, Coil 3), `TASK-24` (PR #29, Companion App prototype + `DemoFixtures` trong `src/debug/`), `TASK-25` (PR #30, Sticker Studio 5 bước + IME Preview trong `src/debug/`), và `TASK-26` (PR #31, `UiDemoActivity` Interactive Hub với `android:exported="false"`, `DebugDemoEntry` an toàn cho Release build).
- Toàn bộ PR #28..#31 vượt qua 100% `Kmoji Android CI` và `Kmoji Security Gate`, đã xuất artifact `kmoji-debug-apk` (run `51932379826` và post-merge `develop` run `51933343625`), và đã được người dùng xác nhận đạt nghiệm thu UX Gate 4; đồng bộ 100% `TASK-23..TASK-26` sang `DONE`, sẵn sàng bước sang Phase 5 (`TASK-27..TASK-33`).

### 2026-12-26 — Hoàn thành Gate 3 (100% Phase 3: `TASK-13` đến `TASK-22`)
- Hoàn thiện task cuối cùng của Phase 3 (`TASK-18`: `PackDownloadWorker` + `PackDownloadWorkerTest`, PR #26) với đầy đủ Resume `Range 206`, kiểm tra dung lượng `>= 50 MB`, SHA-256, chặn Zip Slip, chặn Zip Bomb (`<= 30 MB`, `<= 100` entries), kiểm tra WebP magic bytes và ghi nguyên tử Room `@Transaction`.
- Đồng bộ trạng thái `DONE` cho toàn bộ 10 task Phase 3 (`TASK-13..TASK-22`) kèm mã PR và kết quả Cloud CI (`Kmoji Android CI`, `Kmoji Security Gate`, `Kmoji Catalog Validate`); sẵn sàng bước sang Phase 4 (`TASK-23..TASK-26`).

### 2026-12-25 — Nâng cấp lên Lộ trình 36 Task từ Gốc lên & Gia cố Bảo mật
- Tái cấu trúc `docs/roadmap.md` thành **6 Phase / 36 Task** theo đúng trình tự đáy-lên: Hạ tầng & Bảo mật -> Database -> Backend/Domain -> Frontend Wireframe & Demo APK -> Frontend Thực tế -> Security Audit & Release.
- Bổ sung lớp bảo mật chống dịch ngược, chống tamper và chống khai thác đầu vào (`AppIntegrityGuard`, `InputSanitizer`, `ImageMagicBytesValidator`, `Zip Bomb Guard`, `allowBackup=false`, `exported=false`, CI Security Gate).
- Bổ sung quy trình làm việc chi tiết (Layer Gates, Task Gate 9 bước, quy trình phối hợp Cloud Build) trong `docs/git-workflow.md`.
