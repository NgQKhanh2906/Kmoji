# Cấu hình Kho Lưu trữ GitHub & CI/CD (GitHub Setup) — Kmoji

Tài liệu này cung cấp đầy đủ thiết lập kho lưu trữ GitHub, nội dung chuẩn của `.env.example`, `.gitignore`, 2 workflow GitHub Actions (CI build Android và kiểm định Static Catalog) cùng 2 mẫu Issue cho dự án **Kmoji** (`com.kmoji.keyboard`).

---

## 1. Cấu hình Kho Lưu trữ & Bảo mật GitHub

### 1.1. Thiết lập Nhánh & Quyền
- **Default branch:** `main` (hoặc đặt `develop` làm mặc định trong lúc phát triển MVP và chỉ merge sang `main` mỗi khi chốt Release).
- **Branch Protection Rules (áp dụng cho `main`):**
  - Bật `Require status checks to pass before merging` (chọn check `build-and-test` từ `android-ci.yml`).
  - Bật `Block force pushes` và `Restrict deletions`.
- **GitHub Pages (nếu chọn host Static Catalog miễn phí trên GitHub):**
  - Vào **Settings > Pages > Source**, chọn **GitHub Actions** hoặc nhánh `gh-pages` trỏ nội dung thư mục `catalog-static/`.

### 1.2. Danh sách GitHub Actions Secrets (phục vụ ký Release APK tự động)
Vào **Settings > Secrets and variables > Actions** để khai báo khi chuẩn bị phát hành:

| Tên Secret | Mô tả | Cách tạo / Lấy giá trị |
| :--- | :--- | :--- |
| `CATALOG_BASE_URL` | URL gốc HTTPS của Static Catalog | Ví dụ: `https://<username>.github.io/kmoji-catalog/v1` |
| `KMOJI_KEYSTORE_BASE64` | Nội dung file `kmoji-release.jks` mã hóa Base64 | Chạy `[Convert]::ToBase64String([IO.File]::ReadAllBytes("kmoji-release.jks"))` trên PowerShell |
| `KMOJI_KEYSTORE_PASSWORD` | Mật khẩu mở keystore | Mật khẩu đặt khi tạo bằng `keytool` |
| `KMOJI_KEY_ALIAS` | Tên alias khóa ký APK | Ví dụ: `kmoji_release` |
| `KMOJI_KEY_PASSWORD` | Mật khẩu riêng của alias | Mật khẩu đặt khi tạo bằng `keytool` |

---

## 2. Nội dung Chuẩn File `.env.example`

Sao chép thành `.env` (hoặc nạp vào `local.properties` / biến môi trường hệ thống khi build local). **Không bao giờ commit file `.env` thật.**

```dotenv
# === Static Sticker Catalog ===
# URL goc HTTPS tro toi noi host catalog.json (GitHub Pages hoac Cloudflare R2)
CATALOG_BASE_URL=https://your-username.github.io/kmoji-catalog/v1

# Thoi gian cache mac dinh (phut) truoc khi kiem tra ETag lai
CATALOG_REFRESH_TTL_MINUTES=360

# === Cau hinh Ky so APK Release (de trong khi chi build Debug) ===
KMOJI_KEYSTORE_PATH=path/to/kmoji-release.jks
KMOJI_KEYSTORE_PASSWORD=replace_with_keystore_password
KMOJI_KEY_ALIAS=kmoji_release
KMOJI_KEY_PASSWORD=replace_with_key_password

# === Thong so Phat hanh ===
KMOJI_VERSION_NAME=1.0.0
KMOJI_VERSION_CODE=1
```

---

## 3. Nội dung Chuẩn File `.gitignore`

```gitignore
# Built application files
*.apk
*.aab
*.ap_
*.dex
app/build/
build/
.gradle/
.cxx/
captures/
output-metadata.json

# Local configuration & secrets (NEVER commit)
local.properties
.env
.env.local
*.jks
*.keystore
keystore.properties
google-services.json

# Android Studio / IntelliJ IDEA
.idea/
*.iml
*.iws
*.ipr
.navigation/
.externalNativeBuild/

# NDK / C++ native build outputs
obj/
libs/armeabi-v7a/*.so
libs/arm64-v8a/*.so
libs/x86/*.so
libs/x86_64/*.so

# Python helper outputs (catalog scripts)
__pycache__/
*.py[cod]
.venv/

# Temporary downloads & test artifacts
catalog-static/tmp/
*.zip.part
*.hprof
*.log

# OS generated files
.DS_Store
Thumbs.db
desktop.ini
```

---

## 4. Cấu hình GitHub Actions Workflows

### 4.1. `.github/workflows/android-ci.yml`

Tự động kiểm tra Unit Test, Lint và biên dịch `app-debug.apk` mỗi khi push hoặc mở Pull Request vào `develop` và `main`.

```yaml
name: Kmoji Android CI

on:
  push:
    branches: [develop, main]
  pull_request:
    branches: [develop, main]

concurrency:
  group: android-ci-${{ github.ref }}
  cancel-in-progress: true

jobs:
  build-and-test:
    runs-on: ubuntu-latest
    timeout-minutes: 25

    steps:
      - name: Checkout repository
        uses: actions/checkout@v4

      - name: Set up JDK 17
        uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: "17"

      - name: Set up Gradle Cache
        uses: gradle/actions/setup-gradle@v4

      - name: Grant execute permission for gradlew
        run: chmod +x gradlew

      - name: Run Unit Tests
        env:
          CATALOG_BASE_URL: ${{ secrets.CATALOG_BASE_URL || 'https://example.invalid/v1' }}
        run: ./gradlew testDebugUnitTest --stacktrace

      - name: Run Android Lint
        env:
          CATALOG_BASE_URL: ${{ secrets.CATALOG_BASE_URL || 'https://example.invalid/v1' }}
        run: ./gradlew lintDebug

      - name: Build Debug APK
        env:
          CATALOG_BASE_URL: ${{ secrets.CATALOG_BASE_URL || 'https://example.invalid/v1' }}
        run: ./gradlew assembleDebug

      - name: Upload Debug APK Artifact
        uses: actions/upload-artifact@v4
        with:
          name: kmoji-debug-apk
          path: app/build/outputs/apk/debug/*.apk
          retention-days: 7
```

### 4.2. `.github/workflows/catalog-validate.yml`

Tự động kiểm định cấu trúc `catalog-static/catalog.json`, đối chiếu mã băm `sha256` của từng file `.zip` và giới hạn kích thước mỗi sticker khi cập nhật Kho Sticker hệ thống.

```yaml
name: Validate Static Sticker Catalog

on:
  push:
    paths:
      - "catalog-static/**"
  pull_request:
    paths:
      - "catalog-static/**"

jobs:
  validate-catalog:
    runs-on: ubuntu-latest
    timeout-minutes: 5

    steps:
      - name: Checkout repository
        uses: actions/checkout@v4

      - name: Set up Python 3.12
        uses: actions/setup-python@v5
        with:
          python-version: "3.12"

      - name: Validate catalog schema, sha256, and zip integrity
        run: |
          python3 - << 'EOF'
          import hashlib, json, os, sys, zipfile

          root = "catalog-static"
          catalog_path = os.path.join(root, "catalog.json")
          if not os.path.isfile(catalog_path):
              sys.exit("ERROR: catalog-static/catalog.json not found")

          with open(catalog_path, "r", encoding="utf-8") as f:
              catalog = json.load(f)

          assert catalog.get("schema_version") == 1, "Invalid schema_version"
          packs = catalog.get("packs", [])
          assert len(packs) > 0, "Catalog packs list is empty"

          required_pack_keys = {
              "pack_id", "name", "author", "license", "category",
              "version", "sticker_count", "size_bytes", "sha256",
              "cover_url", "manifest_url", "download_url"
          }
          allowed_licenses = {"MIT", "Apache-2.0", "CC0", "CC-BY-SA-4.0", "CC-BY-4.0"}

          for p in packs:
              missing = required_pack_keys - set(p.keys())
              assert not missing, f"Pack {p.get('pack_id')} missing keys: {missing}"
              assert p["license"] in allowed_licenses, f"Disallowed license: {p['license']}"

              zip_rel = p["download_url"].lstrip("/")
              zip_path = os.path.join(root, zip_rel)
              assert os.path.isfile(zip_path), f"Missing zip file: {zip_path}"

              h = hashlib.sha256()
              with open(zip_path, "rb") as zf:
                  for chunk in iter(lambda: zf.read(65536), b""):
                      h.update(chunk)
              actual_sha = h.hexdigest()
              assert actual_sha == p["sha256"], (
                  f"SHA-256 mismatch for {p['pack_id']}: expected {p['sha256']}, got {actual_sha}"
              )

              with zipfile.ZipFile(zip_path, "r") as z:
                  names = z.namelist()
                  assert "pack.json" in names, f"pack.json missing inside {zip_path}"
                  for name in names:
                      assert not name.startswith("/") and ".." not in name.split("/"), (
                          f"Unsafe ZipSlip entry {name} in {zip_path}"
                      )
                      if name.endswith(".webp"):
                          info = z.getinfo(name)
                          assert info.file_size <= 250 * 1024, (
                              f"Sticker {name} exceeds 250KB ({info.file_size} bytes)"
                          )

          print(f"OK: Validated {len(packs)} packs successfully.")
          EOF
```

---

## 5. Mẫu Issue Templates

### 5.1. `.github/ISSUE_TEMPLATE/bug_report.md`

```markdown
---
name: Báo lỗi (Bug Report)
about: Báo cáo lỗi gõ phím, gửi sticker, tạo sticker hoặc giao diện trên Android
title: "[BUG] "
labels: ["bug"]
---

## Mô tả lỗi ngắn gọn
(Nêu rõ hiện tượng gặp phải và hành vi mong đợi.)

## Thông tin thiết bị (bắt buộc)
- **Mẫu máy:** (ví dụ: Redmi Note 13 Pro 5G)
- **Phiên bản Android / HyperOS / MIUI:** (ví dụ: Android 14 / HyperOS 1.0.x VN)
- **Loại ROM:** Global / VN / EU / CN / Khác
- **Chế độ điều hướng:** Cử chỉ toàn màn hình / 3 nút điều hướng
- **Phiên bản Kmoji APK:** (ví dụ: v1.0.0)
- **Ứng dụng chat xảy ra lỗi (nếu có):** Telegram / Messenger / Zalo / WhatsApp / TikTok / Khác

## Các bước tái hiện lỗi
1. Mở ứng dụng ...
2. Thực hiện thao tác ...
3. Kết quả thực tế: ...

## Log lỗi (`adb logcat`) hoặc ảnh chụp màn hình
(Dán đoạn log liên quan nếu có; xóa nội dung tin nhắn riêng tư trước khi đăng.)
```

### 5.2. `.github/ISSUE_TEMPLATE/pack_request.md`

```markdown
---
name: Đề xuất Bộ Sticker Mở (Pack Request)
about: Đề xuất bổ sung bộ sticker hợp pháp vào Kho Static Catalog của Kmoji
title: "[PACK] "
labels: ["catalog"]
---

## Thông tin bộ sticker đề xuất
- **Tên bộ:**
- **Danh mục:** Biểu cảm 3D / Meme Việt Nam / Đời sống / Dễ thương
- **Số lượng dự kiến:**

## Nguồn gốc & Xác nhận bản quyền (bắt buộc)
- **Liên kết nguồn:**
- **Giấy phép:** MIT / Apache-2.0 / CC0 / CC-BY-SA-4.0 / Tự thiết kế gốc
- **Xác nhận:** Tôi xác nhận bộ sticker này không sao chép hoặc crawl từ Kibori/Coolboard hay bất kỳ ứng dụng thương mại có bản quyền nào.
```
