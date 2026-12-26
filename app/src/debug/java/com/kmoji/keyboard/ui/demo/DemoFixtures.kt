package com.kmoji.keyboard.ui.demo

import androidx.compose.runtime.Immutable
import com.kmoji.keyboard.ui.components.CatalogPackUiModel
import com.kmoji.keyboard.ui.components.PackDownloadUiState

@Immutable
data class DemoStickerItem(
    val id: String,
    val label: String,
    val assetUri: String,
    val tags: List<String>,
    val isFavorite: Boolean = false
)

@Immutable
data class DemoPackDetail(
    val pack: CatalogPackUiModel,
    val description: String,
    val stickers: List<DemoStickerItem>,
    val isCustom: Boolean = false,
    val isVisibleOnIme: Boolean = true
)

@Immutable
data class DemoKaomojiGroup(
    val name: String,
    val items: List<String>
)

@Immutable
data class DemoClipboardEntry(
    val id: String,
    val text: String,
    val isPinned: Boolean,
    val timeLabel: String
)

@Immutable
data class DemoQuickPhrase(
    val id: String,
    val title: String,
    val content: String
)

object DemoFixtures {
    private const val FLUENT_DIR = "file:///android_asset/bundled_packs/kmoji_fluent_reactions"
    private const val VN_DAILY_DIR = "file:///android_asset/bundled_packs/kmoji_vn_daily"

    val catalogCategories: List<String> = listOf(
        "Tất cả",
        "Biểu cảm 3D",
        "Meme Việt Nam",
        "Học tập/Công sở",
        "Dễ thương"
    )

    private val fluentStickers: List<DemoStickerItem> = listOf(
        sticker("fluent_01", "Cười lớn", "$FLUENT_DIR/01_laugh.webp", listOf("cười", "haha", "vui"), true),
        sticker("fluent_02", "Cười lăn", "$FLUENT_DIR/02_rofl.webp", listOf("cười lăn", "xỉu", "hài")),
        sticker("fluent_03", "Thả tim", "$FLUENT_DIR/03_smile_hearts.webp", listOf("yêu", "thương", "mê"), true),
        sticker("fluent_04", "Ôm tim", "$FLUENT_DIR/04_heart_hug.webp", listOf("iu", "tim", "cảm ơn")),
        sticker("fluent_05", "Khóc lớn", "$FLUENT_DIR/05_cry_loud.webp", listOf("khóc", "buồn", "hu hu")),
        sticker("fluent_06", "Năn nỉ", "$FLUENT_DIR/06_sad_pleading.webp", listOf("năn nỉ", "xin", "làm ơn")),
        sticker("fluent_07", "Giận dỗi", "$FLUENT_DIR/07_angry.webp", listOf("giận", "tức", "bực")),
        sticker("fluent_08", "Bất ngờ", "$FLUENT_DIR/08_shocked.webp", listOf("sốc", "bất ngờ", "ủa")),
        sticker("fluent_09", "Suy nghĩ", "$FLUENT_DIR/09_thinking.webp", listOf("nghĩ", "thắc mắc", "hmmm")),
        sticker("fluent_10", "Buồn ngủ", "$FLUENT_DIR/10_sleepy.webp", listOf("ngủ", "buồn ngủ", "mệt"), true),
        sticker("fluent_11", "Cực ngầu", "$FLUENT_DIR/11_cool.webp", listOf("ngầu", "chất", "đỉnh")),
        sticker("fluent_12", "Đồng ý", "$FLUENT_DIR/12_thumbs_up.webp", listOf("ok", "đồng ý", "duyệt")),
        sticker("fluent_13", "Vỗ tay", "$FLUENT_DIR/13_clap.webp", listOf("vỗ tay", "giỏi", "xuất sắc")),
        sticker("fluent_14", "Nổ não", "$FLUENT_DIR/14_mind_blown.webp", listOf("nổ não", "lag", "hết cứu")),
        sticker("fluent_15", "Chúc mừng", "$FLUENT_DIR/15_party.webp", listOf("chúc mừng", "quẩy", "vui quá")),
        sticker("fluent_16", "Cười trừ", "$FLUENT_DIR/16_sweat.webp", listOf("hơi quê", "ngại", "cười trừ"))
    )

    private val vnDailyStickers: List<DemoStickerItem> = listOf(
        sticker("vn_01", "Ok la", "$VN_DAILY_DIR/01_ok_la.webp", listOf("ok", "okla", "duyệt"), true),
        sticker("vn_02", "Chịu luôn", "$VN_DAILY_DIR/02_chiu_luon.webp", listOf("chịu", "bó tay", "bất lực")),
        sticker("vn_03", "Hết cứu", "$VN_DAILY_DIR/03_het_cuu.webp", listOf("hết cứu", "toang", "xong"), true),
        sticker("vn_04", "Chạy deadline", "$VN_DAILY_DIR/04_chay_deadline.webp", listOf("deadline", "bận", "code")),
        sticker("vn_05", "Đi ngủ", "$VN_DAILY_DIR/05_di_ngu.webp", listOf("ngủ", "ngủ ngon", "buồn ngủ")),
        sticker("vn_06", "Ăn chưa", "$VN_DAILY_DIR/06_an_chua.webp", listOf("ăn", "đói", "cơm", "trà sữa")),
        sticker("vn_07", "Xin lỗi", "$VN_DAILY_DIR/07_xin_loi.webp", listOf("xin lỗi", "sorry", "tha lỗi")),
        sticker("vn_08", "Cảm ơn", "$VN_DAILY_DIR/08_cam_on.webp", listOf("cảm ơn", "thanks", "iu")),
        sticker("vn_09", "Đi chơi", "$VN_DAILY_DIR/09_di_choi.webp", listOf("đi chơi", "rảnh", "cafe")),
        sticker("vn_10", "Hóng biến", "$VN_DAILY_DIR/10_hong_bien.webp", listOf("hóng", "drama", "biến")),
        sticker("vn_11", "Không nghe", "$VN_DAILY_DIR/11_khong_nghe.webp", listOf("không nghe", "né", "dỗi")),
        sticker("vn_12", "Tiền đâu", "$VN_DAILY_DIR/12_tien_dau.webp", listOf("hết tiền", "nghèo", "lương")),
        sticker("vn_13", "Quyết tâm", "$VN_DAILY_DIR/13_quyet_tam.webp", listOf("cố lên", "thi tốt", "chiến")),
        sticker("vn_14", "Chốt đơn", "$VN_DAILY_DIR/14_chot_don.webp", listOf("chốt", "mua", "đặt đơn"))
    )

    private val studentDeadlineStickers: List<DemoStickerItem> = listOf(
        vnDailyStickers[3],
        fluentStickers[8],
        fluentStickers[9],
        fluentStickers[13],
        vnDailyStickers[12],
        fluentStickers[15],
        vnDailyStickers[2],
        vnDailyStickers[11]
    )

    private val cuteHeartsStickers: List<DemoStickerItem> = listOf(
        fluentStickers[2],
        fluentStickers[3],
        fluentStickers[5],
        fluentStickers[14],
        vnDailyStickers[7],
        vnDailyStickers[6],
        fluentStickers[0],
        fluentStickers[12]
    )

    private val officeLaughStickers: List<DemoStickerItem> = listOf(
        vnDailyStickers[0],
        vnDailyStickers[1],
        vnDailyStickers[13],
        fluentStickers[10],
        fluentStickers[11],
        vnDailyStickers[5],
        vnDailyStickers[8],
        vnDailyStickers[9]
    )

    val catalogPacks: List<DemoPackDetail> = listOf(
        DemoPackDetail(
            pack = CatalogPackUiModel(
                packId = "kmoji_fluent_reactions",
                title = "Biểu cảm 3D Fluent",
                category = "Biểu cảm 3D",
                author = "Microsoft Fluent Emoji",
                license = "MIT",
                stickerCount = fluentStickers.size,
                sizeText = "0.9 MB",
                previewModels = fluentStickers.take(4).map { it.assetUri },
                downloadState = PackDownloadUiState.Downloaded
            ),
            description = "Bộ 16 biểu cảm 3D sắc nét, tìm kiếm nhanh tiếng Việt có và không dấu.",
            stickers = fluentStickers
        ),
        DemoPackDetail(
            pack = CatalogPackUiModel(
                packId = "kmoji_vn_daily",
                title = "Biểu cảm Đời sống Việt Nam",
                category = "Meme Việt Nam",
                author = "Kmoji Original",
                license = "CC0",
                stickerCount = vnDailyStickers.size,
                sizeText = "0.8 MB",
                previewModels = vnDailyStickers.take(4).map { it.assetUri },
                downloadState = PackDownloadUiState.NotDownloaded
            ),
            description = "Câu cửa miệng hằng ngày: Ok la, Hết cứu, Chạy deadline, Chốt đơn.",
            stickers = vnDailyStickers
        ),
        DemoPackDetail(
            pack = CatalogPackUiModel(
                packId = "kmoji_student_deadline",
                title = "Chạy Deadline Sinh viên",
                category = "Học tập/Công sở",
                author = "Kmoji Community",
                license = "CC-BY-4.0",
                stickerCount = studentDeadlineStickers.size,
                sizeText = "0.6 MB",
                previewModels = studentDeadlineStickers.take(4).map { it.assetUri },
                downloadState = PackDownloadUiState.Downloading(65)
            ),
            description = "Tuyển tập sticker chạy đồ án, ôn thi đêm khuya và chốt báo cáo nhóm.",
            stickers = studentDeadlineStickers
        ),
        DemoPackDetail(
            pack = CatalogPackUiModel(
                packId = "kmoji_cute_hearts",
                title = "Thả Tim Dễ Thương",
                category = "Dễ thương",
                author = "OpenMoji & Fluent",
                license = "Apache 2.0",
                stickerCount = cuteHeartsStickers.size,
                sizeText = "0.5 MB",
                previewModels = cuteHeartsStickers.take(4).map { it.assetUri },
                downloadState = PackDownloadUiState.UpdateAvailable
            ),
            description = "Bộ biểu cảm nhẹ nhàng, cảm ơn, xin lỗi và gửi lời chúc hằng ngày.",
            stickers = cuteHeartsStickers
        ),
        DemoPackDetail(
            pack = CatalogPackUiModel(
                packId = "kmoji_office_laugh",
                title = "Công sở Chốt Đơn",
                category = "Học tập/Công sở",
                author = "Kmoji Studio",
                license = "CC0",
                stickerCount = officeLaughStickers.size,
                sizeText = "0.7 MB",
                previewModels = officeLaughStickers.take(4).map { it.assetUri },
                downloadState = PackDownloadUiState.NotDownloaded
            ),
            description = "Sticker giao tiếp nhanh cho nhóm học tập, rủ ăn trưa và chốt kèo cafe.",
            stickers = officeLaughStickers
        )
    )

    val myPacks: List<DemoPackDetail> = listOf(
        DemoPackDetail(
            pack = CatalogPackUiModel(
                packId = "custom_my_stickers",
                title = "Của tôi",
                category = "Bộ cá nhân",
                author = "Tự tạo từ Studio",
                license = "Cá nhân",
                stickerCount = 6,
                sizeText = "0.4 MB",
                previewModels = listOf(
                    "$VN_DAILY_DIR/01_ok_la.webp",
                    "$VN_DAILY_DIR/03_het_cuu.webp",
                    "$FLUENT_DIR/01_laugh.webp",
                    "$FLUENT_DIR/11_cool.webp"
                ),
                downloadState = PackDownloadUiState.Downloaded
            ),
            description = "Bộ sticker cá nhân tự cắt nền, bo viền và chèn chữ trong Studio.",
            stickers = listOf(
                sticker("custom_01", "Ok la tự làm", "$VN_DAILY_DIR/01_ok_la.webp", listOf("ok", "duyệt"), true),
                sticker("custom_02", "Hết cứu meme", "$VN_DAILY_DIR/03_het_cuu.webp", listOf("hết cứu", "toang")),
                sticker("custom_03", "Cười xỉu", "$FLUENT_DIR/01_laugh.webp", listOf("cười", "haha")),
                sticker("custom_04", "Ngầu lòi", "$FLUENT_DIR/11_cool.webp", listOf("ngầu", "chất")),
                sticker("custom_05", "Chạy gấp", "$VN_DAILY_DIR/04_chay_deadline.webp", listOf("deadline", "gấp")),
                sticker("custom_06", "Chốt kèo", "$VN_DAILY_DIR/14_chot_don.webp", listOf("chốt", "kèo"))
            ),
            isCustom = true,
            isVisibleOnIme = true
        ),
        catalogPacks[0].copy(isVisibleOnIme = true),
        catalogPacks[1].copy(
            pack = catalogPacks[1].pack.copy(downloadState = PackDownloadUiState.Downloaded),
            isVisibleOnIme = true
        )
    )

    val studioSampleStickers: List<DemoStickerItem> = listOf(
        vnDailyStickers[0],
        vnDailyStickers[2],
        vnDailyStickers[3],
        vnDailyStickers[13],
        fluentStickers[0],
        fluentStickers[2],
        fluentStickers[9],
        fluentStickers[10]
    )

    val kaomojiGroups: List<DemoKaomojiGroup> = listOf(
        DemoKaomojiGroup(
            name = "Vui vẻ",
            items = listOf(
                "(^o^)/",
                "(≧▽≦)",
                "(o^▽^o)",
                "(*^▽^*)",
                "ヽ(・∀・)ﾉ",
                "＼(＾▽＾)／",
                "(￣▽￣)"
            )
        ),
        DemoKaomojiGroup(
            name = "Buồn/Khóc",
            items = listOf(
                "(╥﹏╥)",
                "(T_T)",
                "(；ω；)",
                "(｡•́︿•̀｡)",
                "(-_-;)",
                "(;_;)",
                "(︶︹︺)"
            )
        ),
        DemoKaomojiGroup(
            name = "Ngạc nhiên",
            items = listOf(
                "(⊙_⊙)",
                "(°ロ°)!",
                "¯\\_(ツ)_/¯",
                "(・_・;)",
                "(?_?)",
                "(¬_¬ )",
                "(ಠ_ಠ)"
            )
        ),
        DemoKaomojiGroup(
            name = "Yêu thương",
            items = listOf(
                "(´,,•ω•,,)",
                "(っ˘з(˘⌣˘ )",
                "(づ｡◕‿‿◕｡)づ",
                "(⁄ ⁄•⁄ω⁄•⁄ ⁄)",
                "(๑˃̵ᴗ˂̵)و",
                "( ◡‿◡ )",
                "( ˘ ³˘)"
            )
        ),
        DemoKaomojiGroup(
            name = "Hài hước",
            items = listOf(
                "(=^･ω･^=)",
                "(￣ω￣;)",
                "┐(￣ー￣)┌",
                "(╯°□°)╯︵ ┻━┻",
                "┬─┬ノ( º _ ºノ)",
                "(ง'̀-'́)ง",
                "(¬‿¬)"
            )
        )
    )

    val clipboardEntries: List<DemoClipboardEntry> = listOf(
        DemoClipboardEntry(
            id = "clip_1",
            text = "123 Nguyễn Văn Cừ, Phường 4, Quận 5, TP.HCM",
            isPinned = true,
            timeLabel = "Đã ghim"
        ),
        DemoClipboardEntry(
            id = "clip_2",
            text = "STK: 0123456789 - Ngân hàng TMCP Á Châu (ACB)",
            isPinned = true,
            timeLabel = "Đã ghim"
        ),
        DemoClipboardEntry(
            id = "clip_3",
            text = "Mình gửi file báo cáo nhóm bản cuối vào Drive rồi nha.",
            isPinned = false,
            timeLabel = "2 phút trước"
        ),
        DemoClipboardEntry(
            id = "clip_4",
            text = "https://github.com/kmoji-keyboard/kmoji",
            isPinned = false,
            timeLabel = "15 phút trước"
        )
    )

    val quickPhrases: List<DemoQuickPhrase> = listOf(
        DemoQuickPhrase("qp_1", "Cảm ơn", "Cảm ơn bạn nhiều nha!"),
        DemoQuickPhrase("qp_2", "Để xem lại", "Ok la, để mình xem rồi báo lại nhé."),
        DemoQuickPhrase("qp_3", "Đang bận", "Mình đang bận xíu, lát nhắn lại nha."),
        DemoQuickPhrase("qp_4", "Chờ 5 phút", "Bạn chờ mình khoảng 5 phút nhé!"),
        DemoQuickPhrase("qp_5", "Đã nhận", "Đã nhận được rồi, cảm ơn bạn."),
        DemoQuickPhrase("qp_6", "Lời chúc", "Chúc bạn một ngày tốt lành!"),
        DemoQuickPhrase("qp_7", "Ngủ ngon", "Chúc ngủ ngon nhé."),
        DemoQuickPhrase("qp_8", "Đã tới", "Mình tới nơi rồi, ra nhận giúp mình nha.")
    )

    private fun sticker(
        id: String,
        label: String,
        uri: String,
        tags: List<String>,
        favorite: Boolean = false
    ): DemoStickerItem = DemoStickerItem(
        id = id,
        label = label,
        assetUri = uri,
        tags = tags,
        isFavorite = favorite
    )
}
