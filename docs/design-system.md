# Hệ thống Thiết kế Giao diện (Design System) — Kmoji

Tài liệu này quy định toàn bộ ngôn ngữ thị giác, bảng mã màu, Typography, thông số hình học phím chuẩn Gboard, danh mục Component UI và trạng thái màn hình cho **Kmoji** (`com.kmoji.keyboard`), tối ưu đặc biệt cho màn hình **AMOLED 6.67 inch 1.5K 120Hz** của **Redmi Note 13 Pro 5G**.

---

## 1. Triết lý Thiết kế

1. **Ergonomics First (Công thái học Gboard):** Khi ở chế độ gõ chữ, bàn phím phải gọn, quen thuộc và có tỷ lệ phím gần như giống hệt Gboard để bảo toàn trí nhớ cơ bắp.
2. **Visual Calm (Tối giản, chống rối mắt):** Tránh hoàn toàn bố cục nhồi nhét quảng cáo, hiệu ứng LED hay quá nhiều icon rối rắm kiểu Coolboard. Mọi thao tác sticker chỉ xuất hiện khi người dùng chủ động mở hoặc khi có gợi ý tối giản trên thanh toolbar 44dp.
3. **AMOLED Native Contrast:** Chế độ tối (Dark Mode) sử dụng nền tối sâu phù hợp màn AMOLED nhưng vẫn giữ độ tách lớp rõ giữa nền khay bàn phím, mặt phím thường và phím chức năng để mắt không mỏi khi gõ nhanh ban đêm.
4. **Material Design 3 đồng nhất:** Toàn bộ Companion App và ngăn Sticker/Emoji/Clipboard dùng chung token màu, bo góc và độ tương phản chuẩn Material 3.

---

## 2. Bảng Mã Màu (Color Palette — Light & Dark Mode)

### 2.1. Màu Bàn phím (IME Tokens)

| Token | Light Mode (Hex) | Dark Mode (Hex) | Mục đích sử dụng |
| :--- | :--- | :--- | :--- |
| `ime.background` | `#EAEEF4` | `#121417` | Nền tổng thể khay bàn phím và khoảng đệm navigation bar |
| `ime.toolbar.surface` | `#EAEEF4` | `#121417` | Nền thanh công cụ 44dp phía trên lưới phím |
| `ime.toolbar.divider` | `#D7DEE8` | `#242830` | Đường phân cách mảnh 1dp giữa toolbar và ngăn sticker (khi mở drawer) |
| `ime.key.normal` | `#FFFFFF` | `#2A2E35` | Mặt phím chữ cái (`A-Z`), phím số và dấu câu cơ bản |
| `ime.key.normal.pressed` | `#DCE3EE` | `#404650` | Trạng thái nhấn xuống (`ACTION_DOWN`) của phím thường |
| `ime.key.functional` | `#D3DBE6` | `#1F2329` | Mặt phím chức năng (`Shift`, `Backspace`, `?123`, `,`, `.`) |
| `ime.key.functional.pressed` | `#BEC8D6` | `#343A43` | Trạng thái nhấn xuống của phím chức năng |
| `ime.key.action` | `#1A73E8` | `#669DF6` | Nền phím `Enter` / `Send` / `Search` (nhấn mạnh hành động chính) |
| `ime.key.action.pressed` | `#1558B0` | `#8AB4F8` | Trạng thái nhấn của phím hành động |
| `ime.key.action.on` | `#FFFFFF` | `#0C213D` | Màu icon bên trong phím `Enter` / `Send` / `Search` |
| `ime.text.primary` | `#1B1F26` | `#F1F3F6` | Nhãn ký tự chính trên mặt phím và chữ trong popup |
| `ime.text.secondary` | `#5F6978` | `#9CA4B0` | Ký tự phụ long-press (số 1-0 trên hàng đầu), gợi ý thứ cấp |
| `ime.popup.background` | `#FFFFFF` | `#383D47` | Nền bong bóng key preview khi chạm phím |
| `ime.accent` | `#1A73E8` | `#8AB4F8` | Tab đang chọn trong ngăn Sticker, viền focus thanh tìm kiếm |
| `ime.accent.container` | `#D2E3FC` | `#1E3A5F` | Nền pill gợi ý sticker, nền trạng thái bật Shift Lock / Pin |

### 2.2. Màu Companion App & Trạng thái Hệ thống (Material 3 Tokens)

| Token | Light Mode (Hex) | Dark Mode (Hex) | Mục đích sử dụng |
| :--- | :--- | :--- | :--- |
| `app.background` | `#F6F8FB` | `#0F1115` | Nền chính các màn hình app |
| `app.surface` | `#FFFFFF` | `#181B21` | Nền card bộ sticker, sheet lưu, bottom bar |
| `app.surface.variant` | `#EDF1F7` | `#232831` | Nền ô sticker xem trước (đủ tương phản cho cả sticker trắng và đen) |
| `app.outline` | `#D4DCE7` | `#2F3642` | Viền mảnh card, divider, ô nhập liệu |
| `app.text.primary` | `#171B22` | `#EEF1F6` | Tiêu đề, tên bộ sticker, nội dung chính |
| `app.text.secondary` | `#5C6675` | `#9AA3B2` | Mô tả phụ, dung lượng pack, nhãn tác giả |
| `status.success` | `#188038` | `#81C995` | Đã tải bộ sticker, hoàn tất bước Onboarding Redmi |
| `status.success.bg` | `#E6F4EA` | `#153220` | Nền badge thành công |
| `status.warning` | `#B06000` | `#FDD663` | Banner fallback Clipboard (Zalo/WhatsApp), cảnh báo HyperOS |
| `status.warning.bg` | `#FEF7E0` | `#332914` | Nền banner cảnh báo |
| `status.error` | `#C5221F` | `#F28B82` | Lỗi tải mạng, lỗi file ảnh, nút xóa |
| `status.error.bg` | `#FCE8E6` | `#3A1B19` | Nền hộp thông báo lỗi |

### 2.3. Bảng 8 Màu Viền Sticker Mặc định (Sticker Maker Studio)

| Tên màu | Mã Hex | Ghi chú |
| :--- | :--- | :--- |
| Trắng (mặc định) | `#FFFFFF` | Nổi bật nhất trên nền chat tối/màu |
| Đen | `#111317` | Phù hợp sticker chủ thể sáng trên nền chat trắng |
| Vàng chanh | `#FFD43B` | Phong cách meme nổi bật |
| Hồng phấn | `#FF7597` | Phong cách dễ thương |
| Xanh dương | `#3B82F6` | Hiện đại, trung tính |
| Xanh lá | `#22C55E` | Tươi sáng |
| Cam | `#F97316` | Năng lượng cao |
| Tím | `#A855F7` | Cá tính |

---

## 3. Hệ thống Typography

### 3.1. Phông chữ Giao diện
- **Bàn phím & App:** `Roboto` (mặc định hệ thống Android — đảm bảo render dấu Tiếng Việt chuẩn xác, siêu nhanh và không tốn thêm dung lượng APK).
- **Font chèn chữ trong Sticker Maker Studio (4 font OFL nhúng trong `res/font/`):**
  1. `Be Vietnam Pro Bold` (tối ưu tuyệt đối dấu Tiếng Việt, hiện đại).
  2. `Baloo 2 ExtraBold` (tròn trịa, vui nhộn, hợp meme/biểu cảm dễ thương).
  3. `Bangers` (kiểu truyện tranh mạnh mẽ, dùng cho caption meme ngắn).
  4. `JetBrains Mono Bold` (kiểu chữ kỹ thuật/sinh viên CNTT).

### 3.2. Thang Kích thước Chữ

| Vai trò | Kích thước | Trọng lượng | Line Height | Áp dụng |
| :--- | :--- | :--- | :--- | :--- |
| Nhãn phím chữ chính (`a-z`) | `22sp` | Regular (`400`) | `24sp` | Mặt phím QWERTY (in hoa `20sp` khi bật Shift) |
| Nhãn phím số / ký hiệu | `19sp` | Regular (`400`) | `22sp` | Hàng số và ngăn `?123` |
| Ký tự phụ góc trên phải phím | `10sp` | Medium (`500`) | `12sp` | Gợi ý nhấn giữ số `1-0` trên hàng phím đầu |
| Nhãn phím chức năng (`?123`, `ABC`) | `14sp` | Medium (`500`) | `16sp` | Phím chuyển lớp, nhãn `Tiếng Việt` trên Spacebar (`12sp`) |
| Key Preview Popup | `32sp` | Regular (`400`) | `36sp` | Chữ hiển thị phóng to trong popup khi chạm phím |
| Toolbar Suggestion / Banner | `13sp` | Medium (`500`) | `16sp` | Từ gợi ý chính tả và banner thông báo fallback |
| Tiêu đề màn hình App (`TitleLarge`) | `20sp` | SemiBold (`600`) | `26sp` | Tiêu đề Kho Sticker, Studio, Quản lý Pack |
| Tiêu đề Card (`TitleMedium`) | `15sp` | SemiBold (`600`) | `20sp` | Tên bộ sticker, tiêu đề bước Onboarding |
| Nội dung thân (`BodyMedium`) | `14sp` | Regular (`400`) | `20sp` | Mô tả hướng dẫn, nội dung thẻ Clipboard |
| Nhãn phụ (`LabelSmall`) | `11sp` | Medium (`500`) | `14sp` | Dung lượng pack, số lượng sticker, chip tag |

---

## 4. Thông số Hình học Bàn phím Chuẩn Gboard & Quy tắc Khoảng cách

Tối ưu cho màn hình dọc chuẩn của **Redmi Note 13 Pro 5G** (chiều rộng logical khoảng `392dp - 411dp`, tỷ lệ 20:9, 120Hz):

### 4.1. Thang Khoảng cách (Spacing Scale)
- Đơn vị lưới cơ sở: `4dp`.
- Các bước chuẩn: `4dp` (khe phím ngang), `6dp` (khe phím dọc / bo góc phím), `8dp` (khoảng cách ô sticker), `12dp` (padding ngang nội bộ), `16dp` (lề màn hình Companion App), `24dp` (khoảng cách giữa các cụm nội dung lớn).

### 4.2. Kích thước Từng Thành phần IME (Mức Chiều cao Chuẩn `100%`)

| Thành phần | Thông số kích thước | Lý do thiết kế |
| :--- | :--- | :--- |
| **Thanh Toolbar cố định** | Cao `44dp`, padding ngang `8dp` | Không bao giờ thay đổi chiều cao khi chuyển chế độ gợi ý -> tránh giật màn hình |
| **Hàng phím QWERTY (4 hàng)** | Cao mỗi hàng `50dp`, khe dọc `7dp` | Tổng 4 hàng = `221dp` (sát chiều cao Gboard mặc định trên máy 6.67 inch) |
| **Khe hở ngang giữa 2 phím** | `4.5dp` (mỗi cạnh phím `2.25dp`) | Vùng chạm (`hitbox`) thực tế vẫn phủ toàn bộ khe giữa qua thuật toán proximity của HeliBoard |
| **Chiều rộng phím chữ thường** | Tự chia đều theo chiều rộng `10` phím ở hàng 1 (~`35dp` - `38dp`) | Khớp trí nhớ cơ bắp Gboard |
| **Bo góc mặt phím** | `6dp` (phím `Spacebar` bo `6dp`, phím `Enter` bo tròn `24dp` hoặc pill đồng bộ) | Phong cách Gboard Material You gọn gàng |
| **Lề ngang trái/phải IME** | Mặc định `3dp` (người dùng chỉnh được `0dp - 12dp` trong Cài đặt) | Giảm xung đột với cử chỉ vuốt Back cạnh màn hình của HyperOS |
| **Chiều cao tổng vùng nhập liệu** | `44dp` (toolbar) + `221dp` (lưới phím) + `navigationBars inset` động | Khi mở ngăn Sticker/Emoji/Clipboard, ngăn thay thế đúng `221dp` + `44dp` (không làm nhảy ô chat phía trên) |
| **Hàng số tùy chọn (khi bật)** | Cao `40dp` nằm ngay dưới thanh toolbar | Khi tắt mặc định, chiều cao khớp hoàn toàn Gboard không có hàng số |
| **Tỷ lệ khung bàn phím khi chỉnh chiều cao** | Thấp `90%` (`45dp/hàng`), Chuẩn `100%` (`50dp/hàng`), Cao `110%` (`55dp/hàng`), Rất cao `120%` (`60dp/hàng`) | Tương thích tay nhỏ/lớn |

### 4.3. Quy tắc Xử lý Vùng Chạm & Cử chỉ Bottom Bar trên Redmi Note 13 Pro 5G
- **Không hardcode bottom padding:** Luôn đọc `WindowInsetsCompat.Type.navigationBars()` để cộng đúng phần khoảng trống thanh điều hướng (0dp khi ẩn indicator, ~16-24dp khi hiện gesture pill, ~48dp khi dùng 3 nút điều hướng).
- **Vùng loại trừ cử chỉ Back (`setSystemGestureExclusionRects`):** Khai báo vùng chữ nhật bao phủ 2 cạnh trái/phải của lưới phím chữ (cao tối đa `200dp` từ cạnh dưới lưới phím lên, tuân thủ giới hạn Android 10+).

---

## 5. Danh mục Component UI Chính

### 5.1. Nhóm Component Bàn phím (IME)
1. **`Key` (Kế thừa HeliBoard View):** Hiển thị nhãn chính, ký tự phụ góc trên phải; đổi màu nền tức thời tại `ACTION_DOWN` và phóng popup.
2. **`KeyPreviewPopup`:** Bong bóng hiển thị chữ phóng to `32sp`, bo góc `8dp`, bóng đổ nhẹ `elevation 4dp`, đặt cao hơn đầu phím `12dp` để không bị ngón cái che khuất.
3. **`KmojiToolbar`:** Thanh cao `44dp` gồm nút mở nhanh `Sticker`, `Emoji`, `Kaomoji`, `Clipboard`, `Quick Phrases`, `Settings`; vùng giữa linh hoạt hiển thị tối đa 3 từ gợi ý hoặc 1-2 `StickerSuggestionChip`.
4. **`StickerSuggestionChip`:** Thumbnail vuông `32x32dp`, nền `ime.accent.container`, bo góc `8dp`, hiệu ứng mờ dần `120ms` khi xuất hiện/biến mất.
5. **`FallbackBanner`:** Thay thế tạm thời thanh toolbar trong 5 giây khi gặp Zalo/WhatsApp; nền `status.warning.bg`, văn bản ngắn gọn 1 dòng + nút pill **`Gửi nhanh`**.
6. **`StickerGridItem`:** Ô vuông 1:1 (trong lưới 4 cột), bo góc `10dp`, hiệu ứng thu nhỏ nhẹ `scale 0.92f` khi nhấn; hiển thị vòng xoay mini nếu đang chuyển đổi GIF ở Tầng 2.
7. **`StickerBottomPackBar`:** Thanh cao `44dp` dưới cùng của ngăn Sticker gồm nút `ABC`, icon `Recent`, `Favorites`, `My Stickers`, ảnh đại diện `28x28dp` của từng bộ đã tải (chỉ báo active bằng viên thuốc nền `ime.accent.container`), và nút `+`.
8. **`ClipboardCard`:** Card nền `app.surface`, bo góc `10dp`, hiển thị tối đa 2 dòng văn bản + icon Ghim + nút Xóa nhanh.
9. **`KaomojiChip`:** Chip nền `app.surface.variant`, bo góc `8dp`, tự động co giãn theo chiều rộng chuỗi ký tự (dùng `FlowRow` hoặc lưới linh hoạt 2-3 cột).

### 5.2. Nhóm Component Companion App (Jetpack Compose)
1. **`CatalogPackCard`:** Card bo góc `16dp`, padding `12dp`, hiển thị lưới xem trước mini `2x2` (4 sticker đại diện), tên bộ, danh mục, số lượng sticker + dung lượng MB, và nút **`Tải về`** / vòng tròn `%` / **`Đã tải`**.
2. **`StudioCanvas`:** Khung chỉnh sửa trung tâm nền họa tiết bàn cờ xám nhạt (`checkerboard` để thấy rõ vùng trong suốt), hỗ trợ cử chỉ đa điểm zoom/pan và hiển thị kính lúp (`Magnifier`) ở chế độ cọ vẽ.
3. **`BrushToolBar`:** Thanh dưới Canvas gồm nút **Tẩy**, **Khôi phục**, **Undo**, **Redo** (hiển thị mờ `alpha 0.38f` khi không còn lịch sử) và thanh trượt **Cỡ cọ** (`12px` - `80px`).
4. **`BorderControlPanel`:** Thanh trượt độ dày viền (`0px` - `24px`, hiện nhãn số chính xác) và dãy 8 vòng tròn chọn màu viền (vòng tròn đang chọn có vòng focus accent bên ngoài).
5. **`TextOverlayEditor`:** Hộp nhập chữ tiếng Việt có chọn 4 font ngang, chọn màu chữ, toggle viền chữ tương phản và tay cầm xoay/phóng ngay trên Canvas.
6. **`RedmiSetupChecklistCard`:** Card nền `status.warning.bg` (khi chưa xong) chuyển sang `status.success.bg` (khi đã xong), hiển thị icon trạng thái dạng văn bản/vector, mô tả ngắn đường dẫn HyperOS và nút mở cài đặt hệ thống.

---

## 6. Đặc tả 4 Trạng thái Màn hình (Screen States)

| Màn hình / Vùng | Loading / Skeleton | Empty State (Rỗng) | Error State (Lỗi) | Offline State (Mất mạng) |
| :--- | :--- | :--- | :--- | :--- |
| **Ngăn Sticker (trên bàn phím)** | 12 ô vuông xám nhạt nhấp nháy nhẹ (`shimmer` dưới 300ms khi đọc DB lần đầu) | Thông báo ngắn + nút hành động: tab *Gần đây* ("Chưa gửi sticker nào"); tab *Yêu thích* ("Nhấn giữ sticker để thêm yêu thích"); tab *Cá nhân* ("Tạo sticker đầu tiên" mở Studio) | Banner gọn 1 dòng: "Không tải được ảnh sticker" kèm nút thử đọc lại | Vẫn hoạt động **100% bình thường** vì toàn bộ sticker đã lưu cục bộ |
| **Tìm kiếm Sticker** | Spinner nhỏ cạnh ô tìm kiếm (sau debounce 80ms) | "Không tìm thấy sticker cho từ khóa '[query]'" kèm gợi ý thử từ khóa ngắn hơn | Thông báo lỗi truy vấn FTS4 và tự reset danh sách | Hoạt động **100% offline** trên FTS4 cục bộ |
| **Kho Sticker Hệ thống (App)** | 4 khung `CatalogPackCard` shimmer | "Không có bộ sticker nào khớp bộ lọc" kèm nút "Xóa bộ lọc" | Card lỗi ở giữa màn hình: mô tả nguyên nhân + nút **`Thử lại`** | Nếu đã có cache JSON cũ: hiển thị danh sách từ cache + banner mảnh "Đang xem ngoại tuyến"; nếu chưa có cache: màn hình Offline + nút **`Thử lại`** |
| **Sticker Maker Studio (App)** | Lớp phủ bán trong suốt kèm thanh tiến trình: "Đang tách nền trên máy..." (khi ML Kit xử lý) | Không có ảnh: màn hình chọn ảnh lớn kèm 2 nút **Chọn từ thư viện** và **Chụp ảnh** | Dialog báo lỗi cụ thể (ảnh hỏng / hết bộ nhớ / chưa có GMS) + nút **Cắt thủ công** hoặc **Chọn ảnh khác** | Chạy **100% offline** khi máy đã tải xong model ML Kit; chỉ cần mạng duy nhất 1 lần nếu GMS chưa có model |
| **Clipboard & Quick Phrases** | Không cần shimmer (dữ liệu nhỏ nạp tức thời) | "Chưa có mục nào được sao chép" / "Thêm câu trả lời nhanh thường dùng" | Ẩn thẻ lỗi, ghi log debug an toàn | Hoạt động **100% offline** |
