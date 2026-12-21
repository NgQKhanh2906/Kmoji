# Thiết kế Cơ sở Dữ liệu & Lưu trữ Cục bộ (Database Design) — Kmoji

Tài liệu này đặc tả hoàn chỉnh 100% lược đồ cơ sở dữ liệu **Room SQLite (`kmoji_database.db`)**, bảng ảo tìm kiếm toàn văn **FTS4**, chiến lược đánh chỉ mục (Indexes), các truy vấn SQL cốt lõi, chuẩn hóa từ khóa Tiếng Việt, cấu trúc **Jetpack DataStore** và quy hoạch thư mục file vật lý cho ứng dụng **Kmoji** (`com.kmoji.keyboard`).

---

## 1. Tổng quan Cấu hình Cơ sở Dữ liệu

| Thông số | Giá trị | Lý do |
| :--- | :--- | :--- |
| **Tên file DB** | `kmoji_database.db` | Lưu tại `context.getDatabasePath("kmoji_database.db")` |
| **Phiên bản khởi tạo** | `version = 1` (`exportSchema = true`) | Lưu JSON schema tại `app/schemas/` để kiểm thử migration các bản sau |
| **Journal Mode** | `WRITE_AHEAD_LOGGING` (WAL) | Cho phép ngăn Sticker trên IME đọc song song không bị khóa khi `PackDownloadWorker` hoặc `StickerStudioActivity` đang ghi |
| **Foreign Keys** | `PRAGMA foreign_keys = ON` | Tự động dọn dữ liệu phụ thuộc (`ON DELETE CASCADE`) khi xóa bộ sticker |
| **Chiến lược Seed lần đầu** | `BundledPackSeeder` (versioned qua DataStore `bundled_seed_version`) | Giải nén 2 bộ nhúng sẵn (`kmoji_fluent_reactions`, `kmoji_vn_daily`), nạp `kaomoji.json` và `quick_phrases.json` vào lần chạy đầu |

---

## 2. Sơ đồ Thực thể — Quan hệ (ERD)

```mermaid
erDiagram
    sticker_packs ||--o{ stickers : "chứa (ON DELETE CASCADE)"
    stickers ||--|| stickers_fts : "đồng bộ chỉ mục FTS4"
    stickers ||--o| recent_stickers : "lưu lịch sử gửi (ON DELETE CASCADE)"

    sticker_packs {
        TEXT pack_id PK
        TEXT name
        TEXT author
        TEXT license
        TEXT category
        TEXT source_type
        INTEGER version
        TEXT cover_path
        INTEGER is_visible_on_keyboard
        INTEGER sort_order
        INTEGER sticker_count
        INTEGER size_bytes
        TEXT sha256
        INTEGER installed_at
        INTEGER updated_at
    }

    stickers {
        TEXT sticker_id PK
        TEXT pack_id FK
        TEXT file_path
        TEXT file_sha256
        TEXT mime_type
        INTEGER width
        INTEGER height
        INTEGER size_bytes
        TEXT tags_raw
        TEXT tags_normalized
        INTEGER is_favorite
        INTEGER position
        INTEGER created_at
    }

    stickers_fts {
        TEXT tags_raw
        TEXT tags_normalized
    }

    recent_stickers {
        TEXT sticker_id PK, FK
        INTEGER last_used_at
        INTEGER use_count
    }

    clipboard_items {
        INTEGER id PK
        TEXT content
        TEXT content_hash UK
        INTEGER is_pinned
        INTEGER created_at
        INTEGER last_used_at
    }

    quick_phrases {
        INTEGER id PK
        TEXT label
        TEXT content
        INTEGER sort_order
        INTEGER created_at
        INTEGER updated_at
    }

    kaomoji_recents {
        TEXT kaomoji_text PK
        TEXT category
        INTEGER last_used_at
        INTEGER use_count
    }

    catalog_cache {
        TEXT cache_key PK
        TEXT etag
        TEXT payload_json
        INTEGER fetched_at
    }
```

---

## 3. Đặc tả Chi tiết Từng Bảng

### 3.1. Bảng `sticker_packs` (Bộ Sticker: nhúng sẵn, đã tải, và cá nhân)

| Tên cột | Kiểu SQLite | Kiểu Kotlin | Ràng buộc | Mặc định | Mô tả |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `pack_id` | `TEXT` | `String` | `PRIMARY KEY NOT NULL` | Không | Định danh duy nhất (ví dụ: `kmoji_fluent_reactions`, `pack_fluent_animals`, `custom_default`) |
| `name` | `TEXT` | `String` | `NOT NULL` | Không | Tên hiển thị bộ sticker (tối đa 40 ký tự) |
| `author` | `TEXT` | `String` | `NOT NULL` | `''` | Tên tác giả / tổ chức phát hành |
| `license` | `TEXT` | `String` | `NOT NULL` | `'CC0'` | Giấy phép tài nguyên (`MIT`, `Apache-2.0`, `CC-BY-SA-4.0`, `CC0`, `USER_OWNED`) |
| `category` | `TEXT` | `String` | `NOT NULL` | `'custom'` | Danh mục (`fluent_3d`, `vn_meme`, `cute`, `daily`, `custom`) |
| `source_type` | `TEXT` | `String` | `NOT NULL` | `'CUSTOM'` | Nguồn gốc (`BUNDLED`, `CATALOG`, `CUSTOM`) |
| `version` | `INTEGER` | `Int` | `NOT NULL` | `1` | Phiên bản gói (dùng so sánh cập nhật với Static Catalog) |
| `cover_path` | `TEXT` | `String` | `NOT NULL` | `''` | Đường dẫn tương đối từ `filesDir` tới ảnh bìa đại diện |
| `is_visible_on_keyboard` | `INTEGER` | `Boolean` | `NOT NULL` | `1` | `1` = hiện tab trên bàn phím, `0` = tạm ẩn |
| `sort_order` | `INTEGER` | `Int` | `NOT NULL` | `0` | Thứ tự hiển thị tab ở bottom bar của ngăn Sticker (tăng dần) |
| `sticker_count` | `INTEGER` | `Int` | `NOT NULL` | `0` | Tổng số sticker thực tế trong bộ |
| `size_bytes` | `INTEGER` | `Long` | `NOT NULL` | `0` | Tổng dung lượng file trên đĩa (bytes) |
| `sha256` | `TEXT` | `String` | `NULL` | `NULL` | Checksum gói `.zip` gốc (dành cho `CATALOG`, `NULL` với `CUSTOM`) |
| `installed_at` | `INTEGER` | `Long` | `NOT NULL` | Không | Unix timestamp (ms) lúc tạo/cài đặt |
| `updated_at` | `INTEGER` | `Long` | `NOT NULL` | Không | Unix timestamp (ms) lần cập nhật cuối |

### 3.2. Bảng `stickers` (Chi tiết Từng Sticker)

| Tên cột | Kiểu SQLite | Kiểu Kotlin | Ràng buộc | Mặc định | Mô tả |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `sticker_id` | `TEXT` | `String` | `PRIMARY KEY NOT NULL` | Không | Định danh duy nhất (ví dụ: `kmoji_vn_daily_01` hoặc UUIDv4 cho sticker tự tạo) |
| `pack_id` | `TEXT` | `String` | `NOT NULL`, `FK -> sticker_packs(pack_id) ON DELETE CASCADE` | Không | Bộ sticker chứa item này |
| `file_path` | `TEXT` | `String` | `NOT NULL` | Không | Đường dẫn tương đối từ `filesDir` (ví dụ: `packs/kmoji_vn_daily/01_ok_la.webp`) |
| `file_sha256` | `TEXT` | `String` | `NOT NULL` | Không | SHA-256 của file WebP (dùng làm khóa cache GIF tại `gif_cache/{sha256}.gif`) |
| `mime_type` | `TEXT` | `String` | `NOT NULL` | `'image/webp'` | Định dạng gốc (`image/webp` hoặc `image/png`) |
| `width` | `INTEGER` | `Int` | `NOT NULL` | `512` | Chiều rộng pixel |
| `height` | `INTEGER` | `Int` | `NOT NULL` | `512` | Chiều cao pixel |
| `size_bytes` | `INTEGER` | `Long` | `NOT NULL` | `0` | Dung lượng file (bytes) |
| `tags_raw` | `TEXT` | `String` | `NOT NULL` | `''` | Chuỗi từ khóa có dấu hiển thị/chỉnh sửa (phân cách bằng dấu phẩy, ví dụ: `cười, haha, xỉu`) |
| `tags_normalized` | `TEXT` | `String` | `NOT NULL` | `''` | Chuỗi từ khóa đã chuẩn hóa bỏ dấu và `đ -> d` để tìm kiếm FTS4 siêu tốc |
| `is_favorite` | `INTEGER` | `Boolean` | `NOT NULL` | `0` | `1` = nằm trong tab Yêu thích |
| `position` | `INTEGER` | `Int` | `NOT NULL` | `0` | Thứ tự trong bộ (sticker tự tạo mới có `created_at` mới nhất hiển thị đầu tiên) |
| `created_at` | `INTEGER` | `Long` | `NOT NULL` | Không | Unix timestamp (ms) |

### 3.3. Bảng ảo `stickers_fts` (Room `@Fts4`)

- Khai báo Room: `@Fts4(contentEntity = StickerEntity::class, tokenizer = FtsOptions.TOKENIZER_UNICODE61)`.
- Tự động đồng bộ với bảng `stickers` thông qua SQLite triggers do Room sinh sẵn.

| Tên cột | Kiểu SQLite | Kiểu Kotlin | Mô tả |
| :--- | :--- | :--- | :--- |
| `rowid` | `INTEGER` | `Int` | Khóa ẩn tự động liên kết 1-1 với `stickers.rowid` |
| `tags_raw` | `TEXT` | `String` | Đánh chỉ mục toàn văn từ khóa gốc có dấu Tiếng Việt |
| `tags_normalized` | `TEXT` | `String` | Đánh chỉ mục toàn văn từ khóa không dấu (tìm nhanh khi gõ `"ngu"`, `"cuoi"`, `"het cuu"`) |

### 3.4. Bảng `recent_stickers` (Lịch sử Gửi Sticker)

| Tên cột | Kiểu SQLite | Kiểu Kotlin | Ràng buộc | Mặc định | Mô tả |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `sticker_id` | `TEXT` | `String` | `PRIMARY KEY NOT NULL`, `FK -> stickers(sticker_id) ON DELETE CASCADE` | Không | Sticker đã gửi |
| `last_used_at` | `INTEGER` | `Long` | `NOT NULL` | Không | Unix timestamp (ms) lần gửi gần nhất |
| `use_count` | `INTEGER` | `Int` | `NOT NULL` | `1` | Tổng số lần gửi (dùng ưu tiên xếp hạng gợi ý) |

*Quy tắc giới hạn:* Tab `Gần đây` hiển thị tối đa `48` sticker mới nhất theo `last_used_at DESC`.

### 3.5. Bảng `clipboard_items` (Lịch sử Clipboard)

| Tên cột | Kiểu SQLite | Kiểu Kotlin | Ràng buộc | Mặc định | Mô tả |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `id` | `INTEGER` | `Long` | `PRIMARY KEY AUTOINCREMENT NOT NULL` | Auto | Khóa chính tự tăng |
| `content` | `TEXT` | `String` | `NOT NULL` | Không | Nội dung văn bản thuần (tối đa `4000` ký tự; bỏ qua cờ nhạy cảm) |
| `content_hash` | `TEXT` | `String` | `NOT NULL UNIQUE` | Không | SHA-256 của `content` để chống lưu trùng lặp |
| `is_pinned` | `INTEGER` | `Boolean` | `NOT NULL` | `0` | `1` = đã ghim, `0` = chưa ghim |
| `created_at` | `INTEGER` | `Long` | `NOT NULL` | Không | Unix timestamp (ms) lần sao chép đầu |
| `last_used_at` | `INTEGER` | `Long` | `NOT NULL` | Không | Unix timestamp (ms) lần sao chép/dán gần nhất |

*Quy tắc giới hạn:* Giữ tối đa `30` mục chưa ghim (FIFO theo `last_used_at`) và tối đa `20` mục đã ghim.

### 3.6. Bảng `quick_phrases` (Mẫu Trả lời Nhanh)

| Tên cột | Kiểu SQLite | Kiểu Kotlin | Ràng buộc | Mặc định | Mô tả |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `id` | `INTEGER` | `Long` | `PRIMARY KEY AUTOINCREMENT NOT NULL` | Auto | Khóa chính tự tăng |
| `label` | `TEXT` | `String` | `NOT NULL` | Không | Nhãn ngắn hiển thị trên thẻ (tối đa 24 ký tự) |
| `content` | `TEXT` | `String` | `NOT NULL` | Không | Nội dung câu mẫu sẽ chèn vào ô chat (tối đa 500 ký tự) |
| `sort_order` | `INTEGER` | `Int` | `NOT NULL` | `0` | Thứ tự hiển thị |
| `created_at` | `INTEGER` | `Long` | `NOT NULL` | Không | Unix timestamp (ms) |
| `updated_at` | `INTEGER` | `Long` | `NOT NULL` | Không | Unix timestamp (ms) |

### 3.7. Bảng `kaomoji_recents` (Kaomoji & Ký tự Dùng Gần đây)

| Tên cột | Kiểu SQLite | Kiểu Kotlin | Ràng buộc | Mặc định | Mô tả |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `kaomoji_text` | `TEXT` | `String` | `PRIMARY KEY NOT NULL` | Không | Chuỗi Kaomoji hoặc ký tự trang trí |
| `category` | `TEXT` | `String` | `NOT NULL` | `'decor'` | Nhóm (`happy`, `sad`, `shock`, `love`, `decor`) |
| `last_used_at` | `INTEGER` | `Long` | `NOT NULL` | Không | Unix timestamp (ms) |
| `use_count` | `INTEGER` | `Int` | `NOT NULL` | `1` | Số lần sử dụng |

*Quy tắc giới hạn:* Giữ tối đa `24` mục mới nhất.

### 3.8. Bảng `catalog_cache` (Cache JSON Kho Sticker Ngoại tuyến)

| Tên cột | Kiểu SQLite | Kiểu Kotlin | Ràng buộc | Mặc định | Mô tả |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `cache_key` | `TEXT` | `String` | `PRIMARY KEY NOT NULL` | Không | Khóa cache (`'catalog_main'` hoặc `'pack_manifest:{pack_id}'`) |
| `etag` | `TEXT` | `String` | `NULL` | `NULL` | Header `ETag` từ máy chủ tĩnh để gửi `If-None-Match` |
| `payload_json` | `TEXT` | `String` | `NOT NULL` | Không | Toàn bộ chuỗi JSON phản hồi gần nhất |
| `fetched_at` | `INTEGER` | `Long` | `NOT NULL` | Không | Unix timestamp (ms) lần cập nhật thành công cuối |

---

## 4. Chiến lược Đánh Chỉ mục (Indexes) & Truy vấn SQL Trọng yếu

### 4.1. Danh sách Chỉ mục (Indexes)

```sql
CREATE INDEX IF NOT EXISTS idx_packs_visible_sort
  ON sticker_packs(is_visible_on_keyboard, sort_order ASC);

CREATE INDEX IF NOT EXISTS idx_stickers_pack_pos
  ON stickers(pack_id, position ASC, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_stickers_favorite
  ON stickers(is_favorite, created_at DESC)
  WHERE is_favorite = 1;

CREATE INDEX IF NOT EXISTS idx_stickers_sha256
  ON stickers(file_sha256);

CREATE INDEX IF NOT EXISTS idx_recent_last_used
  ON recent_stickers(last_used_at DESC);

CREATE INDEX IF NOT EXISTS idx_clipboard_pinned_time
  ON clipboard_items(is_pinned DESC, last_used_at DESC);

CREATE INDEX IF NOT EXISTS idx_quick_phrases_sort
  ON quick_phrases(sort_order ASC, id ASC);

CREATE INDEX IF NOT EXISTS idx_kaomoji_last_used
  ON kaomoji_recents(last_used_at DESC);
```

### 4.2. Sáu Truy vấn SQL Cốt lõi

1. **Gợi ý Sticker theo từ đang gõ (chạy ở `Dispatchers.IO`, debounce 80ms, ưu tiên sticker hay dùng và yêu thích):**
```sql
SELECT s.*, COALESCE(r.use_count, 0) AS recent_score
FROM stickers s
JOIN stickers_fts fts ON s.rowid = fts.rowid
LEFT JOIN recent_stickers r ON s.sticker_id = r.sticker_id
WHERE stickers_fts MATCH :ftsPrefixQuery
ORDER BY s.is_favorite DESC, recent_score DESC, s.created_at DESC
LIMIT :limit;
```
*(Trong đó `:ftsPrefixQuery` đã làm sạch ký tự đặc biệt FTS4 và gắn hậu tố `*`, ví dụ `"ngu* OR ngon*"`.)*

2. **Lấy danh sách tab bộ sticker đang hiện trên bàn phím:**
```sql
SELECT * FROM sticker_packs
WHERE is_visible_on_keyboard = 1
ORDER BY CASE WHEN source_type = 'CUSTOM' THEN 0 ELSE 1 END,
         sort_order ASC,
         installed_at DESC;
```

3. **Lấy sticker của tab "Gần đây" (giới hạn 48 mục):**
```sql
SELECT s.* FROM stickers s
INNER JOIN recent_stickers r ON s.sticker_id = r.sticker_id
ORDER BY r.last_used_at DESC
LIMIT 48;
```

4. **Ghi nhận gửi Sticker (UPSERT nguyên tử):**
```sql
INSERT INTO recent_stickers (sticker_id, last_used_at, use_count)
VALUES (:stickerId, :nowMs, 1)
ON CONFLICT(sticker_id) DO UPDATE SET
  last_used_at = excluded.last_used_at,
  use_count = use_count + 1;
```

5. **Dọn FIFO Clipboard (giữ tối đa 30 mục chưa ghim):**
```sql
DELETE FROM clipboard_items
WHERE is_pinned = 0
  AND id NOT IN (
    SELECT id FROM clipboard_items
    WHERE is_pinned = 0
    ORDER BY last_used_at DESC
    LIMIT 30
  );
```

6. **Lưu Sticker tự tạo trong `@Transaction`:**
   - Đảm bảo bộ `custom_default` ("Của tôi") tồn tại (`INSERT OR IGNORE` vào `sticker_packs`).
   - Chèn `StickerEntity` mới vào `stickers` (Room tự động đồng bộ `stickers_fts`).
   - Cập nhật `sticker_count`, `size_bytes`, `updated_at` (và `cover_path` nếu là sticker đầu tiên) trong `sticker_packs`.

---

## 5. Quy tắc Chuẩn hóa Từ khóa Tiếng Việt (`VietnameseTagNormalizer`)

Để người dùng gõ không dấu (`"ngu"`, `"het cuu"`) hoặc có dấu (`"ngủ"`, `"hết cứu"`) đều tìm thấy đúng sticker dưới `5ms`:
1. Tách chuỗi theo dấu phẩy `,`, cắt khoảng trắng đầu/cuối, loại bỏ phần tử rỗng và trùng lặp.
2. Lưu chuỗi gốc đẹp vào `tags_raw` (ví dụ: `"hết cứu, toang, chịu"`).
3. Tạo `tags_normalized`:
   - Chuyển toàn bộ về chữ thường (`lowercase(Locale.ROOT)`).
   - Thay thế `đ -> d`.
   - Áp dụng `java.text.Normalizer.normalize(s, Normalizer.Form.NFD)` và loại bỏ toàn bộ ký tự dấu tổ hợp (`\p{InCombiningDiacriticalMarks}+`).
   - Thay thế chuỗi không phải chữ/số thành một khoảng trắng đơn.
   - Ví dụ kết quả: `"het cuu toang chiu"`.
4. Làm sạch chuỗi tìm kiếm người dùng trước khi ghép `MATCH` để tránh lỗi cú pháp SQLite FTS4 (loại bỏ `"`, `*`, `^`, `(`, `)`, `:`, `-`).

---

## 6. Cấu trúc Cài đặt trong Jetpack DataStore (`kmoji_prefs.preferences_pb`)

| Key | Kiểu | Mặc định | Giá trị hợp lệ / Ý nghĩa |
| :--- | :--- | :--- | :--- |
| `theme_mode` | `String` | `"SYSTEM"` | `"SYSTEM"`, `"LIGHT"`, `"DARK"` |
| `vn_input_mode` | `String` | `"TELEX"` | `"TELEX"`, `"VNI"`, `"OFF"` |
| `tone_style` | `String` | `"NEW"` | `"NEW"` (`hòa`, `thủy`), `"OLD"` (`hoà`, `thuỷ`) |
| `keyboard_height_percent` | `Int` | `100` | `90`, `100`, `110`, `120` |
| `horizontal_margin_dp` | `Int` | `3` | Từ `0` đến `12` (chỉnh chống chạm mép HyperOS) |
| `show_number_row` | `Boolean` | `false` | `false` để khớp hình học Gboard mặc định |
| `haptic_strength` | `String` | `"MEDIUM"` | `"OFF"`, `"LIGHT"`, `"MEDIUM"`, `"STRONG"` |
| `enable_sticker_suggestions` | `Boolean` | `true` | Bật/tắt gợi ý 1-2 sticker trên thanh toolbar 44dp |
| `enable_clipboard_monitor` | `Boolean` | `true` | Bật/tắt lưu lịch sử Clipboard tự động |
| `onboarding_completed` | `Boolean` | `false` | `true` sau khi hoàn thành luồng Onboarding 3 bước |
| `redmi_checklist_acknowledged` | `Boolean` | `false` | `true` sau khi xác nhận checklist Autostart/Pin trên HyperOS |
| `bundled_seed_version` | `Int` | `0` | So sánh với hằng số `CURRENT_BUNDLED_SEED_VERSION = 1` khi nâng cấp app |

---

## 7. Quy hoạch Lưu trữ File Vật lý & Quản lý Dung lượng

```text
/data/user/0/com.kmoji.keyboard/
|-- databases/
|   |-- kmoji_database.db
|   |-- kmoji_database.db-wal
|   `-- kmoji_database.db-shm
|-- files/
|   |-- datastore/
|   |   `-- kmoji_prefs.preferences_pb
|   |-- packs/                                 # Bộ sticker nhúng sẵn (BUNDLED) & tải về (CATALOG)
|   |   |-- kmoji_fluent_reactions/
|   |   |   |-- cover.webp
|   |   |   `-- 01_laugh.webp ... 16_sweat.webp
|   |   |-- kmoji_vn_daily/
|   |   `-- {pack_id}/
|   `-- custom_packs/                          # Bộ sticker do người dùng tự tạo (CUSTOM)
|       |-- custom_default/
|       |   `-- {uuid_v4}.webp
|       `-- {custom_pack_id}/
`-- cache/
    |-- gif_cache/                             # Cache file .gif cho Tầng 2 (giới hạn LRU 50 MB)
    |   `-- {file_sha256}.gif
    |-- coil_disk_cache/                       # Cache ảnh xem trước từ Static Catalog (giới hạn 40 MB)
    `-- downloads/                             # File zip tạm khi tải nền (xóa ngay sau khi giải nén)
        `-- {pack_id}.zip.part
```

**Chính sách an toàn dung lượng:**
- Trước khi bắt đầu tải gói mới hoặc xuất sticker mới trong Studio, `StickerFileStore` kiểm tra `StatFs(filesDir.path).availableBytes`. Nếu nhỏ hơn `50 * 1024 * 1024` bytes (`50 MB`), chặn thao tác và trả mã lỗi `KMOJI_ERR_STORAGE_LOW`.
- Khi xóa 1 bộ sticker: (1) xóa bản ghi `sticker_packs` (cascade xóa `stickers` và `recent_stickers`), (2) thu thập danh sách `file_sha256` của bộ để dọn file GIF tương ứng trong `cache/gif_cache/`, (3) xóa đệ quy thư mục vật lý `files/packs/{pack_id}/` hoặc `files/custom_packs/{pack_id}/`.
