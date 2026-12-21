# Đặc tả API & Hợp đồng Giao tiếp (API & Contracts) — Kmoji

Tài liệu này đặc tả toàn bộ 100% giao tiếp từ xa (**Static Catalog HTTP API**), hợp đồng chia sẻ file cục bộ (**`KmojiFileProvider`**), hợp đồng gửi sticker (**`InputConnectionCompat.commitContent` & 4-Tier Pipeline**), hợp đồng nội bộ giữa IME/Repository/Studio và bảng mã lỗi chuẩn (**`KMOJI_ERR_*`**) của **Kmoji** (`com.kmoji.keyboard`).

*Đồng bộ dữ liệu:* Mọi tên trường (`pack_id`, `sticker_id`, `sha256`, `file_sha256`, `tags`, `version`, `license`) và danh sách 5 bộ mẫu đều khớp 100% với [`docs/database.md`](database.md) và [`docs/assets.md`](assets.md).

---

## 1. Tổng quan Giao thức & Cấu hình Mạng

- **Mô hình:** **Static Read-Only API** (host miễn phí trên GitHub Pages hoặc Cloudflare R2 public bucket). Không yêu cầu đăng nhập, không cần API key hay JWT token trong bản MVP.
- **Base URL:** Đọc từ `BuildConfig.CATALOG_BASE_URL` (khai báo trong `.env.example`, ví dụ: `https://kmoji-catalog.example.com/v1`).
- **Cấu hình OkHttp Client (`CatalogApiService`):**
  - Chỉ sử dụng phương thức HTTP `GET` và `HEAD`.
  - Bắt buộc `HTTPS` (chặn cleartext HTTP trong `network_security_config`).
  - Timeout: `connectTimeout = 10s`, `readTimeout = 20s`, `writeTimeout = 15s`.
  - Bật nén `Accept-Encoding: gzip` và gửi `If-None-Match: <etag>` lưu trong bảng `catalog_cache` để tiết kiệm băng thông di động.

---

## 2. Đặc tả Remote Static Catalog Endpoints

### 2.1. `GET /catalog.json` — Lấy Danh mục Tổng các Bộ Sticker Hệ thống

- **Mục đích:** Nạp danh sách các bộ sticker có sẵn trong Kho hệ thống trên `CatalogScreen`.
- **Request Headers:**
  - `Accept: application/json`
  - `If-None-Match: "<etag-cũ>"` (tùy chọn nếu đã có cache trong bảng `catalog_cache`)
- **HTTP Status Responses:**
  - `200 OK`: Trả danh mục JSON mới nhất kèm header `ETag`. Lưu `payload_json` và `etag` vào `catalog_cache` với `cache_key = "catalog_main"`.
  - `304 Not Modified`: Giữ nguyên dữ liệu đang cache, chỉ cập nhật `fetched_at`.
  - `404 Not Found` / `503 Service Unavailable`: Trả lỗi `KMOJI_ERR_CATALOG_PARSE` hoặc `KMOJI_ERR_NET_TIMEOUT`, fallback hiển thị cache cũ kèm banner ngoại tuyến.
- **JSON Response Payload mẫu (`200 OK` — đủ 5 bộ mẫu khớp `docs/assets.md`):**

```json
{
  "schema_version": 1,
  "catalog_version": 20261221,
  "updated_at": "2026-12-21T15:00:00Z",
  "categories": [
    { "id": "all", "label": "Tất cả" },
    { "id": "fluent_3d", "label": "Biểu cảm 3D" },
    { "id": "vn_meme", "label": "Meme Việt Nam" },
    { "id": "daily", "label": "Đời sống" },
    { "id": "cute", "label": "Dễ thương" }
  ],
  "packs": [
    {
      "pack_id": "pack_fluent_mood_extra",
      "name": "Cảm xúc 3D Mở rộng",
      "author": "Microsoft Fluent Emoji",
      "license": "MIT",
      "attribution_url": "https://github.com/microsoft/fluentui-emoji",
      "category": "fluent_3d",
      "version": 1,
      "sticker_count": 24,
      "size_bytes": 1468006,
      "sha256": "a1b2c3d4e5f60718293a4b5c6d7e8f90123456789abcdef0123456789abcdef0",
      "cover_url": "/packs/pack_fluent_mood_extra/cover.webp",
      "manifest_url": "/packs/pack_fluent_mood_extra/pack.json",
      "download_url": "/packs/pack_fluent_mood_extra/pack_fluent_mood_extra.zip",
      "preview_urls": [
        "/packs/pack_fluent_mood_extra/previews/01.webp",
        "/packs/pack_fluent_mood_extra/previews/02.webp",
        "/packs/pack_fluent_mood_extra/previews/03.webp",
        "/packs/pack_fluent_mood_extra/previews/04.webp"
      ],
      "sample_tags": ["cười", "giận", "khóc", "ngạc nhiên", "chill"]
    },
    {
      "pack_id": "pack_fluent_animals",
      "name": "Thú cưng 3D Đáng yêu",
      "author": "Microsoft Fluent Emoji",
      "license": "MIT",
      "attribution_url": "https://github.com/microsoft/fluentui-emoji",
      "category": "cute",
      "version": 1,
      "sticker_count": 20,
      "size_bytes": 1363148,
      "sha256": "b2c3d4e5f60718293a4b5c6d7e8f90123456789abcdef0123456789abcdef012",
      "cover_url": "/packs/pack_fluent_animals/cover.webp",
      "manifest_url": "/packs/pack_fluent_animals/pack.json",
      "download_url": "/packs/pack_fluent_animals/pack_fluent_animals.zip",
      "preview_urls": [
        "/packs/pack_fluent_animals/previews/01.webp",
        "/packs/pack_fluent_animals/previews/02.webp",
        "/packs/pack_fluent_animals/previews/03.webp",
        "/packs/pack_fluent_animals/previews/04.webp"
      ],
      "sample_tags": ["mèo", "chó", "gấu", "thỏ", "vịt", "cute"]
    },
    {
      "pack_id": "pack_noto_hand_gestures",
      "name": "Cử chỉ Tay & Phản ứng",
      "author": "Google Noto Emoji",
      "license": "Apache-2.0",
      "attribution_url": "https://github.com/googlefonts/noto-emoji",
      "category": "fluent_3d",
      "version": 1,
      "sticker_count": 18,
      "size_bytes": 838860,
      "sha256": "c3d4e5f60718293a4b5c6d7e8f90123456789abcdef0123456789abcdef01234",
      "cover_url": "/packs/pack_noto_hand_gestures/cover.webp",
      "manifest_url": "/packs/pack_noto_hand_gestures/pack.json",
      "download_url": "/packs/pack_noto_hand_gestures/pack_noto_hand_gestures.zip",
      "preview_urls": [
        "/packs/pack_noto_hand_gestures/previews/01.webp",
        "/packs/pack_noto_hand_gestures/previews/02.webp",
        "/packs/pack_noto_hand_gestures/previews/03.webp",
        "/packs/pack_noto_hand_gestures/previews/04.webp"
      ],
      "sample_tags": ["ok", "vỗ tay", "xin lỗi", "cố lên", "hi"]
    },
    {
      "pack_id": "pack_openmoji_food_vn",
      "name": "Ăn vặt & Trà sữa",
      "author": "OpenMoji Project",
      "license": "CC-BY-SA-4.0",
      "attribution_url": "https://openmoji.org/",
      "category": "daily",
      "version": 1,
      "sticker_count": 20,
      "size_bytes": 943718,
      "sha256": "d4e5f60718293a4b5c6d7e8f90123456789abcdef0123456789abcdef0123456",
      "cover_url": "/packs/pack_openmoji_food_vn/cover.webp",
      "manifest_url": "/packs/pack_openmoji_food_vn/pack.json",
      "download_url": "/packs/pack_openmoji_food_vn/pack_openmoji_food_vn.zip",
      "preview_urls": [
        "/packs/pack_openmoji_food_vn/previews/01.webp",
        "/packs/pack_openmoji_food_vn/previews/02.webp",
        "/packs/pack_openmoji_food_vn/previews/03.webp",
        "/packs/pack_openmoji_food_vn/previews/04.webp"
      ],
      "sample_tags": ["trà sữa", "phở", "cơm", "đói", "cafe", "ăn"]
    },
    {
      "pack_id": "pack_kmoji_student_pack",
      "name": "Sinh viên & Deadline",
      "author": "Kmoji Original",
      "license": "CC0",
      "attribution_url": "https://github.com/your-org/kmoji",
      "category": "vn_meme",
      "version": 1,
      "sticker_count": 16,
      "size_bytes": 1153433,
      "sha256": "e5f60718293a4b5c6d7e8f90123456789abcdef0123456789abcdef012345678",
      "cover_url": "/packs/pack_kmoji_student_pack/cover.webp",
      "manifest_url": "/packs/pack_kmoji_student_pack/pack.json",
      "download_url": "/packs/pack_kmoji_student_pack/pack_kmoji_student_pack.zip",
      "preview_urls": [
        "/packs/pack_kmoji_student_pack/previews/01.webp",
        "/packs/pack_kmoji_student_pack/previews/02.webp",
        "/packs/pack_kmoji_student_pack/previews/03.webp",
        "/packs/pack_kmoji_student_pack/previews/04.webp"
      ],
      "sample_tags": ["deadline", "thi", "điểm", "qua môn", "ngủ", "nghèo"]
    }
  ]
}
```

### 2.2. `GET /packs/{pack_id}/pack.json` — Lấy Manifest Chi tiết Bộ Sticker

- **URL Params:** `pack_id` (chỉ chấp nhận `[a-z0-9_]+`, dài `3-64` ký tự).
- **Mục đích:** Hiển thị đầy đủ danh sách sticker xem trước ở `PackDetailScreen` và nạp vào bảng `stickers` sau khi giải nén `.zip`.
- **HTTP Status Responses:** `200 OK`, `304 Not Modified`, `404 Not Found` (`KMOJI_ERR_PACK_NOT_FOUND`).
- **JSON Response Payload mẫu (`200 OK`):**

```json
{
  "schema_version": 1,
  "pack_id": "pack_kmoji_student_pack",
  "name": "Sinh viên & Deadline",
  "author": "Kmoji Original",
  "license": "CC0",
  "category": "vn_meme",
  "version": 1,
  "cover_file": "cover.webp",
  "stickers": [
    {
      "sticker_id": "pack_kmoji_student_pack_01",
      "file": "01_chay_deadline.webp",
      "sha256": "111122223333444455556666777788889999aaaabbbbccccddddeeeeffff0001",
      "mime_type": "image/webp",
      "width": 512,
      "height": 512,
      "size_bytes": 68420,
      "position": 1,
      "tags": ["deadline", "chạy bài", "bận", "code", "thức đêm"]
    },
    {
      "sticker_id": "pack_kmoji_student_pack_02",
      "file": "02_qua_mon.webp",
      "sha256": "111122223333444455556666777788889999aaaabbbbccccddddeeeeffff0002",
      "mime_type": "image/webp",
      "width": 512,
      "height": 512,
      "size_bytes": 72150,
      "position": 2,
      "tags": ["qua môn", "điểm cao", "vui", "thi tốt", "cố lên"]
    }
  ]
}
```
*(Ghi chú: File thực tế `pack_kmoji_student_pack/pack.json` trên server chứa đầy đủ cả 16 phần tử khớp `sticker_count: 16`.)*

### 2.3. `GET /packs/{pack_id}/cover.webp` & `GET /packs/{pack_id}/previews/{file}`

- Trả trực tiếp ảnh `Content-Type: image/webp` kèm `Cache-Control: public, max-age=2592000`.
- Ảnh preview thu nhỏ sẵn kích thước `160x160 px` để `PackDetailScreen` nạp cực nhanh trước khi người dùng quyết định tải toàn bộ file `.zip`.

### 2.4. `GET /packs/{pack_id}/{pack_id}.zip` — Tải Gói Sticker Offline

- **Request Headers:** `Range: bytes=<offset>-` (nếu có file tạm `cache/downloads/{pack_id}.zip.part` để tiếp tục tải khi mất mạng).
- **HTTP Status Responses:**
  - `200 OK`: Tải mới từ byte 0 (`Content-Type: application/zip`, `Content-Length`).
  - `206 Partial Content`: Tiếp tục tải từ vị trí `offset` (nếu host hỗ trợ Range Requests).
  - `404 Not Found`: Trả `KMOJI_ERR_PACK_NOT_FOUND`.
- **Quy trình xác thực bắt buộc sau khi tải xong (`PackDownloadWorker`):**
  1. Kiểm tra dung lượng trống `>= 50 MB` (`KMOJI_ERR_STORAGE_LOW`).
  2. Tính SHA-256 toàn file `.zip` và đối chiếu với trường `sha256` trong `catalog.json` (`KMOJI_ERR_CHECKSUM_MISMATCH`).
  3. Giải nén an toàn từng `ZipEntry` (chặn `../` — `KMOJI_ERR_ZIP_SLIP`), kiểm tra sự tồn tại của `pack.json`, `cover.webp` và mọi file `.webp` khai báo.
  4. Chạy `@Transaction` ghi vào `sticker_packs`, `stickers` (tự cập nhật `stickers_fts`) rồi mới xóa file `.zip.part`.

---

## 3. Đặc tả Local `KmojiFileProvider` URI Contract

- **Authority:** `com.kmoji.keyboard.fileprovider`
- **Khai báo `AndroidManifest.xml`:**
  - `android:exported="false"`
  - `android:grantUriPermissions="true"`
- **Cấu hình `app/src/main/res/xml/file_paths.xml`:**

```xml
<?xml version="1.0" encoding="utf-8"?>
<paths xmlns:android="http://schemas.android.com/apk/res/android">
    <files-path name="bundled_and_catalog_packs" path="packs/" />
    <files-path name="user_custom_packs" path="custom_packs/" />
    <cache-path name="transcoded_gif_cache" path="gif_cache/" />
</paths>
```

- **Mẫu URI xuất ra cho ứng dụng đích:**
  - Sticker nhúng sẵn / đã tải: `content://com.kmoji.keyboard.fileprovider/bundled_and_catalog_packs/kmoji_vn_daily/01_ok_la.webp`
  - Sticker tự tạo: `content://com.kmoji.keyboard.fileprovider/user_custom_packs/custom_default/9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d.webp`
  - GIF chuyển đổi tạm (Tầng 2): `content://com.kmoji.keyboard.fileprovider/transcoded_gif_cache/<file_sha256>.gif`

---

## 4. Đặc tả Hợp đồng Gửi Sticker (`StickerDeliveryManager` — 4 Tầng)

### 4.1. Kiểu Kết quả (`StickerDeliveryResult`)

```kotlin
sealed interface StickerDeliveryResult {
    data class DeliveredDirect(val mimeType: String) : StickerDeliveryResult
    data class DeliveredAsGif(val cacheHit: Boolean) : StickerDeliveryResult
    data class CopiedToClipboard(
        val shareUri: android.net.Uri,
        val targetPackage: String?,
        val reason: String
    ) : StickerDeliveryResult
    data class SharedViaIntent(val targetPackage: String?) : StickerDeliveryResult
    data class Failed(val errorCode: String, val userMessage: String) : StickerDeliveryResult
}
```

### 4.2. Ma trận Ánh xạ Theo Ứng dụng Đích (Android 12 - 15)

| Ứng dụng đích | Package Name (`editorInfo.packageName`) | MIME kiểm tra ưu tiên | Tầng thành công dự kiến | Hành vi UX |
| :--- | :--- | :--- | :--- | :--- |
| **Telegram** | `org.telegram.messenger`, `org.telegram.messenger.web` | `image/webp` -> `image/png` | Tầng 1 (`DeliveredDirect`) | Chèn thẳng tức thời, rung xác nhận nhẹ |
| **Facebook Messenger** | `com.facebook.orca`, `com.facebook.mlite` | `image/gif` -> `image/png` -> `image/webp` | Tầng 2 (`DeliveredAsGif`) hoặc Tầng 1 | Ưu tiên GIF đã cache (lần đầu hiện spinner mini trên ô sticker, các lần sau gửi ngay) |
| **Instagram (DM)** | `com.instagram.android` | `image/gif` -> `image/png` | Tầng 2 (`DeliveredAsGif`) ở DM; Tầng 3 ở Comment | Chèn thẳng trong DM; tự chuyển banner dán nếu đang ở ô tìm kiếm/bình luận |
| **Zalo** | `com.zing.zalo` | Kiểm tra `contentMimeTypes`; nếu rỗng hoặc trả `false` | Tầng 3 (`CopiedToClipboard`) -> Tầng 4 (`SharedViaIntent`) | Sao chép URI PNG + hiện banner 5s `"Zalo chưa nhận chèn trực tiếp — Đã sao chép để dán"` kèm nút **`Gửi nhanh`** |
| **WhatsApp** | `com.whatsapp`, `com.whatsapp.w4b` | Kiểm tra `contentMimeTypes`; thường từ chối WebP chuẩn | Tầng 3 (`CopiedToClipboard`) -> Tầng 4 (`SharedViaIntent`) | Tương tự Zalo |
| **TikTok** | `com.ss.android.ugc.trill`, `com.zhiliaoapp.musically` | Thường trả danh sách MIME rỗng | Tầng 3 (`CopiedToClipboard`) | Banner hướng dẫn dán / nút gửi nhanh |

### 4.3. Hợp đồng `GifTranscoder` (Tầng 2)
- Đầu vào: file Static WebP (`512x512`, `ARGB_8888`).
- Xử lý: chạy trên `Dispatchers.Default` kèm `withTimeoutOrNull(3000L)`. Scale giữ nguyên tỷ lệ (tối đa `512x512`), lượng tử hóa bảng màu 255 màu + 1 chỉ số màu trong suốt (`transparent index`), ghi ra `cache/gif_cache/{file_sha256}.gif`.
- Khi vượt ngưỡng tổng dung lượng `50 MB`: xóa các file có `lastModified` cũ nhất trước khi ghi file mới (LRU eviction).
- Nếu lỗi hoặc quá `3 giây`: trả `KMOJI_ERR_GIF_TRANSCODE` và tự động rơi xuống Tầng 3 (Clipboard URI).

---

## 5. Đặc tả Hợp đồng Nội bộ (IME <-> Repository <-> Studio)

### 5.1. Giao diện `VietnameseEngine`

```kotlin
interface VietnameseEngine {
    fun onInputFieldChanged(editorInfo: android.view.inputmethod.EditorInfo?)
    fun onCharacterTyped(codePoint: Int, isShiftActive: Boolean): Boolean
    fun onBackspace(): Boolean
    fun onWordBoundary(commitChar: Char?): Boolean
    fun resetComposition()
}
```
*Quy ước trả về:* Trả `true` nếu `VietnameseEngine` đã tự xử lý sự kiện qua `InputConnection` (báo `InputLogic.java` bỏ qua bước chèn mặc định); trả `false` khi đang tắt Tiếng Việt hoặc ở ô mật khẩu/email/số.

### 5.2. Giao diện `StickerRepository`

```kotlin
interface StickerRepository {
    fun observeVisiblePacks(): kotlinx.coroutines.flow.Flow<List<StickerPackEntity>>
    fun observeStickersInPack(packId: String): kotlinx.coroutines.flow.Flow<List<StickerEntity>>
    fun observeRecentStickers(limit: Int = 48): kotlinx.coroutines.flow.Flow<List<StickerEntity>>
    fun observeFavoriteStickers(): kotlinx.coroutines.flow.Flow<List<StickerEntity>>
    suspend fun searchStickersFts(rawQuery: String, limit: Int = 40): List<StickerEntity>
    suspend fun suggestStickersForWord(word: String, limit: Int = 2): List<StickerEntity>
    suspend fun saveCustomSticker(
        packId: String,
        sourceWebpFile: java.io.File,
        tagsRaw: String,
        width: Int,
        height: Int
    ): Result<StickerEntity>
    suspend fun recordStickerUsage(stickerId: String)
    suspend fun toggleFavorite(stickerId: String): Boolean
    suspend fun updatePackOrder(orderedPackIds: List<String>)
    suspend fun setPackVisibility(packId: String, visible: Boolean)
    suspend fun deletePack(packId: String): Result<Unit>
    suspend fun deleteSticker(stickerId: String): Result<Unit>
}
```

### 5.3. Payload Intent Mở `StickerStudioActivity` từ Bàn phím

Khi người dùng bấm nút `+` trong ngăn Sticker của bàn phím:

```kotlin
val intent = Intent(context, StickerStudioActivity::class.java).apply {
    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    putExtra("extra_source", "IME_DRAWER")          // "IME_DRAWER" | "COMPANION_APP"
    putExtra("extra_target_pack_id", "custom_default")
    putExtra("extra_return_package", activeChatPackage) // Ví dụ: "com.facebook.orca"
}
```
Khi lưu sticker xong, nếu `extra_source == "IME_DRAWER"`, hiển thị Snackbar ngắn *"Đã thêm vào Sticker của tôi"* và nút/hành động đóng Activity để người dùng quay thẳng về ứng dụng chat trước đó.

---

## 6. Bảng Mã Lỗi Chuẩn (`KMOJI_ERR_*`)

| Mã lỗi | Nhóm | Nguồn / HTTP Status | Thông báo Tiếng Việt hiển thị cho người dùng | Hành động khôi phục |
| :--- | :--- | :--- | :--- | :--- |
| `KMOJI_ERR_NET_OFFLINE` | Mạng | `UnknownHostException` / Không có mạng | "Không có kết nối mạng. Bạn vẫn dùng được các bộ sticker đã tải." | Đọc `catalog_cache` (nếu có) + nút **`Thử lại`** |
| `KMOJI_ERR_NET_TIMEOUT` | Mạng | `SocketTimeoutException` / HTTP `503`/`504` | "Kết nối quá chậm hoặc máy chủ tạm bận." | Retry tự động 1 lần với backoff, sau đó hiện nút **`Thử lại`** |
| `KMOJI_ERR_CATALOG_PARSE` | Catalog | Lỗi JSON / `schema_version` không hỗ trợ | "Không đọc được danh mục kho sticker." | Dùng cache cũ, ghi log debug |
| `KMOJI_ERR_PACK_NOT_FOUND` | Catalog | HTTP `404` | "Bộ sticker này hiện không còn khả dụng." | Gợi ý xóa khỏi danh sách chờ tải |
| `KMOJI_ERR_STORAGE_LOW` | Lưu trữ | Bộ nhớ trống `< 50 MB` | "Bộ nhớ máy gần đầy (cần tối thiểu 50 MB). Vui lòng dọn bớt bộ nhớ." | Chặn tải/lưu, giữ nguyên DB hiện tại |
| `KMOJI_ERR_CHECKSUM_MISMATCH` | Tải pack | SHA-256 không khớp | "Tệp tải về bị lỗi hoặc không trọn vẹn." | Xóa `.zip.part`, hiện nút **`Tải lại`** |
| `KMOJI_ERR_ZIP_SLIP` | Bảo mật | `ZipEntry` trỏ ra ngoài thư mục đích | "Gói sticker không hợp lệ và đã bị chặn vì lý do an toàn." | Hủy giải nén, xóa file tạm |
| `KMOJI_ERR_DISK_IO` | Lưu trữ | `IOException` khi ghi/giải nén | "Không thể ghi dữ liệu sticker vào bộ nhớ máy." | Dọn file dở dang, báo thử lại |
| `KMOJI_ERR_COMMIT_REJECTED` | IME Delivery | `commitContent` trả `false` hoặc exception | "App này chưa hỗ trợ chèn trực tiếp — Đã sao chép để bạn dán." | Tự động kích hoạt Tầng 3 (`Clipboard`) + nút Tầng 4 (`Gửi nhanh`) |
| `KMOJI_ERR_GIF_TRANSCODE` | IME Delivery | Lỗi encode GIF hoặc timeout `3s` | "Không chuyển đổi nhanh được định dạng — Đã sao chép để bạn dán." | Tự động rơi xuống Tầng 3 (`Clipboard`) |
| `KMOJI_ERR_FILE_MISSING` | IME Delivery | File WebP gốc không tồn tại trên đĩa | "Không tìm thấy tệp sticker này. Vui lòng tải lại bộ sticker." | Cho phép xóa mục lỗi khỏi `recent_stickers` |
| `KMOJI_ERR_IMAGE_DECODE` | Studio | Ảnh nguồn hỏng / định dạng không hỗ trợ | "Không đọc được ảnh này. Vui lòng chọn ảnh JPG, PNG hoặc WebP khác." | Giữ nguyên màn hình chọn ảnh |
| `KMOJI_ERR_MLKIT_NO_GMS` | Studio | Thiết bị thiếu Google Play Services | "Tính năng tách nền AI cần Google Play Services. Bạn có thể cắt thủ công bằng cọ." | Mở sẵn chế độ Cọ/Crop thủ công |
| `KMOJI_ERR_MLKIT_MODEL_PENDING` | Studio | ML Kit đang tải model lần đầu / chưa có mạng | "Đang chuẩn bị công cụ tách nền AI lần đầu (cần mạng 1 lần)." | Hiển thị nút **`Chờ tải`** và **`Cắt thủ công ngay`** |
