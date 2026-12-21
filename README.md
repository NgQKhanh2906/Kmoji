# Kmoji

**Kmoji** (`com.kmoji.keyboard`) là ứng dụng bàn phím Android mã nguồn mở kết hợp tốc độ và cảm giác gõ chuẩn Gboard với hệ sinh thái sticker đa dạng, công cụ tự tạo sticker offline kiểu Messenger và tiện ích trò chuyện gọn gàng (Emoji, Kaomoji, Clipboard, Mẫu trả lời nhanh). Dự án ưu tiên tối ưu trực tiếp cho **Redmi Note 13 Pro 5G** (Android, HyperOS/MIUI, màn hình 6.67 inch AMOLED 120Hz).

---

## 1. Mục tiêu & Vấn đề Giải quyết

Các ứng dụng bàn phím sticker hiện tại (như Kibori/Coolboard) giải quyết tốt nhu cầu gửi meme và cắt sticker nhưng gặp 3 rào cản lớn:
1. **Lệch tay và gõ chậm:** Vị trí/kích thước phím khác Gboard, thiếu xử lý đa điểm chồng ngón (multi-touch rollover) và vùng chạm cứng làm người dùng phải gõ chậm từng chữ cái.
2. **Hạn chế gửi sticker trên app Việt Nam:** Nhiều ứng dụng chat như Zalo và WhatsApp từ chối `commitContent` chuẩn từ bàn phím bên thứ ba.
3. **Chi phí và quyền riêng tư:** Phản hồi người dùng giai đoạn cuối năm cho thấy Coolboard thu phí thuê bao cao, giới hạn tải gói sticker và giao diện rối mắt.

**Kmoji** khắc phục trực tiếp bằng cách fork nhân **HeliBoard** (kế thừa AOSP LatinIME) làm lõi gõ phím tốc độ cao, kết hợp bộ gõ **Telex/VNI thuần Kotlin**, cơ chế gửi sticker **4 tầng**, **Kho Sticker hệ thống mở** (tải về dùng offline) và **Sticker Maker Studio** chạy hoàn toàn trên thiết bị.

---

## 2. Tính năng Chính (MVP vs Phase 2)

| Nhóm tính năng | Phạm vi MVP | Giai đoạn Phase 2 |
| :--- | :--- | :--- |
| **Lõi bàn phím QWERTY** | Nhân HeliBoard (AOSP LatinIME), multi-touch rollover, proximity correction, hình học sát Gboard, trượt Spacebar di chuyển con trỏ, trượt Backspace xóa từ, hàng số bật/tắt | Gõ lướt (glide/swipe typing), chủ đề nền ảnh tự chọn nâng cao |
| **Bộ gõ Tiếng Việt** | Telex chuẩn (bỏ dấu tự do, bỏ qua từ tiếng Anh, hoàn tác gõ lặp) và VNI tùy chọn viết thuần Kotlin | Telex nâng cao kiểu Laban Key (`cc=ch`, `kk=kh`, `nn=ng`...), từ điển gợi ý từ lóng Việt Nam |
| **Thanh tiện ích (Toolbar 44dp)** | Cố định chiều cao không làm lệch lưới phím; chuyển nhanh Sticker, Emoji, Kaomoji, Clipboard, Cài đặt; gợi ý 1-2 sticker theo từ đang gõ | Tùy biến thứ tự nút trên thanh toolbar, tích hợp dịch nhanh trực tiếp |
| **Ngăn Sticker & Tiện ích** | Tab Gần đây, Yêu thích, Sticker cá nhân, Bộ đã tải; tìm kiếm từ khóa Việt/Anh (FTS4); Emoji; Kaomoji/ASCII art; Clipboard Manager (30 mục, ghim, lọc dữ liệu nhạy cảm); Quick Phrases | Đồng bộ thư viện sticker giữa nhiều thiết bị |
| **Pipeline gửi Sticker 4 tầng** | `commitContent` (WebP/PNG) -> chuyển nền sang GIF có cache -> sao chép URI Clipboard kèm banner dán 1 chạm -> `Intent.ACTION_SEND` cho Zalo/WhatsApp | Tích hợp trực tiếp chuẩn WhatsApp Third-Party Sticker Pack `ContentProvider` |
| **Kho Sticker hệ thống** | Static Catalog JSON host miễn phí (GitHub Pages / Cloudflare R2), 2 bộ nhúng sẵn trong APK, tải 1 chạm về máy dùng offline; 100% tài nguyên mở hợp pháp | Cập nhật bộ theo mùa tự động, tìm kiếm trực tuyến phân trang |
| **Sticker Maker Studio** | Static WebP 512x512: chọn ảnh -> tách nền offline ML Kit -> cọ tẩy/khôi phục + kính lúp + Undo/Redo 15 bước -> Crop -> bo viền trắng/8 màu (0-24px) -> chèn chữ (kéo/xoay/phóng) -> lưu thẳng lên bàn phím | Text-to-Sticker, Sticker động (Animated WebP qua `libwebp` NDK), tách nền dự phòng ONNX/MediaPipe cho China ROM không GMS |
| **Tối ưu Redmi / HyperOS** | `WindowInsetsCompat.Type.navigationBars()` động, `setSystemGestureExclusionRects` chống nuốt phím mép, chỉnh lề ngang, Onboarding hướng dẫn bật Autostart & Battery Saver | Kiểm thử và hồ sơ tối ưu riêng cho nhiều dòng Xiaomi/POCO/Samsung khác |

---

## 3. Công nghệ Sử dụng (Tech Stack)

| Thành phần | Công nghệ / Phiên bản khuyến nghị | Mục đích sử dụng |
| :--- | :--- | :--- |
| **Ngôn ngữ chính** | Kotlin 2.0.x (kèm Java/C++ JNI sẵn có của HeliBoard) | Toàn bộ module `com.kmoji.keyboard`, bộ gõ Tiếng Việt, Compose UI |
| **Nền tảng IME** | Fork `Helium314/HeliBoard` (GPL-3.0, AOSP LatinIME) | Engine gõ phím đa điểm, hình học phím chuẩn, từ điển C++ |
| **Android SDK** | `minSdk 24` (Android 7.0), `targetSdk 35`, `compileSdk 35` | Hỗ trợ từ Android 7 đến Android 15 (HyperOS 1/2 trên Redmi Note 13 Pro 5G) |
| **UI Companion App & Drawer** | Jetpack Compose (BOM 2024.12+), Material Design 3 | Màn hình Kho Sticker, Studio tạo sticker, Quản lý Pack, Ngăn kéo Sticker trong IME |
| **Cơ sở dữ liệu cục bộ** | Room 2.6.x + SQLite FTS4 | Lưu Pack, Sticker, Tags tìm kiếm toàn văn, Recent, Favorites, Clipboard, Quick Phrases |
| **Tải & Hiển thị ảnh** | Coil 3 (kèm `coil-gif` và hỗ trợ WebP) | Hiển thị mượt lưới sticker 4 cột trên màn hình 120Hz |
| **Tách nền Offline** | Google ML Kit Subject Segmentation (`play-services-mlkit-subject-segmentation:16.0.0-beta1`) | Tách chủ thể offline ~200 KB APK (dùng GMS trên Redmi Global/VN) |
| **Mạng & Tác vụ nền** | OkHttp 4.12.x, Retrofit 2.11.x (hoặc Ktor Client), Kotlinx Serialization, WorkManager 2.9.x | Tải `catalog.json` tĩnh, tải gói sticker `.zip` / WebP nền có retry |
| **Xử lý đồ họa** | Android `Bitmap` (`ARGB_8888`), `Canvas`, `Paint`, `StaticLayout` | Crop, cọ sửa mask, tạo viền alpha dilation, chèn chữ, xuất Static WebP 512x512 |
| **Kiểm thử** | JUnit 5/4, Truth, Turbine, Espresso / UI Automator | Unit test bộ gõ Telex/VNI, bộ chọn tầng delivery, renderer viền và kiểm thử UI |

---

## 4. Cấu trúc Bộ Tài liệu Đặc tả (`docs/`)

Dự án áp dụng mô hình Spec-Driven gồm 14 tài liệu kỹ thuật đầy đủ:

### Đợt 1 — Định hình Sản phẩm, Giao diện & Cấu trúc Khung
- [`README.md`](README.md): Tổng quan, tính năng, Tech Stack và hướng dẫn khởi chạy nhanh.
- [`docs/product.md`](docs/product.md): Tầm nhìn, chân dung người dùng, USP, phạm vi MVP và chỉ số thành công.
- [`docs/spec.md`](docs/spec.md): Đặc tả `FR-01..FR-12`, `NFR-01..NFR-07`, luồng người dùng và quy tắc nghiệp vụ.
- [`docs/design-system.md`](docs/design-system.md): Mã màu Light/Dark, Typography, thông số hình học phím Gboard, Component và trạng thái màn hình.
- [`docs/assets.md`](docs/assets.md): Icons, fonts, 2 bộ sticker nhúng sẵn hợp pháp, seed catalog, seed kaomoji và quick phrases.
- [`docs/folder-structure.md`](docs/folder-structure.md): Cây thư mục chi tiết toàn bộ dự án fork HeliBoard + module `com.kmoji.keyboard`.

### Đợt 2 — Kiến trúc, Cơ sở dữ liệu & API (Sẽ khởi tạo ở Đợt 2)
- `docs/architecture.md`: Sơ đồ kiến trúc tổng thể, Data Flow, 4-Tier Delivery Pipeline, HyperOS fixes.
- `docs/database.md`: ERD, toàn bộ bảng Room SQLite + FTS4, ràng buộc và chiến lược đánh index.
- `docs/api.md`: Static Catalog JSON endpoints, schema gói sticker, `FileProvider` URI contract, mã lỗi chuẩn.

### Đợt 3 — Quy trình Git, Triển khai & Lộ trình Thực thi (Sẽ khởi tạo ở Đợt 3)
- `docs/git-workflow.md`: Chiến lược phân nhánh, Conventional Commits và quy tắc merge.
- `docs/github-setup.md`: Cấu hình `.env.example`, `.gitignore`, GitHub Actions CI/CD, Issue templates.
- `docs/deploy.md`: Hướng dẫn build APK ký số, cài qua ADB lên Redmi Note 13 Pro 5G và host Static Catalog.
- `docs/roadmap.md`: Các Phase và danh sách Task độc lập (`TASK-01..TASK-NN`) kèm file và tiêu chí nghiệm thu.
- `docs/worklog.md`: Bảng theo dõi tiến độ thực thi khớp 100% với `roadmap.md`.

---

## 5. Hướng dẫn Khởi chạy Nhanh (Dành cho Giai đoạn Triển khai Code)

### Yêu cầu môi trường
- **Android Studio:** Ladybug (2024.2.1) trở lên.
- **JDK:** Phiên bản 17.
- **Android SDK:** API 35 (Android 15), Build-Tools 35.0.0, Platform-Tools (ADB).
- **Android NDK:** Phiên bản theo cấu hình gốc của HeliBoard (chỉ cần khi biên dịch phần thư viện C++ LatinIME JNI từ nguồn).
- **Thiết bị kiểm thử:** **Redmi Note 13 Pro 5G** (ROM Quốc tế/VN có Google Play Services).

### Các bước thiết lập & cài APK thử nghiệm
1. Sao chép kho mã nguồn `Kmoji` (đã fork từ `Helium314/HeliBoard`) và mở bằng Android Studio.
2. Tạo file `local.properties` trỏ đúng `sdk.dir` (và cấu hình biến URL `CATALOG_BASE_URL` theo `.env.example` ở Đợt 3).
3. Chạy kiểm thử đơn vị (khi đã triển khai code):
   ```powershell
   .\gradlew.bat testDebugUnitTest
   ```
4. Biên dịch APK Debug:
   ```powershell
   .\gradlew.bat assembleDebug
   ```
5. Bật chế độ nhà phát triển trên **Redmi Note 13 Pro 5G**:
   - Vào **Cài đặt > Giới thiệu điện thoại**, chạm 7 lần vào **Phiên bản OS** (HyperOS) hoặc **Phiên bản MIUI**.
   - Vào **Cài đặt > Cài đặt bổ sung > Tùy chọn nhà phát triển**, bật **Gỡ lỗi USB** (bật thêm **Cài đặt qua USB** để cài APK trực tiếp).
6. Cài APK sang điện thoại qua cáp USB:
   ```powershell
   adb install -r app\build\outputs\apk\debug\app-debug.apk
   ```
7. Mở ứng dụng **Kmoji** và hoàn tất Checklist 3 bước Onboarding:
   - Bật bàn phím **Kmoji** trong cài đặt ngôn ngữ & nhập liệu.
   - Chọn **Kmoji** làm phương thức nhập mặc định.
   - Vào thông tin ứng dụng Kmoji trên HyperOS, bật **Tự khởi chạy (Autostart)** và đặt **Tiết kiệm pin: Không hạn chế (No restrictions)**.

---

## 6. Giấy phép & Tuân thủ Bản quyền

- **Mã nguồn:** Kế thừa giấy phép **GNU General Public License v3.0 (GPL-3.0)** từ `Helium314/HeliBoard`. Mọi bản phân phối APK công khai bắt buộc cung cấp mã nguồn tương ứng theo đúng điều khoản GPL-3.0.
- **Tài nguyên sticker:** Dự án **tuyệt đối không** thu thập (crawl) hay tái phân phối sticker có bản quyền từ Kibori/Coolboard hoặc các ứng dụng thương mại khác. Toàn bộ sticker mặc định trong APK và Static Catalog chỉ sử dụng tài nguyên mở (Microsoft Fluent Emoji 3D — MIT, Google Noto Emoji — Apache 2.0, OpenMoji — CC-BY-SA 4.0) và tác phẩm tự thiết kế hợp pháp.
- **Quyền riêng tư:** Kmoji hoạt động offline-first cho toàn bộ quá trình gõ phím; **không** gửi dữ liệu phím bấm, mật khẩu hay nội dung tin nhắn ra bên ngoài thiết bị.
