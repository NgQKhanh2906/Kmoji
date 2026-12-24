# Kiến trúc Hệ thống (System Architecture) — Kmoji

Tài liệu này mô tả kiến trúc tổng thể **100% Kotlin + Jetpack Compose** (không C++, không Rust, không Android NDK), luồng dữ liệu chính (Data Flow), vòng đời Jetpack Compose trong `InputMethodService`, cơ chế bảo mật/toàn vẹn dữ liệu, tối ưu cho **Redmi Note 13 Pro 5G** (HyperOS 120Hz) và các quyết định kiến trúc (ADR) của dự án **Kmoji** (`com.kmoji.keyboard`).

---

## 1. Tổng quan Kiến trúc (Single-Module Kotlin + Compose Architecture)

Kmoji được đóng gói thành **một APK duy nhất** (`com.kmoji.keyboard`), chia thành 2 bề mặt tương tác dùng chung tiến trình và dùng chung **Room SQLite WAL (`kmoji_database.db`)** + **StickerFileStore**:
1. **Companion App (`MainActivity`, `StickerStudioActivity`):** Trung tâm duyệt Kho Sticker, quản lý bộ sticker cá nhân, tạo sticker offline bằng Studio, chia sẻ trực tiếp vào app chat và cấu hình ứng dụng. Hoạt động độc lập như một Android app chuẩn ngay cả khi người dùng chưa bật bàn phím phụ.
2. **Bàn phím Sticker & Tiện ích phụ (`KmojiStickerImeService`):** Kế thừa trực tiếp `android.inputmethodservice.InputMethodService` (không fork HeliBoard), hiển thị bằng Jetpack Compose thông qua `ImeComposeLifecycleOwner`. Phục vụ chọn nhanh Sticker, tìm kiếm FTS4, Emoji, Kaomoji, Clipboard, Quick Phrases và có nút **`Quay lại Gboard`** 1 chạm.

### 1.1. Sơ đồ Kiến trúc Tổng thể

```mermaid
flowchart TD
    subgraph OS["Android OS & HyperOS (Redmi Note 13 Pro 5G)"]
        Gboard["Gboard (Bàn phím gõ chữ chính)"]
        ChatApp["Ứng dụng chat (Telegram / Messenger / Zalo / WhatsApp)"]
        PhotoPicker["Android Photo Picker / Camera"]
        GMS["Google Play Services (ML Kit Model)"]
        SystemUI["SystemUI / WindowInsets / Gesture Bar"]
    end

    subgraph PRES["Tầng Presentation (100% Jetpack Compose)"]
        subgraph IME_UI["KmojiStickerImeService (Bàn phím Sticker phụ)"]
            ImeHeader["Top Bar (Tìm kiếm FTS4 + Nút Quay lại Gboard + Cài đặt)"]
            ImeDrawer["Sticker / Emoji / Kaomoji / Clipboard / Quick Phrases"]
            FallbackBar["FallbackBanner (Dán 1 chạm / Gửi nhanh)"]
        end
        subgraph APP_UI["Companion App (Material 3)"]
            CatalogUI["CatalogScreen & PackDetailScreen"]
            StudioUI["StickerStudioActivity & Canvas"]
            PacksUI["MyPacksScreen & PackEditorScreen"]
            OnboardUI["OnboardingScreen & SettingsScreen"]
        end
    end

    subgraph DOMAIN["Tầng Xử lý & Tương thích (Kotlin)"]
        Delivery["StickerDeliveryManager (Pipeline 4 tầng + PngTranscoder + GifTranscoder)"]
        StudioEng["SubjectSegmenter + MaskBrush + OutlineRenderer + WebpExporter"]
        ClipMon["ClipboardMonitor (Lọc EXTRA_IS_SENSITIVE)"]
        RedmiFix["HyperOsInsetsHelper & GestureExclusionHelper"]
    end

    subgraph DATA["Tầng Dữ liệu (Local-First & Static Remote)"]
        AppCont["AppContainer (DI thủ công)"]
        Repo["StickerRepository / CatalogRepository / UtilityRepository"]
        RoomDB["KmojiDatabase (Room SQLite WAL + stickers_fts)"]
        DataStore["KmojiPreferences (Jetpack DataStore)"]
        FileStore["StickerFileStore / GifCacheStore / PngCacheStore"]
        FileProv["KmojiFileProvider (5 thư mục con an toàn)"]
        Worker["PackDownloadWorker (WorkManager + SHA-256 + ZipSlip Guard)"]
        Api["CatalogApiService (OkHttp + ETag + Kotlinx Serialization)"]
    end

    subgraph REMOTE["Static Hosting & Cloud Build Miễn phí"]
        CDN["GitHub Pages / Cloudflare R2 (catalog.json & pack.zip)"]
        CI["GitHub Actions (Biên dịch APK Debug/Release tự động)"]
    end

    Gboard <-->|"Chuyển đổi 1 chạm (switchToPreviousInputMethod)"| IME_UI
    SystemUI --> RedmiFix
    RedmiFix --> IME_UI
    IME_UI --> Delivery
    APP_UI --> Delivery
    Delivery --> FileProv
    FileProv --> ChatApp
    Delivery --> ChatApp
    ClipMon --> Repo

    PhotoPicker --> StudioUI
    GMS --> StudioEng
    StudioUI --> StudioEng
    StudioEng --> FileStore
    StudioEng --> Repo

    CatalogUI --> Repo
    CatalogUI --> Worker
    Worker --> Api
    Api --> CDN
    Worker --> FileStore
    Worker --> Repo

    PacksUI --> Repo
    OnboardUI --> DataStore
    IME_UI --> Repo
    AppCont --> Repo
    Repo --> RoomDB
    Repo --> DataStore
    Repo --> FileStore
```

---

## 2. Cơ chế Phối hợp Gboard <-> `KmojiStickerImeService`

Vì Kmoji không thay thế lõi gõ chữ của Gboard ở MVP, trải nghiệm chuyển đổi qua lại phải nhanh và không gây kẹt bàn phím:
- **Từ Gboard sang Kmoji:** Người dùng nhấn nút đổi bàn phím (biểu tượng quả cầu trên Gboard hoặc nút bàn phím trên thanh điều hướng hệ thống) để mở `KmojiStickerImeService`.
- **Từ Kmoji quay lại Gboard:**
  - Nút **`ABC / Gboard`** luôn ghim cố định trên thanh đầu/đáy của `KmojiStickerImeService`.
  - Khi bấm, gọi `switchToPreviousInputMethod()` (API chuẩn của `InputMethodService`). Nếu hệ thống không ghi nhận bàn phím trước đó (trường hợp mở Kmoji trực tiếp), fallback mở `InputMethodManager.showInputMethodPicker()`.
  - Có tùy chọn **"Tự quay lại bàn phím trước sau khi gửi sticker"** trong `KmojiPreferences` (mặc định tắt để gửi liên tiếp nhiều sticker, bật nếu chỉ muốn gửi 1 cái rồi gõ chữ tiếp).
- **Chiều cao Ngăn Bàn phím Phụ:** Không bị trói buộc vào chiều cao lưới phím QWERTY; mặc định cao `300dp` (hoặc theo cấu hình người dùng `260dp–340dp`) cộng thêm `paddingBottom` động từ `HyperOsInsetsHelper`, đủ không gian thoải mái cho thanh tìm kiếm (`44dp`), lưới sticker 4 cột và thanh pack bar (`44dp`).

---

## 3. Sơ đồ Luồng Dữ liệu Chi tiết (Data Flows)

### 3.1. Flow A: Pipeline Gửi Sticker 4 Tầng (`StickerDeliveryManager`)

Pipeline này dùng chung cho cả **bàn phím phụ `KmojiStickerImeService`** và **nút Gửi từ Companion App** (khi gọi từ Companion App sẽ đi thẳng tới Tầng 3/4):

```mermaid
sequenceDiagram
    actor User as Người dùng
    participant UI as KmojiStickerImeService
    participant Deliv as StickerDeliveryManager
    participant Mime as MimeNegotiator
    participant Trans as GifTranscoder / PngTranscoder
    participant Prov as KmojiFileProvider
    participant Chat as Ứng dụng Chat Đích

    User->>UI: Chạm 1 lần vào Sticker (Static WebP)
    UI->>Deliv: sendSticker(sticker, editorInfo, inputConnection)
    Deliv->>Mime: inspect(editorInfo)

    alt Tầng 1: App hỗ trợ image/webp hoặc image/png (Telegram)
        Deliv->>Prov: getUriForFile(webpOrTranscodedPngFile)
        Deliv->>Chat: InputConnectionCompat.commitContent(mimeType)
        Chat-->>Deliv: true (Thành công)
        Deliv-->>UI: DeliveredDirect
    else Tầng 2: Messenger (ưu tiên image/gif) hoặc app từ chối WebP nhưng nhận GIF
        Deliv->>Trans: getOrTranscodeGif(sticker.fileSha256, webpPath)
        Note over Trans: Trả ngay nếu đã có trong cache/gif_cache/ (LRU 50MB)
        Trans-->>Deliv: gifFile
        Deliv->>Prov: getUriForFile(gifFile)
        Deliv->>Chat: InputConnectionCompat.commitContent(image/gif)
        Chat-->>Deliv: true (Thành công)
        Deliv-->>UI: DeliveredAsGif
    else Tầng 3: App từ chối commitContent (Zalo, WhatsApp, TikTok)
        Deliv->>Trans: getOrTranscodePng(sticker.fileSha256, webpPath)
        Note over Trans: Xuất PNG thực vào cache/png_cache/ (LRU 30MB)
        Trans-->>Deliv: pngFile
        Deliv->>Prov: getUriForFile(pngFile)
        Deliv->>Deliv: ClipboardFallbackHandler.copyUri(uri, "image/png")
        Deliv-->>UI: CopiedToClipboard
        UI-->>User: Hiện FallbackBanner 5s + nút "Gửi nhanh"
        opt Tầng 4: Người dùng bấm "Gửi nhanh"
            User->>UI: Chạm nút "Gửi nhanh"
            Deliv->>Chat: startActivity(ACTION_SEND, type = "image/png", EXTRA_STREAM = uri, targetPackage)
            Deliv-->>UI: SharedViaIntent
        end
    end
```

*Quy tắc `MimeNegotiator`:*
- Với `com.facebook.orca` / `com.facebook.mlite` (Messenger): ưu tiên kiểm tra `image/gif -> image/png -> image/webp` trong `EditorInfo.contentMimeTypes` để tối ưu hiển thị sticker động/nền trong suốt trên Messenger.
- Với các app khác: ưu tiên Tầng 1 (`image/webp`, `image/png`) trước; nếu thất bại mới sang Tầng 2 (`image/gif`), rồi tới Tầng 3/4.

### 3.2. Flow B: Tạo Sticker Offline trong Studio & Đồng bộ Tức thời (`< 1s`)

```mermaid
sequenceDiagram
    actor User as Người dùng
    participant Studio as StickerStudioActivity
    participant ML as SubjectSegmenterHelper (ML Kit)
    participant Render as MaskBrush + OutlineRenderer
    participant Export as WebpStickerExporter
    participant Repo as StickerRepository (Room WAL)
    participant IME as KmojiStickerImeService

    User->>Studio: Chọn ảnh (Photo Picker) hoặc chụp Camera (cache/camera_temp/)
    Studio->>Studio: Decode + xoay EXIF + thu nhỏ cạnh dài <= 1024px
    Studio->>ML: segmentForeground(scaledBitmap)
    ML-->>Studio: Alpha Mask & Foreground Bitmap (offline ~1s)
    User->>Studio: Cọ tẩy/vẽ + Kính lúp + Bo viền 10px + Chèn chữ
    Studio->>Render: Cập nhật preview (Undo/Redo tối đa 15 bước)
    User->>Studio: Nhập tags & bấm "Lưu Sticker"
    Studio->>Export: exportWebp512(finalLayers)
    Export-->>Studio: File WebP 512x512 (< 150 KB) + file_sha256
    Studio->>Repo: saveCustomSticker(packId, file, tags)
    Note over Repo: Transaction ghi stickers (files/custom_packs/) + cập nhật sticker_count + stickers_fts
    Repo-->>IME: Room Flow phát danh sách mới (< 1s)
    IME-->>User: Sticker mới nằm ngay đầu tab "Sticker của tôi"
```

---

## 4. Quản lý Vòng đời Jetpack Compose trong `InputMethodService`

`KmojiStickerImeService` kế thừa `InputMethodService` (là `Service`, không phải `Activity`), nên toàn bộ UI Compose trong bàn phím phụ được quản lý qua **`ImeComposeLifecycleOwner`**:
- Implement đồng thời `LifecycleOwner`, `ViewModelStoreOwner`, `SavedStateRegistryOwner`.
- Điều phối trạng thái `LifecycleRegistry`:
  - `onCreate()`: gọi `SavedStateRegistryController.performRestore(null)` và chuyển trạng thái lên `CREATED`.
  - `onWindowShown()`: đẩy trạng thái lên `STARTED`, rồi `RESUMED`.
  - `onWindowHidden()`: hạ trạng thái về `CREATED` (tạm dừng animation/coroutine đang hiển thị).
  - `onDestroy()`: gọi `ViewModelStore.clear()` và đẩy trạng thái về `DESTROYED`.
- Gắn `ViewTreeLifecycleOwner`, `ViewTreeViewModelStoreOwner`, `ViewTreeSavedStateRegistryOwner` lên cả `window?.window?.decorView` và `ComposeView`.
- Dùng `ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed` để tránh rò rỉ bộ nhớ khi bàn phím được tạo lại.

---

## 5. Bảo mật, Quyền riêng tư & Toàn vẹn Dữ liệu

| Bề mặt rủi ro | Giải pháp kỹ thuật bắt buộc |
| :--- | :--- |
| **Bảo vệ chống đóng gói lại / Tamper APK** | `AppIntegrityGuard` kiểm tra chữ ký chứng chỉ Release (`GET_SIGNING_CERTIFICATES`) và phát hiện cờ `FLAG_DEBUGGABLE` / debugger ở bản Release. Bật R8 Full Mode làm rối mã nguồn và xóa `Log.v`/`Log.d`/`Log.i`. |
| **Chặn trích xuất dữ liệu qua Backup** | Đặt `android:allowBackup="false"` kèm `backup_rules.xml` & `data_extraction_rules.xml` để chặn sao lưu/trích xuất `kmoji_database.db` và `DataStore` qua `adb backup` hay cloud backup. |
| **Khóa Exported Components** | Mọi component nội bộ (`StickerStudioActivity`, `UiDemoActivity`, `KmojiFileProvider`) đặt `android:exported="false"`, không cho app ngoài gọi chui Intent nội bộ. |
| **Chống Image Bomb / Giả mạo MIME** | `ImageMagicBytesValidator` đọc header bytes thực tế (JPEG/PNG/WEBP), từ chối file giả mạo đuôi và chặn ảnh `> 4096px` hoặc `> 15 MB` trước khi decode bitmap. |
| **Chống SQL/FTS4 Injection** | 100% truy vấn dùng Room parameterized queries; `InputSanitizer` lọc ký tự đặc biệt trước khi đưa vào `MATCH` của `stickers_fts`. |
| **Quyền riêng tư (Offline-First)** | Không gửi nội dung clipboard, tag cá nhân hay ảnh Studio lên server. Loại bỏ `Log.d`/`Log.v` ở bản Release bằng R8 `assumenosideeffects`. |
| **Ô nhập nhạy cảm** | Khi `EditorInfo.inputType` là `password`, `email`, `uri` hoặc `number`: tạm dừng ghi `ClipboardMonitor` và ẩn gợi ý không cần thiết. |
| **Clipboard nhạy cảm (Android 13+)** | `ClipboardMonitor` kiểm tra `clipDescription.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE)`; nếu `true` thì bỏ qua tuyệt đối. |
| **Rò rỉ file qua `KmojiFileProvider`** | Authority `com.kmoji.keyboard.fileprovider` (`exported="false"`, `grantUriPermissions="true"`). Tệp `res/xml/file_paths.xml` chỉ mở đúng **5 thư mục con**: `files/packs/`, `files/custom_packs/`, `cache/gif_cache/`, `cache/png_cache/`, `cache/camera_temp/`. |
| **Android 11+ Package Visibility** | Khai báo `<queries>` tường minh trong `AndroidManifest.xml` cho các app chat (`org.telegram.messenger`, `com.facebook.orca`, `com.facebook.mlite`, `com.zing.zalo`, `com.whatsapp`, `com.instagram.android`, `com.ss.android.ugc.trill`) và Intent `ACTION_IMAGE_CAPTURE` / `miui.intent.action.OP_AUTO_START`. |
| **Tấn công Zip Slip, Zip Bomb & Toàn vẹn Pack** | `PackDownloadWorker` kiểm tra `destFile.canonicalPath.startsWith(packTargetDir.canonicalPath + File.separator)` cho mọi `ZipEntry`, giới hạn tổng dung lượng giải nén (`<= 30 MB`, `<= 100` entries) chống **Zip Bomb**, đối chiếu `SHA-256` trước khi ghi Room DB trong `@Transaction`. |
| **Cấu hình mạng an toàn** | Dùng `network_security_config.xml` chặn cleartext HTTP (`cleartextTrafficPermitted="false"`), chỉ cho phép HTTPS với Static Catalog. |
| **Ghép URL Static Catalog an toàn** | `CATALOG_BASE_URL` kết thúc bằng `/v1/` và mọi đường dẫn tương đối trong `catalog.json`/`pack.json` **không có dấu `/` đầu** (hoặc dùng helper `resolveCatalogUrl(baseUrl, relativePath)` chuẩn hóa) để tránh mất `/v1`. |

---

## 6. Tối ưu Riêng cho Redmi Note 13 Pro 5G (HyperOS & 120Hz)

1. **Đệm đáy động (`HyperOsInsetsHelper`):** Lắng nghe `ViewCompat.setOnApplyWindowInsetsListener` lấy `WindowInsetsCompat.Type.navigationBars().bottom` áp dụng vào đáy của `KmojiStickerImeService` để khớp cả chế độ cử chỉ toàn màn hình và 3 nút.
2. **Né cử chỉ Back cạnh màn hình (`GestureExclusionHelper`):** Gọi `setSystemGestureExclusionRects` ở 2 cạnh trái/phải của ngăn Sticker (`24dp x <= 200dp`) kết hợp tùy chọn `horizontal_margin_dp` (`0–12dp`).
3. **Giữ tiến trình ổn định trên HyperOS (`XiaomiDeviceDetector`):** Cung cấp hướng dẫn và nút mở nhanh cài đặt **Autostart** và **Battery Saver: No restrictions** trong Onboarding.
4. **Mượt 120Hz & RAM thấp:** Coil 3 `ImageLoader` giới hạn memory cache tối đa `20%` RAM heap, disk cache `40 MB`, decode thumbnail lưới ở kích thước `160x160 px` thay vì `512x512 px`.

---

## 7. Quyết định Kiến trúc & Đánh đổi Kỹ thuật (ADR Summary)

| Quyết định | Lựa chọn chốt | Đánh đổi chấp nhận | Hướng mở rộng sau MVP |
| :--- | :--- | :--- | :--- |
| **Tách Gboard & Kmoji IME** | Giữ Gboard gõ chữ; Kmoji chỉ làm `KmojiStickerImeService` phụ | Cần thêm 1 chạm chuyển bàn phím khi đang gõ để gửi sticker | Bổ sung bàn phím QWERTY + Telex sau khi lõi Sticker ổn định |
| **Ngôn ngữ & Stack** | **100% Kotlin + Jetpack Compose** (không C++, không Rust, không NDK) | Chưa làm Animated WebP encoding tốc độ cao ở MVP | Có thể gắn `libwebp` hoặc crate Rust qua `cargo-ndk` ở Phase 2 nếu cần |
| **Dependency Injection** | **DI thủ công (`AppContainer`)** | Phải truyền dependency tường minh khi thêm màn hình mới | Chuyển sang Hilt/Koin nếu số lượng module phình lớn ở Phase 2 |
| **Mạng & JSON** | **OkHttp 4.12.x + Kotlinx Serialization** (không Retrofit/Ktor) | Tự viết vài hàm request HTTP đơn giản trong `CatalogApiService` | Dễ nâng cấp nếu sau này có API backend phức tạp |
| **Build & Phát hành** | **GitHub Actions Cloud Build** | Đợi 3–5 phút mỗi lần CI biên dịch APK trên cloud | Có thể cài thêm JDK 17 + Command-Line Tools nếu muốn build local nhanh hơn |
| **Tách nền Offline** | Google ML Kit Subject Segmentation (~200 KB) | Yêu cầu máy có Google Play Services (ROM Global/VN) | Nhúng fallback ONNX/MediaPipe cho China ROM ở Phase 2 |
