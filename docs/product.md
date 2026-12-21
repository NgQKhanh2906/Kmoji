# Tài liệu Sản phẩm (Product Document) — Kmoji

## 1. Tầm nhìn Sản phẩm (Product Vision)

Trở thành bàn phím Android miễn phí, nhẹ và đáng tin cậy nhất dành cho người dùng Việt Nam thích gửi sticker và chế meme cá nhân: **gõ nhanh mượt như Gboard, gửi sticker tiện như Kibori, tạo sticker gọn như Messenger và tôn trọng quyền riêng tư tuyệt đối**.

---

## 2. Định vị Sản phẩm

Kmoji không đi theo hướng "bàn phím đồ chơi nhiều hiệu ứng nặng nề" mà định vị ở giao điểm giữa 3 trụ cột:

| Trụ cột | Tham chiếu tốt nhất | Cách Kmoji kế thừa / khắc phục |
| :--- | :--- | :--- |
| **Cảm giác gõ phím** | Gboard & HeliBoard (AOSP LatinIME) | Giữ nguyên hình học phím chuẩn Gboard, xử lý multi-touch rollover theo `pointerId`, proximity correction, thanh toolbar cố định 44dp không đẩy lệch vùng phím QWERTY |
| **Bộ gõ Tiếng Việt** | Gboard & UniKey | Module Telex chuẩn (bỏ dấu tự do, không biến từ tiếng Anh thành chữ có dấu, hoàn tác dấu khi gõ lặp) + VNI tùy chọn viết thuần Kotlin |
| **Sticker & Studio** | Kibori (trước khi thu phí) & Messenger | Kho sticker hệ thống mở tải 1 chạm về máy dùng offline; Sticker Maker Studio tách nền offline ML Kit + bo viền + chèn chữ lưu thẳng lên bàn phím; Pipeline gửi 4 tầng giải quyết cả Zalo/WhatsApp |

---

## 3. Chân dung Người dùng (User Personas)

### Persona 1: Minh Anh — Sinh viên thích gõ nhanh và nhắn tin hằng ngày
- **Thiết bị:** Redmi Note 13 Pro 5G (HyperOS, màn hình 6.67 inch 120Hz, ROM Quốc tế/VN).
- **Ứng dụng thường dùng:** Facebook Messenger, Zalo, Telegram, TikTok.
- **Thói quen:** Gõ 2 ngón cái rất nhanh, vừa gõ Tiếng Việt không dấu/có dấu vừa xen kẽ từ tiếng Anh chuyên ngành CNTT.
- **Nỗi đau:** Từng cài Kibori/Coolboard vì thích gửi meme nhưng chỉ sau 1 ngày phải quay về Gboard do phím bị lệch vị trí, bấm nhanh hay mất chữ hoặc dính phím. Tuy nhiên khi dùng Gboard lại thiếu bộ sticker meme Việt Nam và công cụ cắt ảnh tạo sticker ngay trong máy.
- **Nhu cầu với Kmoji:** Bàn phím bấm phải nhạy và quen tay như Gboard 100%, mở sticker ngay trên thanh công cụ trong 1 chạm, gõ từ `"ngủ"` hay `"ok"` là gợi ý ngay sticker phù hợp.

### Persona 2: Hoàng Nam — Người thích chế meme bạn bè & thú cưng
- **Thiết bị:** Điện thoại Android tầm trung có Google Play Services.
- **Ứng dụng thường dùng:** Messenger, nhóm lớp Zalo, Discord.
- **Thói quen:** Chụp ảnh khoảnh khắc hài hước của bạn bè hoặc mèo cưng, muốn tách nền cắt nhanh, bo viền trắng, thêm câu chú thích ngắn rồi gửi thẳng vào nhóm chat trong vài giây.
- **Nỗi đau:** Dùng app tạo sticker riêng lẻ (như Sticker.ly) thì phải mở nhiều bước xuất gói rườm rà; Coolboard bản mới lại giới hạn số gói và yêu cầu đăng ký thuê bao đắt đỏ.
- **Nhu cầu với Kmoji:** Chọn ảnh -> AI tự tách nền offline -> dùng cọ sửa nhẹ chỗ sót -> bo viền + chèn chữ -> lưu một chạm là xuất hiện ngay trong bàn phím để spam vào nhóm chat.

### Persona 3: Thu Hà — Người dùng cũ của Kibori thất vọng sau khi đổi sang Coolboard
- **Thiết bị:** Redmi / Android 13-14.
- **Thói quen:** Thích gửi kaomoji, ký tự trái tim/lấp lánh, câu trả lời nhanh (số tài khoản, địa chỉ nhận hàng) và sticker đáng yêu.
- **Nỗi đau:** Phiên bản mới đổi tên sang Coolboard thu phí nhiều gói cơ bản, giao diện nhiều tab/quảng cáo gây rối mắt, thiếu nút dọn gói lỗi.
- **Nhu cầu với Kmoji:** Giao diện tối giản sạch sẽ theo phong cách Material Design 3, hoàn toàn miễn phí, không quảng cáo, tải bộ sticker nào dùng offline trọn đời bộ đó và xóa dọn dễ dàng.

---

## 4. Phân tích Bài toán & Điểm đau Thực tế

Từ kết quả khảo sát trực tiếp `kibori.app`, App Store `id6746079579` và tài liệu kỹ thuật Android IME:

1. **Lệch trí nhớ cơ bắp (Muscle Memory Disruption):** Người dùng Android đã quen tỷ lệ hàng phím, khoảng cách ngang/dọc và vị trí phím chức năng của Gboard. Chỉ cần chèn thanh công cụ cao bất thường hoặc đặt dấu câu lệch hàng là nhịp gõ bị phá vỡ.
2. **Mất ký tự khi gõ chồng ngón (Multi-Touch Rollover Failure):** Bàn phím bên thứ ba viết bằng thành phần UI rời rạc (`onClick`) sẽ nuốt phím khi ngón thứ hai chạm trước khi ngón thứ nhất nhả ra.
3. **Độ trễ khung hình khi chạm phím (`ACTION_DOWN` Jank):** Nạp ảnh thumbnail sticker, truy cập SQLite hay gọi IPC rung đồng bộ trên Main Thread gây giật lag rõ rệt trên màn hình 120Hz của Redmi Note 13 Pro 5G.
4. **Rào cản nền tảng tại Việt Nam:** Zalo và WhatsApp hạn chế rất mạnh `commitContent` từ bàn phím bên thứ ba. Một bàn phím chỉ gọi `commitContent` đơn thuần sẽ thất bại khi gửi sticker trên Zalo.
5. **Rào cản hệ điều hành HyperOS/MIUI:** Khoảng đệm thanh điều hướng đáy dễ gây lệch tọa độ chạm; Power Keeper tự giết tiến trình bàn phím nền; tính năng chống chạm mép màn hình làm phím `Q`, `A`, `P`, `L` bị trễ.
6. **Phản ứng tiêu cực với mô hình thu phí:** Người dùng Kibori cũ rời bỏ khi Coolboard khóa tính năng cơ bản sau paywall thuê bao ($2.99/tuần - $34.99 trọn đời) và làm rối giao diện.

---

## 5. Giá trị Cốt lõi & Điểm Khác biệt (USP)

1. **G-Feel Typing Engine:** Kế thừa nhân AOSP LatinIME từ HeliBoard thay vì tự vẽ `Button` đơn giản, đảm bảo độ nhạy, rollover 2 ngón cái và hình học sát Gboard nhất trong các bàn phím tích hợp sticker.
2. **Bộ gõ Tiếng Việt Tự nhiên:** Telex chuẩn (bỏ dấu tự do, không bỏ dấu sai từ tiếng Anh, hoàn tác khi gõ lặp) kèm VNI tùy chọn viết thuần Kotlin tối ưu độ trễ.
3. **Pipeline Gửi Sticker 4 Tầng:** Xử lý chủ động mọi ứng dụng chat phổ biến tại Việt Nam: WebP/PNG trực tiếp (Telegram) -> chuyển GIF có cache (Messenger, Instagram DM) -> Clipboard URI dán 1 chạm -> Share Intent (Zalo, WhatsApp).
4. **Studio Tạo Sticker Offline kiểu Messenger:** Tách nền AI bằng ML Kit ngay trên máy (chỉ thêm ~200 KB vào APK), có cọ tẩy/khôi phục kèm kính lúp, bo viền tùy biến và chèn chữ; lưu xong xuất hiện ngay trên bàn phím dưới 1 giây.
5. **Miễn phí, Minh bạch & Offline-First:** Không tài khoản, không quảng cáo, không crawl tài nguyên vi phạm bản quyền, không ghi log nội dung gõ phím; mã nguồn mở GPL-3.0.

---

## 6. Ma trận Phạm vi (MVP vs Phase 2 vs Ngoài Phạm vi)

### Trong phạm vi MVP (Phiên bản 1.0 — APK ưu tiên Redmi Note 13 Pro 5G)
- Lõi gõ QWERTY từ HeliBoard (hình học chuẩn Gboard, trượt Spacebar/Backspace, bật/tắt hàng số).
- Bộ gõ Tiếng Việt: Telex chuẩn + VNI tùy chọn.
- Thanh Toolbar gọn cố định 44dp + gợi ý 1-2 sticker theo từ đang gõ.
- Ngăn Sticker trên bàn phím (Gần đây, Yêu thích, Bộ cá nhân, Bộ đã tải) + Tìm kiếm toàn văn FTS4.
- Ngăn Emoji, Kaomoji / ASCII art, Clipboard Manager (30 mục, ghim, lọc nhạy cảm) & Mẫu trả lời nhanh.
- Pipeline gửi Sticker 4 tầng (`commitContent` -> GIF -> Clipboard -> Share Intent).
- Kho Sticker hệ thống dạng Static Catalog JSON (GitHub Pages / Cloudflare R2), 2 bộ nhúng sẵn hợp pháp, tải về offline 1 chạm.
- Sticker Maker Studio cho Sticker tĩnh (Static WebP 512x512): chọn ảnh, tách nền ML Kit, cọ tẩy/vẽ + kính lúp + Undo/Redo, Crop, bo viền trắng/8 màu (0-24px), chèn chữ kéo/xoay/phóng, gắn tag, lưu thẳng lên bàn phím.
- Quản lý bộ sticker cá nhân (tạo/đổi tên/sắp xếp tab/ẩn hiện/xóa).
- Onboarding 3 bước có checklist tối ưu riêng cho Redmi / HyperOS (Autostart, Battery Saver No restrictions, chỉnh lề ngang).
- Cài đặt giao diện Sáng/Tối theo hệ thống, chiều cao bàn phím, lề ngang, cường độ rung.

### Hoãn sang Phase 2
- Text-to-Sticker (tạo sticker trực tiếp từ câu chữ nghệ thuật không cần ảnh nền).
- Sticker động (Animated WebP mã hóa bằng `libwebp` NDK và GIF động).
- Gõ lướt (glide/swipe typing).
- Bộ gõ Telex nâng cao (`cc=ch`, `kk=kh`, `nn=ng`, `pp=ph`, `tt=th`, `uu=ươ`) và từ điển tiếng lóng cập nhật.
- Chế độ dự phòng tách nền không phụ thuộc Google Play Services (nhúng ONNX/MediaPipe) cho máy Redmi chạy China ROM.
- Tạo bộ sticker chuẩn WhatsApp Third-Party Sticker Pack (`ContentProvider`) để thêm cả pack vào WhatsApp.
- Sao lưu/khôi phục bộ sticker cá nhân bằng file `.zip` cục bộ.

### Tuyệt đối ngoài phạm vi (Non-Goals / Out-of-Scope)
- Không nhập link Telegram Sticker Pack.
- Không crawl, sao chép hoặc phân phối lại kho sticker có bản quyền của Kibori/Coolboard.
- Không xây dựng hệ thống tài khoản, đăng nhập, mạng xã hội upload sticker công khai hay backend server tốn phí duy trì.
- Không thu thập dữ liệu gõ phím, mật khẩu hoặc phân tích hành vi người dùng qua SDK theo dõi quảng cáo.

---

## 7. Chỉ số Thành công Đo lường Được (Success Metrics & KPIs)

Tất cả chỉ số đo trực tiếp trên **Redmi Note 13 Pro 5G** (120Hz, bản Release/Profileable APK):

| Nhóm | Chỉ số (KPI) | Ngưỡng mục tiêu MVP | Phương pháp đo |
| :--- | :--- | :--- | :--- |
| **Độ nhạy gõ phím** | Thời gian phản hồi chạm-hiển thị (`ACTION_DOWN` đến frame popup/phím) | Nhỏ hơn `16ms` (p95 dưới `25ms`) | Perfetto / FrameTimingMetrics |
| **Độ mượt cuộn** | Tỷ lệ frame bị rớt (jank) khi cuộn lưới sticker 4 cột trên màn 120Hz | Nhỏ hơn `3%` | `dumpsys gfxinfo` |
| **Tốc độ mở ngăn Sticker** | Từ lúc chạm icon Sticker trên toolbar đến khi hiển thị đủ lưới đầu tiên | Nhỏ hơn `150ms` (cold < `300ms`) | Android Macrobenchmark / log thời gian |
| **Hiệu năng tách nền** | Thời gian tách nền ML Kit cho ảnh 1080p đã thu nhỏ tối đa 1024px | Nhỏ hơn `1.5 giây` (offline sau khi có model) | Log thời gian xử lý Studio |
| **Đồng bộ Sticker mới** | Từ lúc bấm Lưu trong Studio đến lúc sticker xuất hiện ở đầu tab cá nhân trên bàn phím | Nhỏ hơn `1.0 giây` | Kiểm thử thực tế trên thiết bị |
| **Độ tương thích gửi** | Tỷ lệ gửi thành công (trực tiếp hoặc fallback dán 1 chạm) trên Telegram, Messenger, Zalo, WhatsApp | `100%` không crash; gửi trực tiếp thành công trên Telegram & Messenger | Ma trận kiểm thử thủ công 4 app |
| **Tài nguyên hệ thống** | Dung lượng RAM của tiến trình IME (PSS) | Nhỏ hơn `80 MB` khi gõ; nhỏ hơn `150 MB` khi mở ngăn Sticker | `adb shell dumpsys meminfo` |
| **Dung lượng cài đặt** | Kích thước APK Universal/arm64-v8a (kèm 2 bộ sticker nhúng sẵn) | Nhỏ hơn `25 MB` (mục tiêu `~18 MB`) | Kiểm tra file APK sau build Release |
