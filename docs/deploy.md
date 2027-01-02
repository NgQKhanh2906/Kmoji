# Chiến lược Triển khai & Kiểm thử Thiết bị Thật (Deployment Guide) — Kmoji

Tài liệu này hướng dẫn từng bước triển khai **hoàn toàn miễn phí** cho sinh viên phát triển độc lập: (A) Host Kho Sticker tĩnh (`catalog-static/`), (B) Tạo keystore & build APK Release tối ưu `< 25 MB`, (C) Cài đặt và đo kiểm trực tiếp bằng ADB trên **Redmi Note 13 Pro 5G**, và (D) Phát hành qua GitHub Releases tuân thủ **MIT License**.

---

## Phần A: Host Static Sticker Catalog Miễn phí

Vì Kmoji MVP không dùng backend server hay tài khoản người dùng, toàn bộ `catalog.json`, `pack.json`, ảnh preview và gói `.zip` được host tĩnh qua HTTPS.

### Chuẩn bị Dữ liệu bằng Script `build_catalog.py`
Mỗi khi thêm hoặc cập nhật bộ sticker trong `catalog-static/packs/`:
1. Đảm bảo mỗi sticker đã được nén sang định dạng **Static WebP `512x512`**, dung lượng `<= 250 KB/ảnh`.
2. Đảm bảo mỗi bộ có file `pack.json` hợp lệ và ảnh bìa `cover.webp`.
3. Chạy script đóng gói (trên máy dev):
   ```powershell
   python catalog-static\scripts\build_catalog.py
   ```
   Script sẽ tạo file `<pack_id>.zip`, tính mã băm `sha256`, kích thước `size_bytes`, tạo `previews/` (`160x160`), và xuất `catalog-static/catalog.json` khớp schema ở `docs/api.md`.

### Phương án 1 (Đang áp dụng): GitHub Pages qua GitHub Actions
- **Chi phí:** Miễn phí `100%`.
- **Thông số hỗ trợ:** HTTPS tự động, `ETag`, nén GZIP, hỗ trợ tốt cho quy mô sinh viên/đồ án (giới hạn dung lượng site mềm 1 GB, đủ chứa hơn 500 bộ sticker).
- **Cấu hình thực tế trên kho chính `NgQKhanh2906/Kmoji`:**
  1. Workflow `.github/workflows/catalog-pages.yml` tự động chạy `build_catalog.py --check` và xuất `catalog-static/catalog.json` cùng `catalog-static/packs/` vào thư mục `/v1/` trên GitHub Pages mỗi khi có thay đổi trên `develop` hoặc `main`.
  2. URL kiểm chứng hoạt động:
     `https://ngqkhanh2906.github.io/Kmoji/v1/catalog.json`
  3. Biến `CATALOG_BASE_URL` trong GitHub Actions Secrets được gán giá trị:
     `https://ngqkhanh2906.github.io/Kmoji/v1/`

### Phương án 2 (Khi cần băng thông lớn, miễn phí egress): Cloudflare R2
- **Chi phí Free Tier:** 10 GB lưu trữ/tháng, miễn phí hoàn toàn băng thông tải ra (zero egress fee), hỗ trợ tốt `Range` requests (`206 Partial Content`) cho resume download.
- **Các bước triển khai:**
  1. Đăng nhập Cloudflare Dashboard -> **R2** -> Tạo bucket tên `kmoji-catalog`.
  2. Bật quyền truy cập đọc công khai (Public Development URL `r2.dev` hoặc gắn custom domain HTTPS).
  3. Upload thư mục `v1/` (`catalog.json` và `packs/`) qua `wrangler` CLI hoặc giao diện web với header:
     - Cho `catalog.json` và `pack.json`: `Cache-Control: public, max-age=300`
     - Cho `*.webp` và `*.zip`: `Cache-Control: public, max-age=2592000, immutable`
  4. Gán URL công khai vào `CATALOG_BASE_URL`.

---

## Phần B: Tạo Keystore & Build APK Release Tối ưu (`< 25 MB`)

### Bước 1: Tạo Keystore ký số (chỉ làm 1 lần duy nhất)
Chạy lệnh sau bằng `keytool` đi kèm JDK 17 (lưu file `.jks` ở thư mục an toàn **ngoài** dự án Git):

```powershell
keytool -genkeypair -v -keystore D:\Keys\kmoji-release.jks -keyalg RSA -keysize 4096 -validity 10000 -alias kmoji_release
```
*Lưu ý an toàn:* Sao lưu file `kmoji-release.jks` và mật khẩu vào trình quản lý mật khẩu; nếu mất keystore sẽ không thể cập nhật đè phiên bản mới cho APK đã cài trên điện thoại.

### Bước 2: Cấu hình Ký số & Tối ưu Dung lượng trong `app/build.gradle.kts`
- Đọc thông tin keystore từ biến môi trường / `local.properties` (không ghi mật khẩu trực tiếp vào file code).
- Thiết lập build type `release`:
  - `isMinifyEnabled = true` (kích hoạt R8 loại bỏ code thừa và gỡ bỏ `Log.d`/`Log.v`).
  - `isShrinkResources = true` (loại bỏ tài nguyên không dùng).
  - Bật `splits { abi { isEnable = true; reset(); include("arm64-v8a", "armeabi-v7a"); isUniversalApk = true } }` — bản `arm64-v8a` dành riêng cho **Redmi Note 13 Pro 5G** giúp giảm đáng kể kích thước APK (mục tiêu `~14 - 18 MB`, dưới trần `25 MB`).

### Bước 3: Lệnh Build APK trên Windows PowerShell
```powershell
# Kiểm tra toàn bộ Unit Test trước khi đóng gói
.\gradlew.bat testDebugUnitTest

# Build APK Debug (phục vụ kiểm thử nhanh)
.\gradlew.bat assembleDebug

# Build APK Release ký sẵn (lấy bản arm64-v8a cho Redmi Note 13 Pro 5G)
.\gradlew.bat assembleRelease
```
Đường dẫn đầu ra:
- Debug: `app\build\outputs\apk\debug\app-debug.apk`
- Release arm64-v8a: `app\build\outputs\apk\release\app-arm64-v8a-release.apk`

---

## Phần C: Cài đặt & Đo kiểm Thực tế qua ADB trên Redmi Note 13 Pro 5G

### Bước 1: Cài đặt Google Platform-Tools (ADB) trên Windows
```powershell
winget install --id Google.PlatformTools -e
```
Mở cửa sổ PowerShell mới và xác nhận:
```powershell
adb version
```

### Bước 2: Bật Quyền trên Redmi Note 13 Pro 5G
1. Vào **Cài đặt > Giới thiệu điện thoại**, chạm 7 lần vào **Phiên bản OS** (HyperOS) hoặc **Phiên bản MIUI**.
2. Vào **Cài đặt > Cài đặt bổ sung > Tùy chọn nhà phát triển**:
   - Bật **Gỡ lỗi USB (USB Debugging)**.
   - Bật **Cài đặt qua USB** (để `adb install` không bị HyperOS chặn).
3. Cắm cáp USB Type-C vào máy tính -> chọn **Cho phép gỡ lỗi USB** trên màn hình điện thoại.

### Bước 3: Xác minh Thông số Máy & Kiểm tra GMS (để đảm bảo ML Kit hoạt động)
```powershell
adb devices -l
adb shell getprop ro.product.model
adb shell getprop ro.build.version.release
adb shell getprop ro.miui.ui.version.name
adb shell getprop ro.build.display.id
adb shell pm list packages com.google.android.gms
```
- Nếu mã hiển thị có hậu tố `MI` / `VN` / `EU` và có gói `package:com.google.android.gms`, Google ML Kit Subject Segmentation sẽ tải model offline bình thường.

### Bước 4: Cài đặt APK & Kích hoạt Nhanh
```powershell
adb install -r app\build\outputs\apk\release\app-arm64-v8a-release.apk
adb shell ime list -a | Select-String "com.kmoji.keyboard"
```
Sau khi cài, mở app **Kmoji** và hoàn tất Onboarding 3 bước (bật **Autostart** và **Battery Saver: No restrictions** trong thông tin ứng dụng HyperOS).

### Bước 5: Bộ Lệnh Đo kiểm Hiệu năng & Debug
```powershell
# Kiểm tra dung lượng RAM (PSS) — mục tiêu < 150 MB khi mở Sticker Drawer
adb shell dumpsys meminfo com.kmoji.keyboard

# Kiểm tra độ mượt khung hình 120Hz (mục tiêu Janky frames < 3%)
adb shell dumpsys gfxinfo com.kmoji.keyboard reset
# (Thao tác cuộn lưới sticker 4 cột và chuyển tab tiện ích liên tục 30 giây trên điện thoại, sau đó chạy:)
adb shell dumpsys gfxinfo com.kmoji.keyboard

# Theo dõi log riêng của Kmoji và lỗi crash
adb logcat -s Kmoji:* AndroidRuntime:E
```

### Checklist Kiểm thử Bắt buộc Trước khi Phát hành
- [ ] Chuyển đổi qua lại 1 chạm giữa **Gboard** và **Bàn phím phụ Kmoji** mượt mà; tìm kiếm FTS4 tiếng Việt có/không dấu, Kaomoji, Clipboard (lọc nội dung nhạy cảm) và Quick Phrases hoạt động ổn định, không ảnh hưởng bộ gõ Gboard.
- [ ] Thử chuyển giữa điều hướng **Cử chỉ toàn màn hình** và **3 nút điều hướng** trên HyperOS: không có thanh đen thừa lệch tọa độ, viền ngang ngăn sticker không bị vuốt nhầm thành Back.
- [ ] Gửi sticker thành công qua đúng tầng: Telegram (Tầng 1), Messenger (Tầng 2 GIF / Tầng 1), Zalo (Tầng 3 Clipboard + Tầng 4 Gửi nhanh), WhatsApp (Tầng 3/4) từ cả bàn phím phụ lẫn Companion App.
- [ ] Tải 1 bộ sticker từ Kho hệ thống khi bật Wi-Fi và tắt Wi-Fi giữa chừng (kiểm tra trạng thái lỗi + nút Thử lại hoạt động đúng).
- [ ] Tạo 1 sticker từ ảnh thật (tách nền ML Kit -> cọ tẩy -> bo viền trắng 12px -> chèn chữ -> lưu) và xác nhận hiện ngay ở đầu tab `Sticker của tôi` dưới 1 giây.
- [ ] Khởi động lại máy Redmi Note 13 Pro 5G để xác nhận HyperOS giữ nguyên cấu hình kích hoạt bàn phím phụ Kmoji, Autostart và Battery Saver (No restrictions).

---

## Phần D: Phát hành qua GitHub Releases (Tuân thủ MIT License)

1. Tạo mã kiểm tra toàn vẹn SHA-256 cho APK Release:
   ```powershell
   Get-FileHash app\build\outputs\apk\release\app-arm64-v8a-release.apk -Algorithm SHA256
   ```
   Lưu kết quả vào file `SHA256SUMS.txt` (workflow `.github/workflows/android-release.yml` tự động sinh file này khi gắn tag `v*`).
2. Gắn tag phát hành trên nhánh `main`:
   ```powershell
   git checkout main
   git tag -a v1.0.0 -m "Release Kmoji v1.0.0 for Android (Redmi HyperOS optimized)"
   git push origin v1.0.0
   ```
3. Kiểm tra GitHub Release tự động tạo từ tag `v1.0.0` gồm:
   - File đính kèm: `app-arm64-v8a-release.apk`, `app-armeabi-v7a-release.apk`, `app-universal-release.apk` và `SHA256SUMS.txt`.
   - Ghi chú rõ: giấy phép **MIT**, liên kết trực tiếp tới commit tag mã nguồn tương ứng, ghi chú ghi công tài nguyên mở (`THIRD_PARTY_NOTICES.md` — MIT / Apache-2.0 / CC0 / CC-BY-SA-4.0) và hướng dẫn bật Autostart/Battery Saver trên Redmi HyperOS.
