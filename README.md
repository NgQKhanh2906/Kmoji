# Kmoji

**Kmoji** (`com.kmoji.keyboard`) là ứng dụng Android mã nguồn mở (**100% Kotlin + Jetpack Compose**) kết hợp **Sticker Maker Studio** tách nền AI offline, **Kho Sticker** tải về dùng ngoại tuyến, **Pipeline gửi sticker 4 tầng** (hỗ trợ cả Zalo, WhatsApp, Messenger, Telegram) và **Bàn phím Sticker & Tiện ích phụ** (`KmojiStickerImeService`) chuyển đổi nhanh với **Gboard**.

Dự án được thiết kế theo hướng **tối giản cho người mới làm app**: không phụ thuộc mã nguồn C++/NDK phức tạp, giữ nguyên Gboard (hoặc bàn phím mặc định) để gõ chữ chuẩn xác, và biên dịch `.apk` hoàn toàn tự động trên **GitHub Actions** (không cần cài Android Studio nặng trên máy cá nhân). Thiết bị kiểm thử mục tiêu là **Redmi Note 13 Pro 5G** (Android, HyperOS/MIUI, 120Hz).

---

## 1. Mục tiêu & Vấn đề Giải quyết

Các ứng dụng bàn phím sticker hiện nay (như Kibori/Coolboard) gặp 3 vấn đề lớn:
1. **Ép thay thế cả bàn phím gõ chữ nhưng gõ kém hơn Gboard:** Tự làm lại lõi gõ QWERTY và bộ gõ Tiếng Việt dễ gây lệch tay, mất chữ khi gõ nhanh 2 ngón và trễ khung hình.
2. **Hạn chế gửi sticker trên app chat phổ biến tại Việt Nam:** Zalo và WhatsApp thường từ chối `commitContent` từ bàn phím bên thứ ba.
3. **Thu phí thuê bao cao & giao diện rối:** Khóa nhiều gói sticker cơ bản sau paywall và chèn nhiều thành phần gây rối mắt.

**Hướng giải quyết của Kmoji (Kiến trúc 100% Kotlin):**
- **Không làm lại bộ gõ chữ:** Bạn vẫn gõ Tiếng Việt/Tiếng Anh hằng ngày bằng **Gboard** với độ mượt 100%. Khi cần gửi meme, bấm nút chuyển nhanh sang **Bàn phím Sticker phụ Kmoji** (hoặc gửi trực tiếp từ app Kmoji).
- **Tạo & quản lý sticker offline trong máy:** Tách nền bằng Google ML Kit Subject Segmentation (~200 KB), cọ sửa nét, bo viền, chèn chữ Tiếng Việt và xuất Static WebP `512x512`.
- **Pipeline gửi sticker 4 tầng:** Xử lý chủ động từ `commitContent` (Telegram) -> chuyển GIF có cache (Messenger) -> chuyển PNG + Clipboard dán 1 chạm -> `Intent.ACTION_SEND` (Zalo, WhatsApp).

---

## 2. Tính năng Chính (MVP vs Phase 2)

| Nhóm tính năng | Phạm vi MVP (Phiên bản 1.0) | Giai đoạn Phase 2 |
| :--- | :--- | :--- |
| **Companion App & Quản lý Pack** | Giao diện Jetpack Compose Material 3 (Light/Dark AMOLED), 2 bộ sticker nhúng sẵn hợp pháp, quản lý bộ cá nhân (tạo/đổi tên/sắp xếp/ẩn hiện/xóa), gửi sticker trực tiếp từ app | Sao lưu/khôi phục bộ sticker cá nhân ra file `.zip` cục bộ |
| **Sticker Maker Studio Offline** | Static WebP `512x512`: chọn ảnh (Photo Picker / Camera) -> tách nền offline ML Kit -> cọ tẩy/khôi phục + kính lúp + Undo/Redo 15 bước -> Crop -> bo viền trắng/8 màu (`0–24px`) -> chèn chữ (kéo/xoay/phóng) -> lưu thẳng lên bàn phím | Text-to-Sticker, Sticker động (Animated WebP), tách nền dự phòng ONNX/MediaPipe cho China ROM không GMS |
| **Kho Sticker hệ thống** | Static Catalog JSON host miễn phí (GitHub Pages / Cloudflare R2), tải 1 chạm về máy dùng offline có kiểm tra SHA-256 và chặn Zip Slip | Cập nhật bộ theo mùa, tìm kiếm trực tuyến phân trang |
| **Bàn phím Sticker & Tiện ích phụ** | `KmojiStickerImeService` thuần Kotlin: tab Gần đây, Yêu thích, Sticker cá nhân, Bộ đã tải; tìm kiếm từ khóa Việt/Anh (Room FTS4); Emoji; Kaomoji/ASCII art; Clipboard Manager (30 mục + 20 ghim, lọc nhạy cảm); Quick Phrases; nút quay lại Gboard 1 chạm | Tùy biến bố cục tab, đồng bộ thư viện giữa nhiều thiết bị |
| **Pipeline gửi Sticker 4 tầng** | `commitContent` (WebP/PNG) -> chuyển GIF có cache LRU `50 MB` -> chuyển PNG (`PngTranscoder`) + Clipboard URI kèm banner dán 1 chạm -> `Intent.ACTION_SEND` cho Zalo/WhatsApp | Tích hợp trực tiếp chuẩn WhatsApp Third-Party Sticker Pack `ContentProvider` |
| **Tối ưu Redmi / HyperOS** | `WindowInsetsCompat.Type.navigationBars()` động, `setSystemGestureExclusionRects`, Onboarding 3 bước hướng dẫn Autostart & Battery Saver | Hồ sơ tối ưu riêng cho nhiều dòng Xiaomi/POCO/Samsung khác |

---

## 3. Công nghệ Sử dụng (Tech Stack)

| Thành phần | Công nghệ / Phiên bản mục tiêu | Mục đích sử dụng |
| :--- | :--- | :--- |
| **Ngôn ngữ chính** | **Kotlin 2.0.x** (100% Kotlin, **không C++, không Rust, không Android NDK**) | Toàn bộ Companion App, Studio, Data Layer và `KmojiStickerImeService` |
| **Android SDK** | `minSdk 24` (Android 7.0), `compileSdk 35`, `targetSdk 35` | Tương thích từ Android 7 đến Android 15 (HyperOS trên Redmi Note 13 Pro 5G) |
| **Giao diện (UI)** | Jetpack Compose (Material Design 3) | Toàn bộ màn hình App và Ngăn kéo Sticker trong `InputMethodService` |
| **DI & Cấu trúc** | DI thủ công (`AppContainer` trong `KmojiApplication`) | Khởi tạo gọn nhẹ, không cần cấu hình Hilt/Dagger |
| **Cơ sở dữ liệu** | Room 2.6.x (SQLite WAL + FTS4) + Jetpack DataStore | Lưu Pack, Sticker, chỉ mục tìm kiếm `stickers_fts`, Recent, Clipboard, Quick Phrases, cài đặt |
| **Tải & Hiển thị ảnh** | Coil 3 (`coil-gif`, hỗ trợ WebP) | Hiển thị mượt lưới sticker 4 cột trên màn hình 120Hz |
| **Tách nền Offline** | Google ML Kit Subject Segmentation (`16.0.0-beta1`) | Tách chủ thể offline ~200 KB APK (dùng GMS trên Redmi Global/VN) |
| **Mạng & Tác vụ nền** | OkHttp 4.12.x + Kotlinx Serialization + WorkManager 2.9.x | Tải `catalog.json` (hỗ trợ `ETag`) và tải gói `.zip` nền có resume + SHA-256 |
| **Xử lý đồ họa** | Android `Bitmap` (`ARGB_8888`), `Canvas`, `Paint`, `StaticLayout` | Cọ sửa mask, bo viền alpha dilation, chèn chữ, xuất WebP `512x512` và transcode PNG/GIF |
| **Build & Phát hành** | **GitHub Actions (Cloud Build)** | Tự động chạy Unit Test, Lint và xuất file `.apk` tải trực tiếp về điện thoại |

---

## 4. Cấu trúc Bộ Tài liệu Đặc tả (`docs/`)

- [`README.md`](README.md): Tổng quan dự án, định hướng 100% Kotlin, Tech Stack và quy trình build APK trên Cloud.
- [`docs/product.md`](docs/product.md): Tầm nhìn, chân dung người dùng, USP, phạm vi MVP/Phase 2 và KPIs.
- [`docs/architecture.md`](docs/architecture.md): Kiến trúc tổng thể 100% Kotlin, vòng đời `KmojiStickerImeService`, Data Flow, bảo mật và tối ưu HyperOS.
- [`docs/folder-structure.md`](docs/folder-structure.md): Cây thư mục dự án Kotlin thuần, phân định trách nhiệm và cấu hình `KmojiFileProvider`.
- [`docs/roadmap.md`](docs/roadmap.md): Lộ trình chi tiết 6 Phase / 36 Task (`TASK-01..TASK-36`) xây dựng từ gốc lên (Hạ tầng & Bảo mật -> Database -> Backend -> Wireframe/Demo -> Frontend -> Hardening & Release) kèm kiểm thử từng bước.
- [`docs/worklog.md`](docs/worklog.md): Bảng theo dõi trạng thái thực thi khớp 100% với `roadmap.md`.
- [`docs/git-workflow.md`](docs/git-workflow.md): Quy trình phân nhánh, Layer Gates, Task Gate 9 bước, Conventional Commits và an toàn bảo mật Git.
- [`docs/github-setup.md`](docs/github-setup.md): Cấu hình `.env.example`, `.gitignore`, GitHub Actions build APK + Security Gate trên Cloud và Issue templates.

*Lưu ý đồng bộ:* Các tài liệu đặc tả chi tiết cấp thấp ([`docs/spec.md`](docs/spec.md), [`docs/design-system.md`](docs/design-system.md), [`docs/assets.md`](docs/assets.md), [`docs/database.md`](docs/database.md), [`docs/api.md`](docs/api.md), [`docs/deploy.md`](docs/deploy.md)) đang giữ từ bản thiết kế trước (có phần mô tả fork HeliBoard/Telex) và sẽ được đồng bộ chi tiết ở lượt cập nhật tiếp theo.

---

## 5. Cách Build & Cài APK Lên Điện thoại (Không Cần Cài Android Studio)

Vì dự án không dùng C++/NDK và dùng **GitHub Actions Cloud Build**, bạn có thể tạo và dùng thử app trên điện thoại Android theo 4 bước gọn nhẹ:

1. **Đẩy thay đổi lên GitHub:** Mỗi khi cập nhật code và push/mở Pull Request vào nhánh `develop` hoặc `main`, workflow `.github/workflows/android-ci.yml` tự động chạy Unit Test, Lint và biên dịch `app-debug.apk`.
2. **Tải file APK về điện thoại:**
   - Mở repo GitHub -> tab **Actions** -> chọn lần chạy mới nhất có dấu xanh -> tải Artifact **`kmoji-debug-apk`** (giải nén lấy file `app-debug.apk`).
   - Hoặc với bản Release (khi gắn tag `v*`), tải trực tiếp file `.apk` trong mục **Releases** ngay trên điện thoại.
3. **Cài đặt lên Android (Redmi Note 13 Pro 5G):**
   - Cài trực tiếp file `app-debug.apk` từ trình quản lý tệp trên điện thoại (cho phép "Cài đặt ứng dụng không rõ nguồn gốc" cho trình duyệt/Trình quản lý tệp).
   - *(Tùy chọn qua USB từ Windows)* Nếu muốn đẩy nhanh bằng cáp, chỉ cần cài gói nhẹ **Android Platform-Tools (`adb`)** (`winget install --id Google.PlatformTools -e`), bật **Gỡ lỗi USB** và **Cài đặt qua USB**, rồi chạy `adb install -r app-debug.apk`.
4. **Hoàn tất Onboarding trên máy:** Bật **Bàn phím Sticker Kmoji** trong cài đặt nhập liệu (không cần đặt làm bàn phím gõ chữ mặc định nếu muốn giữ Gboard), và bật **Tự khởi chạy (Autostart)** + **Tiết kiệm pin: Không hạn chế** trên HyperOS.

---

## 6. Giấy phép & Quyền riêng tư

- **Mã nguồn:** Mã nguồn Kmoji viết mới 100% dự kiến phát hành theo giấy phép **MIT** (khai báo tại `LICENSE` khi khởi tạo code).
- **Tài nguyên sticker:** Tuyệt đối không crawl hay phân phối lại sticker có bản quyền từ Kibori/Coolboard hay app thương mại khác. Chỉ sử dụng tài nguyên mở hợp pháp (Microsoft Fluent Emoji 3D — MIT, Google Noto Emoji — Apache 2.0, OpenMoji — CC-BY-SA 4.0, Kmoji Original — CC0) và ghi công đầy đủ trong `THIRD_PARTY_NOTICES.md`.
- **Quyền riêng tư:** Hoạt động offline-first; không thu thập tin nhắn, mật khẩu hay dữ liệu người dùng ra máy chủ ngoài.
