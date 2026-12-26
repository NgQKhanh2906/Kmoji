package com.kmoji.keyboard.ui.demo

import androidx.compose.runtime.Immutable
import java.text.Normalizer
import java.util.Locale

internal const val IME_PACK_RECENT = "recent"
internal const val IME_PACK_FAVORITES = "favorites"
internal const val IME_PACK_MY_STICKERS = "custom_my_stickers"
internal const val IME_DEFAULT_HEIGHT_DP = 300
internal const val IME_DEFAULT_MARGIN_DP = 3
private const val MAX_CHAT_LOG_MESSAGES = 6
private const val MAX_RECENT_STICKERS = 16
private val COMBINING_MARKS_REGEX = "\\p{InCombiningDiacriticalMarks}+".toRegex()

internal enum class HyperOsNavInsetMode(
    val label: String,
    val insetDp: Int
) {
    GESTURE(label = "Cử chỉ 16dp", insetDp = 16),
    THREE_BUTTON(label = "3 nút 48dp", insetDp = 48),
    HIDDEN(label = "Ẩn 0dp", insetDp = 0)
}

@Immutable
internal data class DemoChatMessage(
    val id: Int,
    val text: String,
    val stickerUri: String? = null
)

@Immutable
internal data class ImePreviewState(
    val drawerHeightDp: Int = IME_DEFAULT_HEIGHT_DP,
    val horizontalMarginDp: Int = IME_DEFAULT_MARGIN_DP,
    val showFallbackBanner: Boolean = false,
    val navInsetMode: HyperOsNavInsetMode = HyperOsNavInsetMode.GESTURE,
    val activeTab: ImeDrawerTab = ImeDrawerTab.STICKER,
    val searchQuery: String = "",
    val selectedPackId: String = DemoFixtures.myPacks.first().pack.packId,
    val selectedKaomojiGroupIndex: Int = 0,
    val recentStickers: List<DemoStickerItem> = DemoFixtures.studioSampleStickers.take(4),
    val clipboardEntries: List<DemoClipboardEntry> = DemoFixtures.clipboardEntries,
    val chatMessages: List<DemoChatMessage> = listOf(
        DemoChatMessage(id = 1, text = "Chào bạn, thử gửi sticker từ Kmoji IME nhé!")
    ),
    val nextMessageId: Int = 2,
    val statusNote: String? = null
)

@Immutable
internal data class ImePreviewCallbacks(
    val onHeightChange: (Int) -> Unit,
    val onMarginChange: (Int) -> Unit,
    val onToggleFallbackBanner: (Boolean) -> Unit,
    val onSelectNavInset: (HyperOsNavInsetMode) -> Unit,
    val onSelectTab: (ImeDrawerTab) -> Unit,
    val onSearchQueryChange: (String) -> Unit,
    val onSelectPack: (String) -> Unit,
    val onBackToGboard: () -> Unit,
    val onQuickSendFallback: () -> Unit,
    val onSendSticker: (DemoStickerItem) -> Unit,
    val onOpenStudio: () -> Unit,
    val onSelectKaomojiGroup: (Int) -> Unit,
    val onInsertKaomoji: (String) -> Unit,
    val onPasteClipboard: (DemoClipboardEntry) -> Unit,
    val onTogglePinClipboard: (String) -> Unit,
    val onDeleteClipboard: (String) -> Unit,
    val onClearUnpinnedClipboard: () -> Unit,
    val onInsertQuickPhrase: (DemoQuickPhrase) -> Unit
)

internal fun imeDrawerTabLabel(tab: ImeDrawerTab): String = when (tab) {
    ImeDrawerTab.STICKER -> "Sticker"
    ImeDrawerTab.KAOMOJI -> "Kaomoji"
    ImeDrawerTab.CLIPBOARD -> "Clipboard"
    ImeDrawerTab.QUICK_PHRASES -> "Mẫu câu"
}

internal fun normalizeImeSearch(raw: String): String {
    val lowered = raw.trim().lowercase(Locale.ROOT).replace('đ', 'd')
    val decomposed = Normalizer.normalize(lowered, Normalizer.Form.NFD)
    return COMBINING_MARKS_REGEX.replace(decomposed, "")
}

internal fun resolveVisibleImeStickers(state: ImePreviewState): List<DemoStickerItem> {
    val allPackStickers = DemoFixtures.myPacks.flatMap { it.stickers }.distinctBy { it.id }
    val normalizedQuery = normalizeImeSearch(state.searchQuery)
    if (normalizedQuery.isNotEmpty()) {
        return allPackStickers.filter { sticker ->
            val labelMatches = normalizeImeSearch(sticker.label).contains(normalizedQuery)
            val tagMatches = sticker.tags.any { tag ->
                normalizeImeSearch(tag).contains(normalizedQuery)
            }
            labelMatches || tagMatches
        }
    }
    return when (state.selectedPackId) {
        IME_PACK_RECENT -> state.recentStickers
        IME_PACK_FAVORITES -> allPackStickers.filter { it.isFavorite }
        else -> DemoFixtures.myPacks
            .firstOrNull { it.pack.packId == state.selectedPackId }
            ?.stickers
            ?: allPackStickers
    }
}

internal fun ImePreviewState.withSentSticker(sticker: DemoStickerItem): ImePreviewState {
    val updatedRecent = (listOf(sticker) + recentStickers.filterNot { it.id == sticker.id })
        .take(MAX_RECENT_STICKERS)
    val message = DemoChatMessage(
        id = nextMessageId,
        text = "Đã gửi sticker: ${sticker.label}",
        stickerUri = sticker.assetUri
    )
    return copy(
        recentStickers = updatedRecent,
        chatMessages = (chatMessages + message).takeLast(MAX_CHAT_LOG_MESSAGES),
        nextMessageId = nextMessageId + 1,
        statusNote = "Đã gửi \"${sticker.label}\" và lưu vào Gần đây"
    )
}

internal fun ImePreviewState.withSentText(text: String, note: String): ImePreviewState {
    val message = DemoChatMessage(id = nextMessageId, text = text)
    return copy(
        chatMessages = (chatMessages + message).takeLast(MAX_CHAT_LOG_MESSAGES),
        nextMessageId = nextMessageId + 1,
        statusNote = note
    )
}

internal fun ImePreviewState.withToggledClipboardPin(entryId: String): ImePreviewState {
    val updated = clipboardEntries.map { entry ->
        if (entry.id == entryId) {
            val nextPinned = !entry.isPinned
            entry.copy(
                isPinned = nextPinned,
                timeLabel = if (nextPinned) "Đã ghim" else "Vừa bỏ ghim"
            )
        } else {
            entry
        }
    }.sortedByDescending { it.isPinned }
    return copy(clipboardEntries = updated)
}
