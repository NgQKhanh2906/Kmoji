# Danh mục Tài nguyên Tĩnh & Dữ liệu Mẫu (Assets & Seed Data) — Kmoji

Tài liệu này liệt kê toàn bộ tài nguyên tĩnh (icons, fonts, sticker nhúng sẵn, dữ liệu mẫu Kho Sticker hệ thống, seed Kaomoji, Quick Phrases và minh họa Onboarding) cần chuẩn bị cho **Kmoji**. Toàn bộ tài nguyên sử dụng **giấy phép mở hợp pháp**, tuyệt đối không lấy dữ liệu có bản quyền từ Kibori/Coolboard.

---

## 1. Bộ Biểu tượng Giao diện (UI Icons)

- **Nguồn:** Google Material Symbols Rounded (Apache License 2.0), xuất dạng Android Vector Drawable `.xml` kích thước chuẩn `24x24dp`, `tint` động theo token màu Light/Dark.
- **Danh sách đầy đủ icon cần chuẩn bị (`app/src/main/res/drawable/`):**

| Tên file dự kiến | Nơi sử dụng | Ý nghĩa |
| :--- | :--- | :--- |
| `ic_kmoji_sticker.xml` | Toolbar IME, Bottom nav app | Mở ngăn Sticker |
| `ic_kmoji_emoji.xml` | Toolbar IME, Tab con drawer | Mở ngăn Emoji |
| `ic_kmoji_kaomoji.xml` | Toolbar IME, Tab con drawer | Mở ngăn Kaomoji & ký tự |
| `ic_kmoji_clipboard.xml` | Toolbar IME | Mở Clipboard Manager |
| `ic_kmoji_quick_phrase.xml` | Toolbar IME | Mở Mẫu trả lời nhanh |
| `ic_kmoji_settings.xml` | Toolbar IME, App Bar | Mở Cài đặt Kmoji |
| `ic_kmoji_abc.xml` | Bottom bar ngăn Sticker | Quay lại bàn phím chữ |
| `ic_kmoji_recent.xml` | Tab cố định ngăn Sticker | Sticker gần đây |
| `ic_kmoji_favorite_outline.xml` | Tab & Menu giữ | Chưa yêu thích |
| `ic_kmoji_favorite_filled.xml` | Tab & Menu giữ | Đã yêu thích |
| `ic_kmoji_my_pack.xml` | Tab cố định ngăn Sticker | Sticker cá nhân tự tạo |
| `ic_kmoji_add.xml` | Bottom bar ngăn Sticker, App FAB | Thêm / Tạo mới |
| `ic_kmoji_search.xml` | Thanh tìm kiếm drawer & Kho | Tìm kiếm |
| `ic_kmoji_close.xml` | Nút xóa query, đóng banner | Đóng / Xóa |
| `ic_kmoji_pin.xml` | Thẻ Clipboard | Ghim mục quan trọng |
| `ic_kmoji_delete.xml` | Menu giữ sticker, Quản lý pack | Xóa |
| `ic_kmoji_share.xml` | Banner fallback, Menu giữ | Gửi qua Share Intent (Tầng 4) |
| `ic_kmoji_download.xml` | Card Kho Sticker | Tải bộ sticker |
| `ic_kmoji_check_circle.xml` | Card Kho Sticker, Onboarding | Đã tải / Đã hoàn tất bước |
| `ic_kmoji_brush_erase.xml` | Sticker Maker Studio | Cọ tẩy nền thừa |
| `ic_kmoji_brush_restore.xml` | Sticker Maker Studio | Cọ khôi phục chi tiết |
| `ic_kmoji_crop.xml` | Sticker Maker Studio | Cắt ảnh |
| `ic_kmoji_border.xml` | Sticker Maker Studio | Chỉnh viền sticker |
| `ic_kmoji_text.xml` | Sticker Maker Studio | Chèn chữ |
| `ic_kmoji_undo.xml` | Sticker Maker Studio | Hoàn tác |
| `ic_kmoji_redo.xml` | Sticker Maker Studio | Làm lại |
| `ic_kmoji_drag_handle.xml` | Màn hình Quản lý Pack | Kéo thả sắp xếp thứ tự tab |
| `ic_kmoji_battery.xml` | Checklist HyperOS Redmi | Tối ưu pin không hạn chế |

---

## 2. Phông chữ (Fonts)

| Tên file (`app/src/main/res/font/`) | Font gốc | Giấy phép | Dung lượng ước tính | Nơi sử dụng |
| :--- | :--- | :--- | :--- | :--- |
| *(Hệ thống)* | Roboto | Apache 2.0 | `0 KB` | Toàn bộ mặt phím IME và giao diện app |
| `be_vietnam_pro_bold.ttf` | Be Vietnam Pro Bold | SIL OFL 1.1 | `~115 KB` | Sticker Maker Studio (mặc định, dấu Việt rất đẹp) |
| `baloo2_extrabold.ttf` | Baloo 2 ExtraBold | SIL OFL 1.1 | `~140 KB` | Sticker Maker Studio (chữ tròn vui nhộn) |
| `bangers_regular.ttf` | Bangers | SIL OFL 1.1 | `~75 KB` | Sticker Maker Studio (chữ meme truyện tranh) |
| `jetbrains_mono_bold.ttf` | JetBrains Mono Bold | SIL OFL 1.1 | `~110 KB` | Sticker Maker Studio (phong cách kỹ thuật/IT) |

---

## 3. Bộ Sticker Nhúng sẵn Offline trong APK (`assets/bundled_packs/`)

Nhằm đảm bảo người dùng mở bàn phím dùng được ngay kể cả khi chưa có mạng, APK đóng gói sẵn **2 bộ sticker mở** định dạng **Static WebP `512x512`**, nền trong suốt, tổng dung lượng mục tiêu **dưới `1.8 MB`**.

### 3.1. Bộ 1: `kmoji_fluent_reactions` (16 sticker — Biểu cảm 3D)
- **Nguồn & Giấy phép:** Microsoft Fluent Emoji 3D (MIT License — chuyển đổi sang WebP `512x512`, giữ file `LICENSE_FLUENT.txt` trong APK).
- **Danh sách tệp và từ khóa gợi ý (Việt + Anh):**

| File | Mô tả biểu cảm | Tags (dùng cho FTS4 & gợi ý khi gõ) |
| :--- | :--- | :--- |
| `01_laugh.webp` | Cười ra nước mắt | `cười, haha, hehe, lol, vui, laugh` |
| `02_rofl.webp` | Cười lăn lộn | `cười lăn, hahaha, xỉu, hài, rofl` |
| `03_smile_hearts.webp` | Mắt trái tim yêu thương | `yêu, thương, thích, mê, crush, love` |
| `04_heart_hug.webp` | Ôm trái tim | `iu, tim, thả tim, cảm ơn, heart` |
| `05_cry_loud.webp` | Khóc nức nở | `khóc, buồn, hu hu, tủi thân, cry, sad` |
| `06_sad_pleading.webp` | Mắt long lanh năn nỉ | `năn nỉ, xin, làm ơn, tội, please` |
| `07_angry.webp` | Tức giận đỏ mặt | `giận, tức, bực, cay, angry, mad` |
| `08_shocked.webp` | Há mồm bất ngờ | `sốc, bất ngờ, ủa, trời ơi, omg, shock` |
| `09_thinking.webp` | Chống cằm suy nghĩ | `nghĩ, hmmm, thắc mắc, khó hiểu, think` |
| `10_sleepy.webp` | Ngáp ngủ / buồn ngủ | `ngủ, buồn ngủ, gục, mệt, sleep, zzz` |
| `11_cool.webp` | Đeo kính râm ngầu | `ngầu, chất, đỉnh, vip, cool` |
| `12_thumbs_up.webp` | Giơ ngón cái đồng ý | `ok, oke, đồng ý, duyệt, chuẩn, like` |
| `13_clap.webp` | Vỗ tay khen ngợi | `vỗ tay, giỏi, xuất sắc, tuyệt, clap` |
| `14_mind_blown.webp` | Nổ não | `nổ não, lag, lú, hết cứu, mindblown` |
| `15_party.webp` | Thổi kèn chúc mừng | `chúc mừng, vui quá, quẩy, party, yay` |
| `16_sweat.webp` | Cười trừ đổ mồ hôi | `hơi quê, ngại, cười trừ, á, oof, sweat` |

### 3.2. Bộ 2: `kmoji_vn_daily` (14 sticker — Biểu cảm Đời sống Việt Nam)
- **Nguồn & Giấy phép:** Bộ sticker chữ/biểu cảm minh họa tối giản tự thiết kế cho Kmoji (CC0 / MIT, không chứa tài nguyên của bên thứ ba).
- **Danh sách tệp và từ khóa gợi ý:**

| File | Nội dung / Biểu cảm | Tags |
| :--- | :--- | :--- |
| `01_ok_la.webp` | Chữ cách điệu "Ok la" + viền trắng | `ok, okla, được, duyệt, chốt` |
| `02_chiu_luon.webp` | Biểu cảm bất lực "Chịu luôn" | `chịu, bó tay, hết nói, bất lực` |
| `03_het_cuu.webp` | Biểu cảm meme "Hết cứu" | `hết cứu, toang, xong, chịu` |
| `04_chay_deadline.webp` | Nhân vật ôm laptop "Chạy deadline" | `deadline, bận, học, code, làm bài` |
| `05_di_ngu.webp` | Nhân vật trùm chăn "Đi ngủ thôi" | `ngủ, ngủ ngon, g9, buồn ngủ` |
| `06_an_chua.webp` | Bát phở/đồ ăn "Ăn cơm chưa" | `ăn, đói, cơm, ăn gì, trà sữa` |
| `07_xin_loi.webp` | Chắp tay "Xin lỗi mà" | `xin lỗi, sorry, tha lỗi, lỗi tại mình` |
| `08_cam_on.webp` | Cúi chào tươi cười "Cảm ơn nha" | `cảm ơn, thanks, tks, iu` |
| `09_di_choi.webp` | Đeo kính "Đi chơi không" | `đi chơi, rảnh, kèo, cafe, lượn` |
| `10_hong_bien.webp` | Cầm ly nước "Hóng biến" | `hóng, drama, biến, kể đi, nghe` |
| `11_khong_nghe.webp` | Bịt tai "Không nghe gì hết" | `không nghe, lờ đi, né, dỗi` |
| `12_tien_dau.webp` | Ví rỗng "Hết tiền rồi" | `hết tiền, nghèo, cháy túi, lương, ví` |
| `13_quyet_tam.webp` | Nắm tay "Cố lên nào" | `cố lên, cố gắng, thi tốt, chiến` |
| `14_chot_don.webp` | Giơ thẻ "Chốt đơn" | `chốt, mua, đặt, đơn, order` |

---

## 4. Dữ liệu Mẫu Kho Sticker Hệ thống (Seed Static Catalog JSON)

Danh mục `catalog-static/catalog.json` dự kiến host miễn phí trên GitHub Pages hoặc Cloudflare R2 gồm **5 bộ mẫu** để người dùng duyệt và tải thẳng về máy:

| `pack_id` | Tên hiển thị | Danh mục | Số lượng | Dung lượng | Nguồn & Giấy phép | Tags đại diện |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `pack_fluent_mood_extra` | Cảm xúc 3D Mở rộng | Biểu cảm 3D | 24 | `1.4 MB` | Microsoft Fluent Emoji 3D (MIT) | `cười, giận, khóc, ngạc nhiên, chill` |
| `pack_fluent_animals` | Thú cưng 3D Đáng yêu | Dễ thương | 20 | `1.3 MB` | Microsoft Fluent Emoji 3D (MIT) | `mèo, chó, gấu, thỏ, vịt, cute` |
| `pack_noto_hand_gestures` | Cử chỉ Tay & Phản ứng | Biểu cảm 3D | 18 | `0.8 MB` | Google Noto Emoji (Apache 2.0) | `ok, vỗ tay, xin lỗi, cố lên, hi` |
| `pack_openmoji_food_vn` | Ăn vặt & Trà sữa | Đời sống | 20 | `0.9 MB` | OpenMoji (CC-BY-SA 4.0) | `trà sữa, phở, cơm, đói, cafe, ăn` |
| `pack_kmoji_student_pack` | Sinh viên & Deadline | Meme Việt Nam | 16 | `1.1 MB` | Kmoji Original (CC0) | `deadline, thi, điểm, qua môn, ngủ, nghèo` |

*Lưu ý tuân thủ giấy phép:* Khi đóng gói các bộ dùng OpenMoji, ghi công đầy đủ tác giả OpenMoji trong mục Cài đặt > Giấy phép & Ghi công.

---

## 5. Dữ liệu Seed Kaomoji & Ký tự Đặc biệt (`assets/kaomoji.json`)

Nhúng sẵn trong APK với **5 nhóm, tổng cộng 45 mẫu** cụ thể để sử dụng offline ngay:

| Nhóm (`category`) | Danh sách mẫu |
| :--- | :--- |
| **Vui vẻ (`happy`)** | `(＾▽＾)`, `(≧▽≦)`, `(o^▽^o)`, `(*^▽^*)`, `ヽ(・∀・)ﾉ`, `٩(◕‿◕｡)۶`, `(ﾉ´ヮ`)ﾉ*: ･ﾟ`, `＼(＾▽＾)／`, `(￣▽￣)` |
| **Buồn / Khóc (`sad`)** | `(╥﹏╥)`, `(T_T)`, `(；ω；)`, `(｡•́︿•̀｡)`, `(っ˘̩╭╮˘̩)っ`, `(-_-;)`, `(ಥ﹏ಥ)`, `(;_;)`, `(︶︹︺)` |
| **Ngạc nhiên / Bối rối (`shock`)** | `(⊙_⊙)`, `(°ロ°)!`, `Σ(°△°|||)︴`, `¯\_(ツ)_/¯`, `(・_・;)`, `(?_?)`, `(¬_¬ )`, `(ಠ_ಠ)`, `(・ω・)` |
| **Yêu thương (`love`)** | `(♡°▽°♡)`, `(´,,•ω•,,)♡`, `(っ˘з(˘⌣˘ )`, `(づ｡◕‿‿◕｡)づ`, `(⁄ ⁄•⁄ω⁄•⁄ ⁄)`, `(●♡∀♡)`, `(๑˃̵ᴗ˂̵)و`, `♡( ◡‿◡ )`, `( ˘ ³˘)♥` |
| **Ký tự trang trí (`decor`)** | `★`, `☆`, `♥`, `♡`, `✦`, `✧`, `♪`, `♫`, `→` |

---

## 6. Dữ liệu Seed Mẫu Trả lời Nhanh (`assets/quick_phrases.json`)

Nạp 8 mẫu mặc định khi khởi tạo DB lần đầu (người dùng có thể sửa/xóa/thêm tự do):

1. `Cảm ơn bạn nhiều nha!` (nhãn ngắn: `Cảm ơn`)
2. `Ok la, để mình xem rồi báo lại nhé.` (nhãn ngắn: `Để xem lại`)
3. `Mình đang bận xíu, lát nhắn lại nha.` (nhãn ngắn: `Đang bận`)
4. `Bạn chờ mình khoảng 5 phút nhé!` (nhãn ngắn: `Chờ 5 phút`)
5. `Đã nhận được rồi, cảm ơn bạn.` (nhãn ngắn: `Đã nhận`)
6. `Chúc bạn một ngày tốt lành!` (nhãn ngắn: `Lời chúc`)
7. `Chúc ngủ ngon nhé.` (nhãn ngắn: `Ngủ ngon`)
8. `Mình tới nơi rồi, ra nhận giúp mình nha.` (nhãn ngắn: `Đã tới`)

---

## 7. Hình Minh họa Onboarding (Vector Drawables)

| Tên file dự kiến (`res/drawable/`) | Kích thước gợi ý | Nội dung minh họa |
| :--- | :--- | :--- |
| `ill_onboarding_enable_ime.xml` | `200x160dp` | Sơ đồ màn hình công tắc kích hoạt bàn phím Kmoji trong Cài đặt Android |
| `ill_onboarding_pick_default.xml` | `200x160dp` | Sơ đồ hộp thoại chọn Kmoji làm bàn phím mặc định |
| `ill_onboarding_hyperos_power.xml` | `200x160dp` | Sơ đồ tối ưu Autostart và pin không hạn chế trên máy Redmi HyperOS |
