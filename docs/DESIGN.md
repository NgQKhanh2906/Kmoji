# Kmoji Design System — Organic Earthy Pastel

Tài liệu nguồn chân lý thiết kế (Source of Truth) cho bộ nhận diện màu sắc, typography, hình học thành phần và bố cục 6 luồng màn hình của **Kmoji** (`com.kmoji.keyboard`).

---

## 1. Triết lý Thương hiệu và Ranh giới Màu sắc

- **Phong cách chủ đạo:** **Organic Earthy Pastel** — ấm áp, tinh tế, thân thiện, giàu cá tính nhưng nhẹ mắt khi dùng lâu trên Companion App lẫn bàn phím phụ IME.
- **Bảng màu cốt lõi (thuần 100%):** Warm Cream, Warm Espresso, Honey Apricot, Soft Sage, Warm Taupe và Terracotta trầm cho trạng thái cảnh báo/lỗi.
- **Màu sắc bị cấm tuyệt đối trong giao diện hệ thống:**
  - Không dùng Material Blue cũ (`#1A73E8`, `#669DF6`, `#8AB4F8`, `#D2E3FC`).
  - Không pha Coral (`#F25C66`) hay Navy (`#26284A`).
  - Không dùng nền gradient tím-xanh, bóng đen gắt, hoặc emoji thay thế hệ thống icon SVG/Vector Drawable.
- **Ghi chú lộ trình:**
  - **Giai đoạn 1:** Hoàn thiện `docs/DESIGN.md` và bản xem trước tương tác độc lập [kmoji-preview.html](preview/kmoji-preview.html) để duyệt trực quan trên trình duyệt.
  - **Giai đoạn 2:** Đồng bộ 1-1 toàn bộ token sang `Color.kt`, `Type.kt`, Component Kit và 6 luồng Jetpack Compose sau khi Giai đoạn 1 được duyệt.

---

## 2. Hệ thống Token Màu sắc (Light & Dark Warm Espresso AMOLED)

Ánh xạ trực tiếp sang 27 trường hiện có của `KmojiExtendedColors` trong `app/src/main/java/com/kmoji/keyboard/ui/theme/Color.kt` và bổ sung 5 token nhận diện mới (`cardApricot`, `cardSage`, `cardSand`, `heroTaupe`, `caramelAccent`).

| Token | Light Hex | Dark AMOLED Hex | Vai trò sử dụng |
| :--- | :--- | :--- | :--- |
| `appBackground` | `#FAF7F2` | `#141110` | Nền tổng thể Warm Cream / Warm Espresso AMOLED |
| `appSurface` | `#FFFFFF` | `#1F1A18` | Bề mặt thẻ trắng / thẻ Espresso sâu / Bottom sheet |
| `appSurfaceVariant` | `#F3EDE4` | `#2A2320` | Nền nút phụ, ô tìm kiếm phụ, chip chưa chọn |
| `appOutline` | `#E6DDD0` | `#3A312C` | Viền cát mảnh 1–1.5dp cho nút tròn, thẻ, input |
| `appTextPrimary` | `#3D241C` | `#F6EFE6` | Chữ tiêu đề, nội dung chính |
| `appTextSecondary` | `#6F5F55` | `#BEB1A4` | Phụ đề, mô tả, metadata, nhãn phụ |
| `imeAccent` | `#3D241C` | `#F5BC70` | Primary Brand CTA (`Tải về`, `Mở ngay`), vòng active Bottom Bar |
| `imeAccentContainer` | `#FCE8CF` | `#3B2C1B` | Nền vòng tròn icon Apricot trong Settings, nút `+` Studio |
| `imeKeyAction` | `#3D241C` | `#F5BC70` | Nút hành động chính trong IME |
| `imeKeyActionPressed` | `#2B1812` | `#E5A44E` | Trạng thái nhấn của nút hành động chính |
| `imeKeyActionOn` | `#FAF7F2` | `#2A1811` | Chữ/icon đặt trên `imeAccent` / `imeKeyAction` |
| `imeBackground` | `#EFE9DF` | `#161311` | Khay nền bàn phím IME Warm Sand / Espresso AMOLED |
| `imeToolbarSurface` | `#EFE9DF` | `#161311` | Thanh công cụ trên cùng của khay IME |
| `imeToolbarDivider` | `#DFD6C8` | `#2E2723` | Đường phân cách mảnh trong khay IME |
| `imeKeyNormal` | `#FFFFFF` | `#2B2521` | Nền ô sticker / nút thường trong IME |
| `imeKeyNormalPressed` | `#E5DCCE` | `#3E3630` | Trạng thái nhấn ô/nút thường trong IME |
| `imeKeyFunctional` | `#E2D9CC` | `#241F1C` | Nút `"Quay lại Gboard"`, tab phụ IME |
| `imeKeyFunctionalPressed` | `#D3C7B6` | `#352E29` | Trạng thái nhấn nút chức năng IME |
| `imeTextPrimary` | `#3D241C` | `#F6EFE6` | Chữ chính trong bàn phím IME |
| `imeTextSecondary` | `#6A5B51` | `#B9ACA0` | Placeholder và chữ phụ trong bàn phím IME |
| `imePopupBackground` | `#FFFFFF` | `#2F2824` | Nền popup / popover trong bàn phím IME |
| `statusSuccess` | `#3B5E2B` | `#B5D18E` | Chữ/icon trạng thái Đã tải, Sẵn sàng, Checklist đạt |
| `statusSuccessBg` | `#E6F0D8` | `#212C1A` | Nền badge thành công |
| `statusWarning` | `#8C4B12` | `#F7C983` | Chữ/icon ngoại tuyến, `FallbackBanner` |
| `statusWarningBg` | `#FDEBD0` | `#332515` | Nền `FallbackBanner` Zalo và banner ngoại tuyến |
| `statusError` | `#9E3828` | `#F29C89` | Chữ/icon lỗi tải, giới hạn 20 pin (Terracotta trầm) |
| `statusErrorBg` | `#F8E1DC` | `#381E1A` | Nền banner lỗi |
| `cardApricot` (mới) | `#F8CA88` | `#362819` | Thẻ bộ sticker nhóm Ấm, logo squircle `K`, Onboarding Bước 2 |
| `cardSage` (mới) | `#B8D293` | `#212C1B` | Thẻ bộ sticker nhóm Tươi, Header Profile Cài đặt, Onboarding Bước 1 |
| `cardSand` (mới) | `#EFE6D8` | `#2B241F` | Ô sticker nổi bật nền cát ấm |
| `heroTaupe` (mới) | `#6C5D53` | `#2D2623` | Banner trạng thái IME / tiến độ có vòng Apricot |
| `caramelAccent` (mới) | `#9A511D` | `#F5BC70` | Link `"Xem tất cả >"`, icon viền ấm trong nút tròn |

### Bảng màu viền Sticker Studio (`KmojiStickerBorderColors` — giữ nguyên)
`#FFFFFF` (Trắng), `#111317` (Đen), `#FFD43B` (Vàng chanh), `#FF7597` (Hồng phấn), `#3B82F6` (Xanh dương), `#22C55E` (Xanh lá), `#F97316` (Cam), `#A855F7` (Tím).

---

## 3. Kiểm chứng Độ tương phản WCAG 2.1 (25 / 25 cặp đạt AA/AAA)

| Cặp màu | Light / Dark | Tỷ lệ | Đánh giá |
| :--- | :--- | :--- | :--- |
| `#3D241C` trên `#FAF7F2` (`appTextPrimary` / `appBackground`) | Light | `13.39:1` | AAA |
| `#3D241C` trên `#FFFFFF` (`appTextPrimary` / `appSurface`) | Light | `14.31:1` | AAA |
| `#6F5F55` trên `#FAF7F2` (`appTextSecondary` / `appBackground`) | Light | `5.71:1` | AA |
| `#6F5F55` trên `#FFFFFF` (`appTextSecondary` / `appSurface`) | Light | `6.10:1` | AA |
| `#FAF7F2` trên `#3D241C` (`imeKeyActionOn` / `imeAccent`) | Light | `13.39:1` | AAA |
| `#3D241C` trên `#F8CA88` (`appTextPrimary` / `cardApricot`) | Light | `9.40:1` | AAA |
| `#3D241C` trên `#B8D293` (`appTextPrimary` / `cardSage`) | Light | `8.64:1` | AAA |
| `#FAF7F2` trên `#6C5D53` (Chữ sáng / `heroTaupe`) | Light | `5.90:1` | AA |
| `#9A511D` trên `#FAF7F2` (`caramelAccent` / `appBackground`) | Light | `5.51:1` | AA |
| `#3B5E2B` trên `#E6F0D8` (`statusSuccess` / `statusSuccessBg`) | Light | `6.31:1` | AA |
| `#8C4B12` trên `#FDEBD0` (`statusWarning` / `statusWarningBg`) | Light | `5.74:1` | AA |
| `#9E3828` trên `#F8E1DC` (`statusError` / `statusErrorBg`) | Light | `5.51:1` | AA |
| `#3D241C` trên `#EFE9DF` (`imeTextPrimary` / `imeBackground`) | Light | `11.85:1` | AAA |
| `#6A5B51` trên `#EFE9DF` (`imeTextSecondary` / `imeBackground`) | Light | `5.39:1` | AA |
| `#F6EFE6` trên `#141110` (`appTextPrimary` / `appBackground`) | Dark | `16.47:1` | AAA |
| `#F6EFE6` trên `#1F1A18` (`appTextPrimary` / `appSurface`) | Dark | `15.10:1` | AAA |
| `#BEB1A4` trên `#1F1A18` (`appTextSecondary` / `appSurface`) | Dark | `8.21:1` | AAA |
| `#2A1811` trên `#F5BC70` (`imeKeyActionOn` / `imeAccent`) | Dark | `9.95:1` | AAA |
| `#1C2615` trên `#B5D18E` (Chữ tối / `statusSuccess`) | Dark | `9.33:1` | AAA |
| `#F5BC70` trên `#1F1A18` (`imeAccent` / `appSurface`) | Dark | `10.10:1` | AAA |
| `#B5D18E` trên `#212C1A` (`statusSuccess` / `statusSuccessBg`) | Dark | `8.66:1` | AAA |
| `#F7C983` trên `#332515` (`statusWarning` / `statusWarningBg`) | Dark | `9.63:1` | AAA |
| `#F29C89` trên `#381E1A` (`statusError` / `statusErrorBg`) | Dark | `7.23:1` | AAA |
| `#F6EFE6` trên `#161311` (`imeTextPrimary` / `imeBackground`) | Dark | `16.21:1` | AAA |
| `#B9ACA0` trên `#161311` (`imeTextSecondary` / `imeBackground`) | Dark | `8.34:1` | AAA |

---

## 4. Typography, Bo góc, Khoảng cách & Touch Target

- **Display / Brand Font (`KmojiDisplay`):** `Baloo 2 ExtraBold` (`app/src/main/res/font/baloo2_extrabold.ttf`) — dùng cho tên thương hiệu `"Kmoji"`, tiêu đề màn hình chính (`Kho Sticker`, `Bộ của tôi`, `Cài đặt`), tiêu đề thẻ nổi bật, số đếm trên banner.
- **UI Body & Control Font (`KmojiSans`):** `Be Vietnam Pro Bold` (`app/src/main/res/font/be_vietnam_pro_bold.ttf`) kết hợp sans tiếng Việt hệ thống — dùng cho nhãn nút, chip, thẻ metadata, mẫu câu.
- **Font phụ trong Sticker Studio:** `Bangers` (`bangers_regular.ttf`) và `JetBrains Mono` (`jetbrains_mono_bold.ttf`).
- **Thang bo góc (Radius Rhythm):**
  - Thẻ bộ sticker lớn, Hero Banner, Header cong Profile: `22–28dp`.
  - Ô sticker nổi bật pastel: `18dp`.
  - Ô tìm kiếm, nút CTA chính, chip danh mục, thanh Bottom Navigation nổi: `999dp` / `28dp`.
  - Phím tắt nhanh dạng tròn: `54dp` đường kính, viền cát `1.5dp`.
- **Touch Target:** Tối thiểu `48x48dp` cho mọi nút điều khiển trên Companion App, Studio và khay IME.
- **Iconography:** Icon vector nét đồng nhất (`stroke-width: 1.9`, `stroke-linecap: round`, `stroke-linejoin: round`), không dùng emoji hệ thống.

---

## 5. Kiến trúc 6 Luồng Màn hình

1. **`Kho Sticker` (Home Hub lai Ảnh 1 + Ảnh 2):**
   - Header chào mừng: Huy hiệu `K` bo góc nền Apricot `#F8CA88` có gờ đáy `#DC9C4B`, dòng phụ `"Xin chào,"` + `"Kmoji"` (`Baloo 2`), nút pill Apricot `"+ Studio"`, nút tròn Cài đặt `#F3EDE4`.
   - Hero Banner trạng thái IME: Nền Warm Taupe `#6C5D53` bo `22dp`, khiên Apricot trái, trạng thái `"Kmoji IME sẵn sàng! 30 sticker ngoại tuyến"`, vòng tiến độ Apricot phải (`100%`).
   - Hàng 4 phím tắt tròn viền cát `#E6DDD0`: `Tạo mới`, `Bộ của tôi`, `Kaomoji`, `Mẫu câu`.
   - Khu `"Sticker nổi bật"`: Link `"Xem tất cả >"` màu Caramel `#9A511D`; lưới 2x4 sticker thật trong ô vuông bo `18dp` luân phiên `#FDEBD2`, `#E5EED6`, `#F3ECE1`.
   - Tìm kiếm dạng pill + chip danh mục (active: Espresso `#3D241C`) + thẻ bộ sticker lớn bo `22dp` luân phiên nền `cardApricot` và `cardSage`, ribbon số `01..05` góc trên phải, dải 4 sticker xem trước trên nền trắng ấm, nút pill Espresso `"Tải về"` / `"Mở ngay"`.
   - Thanh **Floating Bottom Navigation Bar** bo `28dp`: 3 tab (`Kho Sticker`, `Bộ của tôi`, `Cài đặt`) với vòng tròn đặc Espresso `#3D241C` (Dark: `#F5BC70`) bọc icon active.
2. **`Bộ của tôi` & `Pack Editor`:** Thẻ tóm tắt Sage nhạt + danh sách bộ kiểu Leaderboard Ảnh 2 (avatar tròn pastel, viền Espresso cho bộ đang chọn, công tắc hiển thị IME tông Sage, đổi vị trí lên/xuống, chỉnh tag/chuyển bộ/xóa/chia sẻ).
3. **`Cài đặt` & `Mẫu câu nhanh` (kiểu Profile Ảnh 2):** Header cong nền Soft Sage `#B8D293` (Dark: `#212C1B`) với đồ họa đồi/cây tối giản, huy hiệu tròn Kmoji, `Kmoji v1.0.0`, 2 chỉ số (`30 sticker sẵn`, `1.2 MB cache`), tấm nền trắng ấm bo cong `28dp` bên dưới gồm các dòng cài đặt có vòng tròn icon Apricot `#FCE8CF`.
4. **`Onboarding 3 bước`:** Header bo cong đổi màu pastel theo bước (Sage -> Apricot -> Sage dịu), minh họa SVG cố định `56x56px` căn giữa trong khung `overflow: hidden`, nhãn `"Bước X / 3"`, checklist tối ưu HyperOS Redmi Note 13 Pro 5G, nút pill Espresso.
5. **`Sticker Studio 5 bước`:** Canvas bàn cờ màu cát ấm (`#F1EAE0` / `#FFFFFF`), bảng 8 màu viền, thanh 4 font có padding cuộn đủ rộng (không cắt mép pill `"JetBrains Mono"`), thanh trượt độ dày viền, xem trước văn bản và xuất WebP.
6. **`Bàn phím Phụ IME (Zalo Tầng 3/4)`:** Khay Warm Sand `#EFE9DF` (Dark: `#161311`), nút `"Quay lại Gboard"`, ô tìm FTS4, nút `+` Studio Apricot, 4 tab (`Sticker`, `Kaomoji`, `Clipboard`, `Mẫu câu`), thanh bộ sticker dưới đáy có padding cuộn đầy đủ (không cắt mép pill bộ thứ 5), `FallbackBanner` nền `#FDEBD0` + nút `"Gửi nhanh"` Espresso đếm ngược 5 giây.

---

## 6. Danh mục Đồng bộ Giai đoạn 2 (Android Jetpack Compose)

Chỉ triển khai sau khi người dùng duyệt bản xem trước HTML của Giai đoạn 1:
- Cập nhật `Color.kt`: Thay `LightKmojiExtendedColors` / `DarkKmojiExtendedColors`, thêm 5 token (`cardApricot`, `cardSage`, `cardSand`, `heroTaupe`, `caramelAccent`), cập nhật `KmojiLightColorScheme` / `KmojiDarkColorScheme`.
- Cập nhật `Type.kt`: Dùng `Baloo 2 ExtraBold` cho `headlineMedium`/`titleLarge` và `Be Vietnam Pro Bold` cho `titleMedium`/`labelLarge`.
- Cập nhật `KmojiNavHost.kt` (Floating Bottom Bar), `CatalogScreen.kt` (Home Hub), `CatalogPackCard.kt` (thẻ pastel bo `22dp`), `MyPacksScreen.kt` / `PackEditorScreen.kt`, `SettingsScreen.kt` (Profile Sage Header), `OnboardingScreen.kt`, `StickerStudioScreen.kt`, `StickerDrawerScreen.kt`, `FallbackBannerView.kt`, `StateViews.kt`.
- Cập nhật `ThemeAndComponentsTest.kt` khớp token mới và nối lại `build_preview.py` đọc trực tiếp từ `Color.kt`.
- Chạy xanh `Kmoji Android CI`, `Kmoji Security Gate`, và `Kmoji Release APK` dry-run trên RC PR #50.
