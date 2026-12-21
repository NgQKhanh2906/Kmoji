# Đặc tả Kỹ thuật & Nghiệp vụ (Product & Functional Spec) — Kmoji

Tài liệu này định nghĩa chi tiết 100% yêu cầu chức năng (`FR-01` đến `FR-12`), yêu cầu phi chức năng (`NFR-01` đến `NFR-07`), luồng người dùng (User Flows) và quy tắc xử lý ngoại lệ cho ứng dụng **Kmoji** (`com.kmoji.keyboard`).

---

## 1. Yêu cầu Chức năng (Functional Requirements)

### FR-01: Lõi Bàn phím QWERTY chuẩn Gboard (Kế thừa HeliBoard)
- **Mục tiêu:** Đảm bảo người dùng chuyển từ Gboard sang Kmoji gõ nhanh ngay lập tức mà không bị lệch tay hay nuốt phím.
- **Yêu cầu chi tiết:**
  - Kế thừa trực tiếp `LatinIME`, `InputLogic`, `KeyboardSwitcher`, `MainKeyboardView` từ **HeliBoard** (AOSP LatinIME).
  - Giữ nguyên bố cục phím chuẩn Gboard: 3 hàng chữ cái QWERTY (10-9-7 phím), phím `Shift`, `Backspace`, `?123`, dấu phẩy `,`, phím Emoji/Sticker nhỏ bên trái `Spacebar` (tùy chọn bật/tắt), `Spacebar`, dấu chấm `.`, phím `Enter`/`Send`/`Search` động theo `EditorInfo.imeOptions`.
  - Hỗ trợ **multi-touch rollover** theo `pointerId` trong `MotionEvent` (cho phép ngón 2 nhấn phím kế tiếp khi ngón 1 chưa kịp nhả).
  - Kích hoạt **key preview popup** và **rung haptic** (`VibrationEffect.EFFECT_CLICK` hoặc `HapticFeedbackConstants.KEYBOARD_TAP`) ngay tại thời điểm `ACTION_DOWN` không chặn Main Thread.
  - Hỗ trợ cử chỉ **trượt trên `Spacebar`** sang trái/phải để di chuyển con trỏ văn bản theo từng ký tự.
  - Hỗ trợ cử chỉ **trượt từ `Backspace` sang trái** để bôi đen và xóa từng từ.
  - Nhấn giữ hàng trên cùng (`Q` đến `P`) để nhập nhanh chữ số `1` đến `0`; hỗ trợ bật/tắt hàng phím số riêng biệt trong Cài đặt (mặc định **tắt** để giữ tỷ lệ hình học sát Gboard).
  - Hỗ trợ nhấn giữ phím để mở popup ký tự phụ và nhấn giữ dấu chấm `.` để mở nhanh dấu câu thường dùng (`!`, `?`, `:`, `;`, `-`, `...`).

### FR-02: Bộ gõ Tiếng Việt Telex chuẩn & VNI (Thuần Kotlin)
- **Mục tiêu:** Gõ Tiếng Việt nhanh, chính xác, không gây xung đột với từ tiếng Anh và hoàn toàn không phụ thuộc NDK Rust/C++.
- **Quy tắc Telex chuẩn (bật mặc định):**
  - Chuyển đổi nguyên âm và phụ âm đặc biệt: `aa -> â`, `aw -> ă`, `ee -> ê`, `oo -> ô`, `ow -> ơ`, `uw -> ư`, `dd -> đ`, phím `w` đứng riêng -> `ư` (trừ khi nằm trong từ tiếng Anh hợp lệ).
  - Dấu thanh (bỏ dấu tự do bất kỳ vị trí nào trong âm tiết): `s` (sắc), `f` (huyền), `r` (hỏi), `x` (ngã), `j` (nặng), `z` (xóa dấu thanh).
  - **Hoàn tác khi gõ lặp (Undo double-tap):** Gõ lặp phím biến đổi sẽ hoàn nguyên về ký tự gốc kèm chữ cái vừa gõ (`aa -> â -> aaa -> aa`, `dd -> đ -> ddd -> dd`, `as -> á -> ass -> as`).
- **Quy tắc VNI (tùy chọn trong Cài đặt, tự động khuyến nghị bật hàng số):**
  - Biến đổi: `6` (mũ: â, ê, ô), `7` (râu: ơ, ư), `8` (trăng: ă), `9` (đ).
  - Dấu thanh: `1` (sắc), `2` (huyền), `3` (hỏi), `4` (ngã), `5` (nặng), `0` (xóa dấu).
- **Quy tắc vị trí dấu thanh (hỗ trợ cấu hình kiểu mới mặc định như Gboard / kiểu cũ như UniKey):**
  - Kiểu mới (mặc định): `hòa`, `thủy`, `khỏe`, `quý`, `gì`.
  - Kiểu cũ (tùy chọn): `hoà`, `thuỷ`, `khoẻ`.
  - Cụm nguyên âm 3 ký tự: `iêu/yêu/uôi/ươi/uya/uây` luôn đặt dấu đúng nguyên âm giữa (`hiểu`, `chuối`, `tươi`, `khuya`).
  - Xử lý đúng phụ âm ghép `gi` và `qu` (trong `gì`, `giá`, `quả`, `quốc`, ký tự `i` sau `g` hoặc `u` sau `q` không được nhận nhầm là nguyên âm mang dấu khi còn nguyên âm khác đứng sau).
- **Bộ lọc từ tiếng Anh (English Word Filter):**
  - Tự động phát hiện cấu trúc không hợp lệ tiếng Việt (phụ âm cuối ngoài `c, ch, m, n, ng, nh, p, t`, hoặc mẫu `f, j, w, z` không tạo dấu hợp lệ, hoặc danh sách từ tiếng Anh phổ biến như `boss`, `class`, `word`, `free`, `pass`, `press`, `review`, `server`, `app`, `ok`, `web`, `view`, `user`) và **khôi phục chuỗi thô** (raw ASCII buffer) thay vì biến dạng chữ.
- **Xử lý phím `Backspace` và con trỏ:**
  - Khi đang trong `composing` buffer: xóa ký tự logic cuối cùng trong chuỗi gốc rồi tái tạo chuỗi có dấu chính xác (ví dụ từ `việt`, nhấn Backspace xóa `t` -> `việ`, nhấn tiếp -> `việ` không mất dấu bất thường).
  - Khi gặp ký tự kết thúc từ (space, enter, dấu câu) hoặc nhấn di chuyển con trỏ: chốt `finishComposingText()` và reset buffer.
  - Không áp dụng biến đổi Telex/VNI trong các ô nhập `TYPE_TEXT_VARIATION_PASSWORD`, `TYPE_TEXT_VARIATION_EMAIL_ADDRESS`, `TYPE_TEXT_VARIATION_URI`, `TYPE_CLASS_NUMBER`.

### FR-03: Thanh Tiện ích Cố định trên Bàn phím (Toolbar 44dp)
- **Mục tiêu:** Cung cấp lối vào nhanh các tính năng kiểu Kibori mà **không** đẩy xô lệch chiều cao hay vị trí hàng phím QWERTY.
- **Cấu trúc:**
  - Chiều cao cố định đúng `44dp` (nằm ở vị trí thanh gợi ý từ có sẵn của HeliBoard).
  - **Chế độ mặc định (khi chưa gõ từ khớp sticker):** Hiển thị các nút icon tối giản cách đều nhau bên trái/phải: `Sticker`, `Emoji`, `Kaomoji`, `Clipboard`, `Quick Phrases`, `Mở App Kmoji / Cài đặt`. Khoảng giữa hiển thị tối đa 3 từ gợi ý từ HeliBoard khi đang gõ chữ.
  - **Chế độ gợi ý Sticker thông minh (khi từ đang gõ khớp tag trong FTS4):**
    - Khi bật tùy chọn *"Gợi ý sticker khi gõ"* (bật mặc định), hệ thống tra cứu từ cuối cùng đang soạn trong `sticker_tags_fts` (debounce `80ms`, chạy hoàn toàn trên `Dispatchers.IO`, tuyệt đối không chặn UI thread).
    - Nếu có kết quả khớp, hiển thị 1-2 ảnh thumbnail nhỏ gọn (`32x32dp`) ngay góc trái thanh toolbar (vẫn giữ chỗ cho từ gợi ý chính và nút đóng nhanh).
    - Nhấn 1 chạm vào thumbnail để gửi sticker qua Pipeline 4 tầng (FR-05).
    - **Chống làm phiền:** Nếu người dùng gõ tiếp ký tự không còn khớp hoặc xóa từ, gợi ý biến mất mượt mà; không hiển thị gợi ý trong ô mật khẩu/email/số.

### FR-04: Ngăn Sticker trên Bàn phím (Sticker Drawer)
- **Kích thước:** Thay thế tạm thời đúng vùng chiều cao của lưới phím QWERTY (giữ nguyên khung IME, không làm giật layout ứng dụng chat phía dưới).
- **Cấu trúc thanh tab dưới cùng (Bottom Pack Bar, cao `44dp`):**
  - Nút quay lại bàn phím chữ (`ABC`).
  - Các tab cố định: **Gần đây (`Recent`)**, **Yêu thích (`Favorites`)**, **Sticker của tôi (`My Stickers`)**.
  - Các tab động: biểu tượng đại diện của từng bộ sticker đã tải về từ Kho hệ thống (theo thứ tự người dùng sắp xếp).
  - Nút `+` dẫn nhanh sang màn hình Kho Sticker hoặc Sticker Maker Studio trong Companion App.
- **Thanh đầu ngăn (cao `44dp`):** Thanh tìm kiếm nhanh theo từ khóa Việt/Anh (mở mini search bar ngay phía trên để gõ lọc sticker trực tiếp qua FTS4) + nút xóa tìm kiếm.
- **Lưới hiển thị:** 4 cột (`GridCells.Fixed(4)`), khoảng cách `8dp`, mỗi ô hình vuông tỷ lệ 1:1 kèm `padding 6dp`, hỗ trợ hiển thị cả nền tối/sáng đảm bảo sticker viền trắng hoặc hình đen đều nổi bật.
- **Tương tác:**
  - **Nhấn 1 chạm:** Gửi sticker lập tức qua Pipeline 4 tầng (FR-05) và ghi nhận vào bảng `recent_stickers` (đẩy lên đầu tab Gần đây, tăng `use_count`).
  - **Nhấn giữ (`Long Press`):** Mở menu nổi gọn trên ô sticker gồm: **Thêm/Bỏ Yêu thích**, **Xem lớn**, **Gửi qua ứng dụng khác (Share Intent)**, và **Xóa** (chỉ hiện với sticker thuộc bộ cá nhân).

### FR-05: Pipeline Gửi Sticker 4 Tầng (4-Tier Delivery Pipeline)
- **Mục tiêu:** Đảm bảo người dùng gửi sticker mượt nhất trên từng ứng dụng chat Android tại Việt Nam mà không gặp lỗi im lặng hay crash.
- **Quy trình thực thi tuần tự khi nhấn gửi 1 sticker:**
  1. **Tầng 1 — Direct `commitContent` (`image/webp` hoặc `image/png`):**
     - Đọc danh sách MIME types mà ô nhập hiện tại chấp nhận qua `EditorInfoCompat.getContentMimeTypes(editorInfo)`.
     - Nếu app đích chấp nhận `image/webp` (hoặc `image/png`), cấp `content://` URI từ `KmojiFileProvider` kèm cờ `INPUT_CONTENT_GRANT_READ_URI_PERMISSION` và gọi `InputConnectionCompat.commitContent(...)`.
     - Nếu trả về `true`: hoàn tất (rung xác nhận nhẹ).
  2. **Tầng 2 — GIF Transcode có Cache (`image/gif`):**
     - Nếu Tầng 1 không hỗ trợ/thất bại **và** app đích chấp nhận `image/gif` (trường hợp điển hình của **Facebook Messenger** và **Instagram DM**):
     - Kiểm tra cache file `.gif` theo SHA-256 hash của sticker trong thư mục `cacheDir/gif_cache/`.
     - Nếu chưa có cache: chuyển đổi sticker Static WebP sang GIF kích thước tối đa `512x512` trên `Dispatchers.IO` (hiển thị vòng xoay nhỏ ngay trên ô sticker trong lúc chuyển).
     - Gọi `commitContent` với `image/gif`. Nếu trả về `true`: hoàn tất.
  3. **Tầng 3 — Clipboard URI Fallback:**
     - Nếu Tầng 1 và Tầng 2 đều không được hỗ trợ hoặc trả về `false` (trường hợp điển hình của **Zalo**, **WhatsApp**, **TikTok** hoặc ô nhập tìm kiếm):
     - Đẩy `FileProvider` URI của ảnh PNG/WebP vào `ClipboardManager` bằng `ClipData.newUri(contentResolver, "Kmoji Sticker", uri)`.
     - Hiện banner gọn ngay trên thanh toolbar (`44dp`, tự ẩn sau 5 giây) với nội dung: `"App này chưa nhận chèn trực tiếp — Đã sao chép để bạn dán"` kèm nút **`Gửi nhanh`** (chuyển sang Tầng 4).
  4. **Tầng 4 — 1-Tap Share Intent:**
     - Khi người dùng bấm nút **`Gửi nhanh`** trên banner (hoặc chọn *Gửi qua app khác* trong menu nhấn giữ):
     - Phát `Intent(Intent.ACTION_SEND)` với `type = "image/png"` (tương thích Zalo/WhatsApp tốt nhất), `EXTRA_STREAM = contentUri`, cờ `FLAG_GRANT_READ_URI_PERMISSION | FLAG_ACTIVITY_NEW_TASK`, nhắm thẳng package hiện tại (`setPackage(targetPackage)` nếu xác định được) hoặc mở chooser hệ thống.
- **Quy tắc bảo vệ cache:** Thư mục `gif_cache` giới hạn tối đa `50 MB`, dọn tự động theo thuật toán LRU khi vượt ngưỡng.

### FR-06: Ngăn Emoji, Kaomoji & Ký tự Đặc biệt
- Tích hợp chuyển đổi mượt giữa 3 tab con: **Emoji** (tận dụng dữ liệu Emoji chuẩn của hệ thống/HeliBoard), **Kaomoji** (5 nhóm: Vui vẻ, Buồn/Khóc, Ngạc nhiên/Bối rối, Yêu thương, Hài hước/Mèo), và **Ký tự trang trí** (trái tim, lấp lánh, mũi tên, dấu phân cách dòng, khung chữ ASCII).
- Dữ liệu seed nạp từ `assets/kaomoji.json` (xem chi tiết tại `docs/assets.md`).
- Nhấn 1 chạm chèn thẳng chuỗi ký tự vào ô nhập thông qua `currentInputConnection.commitText(text, 1)`.
- Lưu nhóm `Gần đây` cho Kaomoji (tối đa 24 mục) để truy cập nhanh.

### FR-07: Clipboard Manager & Mẫu trả lời nhanh (Quick Phrases)
- **Clipboard Manager:**
  - Theo dõi `ClipboardManager.OnPrimaryClipChangedListener` khi dịch vụ IME hoạt động (chỉ lưu nội dung dạng văn bản thuần khi không gắn cờ nhạy cảm).
  - **Bảo mật bắt buộc:** Trên Android 13+ (API 33+), kiểm tra `clipDescription.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE)`; **tuyệt đối bỏ qua** mật khẩu/mã OTP được đánh dấu nhạy cảm.
  - Lưu tối đa **30 mục chưa ghim** (tự xóa mục cũ nhất theo FIFO); không giới hạn số lượng tối đa cho đến 20 mục được **ghim (Pin)**.
  - Chức năng trên từng thẻ: Nhấn 1 chạm để dán, Ghim/Bỏ ghim, Xóa từng mục, Xóa toàn bộ mục chưa ghim.
- **Mẫu trả lời nhanh (Quick Phrases):**
  - Danh sách các đoạn văn bản mẫu người dùng thường dùng (địa chỉ, số điện thoại, lời chào, email, mẫu trả lời công việc).
  - Nạp sẵn 8 mẫu mặc định từ `assets/quick_phrases.json`.
  - Chèn 1 chạm trên bàn phím; thêm/sửa/xóa/sắp xếp trong Companion App.

### FR-08: Kho Sticker Hệ thống (Static Catalog) trong Companion App
- **Nguồn dữ liệu:** Đọc file JSON tĩnh `catalog.json` host miễn phí trên GitHub Pages hoặc Cloudflare R2 (không cần backend server/tài khoản).
- **Tính năng màn hình Kho Sticker:**
  - Hiển thị danh mục (Tất cả, Biểu cảm 3D, Meme Việt Nam, Học tập/Công sở, Dễ thương).
  - Thanh tìm kiếm theo tên bộ hoặc tag.
  - Thẻ bộ sticker hiển thị ảnh bìa, tên, tác giả/giấy phép, số lượng sticker, dung lượng gói (MB) và trạng thái nút (`Tải về` / `Đang tải %` / `Đã tải` / `Cập nhật`).
  - **Màn hình Chi tiết Bộ (Pack Detail):** Xem trước toàn bộ lưới sticker trong bộ trước khi tải; nút `Tải bộ này` tải gói `.zip` hoặc các file WebP nền thông qua `WorkManager` (`PackDownloadWorker`), hỗ trợ tiếp tục khi bật lại mạng và nút `Thử lại` nếu lỗi.
  - Sau khi tải xong: giải nén an toàn (chống lỗi Zip Slip path traversal), kiểm tra checksum SHA-256, ghi vào `filesDir/packs/<pack_id>/`, chèn dữ liệu vào Room + FTS4 và phát tín hiệu cập nhật để bàn phím thấy ngay.
  - Cho phép **Xóa bộ đã tải** để giải phóng dung lượng bộ nhớ máy (tự dọn file vật lý + bản ghi DB + cache GIF liên quan).

### FR-09: Sticker Maker Studio (Static WebP 512x512 kiểu Messenger)
- **Đầu vào:** Chọn ảnh từ thư viện thông qua **Android Photo Picker** (`PickVisualMedia` — không cần xin quyền đọc toàn bộ bộ nhớ trên Android 13+) hoặc chụp ảnh mới từ Camera.
- **Quy trình chỉnh sửa 5 bước liền mạch trên 1 màn hình Canvas trực quan:**
  1. **Thu nhỏ an toàn:** Tự động decode và scale ảnh nguồn về cạnh dài tối đa `1024px` (tránh lỗi `OutOfMemoryError` và giúp ML Kit chạy dưới 1.5 giây). Tự xoay đúng góc EXIF.
  2. **Tách nền AI tự động (ML Kit Subject Segmentation):**
     - Chạy hoàn toàn offline sau lần tải model đầu tiên qua Google Play Services.
     - Trả về foreground alpha mask; nếu thiết bị chưa tải model GMS, hiển thị tiến trình tải ngắn kèm nút chuyển sang chế độ *Cắt thủ công* nếu không có mạng.
  3. **Tinh chỉnh mép bằng cọ (Manual Mask Brush):**
     - 2 chế độ: **Cọ Tẩy** (xóa vùng nền sót) và **Cọ Khôi phục** (lấy lại chi tiết chủ thể bị cắt mất).
     - Thanh trượt chỉnh cỡ cọ (`12px` - `80px`).
     - Hiển thị **kính lúp xem trước (Magnifier)** lệch lên phía trên ngón tay để thao tác chính xác trên màn hình nhỏ.
     - Hỗ trợ phóng to/di chuyển 2 ngón (pinch-to-zoom & pan) và **Undo / Redo tối đa 15 bước**.
  4. **Cắt ảnh (Crop) & Bo viền (Sticker Outline):**
     - Chế độ cắt tự động sát biên chủ thể (auto-trim padding) hoặc cắt khung 1:1 / tự do.
     - Bo viền sticker (thực hiện bằng thuật toán alpha dilation/blur + threshold trên background thread):
       - Thanh trượt **độ dày viền**: `0px` đến `24px` (mặc định `10px`).
       - Chọn màu viền: **Trắng (mặc định)**, Đen, Vàng, Hồng, Xanh dương, Xanh lá, Cam, Tím.
  5. **Chèn chữ (Text Overlay):**
     - Nhập văn bản Tiếng Việt (hỗ trợ đa dòng), chọn 1 trong 4 font mở (`Be Vietnam Pro Bold`, `Baloo 2 ExtraBold`, `Bangers`, `JetBrains Mono Bold`).
     - Chọn màu chữ và bật/tắt viền chữ (`stroke`) tương phản.
     - Hỗ trợ kéo di chuyển, phóng to/thu nhỏ và xoay 2 ngón trực tiếp trên Canvas; hỗ trợ thêm tối đa 3 lớp chữ.
- **Lưu & Đồng bộ tức thời lên bàn phím:**
  - Chọn **bộ sticker cá nhân đích** (mặc định chọn bộ `"Của tôi"` hoặc cho phép bấm tạo bộ mới ngay trong sheet lưu).
  - Nhập **từ khóa gợi ý (tags)** phân cách bởi dấu phẩy (ví dụ: `cười, haha, troll, meme`) để tìm kiếm và auto-suggest khi gõ.
  - Xuất file **Static WebP `512x512` px** (`WEBP_LOSSLESS` chất lượng `90`, nền trong suốt, mục tiêu dung lượng `< 150 KB/sticker`).
  - Ghi vào Room DB + cập nhật FTS4 index + phát thông báo nội bộ (`ContentResolver.notifyChange` hoặc shared DB invalidation tracker). **Bàn phím Kmoji hiển thị ngay sticker mới ở đầu tab `Sticker của tôi` trong dưới 1 giây mà không cần khởi động lại.**

### FR-10: Quản lý Bộ Sticker Cá nhân
- Xem toàn bộ danh sách các bộ đã tải và bộ tự tạo.
- **Tạo bộ cá nhân mới:** Đặt tên (tối đa 40 ký tự), chọn ảnh đại diện bộ (sticker đầu tiên hoặc chọn lại).
- **Sắp xếp thứ tự tab trên bàn phím:** Kéo thả (drag-and-drop) để thay đổi thứ tự các tab bộ sticker xuất hiện ở bottom bar của ngăn Sticker.
- **Ẩn / Hiện bộ trên bàn phím:** Công tắc toggle để tạm ẩn các bộ ít dùng khỏi bàn phím mà không cần xóa dữ liệu.
- **Chỉnh sửa sticker cá nhân:** Sửa danh sách tags tìm kiếm, chuyển sticker sang bộ cá nhân khác, hoặc xóa sticker (xác nhận trước khi xóa).

### FR-11: Onboarding & Tối ưu Riêng cho Redmi / HyperOS
- Luồng 3 bước ngắn gọn khi mở app lần đầu (có thanh tiến trình 1-2-3):
  - **Bước 1 — Bật bàn phím Kmoji:** Nút mở thẳng `Settings.ACTION_INPUT_METHOD_SETTINGS`, tự động phát hiện trạng thái đã bật khi quay lại app.
  - **Bước 2 — Chọn Kmoji làm mặc định:** Nút gọi `InputMethodManager.showInputMethodPicker()`, có ô nhập văn bản thử nghiệm ngay trong màn hình để test gõ Telex và gửi sticker tại chỗ.
  - **Bước 3 — Checklist Tối ưu Redmi / HyperOS** (tự động hiển thị nổi bật khi `Build.MANUFACTURER` là `Xiaomi`, `Redmi`, hoặc `POCO`):
    - Mục 1: **Bật Tự khởi chạy (Autostart)** — nút mở thẳng màn hình cài đặt Autostart (kèm đường dẫn hướng dẫn thủ công dự phòng nếu HyperOS chặn intent sâu).
    - Mục 2: **Tắt hạn chế pin (Battery Saver: No restrictions)** — nút mở thẳng App Info của Kmoji.
    - Mục 3: **Kiểm tra phím mép & cử chỉ Back** — gợi ý tùy chọn chỉnh lề ngang bàn phím (`0dp` - `12dp`) nếu người dùng hay bị cử chỉ vuốt cạnh trái/phải của HyperOS chạm nhầm vào phím `Q/A/P/L`.

### FR-12: Cài đặt Bàn phím & Tùy biến Cơ bản
- Giao diện: Theo hệ thống / Sáng (Light) / Tối (Dark AMOLED).
- Kiểu gõ Tiếng Việt: **Telex chuẩn** (mặc định) / **VNI** / **Tắt (English only)**; chuyển kiểu đặt dấu (Kiểu mới / Kiểu cũ).
- Hình học & Cảm giác chạm: Chiều cao bàn phím (Thấp `90%` / Chuẩn Gboard `100%` / Cao `110%` / Rất cao `120%`), Lề ngang trái-phải (`0dp` - `12dp`), Hàng phím số (Bật/Tắt — mặc định Tắt), Độ mạnh rung khi chạm phím (Tắt / Nhẹ / Vừa / Mạnh).
- Sticker & Tiện ích: Bật/tắt gợi ý sticker theo từ đang gõ, Bật/tắt Clipboard Manager, Quản lý Quick Phrases, Xóa cache GIF tạm (hiển thị dung lượng đang chiếm).
- Thông tin pháp lý: Xem giấy phép GPL-3.0, mã nguồn dự án và ghi công giấy phép các bộ sticker mở (MIT / Apache 2.0 / CC-BY-SA).

---

## 2. Yêu cầu Phi chức năng (Non-Functional Requirements)

| Mã | Nhóm | Tiêu chí đo lường được |
| :--- | :--- | :--- |
| **NFR-01** | **Hiệu năng 120Hz** | Độ trễ từ `ACTION_DOWN` đến frame key preview/phím đổi màu dưới `16ms` trên Redmi Note 13 Pro 5G; tuyệt đối không chạy truy vấn Room DB, đọc file WebP, chuyển đổi GIF hay gọi mạng trên Main Thread. |
| **NFR-02** | **Bộ nhớ (RAM)** | Tiến trình IME giữ PSS dưới `80 MB` khi gõ chữ bình thường và dưới `150 MB` khi mở ngăn Sticker (giải phóng bộ nhớ ảnh không hiển thị qua Coil memory cache giới hạn 20% heap). |
| **NFR-03** | **Dung lượng APK** | APK bản Release (`arm64-v8a` hoặc split ABI) nhỏ hơn `25 MB` (bao gồm 2 bộ sticker nhúng sẵn dưới `2 MB` và ML Kit unbundled `~200 KB`). |
| **NFR-04** | **Quyền riêng tư (Privacy)** | 100% thao tác gõ phím và lưu Clipboard chạy cục bộ trên máy; **không** khai báo quyền internet cho luồng gửi phím; **không** ghi log văn bản người dùng vào Logcat ở bản Release; bỏ qua cờ `EXTRA_IS_SENSITIVE`. |
| **NFR-05** | **Tương thích OS & ROM** | Hỗ trợ `minSdk 24` (Android 7.0) đến `targetSdk 35` (Android 15). Tối ưu đặc biệt cho màn hình 6.67 inch AMOLED 1.5K 120Hz của **Redmi Note 13 Pro 5G** (HyperOS 1/2, cả chế độ 3 nút và cử chỉ toàn màn hình). |
| **NFR-06** | **Độ tin cậy & Ngoại lệ** | Tỉ lệ crash-free session `>= 99.5%`. Xử lý an toàn mọi ngoại lệ: mất mạng khi tải pack, hết dung lượng lưu trữ (`< 50 MB`), thiếu model ML Kit GMS, ảnh nguồn quá lớn/hỏng, gói zip lỗi/Zip Slip, app đích từ chối URI. |
| **NFR-07** | **Khả năng bảo trì** | Tách biệt rõ mã nguồn gốc HeliBoard (`helium314.keyboard`) và phần mở rộng Kmoji (`com.kmoji.keyboard`), chỉ chèn điểm móc nối (hooks) tối thiểu vào nhân HeliBoard để dễ dàng đồng bộ bản vá lỗi từ upstream. |

---

## 3. Luồng Người dùng Chi tiết (User Flows)

### Flow 1: Cài đặt lần đầu & Tối ưu trên Redmi Note 13 Pro 5G
1. Người dùng cài APK Kmoji và mở ứng dụng lần đầu.
2. Màn hình Onboarding Bước 1 hiện ra -> Người dùng bấm **"Bật bàn phím Kmoji"** -> chuyển sang Cài đặt hệ thống -> gạt công tắc Kmoji -> xác nhận cảnh báo chuẩn của Android -> quay lại app.
3. App tự nhận diện Kmoji đã bật, chuyển sang Bước 2 -> Người dùng bấm **"Chọn Kmoji làm bàn phím mặc định"** -> chọn Kmoji trong hộp thoại hệ thống -> gõ thử vào ô text demo (kiểm tra nhanh Telex).
4. App nhận diện `Build.MANUFACTURER` là Xiaomi/Redmi -> chuyển sang Bước 3 (**Checklist HyperOS**). Người dùng bấm mở cài đặt bật **Autostart** và chọn **Tiết kiệm pin: Không hạn chế**, sau đó bấm **"Hoàn tất & Vào Kho Sticker"**.

### Flow 2: Gõ nhanh Tiếng Việt Telex & Gửi Sticker gợi ý trên Messenger
1. Người dùng mở Facebook Messenger, chạm ô nhập tin nhắn.
2. Bàn phím Kmoji hiển thị sát đáy (đã bù động `navigationBars` inset), giữ nguyên chiều cao hàng phím như Gboard và thanh toolbar `44dp`.
3. Người dùng gõ nhanh 2 ngón: `"toi buon ngu qua"`. `VietnameseEngine` chuyển tức thời thành `"tôi buồn ngủ quá"` với độ trễ dưới 16ms.
4. Khi gõ đến `"ngu"` (`"ngủ"`), luồng nền truy vấn FTS4 tìm thấy tag `"ngủ"` sau `80ms` và hiển thị 2 thumbnail sticker nhỏ trên thanh toolbar.
5. Người dùng chạm 1 lần vào thumbnail -> `StickerDeliveryManager` kiểm tra MIME Messenger -> Tầng 1 thử WebP/PNG (nếu bị từ chối tự động sang Tầng 2 GIF có cache) -> gửi thẳng vào khung chat mà không cần rời bàn phím chữ.

### Flow 3: Gửi Sticker trên Zalo (Luồng Fallback Tầng 3 -> Tầng 4)
1. Người dùng mở Zalo, chạm ô nhập tin nhắn -> bấm icon `Sticker` trên toolbar Kmoji.
2. Ngăn Sticker mở trong dưới 150ms ở tab `Gần đây`. Người dùng chạm chọn 1 sticker meme.
3. `StickerDeliveryManager` thấy Zalo không hỗ trợ/từ chối `commitContent` (Tầng 1 & Tầng 2 trả `false`).
4. Hệ thống tự động chạy Tầng 3: sao chép `FileProvider` URI ảnh PNG vào `ClipboardManager` và hiện banner trên toolbar: `"Zalo chưa hỗ trợ chèn trực tiếp — Đã sao chép để dán"` kèm nút **`Gửi nhanh`**.
5. Người dùng có 2 lựa chọn: (a) bấm dán trực tiếp từ gợi ý ảnh của Zalo, hoặc (b) bấm nút **`Gửi nhanh`** để chạy Tầng 4 (`Intent.ACTION_SEND` mở thẳng màn hình chọn gửi ảnh sang đúng cuộc trò chuyện Zalo).

### Flow 4: Duyệt & Tải Bộ Sticker từ Kho Hệ thống
1. Người dùng mở app Kmoji -> tab **Kho Sticker**.
2. Chọn danh mục `"Meme Việt Nam"` -> bấm vào bộ *"Đời sống sinh viên"* để xem trước toàn bộ 20 sticker trong bộ.
3. Bấm **`Tải về (1.8 MB)`** -> `PackDownloadWorker` tải nền file `.zip` -> nút chuyển sang vòng tròn tiến trình `%`.
4. **Trường hợp ngoại lệ mất mạng:** Tiến trình dừng an toàn, hiện thông báo *"Mất kết nối mạng"* kèm nút **`Thử lại`**.
5. Khi tải xong: kiểm tra SHA-256, giải nén an toàn, nạp Room DB + FTS4 -> nút đổi thành **`Đã tải (Mở trên bàn phím)`**. Mở bất kỳ ứng dụng chat nào sẽ thấy ngay tab bộ mới trên thanh bottom bar của bàn phím.

### Flow 5: Tạo Sticker Mới Offline kiểu Messenger & Dùng Ngay
1. Từ app Kmoji (hoặc bấm nút `+` trong ngăn Sticker trên bàn phím), người dùng chọn **Tạo Sticker mới**.
2. Android Photo Picker mở ra -> chọn ảnh chú mèo từ thư viện.
3. Ảnh được thu nhỏ an toàn về cạnh dài tối đa `1024px`. **ML Kit Subject Segmentation** tự động tách nền con mèo trong khoảng 1 giây.
4. Người dùng thấy sót một mảng chăn nhỏ bên tai -> chọn **Cọ Tẩy**, nhìn qua kính lúp phía trên ngón tay để xóa gọn phần thừa (nhỡ tay xóa lẹm thì bấm **Undo**).
5. Chuyển sang tab **Viền** -> kéo thanh độ dày lên `12px`, giữ màu **Trắng**.
6. Chuyển sang tab **Chữ** -> nhập `"Hết pin rồi"`, chọn font `Baloo 2 ExtraBold`, màu chữ vàng viền đen, dùng 2 ngón kéo xuống góc dưới và hơi xoay nghiêng.
7. Bấm **Tiếp tục / Lưu** -> nhập tag `"hết pin, mệt, mèo, ngủ"`, giữ bộ đích là `"Của tôi"` -> bấm **Lưu Sticker**.
8. Hệ thống xuất Static WebP `512x512` (nền trong suốt), lưu DB + FTS4 và phát tín hiệu cập nhật. Người dùng quay lại Messenger, mở ngăn Sticker tab **Sticker của tôi** thấy ngay sticker vừa tạo ở vị trí đầu tiên.

---

## 4. Quy tắc Nghiệp vụ & Xử lý Ngoại lệ Cốt lõi

| Tình huống ngoại lệ | Hành vi bắt buộc của hệ thống |
| :--- | :--- |
| **Gõ mật khẩu / OTP / email** | Tắt bộ gõ Telex/VNI, tắt gợi ý sticker theo từ khóa, tắt ghi nhận Clipboard cho ô nhập nhạy cảm. |
| **Chưa tải xong model ML Kit / Không có mạng lần đầu mở Studio** | Hiển thị hộp thoại rõ trạng thái tải model GMS; cung cấp nút *Chờ tải* hoặc *Cắt thủ công bằng cọ/khung vuông* để người dùng vẫn tạo được sticker. |
| **Thiết bị không có Google Play Services** | Ghi nhận ngoại lệ `UnavailableException`, thông báo rõ tính năng tách nền AI cần Google Play Services trên bản MVP và mở sẵn chế độ cắt thủ công. |
| **Bộ nhớ máy còn dưới `50 MB`** | Chặn thao tác tải pack mới và cảnh báo rõ dung lượng còn thiếu trước khi ghi file để tránh hỏng DB SQLite. |
| **File ảnh nguồn lỗi hoặc không giải mã được** | Bắt ngoại lệ decoder, không crash, hiện thông báo *"Không đọc được ảnh này — vui lòng chọn ảnh JPG/PNG/WebP khác"*. |
| **File `.zip` tải về sai checksum hoặc có đường dẫn độc hại (`../`)** | Từ chối giải nén (Zip Slip guard), xóa file tạm, hiện nút **`Thử lại`**. |
| **HyperOS giết tiến trình bàn phím nền** | Onboarding đã hướng dẫn Autostart + No restrictions; khi người dùng mở lại app, hiển thị thanh cảnh báo nhỏ nếu phát hiện Kmoji không còn là bàn phím mặc định. |
| **Bàn phím bị kéo lệch đáy khi chuyển giữa 3 nút và cử chỉ HyperOS** | Luôn đọc lại `WindowInsetsCompat.Type.navigationBars()` trong `onApplyWindowInsets` và cập nhật lại bottom padding + `setSystemGestureExclusionRects` ngay lập tức. |
