# Tài liệu Sản phẩm (Product Document) — Kmoji

## 1. Tầm nhìn Sản phẩm (Product Vision)

Trở thành ứng dụng tạo và gửi sticker miễn phí, nhẹ và đáng tin cậy nhất trên Android cho người dùng Việt Nam: **giữ nguyên trải nghiệm gõ chữ hoàn hảo của Gboard, tạo sticker offline gọn như Messenger, gửi được vào mọi app chat Việt Nam (kể cả Zalo/WhatsApp) và tôn trọng quyền riêng tư tuyệt đối**.

---

## 2. Định vị Sản phẩm

Kmoji không cố cạnh tranh trực tiếp với Gboard ở mảng lõi gõ chữ QWERTY/Telex (vốn rất dễ gây lỗi mất chữ khi mới phát triển), mà tập trung giải quyết trọn vẹn 3 nhu cầu thực tế:

| Trụ cột | Tham chiếu tốt nhất | Cách Kmoji thực hiện (100% Kotlin) |
| :--- | :--- | :--- |
| **Gõ chữ hằng ngày** | Gboard (giữ nguyên làm bàn phím chính) | Người dùng tiếp tục gõ chữ bằng Gboard như bình thường; chỉ chạm nút đổi bàn phím khi cần mở ngăn Sticker/Kaomoji/Clipboard của Kmoji rồi tự quay lại Gboard |
| **Sticker Maker Studio** | Messenger Sticker Maker | Tách nền offline ngay trên máy bằng Google ML Kit (~200 KB APK), cọ tẩy/khôi phục có kính lúp, bo viền 8 màu, chèn chữ Tiếng Việt, xuất Static WebP `512x512` |
| **Kho Sticker & Gửi đa app** | Kibori (trước khi thu phí) | Kho sticker mở tải 1 chạm về dùng offline; Pipeline gửi 4 tầng (`commitContent` -> GIF -> PNG/Clipboard -> Share Intent) hoạt động ổn định trên Telegram, Messenger, Zalo, WhatsApp |

---

## 3. Chân dung Người dùng (User Personas)

### Persona 1: Minh Anh — Sinh viên thích nhắn tin nhanh và gửi meme
- **Thiết bị:** Redmi Note 13 Pro 5G (HyperOS, màn hình 6.67 inch 120Hz, ROM Quốc tế/VN).
- **Ứng dụng thường dùng:** Facebook Messenger, Zalo, Telegram, TikTok.
- **Nỗi đau:** Từng cài bàn phím sticker bên thứ ba nhưng phải gỡ sau 1 ngày vì gõ Tiếng Việt bị lệch phím và mất chữ so với Gboard.
- **Nhu cầu với Kmoji:** Không phải đánh đổi cảm giác gõ của Gboard, nhưng vẫn có kho sticker meme Tiếng Việt tìm kiếm nhanh và chuyển qua gửi ngay trong vài giây.

### Persona 2: Hoàng Nam — Người thích chế meme bạn bè & thú cưng
- **Thiết bị:** Điện thoại Android tầm trung có Google Play Services.
- **Ứng dụng thường dùng:** Messenger, nhóm lớp Zalo, Discord.
- **Nỗi đau:** Dùng app tạo sticker rời thì nhiều quảng cáo hoặc thu phí cao; tạo xong khó đưa nhanh sang nhiều app chat khác nhau.
- **Nhu cầu với Kmoji:** Chọn ảnh -> AI tự tách nền offline -> dùng cọ sửa nét -> bo viền + chèn chữ -> lưu một chạm là gửi thẳng sang Zalo/Messenger/WhatsApp hoặc mở qua bàn phím phụ.

### Persona 3: Thu Hà — Người dùng cần Kaomoji, Clipboard & Câu trả lời nhanh
- **Thiết bị:** Redmi / Android 13–15.
- **Nỗi đau:** Các app tiện ích bàn phím hiện nay nhiều quảng cáo, thu phí thuê bao cao và giao diện rối.
- **Nhu cầu với Kmoji:** Giao diện Material Design 3 sạch sẽ, miễn phí, không quảng cáo, có sẵn tab Kaomoji/ASCII art, Clipboard có ghim và Quick Phrases dùng offline.

---

## 4. Giá trị Cốt lõi & Điểm Khác biệt (USP)

1. **Không phá hỏng thói quen gõ Gboard:** Kmoji đóng vai trò Companion App + Bàn phím Sticker/Tiện ích phụ (`KmojiStickerImeService`), chuyển đổi qua lại 1 chạm với Gboard.
2. **Pipeline Gửi Sticker 4 Tầng:** Tự động thích ứng theo app chat: WebP/PNG trực tiếp (Telegram) -> chuyển GIF có cache (Messenger, IG DM) -> chuyển PNG + Clipboard URI dán 1 chạm -> Share Intent trực tiếp (Zalo, WhatsApp). Hỗ trợ gửi cả từ Companion App lẫn từ bàn phím phụ.
3. **Studio Tạo Sticker Offline kiểu Messenger:** Tách nền AI bằng ML Kit ngay trên máy, có cọ tẩy/khôi phục kèm kính lúp, bo viền tùy biến và chèn chữ; lưu xong xuất hiện ngay trên bàn phím dưới 1 giây.
4. **Miễn phí, Minh bạch & Offline-First:** 100% Kotlin gọn nhẹ, không tài khoản, không quảng cáo, không thu thập dữ liệu, không crawl sticker bản quyền.
5. **Tối ưu quy trình tạo sản phẩm cho người mới:** Không dùng C++/Rust/NDK, biên dịch `.apk` trực tiếp bằng GitHub Actions trên Cloud.

---

## 5. Ma trận Phạm vi (MVP vs Phase 2 vs Ngoài Phạm vi)

### Trong phạm vi MVP (Phiên bản 1.0 — Tối ưu cho Android & Redmi Note 13 Pro 5G)
- **Companion App (Jetpack Compose Material 3):**
  - Kho Sticker hệ thống dạng Static Catalog JSON (GitHub Pages / Cloudflare R2), 2 bộ nhúng sẵn hợp pháp, tải về offline 1 chạm (resume, kiểm tra SHA-256, chống Zip Slip).
  - Sticker Maker Studio cho Sticker tĩnh (Static WebP `512x512`): chọn ảnh/Camera, tách nền ML Kit, cọ tẩy/vẽ + kính lúp + Undo/Redo 15 bước, Crop, bo viền trắng/8 màu (`0–24px`), chèn chữ kéo/xoay/phóng, gắn tag, lưu thẳng lên thư viện.
  - Quản lý bộ sticker cá nhân & đã tải (tạo/đổi tên/sắp xếp tab/ẩn hiện/xóa/sửa tag).
  - Chia sẻ sticker trực tiếp từ Companion App sang Zalo, Messenger, WhatsApp, Telegram.
- **Bàn phím Sticker & Tiện ích phụ (`KmojiStickerImeService`):**
  - Ngăn Sticker (Gần đây, Yêu thích, Bộ cá nhân, Bộ đã tải) + Tìm kiếm toàn văn Room FTS4 (tiếng Việt có/không dấu).
  - Ngăn Emoji, Kaomoji / ASCII art, Clipboard Manager (30 mục + 20 mục ghim, lọc `EXTRA_IS_SENSITIVE`) & Quick Phrases.
  - Nút **`Quay lại Gboard`** 1 chạm (kèm tùy chọn tự quay lại bàn phím trước sau khi gửi sticker).
  - Pipeline gửi Sticker 4 tầng (`commitContent` -> GIF -> PNG/Clipboard -> Share Intent).
- **Tối ưu Redmi HyperOS & Cài đặt:**
  - Onboarding 3 bước hướng dẫn bật bàn phím phụ, tối ưu Autostart / Battery Saver `No restrictions`.
  - Cài đặt giao diện Sáng/Tối AMOLED, chiều cao ngăn bàn phím, lề ngang, dọn cache GIF/PNG, màn hình giấy phép & ghi công.

### Hoãn sang Phase 2
- Thêm **bàn phím gõ chữ QWERTY + bộ gõ Tiếng Việt Telex/VNI** (chỉ thực hiện sau khi cốt lõi Sticker & Studio đã chạy ổn định trên máy thật).
- Text-to-Sticker (tạo sticker từ chữ nghệ thuật không cần ảnh).
- Sticker động (Animated WebP / GIF động).
- Chế độ tách nền dự phòng ONNX / MediaPipe cho máy China ROM không có Google Play Services.
- Tích hợp chuẩn WhatsApp Third-Party Sticker Pack (`ContentProvider`) để thêm cả gói sticker vào WhatsApp.
- Sao lưu/khôi phục bộ sticker cá nhân bằng file `.zip` cục bộ.

### Tuyệt đối ngoài phạm vi (Non-Goals / Out-of-Scope)
- Không nhập link Telegram Sticker Pack.
- Không crawl, sao chép hoặc phân phối lại kho sticker có bản quyền của Kibori/Coolboard.
- Không xây dựng hệ thống tài khoản, đăng nhập, mạng xã hội upload công khai hay backend server tốn phí duy trì.
- Không thu thập dữ liệu người dùng hoặc nhúng SDK quảng cáo.

---

## 6. Chỉ số Thành công Đo lường Được (Success Metrics & KPIs)

Đo kiểm trên **Redmi Note 13 Pro 5G** (120Hz, bản Release APK biên dịch từ GitHub Actions):

| Nhóm | Chỉ số (KPI) | Ngưỡng mục tiêu MVP | Phương pháp đo |
| :--- | :--- | :--- | :--- |
| **Tốc độ mở ngăn Sticker** | Từ lúc chuyển sang bàn phím phụ Kmoji đến khi hiển thị lưới sticker | Nhỏ hơn `150ms` (warm), dưới `300ms` (cold) | Log thời gian / kiểm thử thực tế |
| **Độ mượt cuộn** | Tỷ lệ frame bị rớt (jank) khi cuộn lưới sticker 4 cột trên màn 120Hz | Nhỏ hơn `3%` | `adb shell dumpsys gfxinfo` |
| **Hiệu năng tách nền** | Thời gian tách nền ML Kit cho ảnh 1080p đã thu nhỏ tối đa `1024px` | Nhỏ hơn `1.5 giây` (offline sau khi có model) | Log thời gian xử lý Studio |
| **Đồng bộ Sticker mới** | Từ lúc bấm Lưu trong Studio đến lúc sticker xuất hiện ở đầu tab cá nhân | Nhỏ hơn `1.0 giây` | Kiểm thử thực tế trên thiết bị |
| **Độ tương thích gửi** | Tỷ lệ gửi thành công (trực tiếp hoặc fallback dán 1 chạm / Share Intent) trên Telegram, Messenger, Zalo, WhatsApp | `100%` không crash; gửi trực tiếp trên Telegram & Messenger | Ma trận kiểm thử 4 app chat |
| **Tài nguyên hệ thống** | Dung lượng RAM của tiến trình khi mở ngăn Sticker (PSS) | Nhỏ hơn `150 MB` | `adb shell dumpsys meminfo` |
| **Dung lượng cài đặt** | Kích thước APK Release `arm64-v8a` (kèm 2 bộ sticker nhúng sẵn) | Nhỏ hơn `25 MB` (mục tiêu `~15–20 MB`) | Kiểm tra file APK đầu ra trên GitHub Actions |
