# Kiến trúc Hệ thống (System Architecture) — Kmoji

Tài liệu này mô tả kiến trúc tổng thể, 4 điểm móc nối (integration hooks) vào nhân **HeliBoard**, luồng dữ liệu (Data Flow), cơ chế bảo mật/quyền riêng tư, quản lý vòng đời Jetpack Compose trong `InputMethodService`, tối ưu riêng cho **Redmi Note 13 Pro 5G** (HyperOS/MIUI 120Hz) và lý do lựa chọn Tech Stack của dự án **Kmoji** (`com.kmoji.keyboard`).

---

## 1. Tổng quan Kiến trúc (Layered + Modular Hybrid Architecture)

Kmoji được đóng gói trong **một APK duy nhất** (`com.kmoji.keyboard`), trong đó dịch vụ bàn phím (`LatinIME`) và ứng dụng đồng hành (`MainActivity`, `StickerStudioActivity`) chạy chung tiến trình mặc định của Android để chia sẻ trực tiếp cơ sở dữ liệu **Room WAL (`kmoji_database.db`)** và kho file nội bộ (`StickerFileStore`) với độ trễ đồng bộ dưới `1 giây`.

Về mặt mã nguồn, dự án cô lập rõ 2 vùng:
1. **`helium314.keyboard.*` (Core IME Upstream — GPL-3.0):** Giữ nguyên toàn bộ engine cảm ứng đa điểm (`MotionEvent` theo `pointerId`), thuật toán proximity correction, hình học phím sát Gboard và bộ từ điển C++ JNI. Chỉ chèn đúng 4 điểm móc nối tối thiểu.
2. **`com.kmoji.keyboard.*` (Kmoji Extension Layer — Kotlin):** Chứa toàn bộ bộ gõ Tiếng Việt Telex/VNI, thanh toolbar 44dp, ngăn kéo Sticker/Emoji/Kaomoji/Clipboard/Quick Phrases, Pipeline gửi sticker 4 tầng, Kho Sticker tĩnh, Sticker Maker Studio và lớp tương thích HyperOS.

### 1.1. Sơ đồ Kiến trúc Tổng thể

```mermaid
flowchart TD
    subgraph OS["Android OS & HyperOS (Redmi Note 13 Pro 5G)"]
        ChatApp["Ứng dụng chat (Telegram / Messenger / Zalo / WhatsApp)"]
        PhotoPicker["Android Photo Picker / Camera"]
        GMS["Google Play Services (ML Kit Model)"]
        SystemUI["SystemUI / WindowInsets / Gesture Bar"]
    end

    subgraph PRES["Tầng Presentation (IME + Companion App)"]
        subgraph IME_UI["Kmoji InputMethodService (LatinIME)"]
            CoreKeys["MainKeyboardView (Lưới phím AOSP LatinIME)"]
            Toolbar["KmojiToolbarView (44dp + Suggestion + FallbackBanner)"]
            Drawer["StickerDrawerComposeView (Sticker / Emoji / Kaomoji / Clipboard)"]
        end
        subgraph APP_UI["Companion App (Jetpack Compose M3)"]
            CatalogUI["CatalogScreen & PackDetailScreen"]
            StudioUI["StickerStudioActivity & Canvas"]
            PacksUI["MyPacksScreen & PackEditorScreen"]
            OnboardUI["OnboardingScreen & SettingsScreen"]
        end
    end

    subgraph DOMAIN["Tầng Domain & Engine (Kotlin)"]
        VNEngine["VietnameseEngine (Telex / VNI / EnglishFilter)"]
        Delivery["StickerDeliveryManager (4-Tier Pipeline)"]
        StudioEng["SubjectSegmenter + MaskBrush + OutlineRenderer + WebpExporter"]
        ClipMon["ClipboardMonitor (Lọc EXTRA_IS_SENSITIVE)"]
        RedmiFix["HyperOsInsetsHelper & GestureExclusionHelper"]
    end

    subgraph DATA["Tầng Dữ liệu (Local-First & Static Remote)"]
        Repo["StickerRepository / CatalogRepository / UtilityRepository"]
        RoomDB["KmojiDatabase (Room SQLite WAL + FTS4)"]
        DataStore["KmojiPreferences (Jetpack DataStore)"]
        FileStore["StickerFileStore & GifCacheStore (LRU 50MB)"]
        FileProv["KmojiFileProvider (com.kmoji.keyboard.fileprovider)"]
        Worker["PackDownloadWorker (WorkManager + SHA-256 + ZipSlip Guard)"]
        Api["CatalogApiService (OkHttp + ETag)"]
    end

    subgraph REMOTE["Static Hosting Miễn phí"]
        CDN["GitHub Pages / Cloudflare R2 (catalog.json & pack.zip)"]
    end

    SystemUI --> RedmiFix
    RedmiFix --> CoreKeys
    CoreKeys --> VNEngine
    VNEngine --> ChatApp
    VNEngine --> Toolbar
    Toolbar --> Drawer
    Drawer --> Delivery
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
    Drawer --> Repo
    Toolbar --> Repo
    Repo --> RoomDB
    Repo --> DataStore
    Repo --> FileStore
```

---

## 2. Bốn Điểm Móc nối Tối thiểu vào Nhân HeliBoard

Để đảm bảo khả năng đồng bộ bản vá lỗi từ upstream HeliBoard và không làm suy giảm tốc độ gõ phím, Kmoji chỉ chèn 4 hook sau:

| Vị trí Hook (Upstream HeliBoard) | Thời điểm gọi | Thành phần Kmoji nhận lời gọi | Trách nhiệm chi tiết |
| :--- | :--- | :--- | :--- |
| **`LatinIME.java`** | `onCreate()`, `onCreateInputView()`, `onStartInputView()`, `onFinishInputView()`, `onDestroy()` | `ImeComposeLifecycleOwner`, `HyperOsInsetsHelper`, `KmojiToolbarView`, `ClipboardMonitor` | Khởi tạo Owner cho `ComposeView`, gắn listener `WindowInsetsCompat.Type.navigationBars()` lên root view IME, chèn thanh `KmojiToolbarView` cố định `44dp`, báo `EditorInfo` mới cho `VietnameseEngine` và `StickerDeliveryManager`, giải phóng tài nguyên ở `onDestroy()`. |
| **`InputLogic.java`** | `onCodeInput()` (phím chữ/số/Backspace/dấu câu) | `VietnameseEngine`, `StickerSuggestionBar` | Khi subtype đang bật Tiếng Việt (`Telex` hoặc `VNI`) và ô nhập không thuộc loại nhạy cảm (`password`, `email`, `uri`, `number`), chuyển sự kiện phím sang `VietnameseEngine` để biến đổi buffer composing qua `InputConnection.setComposingText()`. Đồng thời gửi từ đang soạn (bất đồng bộ) cho `StickerSuggestionBar.onComposingWordChanged(word)`. |
| **`KeyboardSwitcher.java`** | `showKmojiDrawer(DrawerTab)`, `hideKmojiDrawer()` | `StickerDrawerComposeView` | Ẩn/hiện `StickerDrawerComposeView` đè khít lên vùng chiều cao của `MainKeyboardView` (giữ nguyên tổng chiều cao cửa sổ IME để tránh giật giao diện app chat phía dưới). |
| **`MainKeyboardView.java`** | `onLayout()` | `GestureExclusionHelper` | Sau mỗi lần tính lại khung phím, gọi `GestureExclusionHelper.applyExclusionRects(this)` để loại trừ cử chỉ vuốt Back cạnh trái/phải của HyperOS trên vùng lưới phím chữ. |

*Nguyên tắc vàng tại hook:* Mọi thao tác trong `MainKeyboardView.onTouchEvent()` (kể cả key preview popup và haptic tick ở `ACTION_DOWN`) **không** được gọi bất kỳ tác vụ Room DB, I/O file hay mạng nào.

---

## 3. Sơ đồ Luồng Dữ liệu Chi tiết (Data Flows)

### 3.1. Flow A: Gõ phím Telex + Gợi ý Sticker không chặn Main Thread (Ngân sách `< 16ms` ở 120Hz)

```mermaid
sequenceDiagram
    actor User as Người dùng
    participant KeyView as MainKeyboardView (UI Thread)
    participant VN as VietnameseEngine (UI Thread, O(1))
    participant IC as InputConnection (App Chat)
    participant Bar as StickerSuggestionBar (Debounce 80ms)
    participant DB as KmojiDatabase FTS4 (Dispatchers.IO)

    User->>KeyView: Chạm phím (ACTION_DOWN)
    activate KeyView
    KeyView-->>User: Hiện KeyPreviewPopup + Rung Haptic (< 16ms)
    KeyView->>VN: onCharacterTyped(codePoint)
    VN->>VN: Biến đổi Telex / Lọc từ tiếng Anh (< 1ms)
    VN->>IC: setComposingText("ngủ", 1)
    VN-->>Bar: onComposingWordChanged("ngủ")
    deactivate KeyView

    Note over Bar,DB: Chạy bất đồng bộ, không chặn phím tiếp theo
    Bar->>Bar: Hủy Job cũ, chờ debounce 80ms
    Bar->>DB: MATCH stickers_fts ("ngu*" OR "ngủ*") LIMIT 2
    DB-->>Bar: Danh sách tối đa 2 Sticker (thumbnail WebP)
    Bar-->>User: Hiển thị fade-in 120ms trên KmojiToolbar (cao cố định 44dp)
```

### 3.2. Flow B: Pipeline Gửi Sticker 4 Tầng (`StickerDeliveryManager`)

```mermaid
sequenceDiagram
    actor User as Người dùng
    participant Drawer as StickerDrawerScreen
    participant Deliv as StickerDeliveryManager
    participant Mime as MimeNegotiator
    participant Gif as GifTranscoder & GifCacheStore
    participant Prov as KmojiFileProvider
    participant Chat as Ứng dụng Chat Đích

    User->>Drawer: Nhấn 1 chạm vào Sticker
    Drawer->>Deliv: sendSticker(sticker, editorInfo, inputConnection)
    Deliv->>Mime: inspect(editorInfo)

    alt Tầng 1: App hỗ trợ image/webp hoặc image/png (Telegram)
        Deliv->>Prov: getUriForFile(webpPath)
        Deliv->>Chat: InputConnectionCompat.commitContent(webp/png)
        Chat-->>Deliv: true (Thành công)
        Deliv-->>Drawer: StickerDeliveryResult.DeliveredDirect
    else Tầng 2: Từ chối WebP/PNG nhưng nhận image/gif (Messenger, IG DM)
        Deliv->>Gif: getOrTranscodeGif(sticker.fileSha256, webpPath)
        Note over Gif: Trả ngay nếu đã có trong cache LRU 50MB
        Gif-->>Deliv: gifFile
        Deliv->>Prov: getUriForFile(gifFile)
        Deliv->>Chat: InputConnectionCompat.commitContent(image/gif)
        Chat-->>Deliv: true (Thành công)
        Deliv-->>Drawer: StickerDeliveryResult.DeliveredAsGif
    else Tầng 3: App không hỗ trợ hoặc từ chối (Zalo, WhatsApp, TikTok)
        Deliv->>Prov: getUriForFile(pngOrWebpFile)
        Deliv->>Deliv: ClipboardFallbackHandler.copyUri(uri)
        Deliv-->>Drawer: StickerDeliveryResult.CopiedToClipboard
        Drawer-->>User: Hiện FallbackBanner 5s + nút "Gửi nhanh"
        opt Tầng 4: Người dùng bấm "Gửi nhanh"
            User->>Drawer: Chạm nút "Gửi nhanh"
            Deliv->>Chat: startActivity(ACTION_SEND, EXTRA_STREAM = uri, targetPackage)
            Deliv-->>Drawer: StickerDeliveryResult.SharedViaIntent
        end
    end
```

### 3.3. Flow C: Tạo Sticker Offline trong Studio & Đồng bộ Tức thời (`< 1s`) sang IME

```mermaid
sequenceDiagram
    actor User as Người dùng
    participant Studio as StickerStudioActivity
    participant ML as SubjectSegmenterHelper (ML Kit)
    participant Render as MaskBrush + OutlineRenderer
    participant Export as WebpStickerExporter
    participant Repo as StickerRepository (Room WAL)
    participant Drawer as StickerDrawerScreen (IME)

    User->>Studio: Chọn ảnh từ Android Photo Picker
    Studio->>Studio: Decode + xoay EXIF + thu nhỏ cạnh dài <= 1024px
    Studio->>ML: segmentForeground(scaledBitmap)
    ML-->>Studio: Alpha Mask & Foreground Bitmap (offline ~1s)
    User->>Studio: Cọ tẩy/vẽ + Bo viền trắng 12px + Chèn chữ
    Studio->>Render: Cập nhật preview (Undo/Redo tối đa 15 bước)
    User->>Studio: Nhập tags & bấm "Lưu Sticker"
    Studio->>Export: exportWebp512(finalLayers)
    Export-->>Studio: File WebP 512x512 (< 150 KB) + file_sha256
    Studio->>Repo: saveCustomSticker(packId, file, tags)
    Note over Repo: Transaction ghi stickers + cập nhật sticker_count + FTS4
    Repo-->>Drawer: Room Flow phát danh sách mới (< 1s)
    Drawer-->>User: Sticker mới nằm ngay đầu tab "Sticker của tôi"
```

---

## 4. Quản lý Vòng đời Jetpack Compose trong `InputMethodService`

Vì `InputMethodService` kế thừa `Service` chứ không phải `Activity`, việc nhúng `ComposeView` vào `StickerDrawerComposeView` và `KmojiToolbarView` bắt buộc thông qua lớp wrapper **`ImeComposeLifecycleOwner`** để tránh crash (`ViewTreeLifecycleOwner not found`) và tránh rò rỉ bộ nhớ (memory leak):

- Implement đồng thời 3 interface: `LifecycleOwner`, `ViewModelStoreOwner`, `SavedStateRegistryOwner`.
- Sử dụng `LifecycleRegistry` điều phối trạng thái:
  - `LatinIME.onCreate()` -> khởi tạo `SavedStateRegistryController.performRestore(null)` và đẩy trạng thái lên `CREATED`.
  - `LatinIME.onWindowShown()` -> đẩy trạng thái lên `STARTED`, sau đó `RESUMED`.
  - `LatinIME.onWindowHidden()` -> hạ trạng thái về `CREATED` (tạm dừng animation shimmer/coroutine UI).
  - `LatinIME.onDestroy()` -> xóa `ViewModelStore.clear()` và đẩy trạng thái về `DESTROYED`.
- Gắn cả 3 `ViewTree*Owner` trực tiếp lên `window?.window?.decorView` **và** trên `ComposeView`.
- Đặt `setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)` để Compose tự hủy slot table khi bàn phím bị tái tạo.

---

## 5. Cơ chế Bảo mật, Quyền riêng tư & Toàn vẹn Dữ liệu

| Bề mặt rủi ro | Giải pháp kỹ thuật bắt buộc trong Kmoji |
| :--- | :--- |
| **Lộ dữ liệu phím bấm (Keystroke Privacy)** | Package `ime/vietnamese/` không có bất kỳ dependency mạng nào. Không ghi nội dung gõ phím, tag cá nhân hoặc nội dung clipboard ra `Log` trong bản build Release (loại bỏ bằng R8/ProGuard `assumenosideeffects`). |
| **Ô nhập nhạy cảm (Password / OTP / Email)** | Kiểm tra `EditorInfo.inputType` bằng `InputType.TYPE_MASK_VARIATION` và `TYPE_MASK_CLASS`. Khi là mật khẩu, email, URI hoặc số: tắt `VietnameseEngine`, tắt gợi ý sticker FTS4, và tạm dừng ghi Clipboard. |
| **Clipboard nhạy cảm (Android 13+)** | `ClipboardMonitor` bắt buộc đọc `clipDescription.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE)` và bỏ qua nếu bằng `true`. |
| **Rò rỉ file nội bộ qua URI** | `KmojiFileProvider` (`com.kmoji.keyboard.fileprovider`, `exported="false"`, `grantUriPermissions="true"`) chỉ khai báo đúng 3 thư mục con trong `res/xml/file_paths.xml`: `files/packs/`, `files/custom_packs/` và `cache/gif_cache/`. Chỉ cấp quyền đọc tạm thời `FLAG_GRANT_READ_URI_PERMISSION` cho từng URI khi gửi. |
| **Tấn công Zip Slip khi tải Pack** | Trong `PackDownloadWorker`, mọi `ZipEntry` trước khi ghi đều kiểm tra `destFile.canonicalPath.startsWith(packTargetDir.canonicalPath + File.separator)`. Nếu sai phạm -> hủy giải nén, xóa file tạm, trả mã lỗi `KMOJI_ERR_ZIP_SLIP`. |
| **File tải về bị hỏng / giả mạo** | So sánh checksum `SHA-256` của file `.zip` (và từng file `.webp` theo `pack.json`) trước khi ghi vào Room DB. Không khớp -> từ chối cài đặt (`KMOJI_ERR_CHECKSUM_MISMATCH`). |

---

## 6. Kiến trúc Tối ưu Riêng cho Redmi Note 13 Pro 5G (HyperOS / MIUI & 120Hz)

1. **Xử lý thanh đệm đáy động (`HyperOsInsetsHelper`):**
   - Lắng nghe `ViewCompat.setOnApplyWindowInsetsListener` trên root layout của IME để lấy giá trị `WindowInsetsCompat.Type.navigationBars().bottom`.
   - Áp dụng đúng `paddingBottom` động cho nền `ime.background`, đảm bảo tọa độ phím không bị đẩy lệch dù người dùng bật thanh điều hướng 3 nút, bật thanh cử chỉ HyperOS, hay ẩn hoàn toàn indicator.
2. **Loại trừ cử chỉ Back cạnh màn hình (`GestureExclusionHelper`):**
   - Trên Android 10+ (API 29+), gọi `View.setSystemGestureExclusionRects(rects)` với 2 vùng chữ nhật trái/phải rộng `24dp` và cao tối đa `200dp` tính từ cạnh dưới lưới phím lên (tuân thủ giới hạn hệ điều hành).
   - Kết hợp tùy chọn lề ngang (`horizontal_margin_dp` từ `0dp` đến `12dp`) để tránh thuật toán chống chạm mép (Edge Touch Rejection) của HyperOS nuốt phím `Q`, `A`, `P`, `L`, `Shift`, `Backspace`.
3. **Chống Power Keeper giết tiến trình IME (`XiaomiDeviceDetector`):**
   - Nhận diện thiết bị qua `Build.MANUFACTURER` / `Build.BRAND` (`xiaomi`, `redmi`, `poco`) và đọc thuộc tính hệ thống HyperOS/MIUI.
   - Cung cấp Intent mở trực tiếp `miui.intent.action.OP_AUTO_START` (fallback về `ACTION_APPLICATION_DETAILS_SETTINGS` nếu HyperOS chặn intent sâu) và nhắc người dùng chọn **Battery Saver: No restrictions**.
4. **Đạt chuẩn 120Hz mượt & RAM thấp:**
   - Trong `KmojiApplication.kt`, cấu hình `ImageLoader` (Coil 3) dùng memory cache tối đa `20%` RAM heap, disk cache `40 MB`, decode kích thước thực tế cho ô lưới (`160x160 px` thay vì nạp nguyên `512x512 px` vào VRAM cho 16-24 ô cùng lúc).
   - Kích hoạt R8 fullMode + Baseline Profile ở bản Release để giảm thời gian khởi động IME (cold start mở ngăn Sticker dưới `300ms`).

---

## 7. Quyết định Kiến trúc & Đánh đổi Kỹ thuật (ADR Summary)

| Quyết định | Lựa chọn chốt | Đánh đổi chấp nhận | Hướng nâng cấp Phase 2 |
| :--- | :--- | :--- | :--- |
| **Nền tảng IME** | Fork `HeliBoard` (GPL-3.0) | Phải công khai mã nguồn nếu phát hành APK; phần phím dùng XML/View thay vì Compose | Giữ đồng bộ các bản vá cảm ứng & từ điển từ upstream |
| **Engine Tiếng Việt** | Thuần Kotlin (`TelexProcessor`, `VniProcessor`) | Không có sẵn toàn bộ từ điển kiểm tra chính tả sâu như `OpenKey` C++ | Bổ sung Telex nâng cao & từ điển tiếng lóng Việt Nam |
| **Tìm kiếm & Gợi ý Sticker** | Room SQLite + bảng ảo `FTS4` + `tags_normalized` | Không hiểu ngữ nghĩa AI (chỉ khớp từ khóa/tiền tố) | Thêm bảng đồng nghĩa nhỏ cục bộ (synonym map) |
| **Kho Sticker Hệ thống** | Static Catalog JSON trên GitHub Pages / Cloudflare R2 | Không có tương tác xã hội (like, comment, upload công khai) | Bổ sung Workers/API nhẹ nếu mở rộng cộng đồng |
| **Tách nền Offline** | Google ML Kit Subject Segmentation (`~200 KB`) | Yêu cầu thiết bị có Google Play Services (ROM Quốc tế/VN) | Nhúng fallback ONNX / MediaPipe nếu hỗ trợ China ROM |
| **Định dạng Sticker Maker** | Static WebP `512x512` (native `Bitmap.compress`) | Chưa hỗ trợ tạo sticker động ở bản 1.0 | Tích hợp `libwebp` (`WebPAnimEncoder`) qua NDK/JNI |
