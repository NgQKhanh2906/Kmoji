@file:Suppress("TooManyFunctions")

package com.kmoji.keyboard.features.packs

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kmoji.keyboard.data.local.StickerFileStore
import com.kmoji.keyboard.data.local.entity.StickerEntity
import com.kmoji.keyboard.data.local.entity.StickerPackEntity
import com.kmoji.keyboard.data.repository.StickerRepository
import com.kmoji.keyboard.di.AppContainer
import com.kmoji.keyboard.ime.delivery.StickerDeliveryManager
import com.kmoji.keyboard.ime.delivery.StickerDeliveryResult
import com.kmoji.keyboard.security.InputSanitizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

private const val BYTES_PER_KILOBYTE = 1024L
private const val BYTES_PER_MEGABYTE = 1024L * 1024L
private const val SOURCE_TYPE_CUSTOM = "CUSTOM"
private const val SOURCE_TYPE_BUNDLED = "BUNDLED"
private const val MAX_TAGS_RAW_LENGTH = 200

sealed interface PackNameValidation {
    data class Valid(val sanitizedName: String) : PackNameValidation
    data class Invalid(val errorMessage: String) : PackNameValidation
}

@Immutable
data class MyPackItemUiModel(
    val packId: String,
    val name: String,
    val sourceType: String,
    val isCustom: Boolean,
    val sourceLabel: String,
    val stickerCount: Int,
    val sizeText: String,
    val coverModel: Any?,
    val isVisibleOnKeyboard: Boolean,
    val sortOrder: Int,
    val canMoveUp: Boolean,
    val canMoveDown: Boolean
)

@Immutable
data class EditableStickerUiModel(
    val stickerId: String,
    val packId: String,
    val imageModel: Any?,
    val displayLabel: String,
    val tagsRaw: String,
    val tags: List<String>,
    val isFavorite: Boolean,
    val sizeText: String
)

@Immutable
data class PackEditorUiState(
    val packId: String = "",
    val pack: MyPackItemUiModel? = null,
    val stickers: List<EditableStickerUiModel> = emptyList(),
    val otherPacks: List<MyPackItemUiModel> = emptyList(),
    val isLoading: Boolean = false
)

@Immutable
data class MyPacksUiState(
    val isLoading: Boolean = true,
    val packs: List<MyPackItemUiModel> = emptyList(),
    val editorState: PackEditorUiState = PackEditorUiState(),
    val feedbackMessage: String? = null,
    val errorMessage: String? = null,
    val lastShareResult: StickerDeliveryResult? = null
)

private data class InternalMyPacksData(
    val hasLoadedPacks: Boolean = false,
    val rawPacks: List<StickerPackEntity> = emptyList(),
    val selectedPackId: String = "",
    val hasLoadedEditorStickers: Boolean = false,
    val editorStickers: List<StickerEntity> = emptyList(),
    val feedbackMessage: String? = null,
    val errorMessage: String? = null,
    val lastShareResult: StickerDeliveryResult? = null
)

class MyPacksViewModel(
    private val stickerRepository: StickerRepository,
    private val stickerDeliveryManager: StickerDeliveryManager,
    private val stickerFileStore: StickerFileStore,
    private val overrideScope: CoroutineScope? = null
) : ViewModel() {

    private val scope: CoroutineScope
        get() = overrideScope ?: viewModelScope

    private val internalState = MutableStateFlow(InternalMyPacksData())
    private val _uiState = MutableStateFlow(MyPacksUiState())
    val uiState: StateFlow<MyPacksUiState> = _uiState.asStateFlow()

    private var stickersObserverJob: Job? = null

    init {
        observePacks()
    }

    fun validatePackName(rawName: String): PackNameValidation =
        validateAndSanitizePackName(rawName)

    fun createCustomPack(rawName: String) {
        when (val validation = validateAndSanitizePackName(rawName)) {
            is PackNameValidation.Invalid -> {
                updateState {
                    it.copy(errorMessage = validation.errorMessage, feedbackMessage = null)
                }
            }
            is PackNameValidation.Valid -> {
                updateState { it.copy(errorMessage = null, feedbackMessage = null) }
                scope.launch {
                    val result = stickerRepository.createCustomPack(validation.sanitizedName)
                    if (result.isSuccess) {
                        updateState {
                            it.copy(
                                feedbackMessage = "Đã tạo bộ \"${validation.sanitizedName}\".",
                                errorMessage = null
                            )
                        }
                    } else {
                        updateState {
                            it.copy(
                                errorMessage = MSG_CREATE_PACK_FAILED,
                                feedbackMessage = null
                            )
                        }
                    }
                }
            }
        }
    }

    fun renamePack(packId: String, rawName: String) {
        when (val validation = validateAndSanitizePackName(rawName)) {
            is PackNameValidation.Invalid -> {
                updateState {
                    it.copy(errorMessage = validation.errorMessage, feedbackMessage = null)
                }
            }
            is PackNameValidation.Valid -> {
                updateState { it.copy(errorMessage = null, feedbackMessage = null) }
                scope.launch {
                    val result = stickerRepository.renamePack(packId, validation.sanitizedName)
                    if (result.isSuccess) {
                        updateState {
                            it.copy(
                                feedbackMessage = "Đã đổi tên bộ thành \"${validation.sanitizedName}\".",
                                errorMessage = null
                            )
                        }
                    } else {
                        updateState {
                            it.copy(
                                errorMessage = MSG_RENAME_PACK_FAILED,
                                feedbackMessage = null
                            )
                        }
                    }
                }
            }
        }
    }

    fun movePackUp(packId: String) {
        movePackByDelta(packId = packId, delta = -1)
    }

    fun movePackDown(packId: String) {
        movePackByDelta(packId = packId, delta = 1)
    }

    fun reorderPacks(orderedPackIds: List<String>) {
        val cleaned = orderedPackIds.filter { it.isNotBlank() }.distinct()
        if (cleaned.isEmpty()) {
            return
        }
        scope.launch {
            stickerRepository.updatePackOrder(cleaned)
        }
    }

    fun setPackVisibility(packId: String, visible: Boolean) {
        scope.launch {
            stickerRepository.setPackVisibility(packId, visible)
        }
    }

    fun deletePack(packId: String) {
        updateState { it.copy(errorMessage = null, feedbackMessage = null) }
        scope.launch {
            val result = stickerRepository.deletePack(packId)
            if (result.isSuccess) {
                updateState {
                    it.copy(
                        feedbackMessage = MSG_DELETE_PACK_SUCCESS,
                        errorMessage = null
                    )
                }
            } else {
                updateState {
                    it.copy(
                        errorMessage = MSG_DELETE_PACK_FAILED,
                        feedbackMessage = null
                    )
                }
            }
        }
    }

    fun selectPack(packId: String) {
        if (packId.isBlank()) {
            return
        }
        if (internalState.value.selectedPackId == packId && stickersObserverJob?.isActive == true) {
            return
        }
        stickersObserverJob?.cancel()
        updateState {
            it.copy(
                selectedPackId = packId,
                hasLoadedEditorStickers = false,
                editorStickers = emptyList()
            )
        }
        stickersObserverJob = scope.launch {
            stickerRepository.observeStickersInPack(packId).collect { stickers ->
                updateState { current ->
                    if (current.selectedPackId != packId) {
                        current
                    } else {
                        current.copy(
                            hasLoadedEditorStickers = true,
                            editorStickers = stickers
                        )
                    }
                }
            }
        }
    }

    fun updateStickerTags(stickerId: String, tagsRaw: String) {
        val boundedTags = tagsRaw.take(MAX_TAGS_RAW_LENGTH)
        updateState { it.copy(errorMessage = null, feedbackMessage = null) }
        scope.launch {
            val result = stickerRepository.updateStickerTags(stickerId, boundedTags)
            if (result.isSuccess) {
                updateState {
                    it.copy(
                        feedbackMessage = MSG_UPDATE_TAGS_SUCCESS,
                        errorMessage = null
                    )
                }
            } else {
                updateState {
                    it.copy(
                        errorMessage = MSG_UPDATE_TAGS_FAILED,
                        feedbackMessage = null
                    )
                }
            }
        }
    }

    fun moveStickerToPack(stickerId: String, targetPackId: String) {
        updateState { it.copy(errorMessage = null, feedbackMessage = null) }
        scope.launch {
            val result = stickerRepository.moveStickerToPack(stickerId, targetPackId)
            if (result.isSuccess) {
                updateState {
                    it.copy(
                        feedbackMessage = MSG_MOVE_STICKER_SUCCESS,
                        errorMessage = null
                    )
                }
            } else {
                updateState {
                    it.copy(
                        errorMessage = MSG_MOVE_STICKER_FAILED,
                        feedbackMessage = null
                    )
                }
            }
        }
    }

    fun deleteSticker(stickerId: String) {
        updateState { it.copy(errorMessage = null, feedbackMessage = null) }
        scope.launch {
            val result = stickerRepository.deleteSticker(stickerId)
            if (result.isSuccess) {
                updateState {
                    it.copy(
                        feedbackMessage = MSG_DELETE_STICKER_SUCCESS,
                        errorMessage = null
                    )
                }
            } else {
                updateState {
                    it.copy(
                        errorMessage = MSG_DELETE_STICKER_FAILED,
                        feedbackMessage = null
                    )
                }
            }
        }
    }

    fun shareSticker(stickerId: String, targetPackage: String? = null) {
        scope.launch {
            val sticker = internalState.value.editorStickers
                .firstOrNull { it.stickerId == stickerId }
                ?: stickerRepository.getStickerById(stickerId)
            if (sticker == null) {
                updateState {
                    it.copy(
                        errorMessage = MSG_STICKER_NOT_FOUND,
                        feedbackMessage = null
                    )
                }
                return@launch
            }
            val result = stickerDeliveryManager.shareFromApp(sticker, targetPackage)
            applyShareResult(sticker.stickerId, result)
        }
    }

    fun dismissFeedback() {
        updateState { it.copy(feedbackMessage = null) }
    }

    fun dismissError() {
        updateState { it.copy(errorMessage = null) }
    }

    private fun observePacks() {
        scope.launch {
            stickerRepository.observeAllPacks().collect { packs ->
                updateState {
                    it.copy(
                        hasLoadedPacks = true,
                        rawPacks = packs
                    )
                }
            }
        }
    }

    private fun movePackByDelta(packId: String, delta: Int) {
        val currentPacks = internalState.value.rawPacks
        val index = currentPacks.indexOfFirst { it.packId == packId }
        val targetIndex = index + delta
        if (index < 0 || targetIndex !in currentPacks.indices) {
            return
        }
        val sourceIsCustom = currentPacks[index].sourceType == SOURCE_TYPE_CUSTOM
        val targetIsCustom = currentPacks[targetIndex].sourceType == SOURCE_TYPE_CUSTOM
        if (sourceIsCustom != targetIsCustom) {
            return
        }
        val reorderedIds = currentPacks.map { it.packId }.toMutableList()
        val movedId = reorderedIds.removeAt(index)
        reorderedIds.add(targetIndex, movedId)
        scope.launch {
            stickerRepository.updatePackOrder(reorderedIds)
        }
    }

    private suspend fun applyShareResult(stickerId: String, result: StickerDeliveryResult) {
        when (result) {
            is StickerDeliveryResult.SharedViaIntent -> {
                stickerRepository.recordStickerUsage(stickerId)
                updateState {
                    it.copy(
                        lastShareResult = result,
                        feedbackMessage = MSG_SHARE_OPENED,
                        errorMessage = null
                    )
                }
            }
            is StickerDeliveryResult.Failed -> {
                updateState {
                    it.copy(
                        lastShareResult = result,
                        errorMessage = result.userMessage,
                        feedbackMessage = null
                    )
                }
            }
            else -> {
                updateState { it.copy(lastShareResult = result) }
            }
        }
    }

    private fun updateState(transform: (InternalMyPacksData) -> InternalMyPacksData) {
        val snapshot = internalState.updateAndGet(transform)
        _uiState.value = buildUiState(snapshot)
    }

    private fun buildUiState(data: InternalMyPacksData): MyPacksUiState {
        val packModels = data.rawPacks.mapIndexed { index, entity ->
            mapPackToUiModel(entity = entity, index = index, allPacks = data.rawPacks)
        }
        val selectedPack = packModels.firstOrNull { it.packId == data.selectedPackId }
        val otherPacks = packModels.filter { it.packId != data.selectedPackId }
        val stickerModels = data.editorStickers.mapIndexed { index, entity ->
            mapStickerToUiModel(entity = entity, index = index)
        }
        val editorLoading = data.selectedPackId.isNotEmpty() &&
            (!data.hasLoadedPacks || !data.hasLoadedEditorStickers)
        return MyPacksUiState(
            isLoading = !data.hasLoadedPacks,
            packs = packModels,
            editorState = PackEditorUiState(
                packId = data.selectedPackId,
                pack = selectedPack,
                stickers = stickerModels,
                otherPacks = otherPacks,
                isLoading = editorLoading
            ),
            feedbackMessage = data.feedbackMessage,
            errorMessage = data.errorMessage,
            lastShareResult = data.lastShareResult
        )
    }

    private fun mapPackToUiModel(
        entity: StickerPackEntity,
        index: Int,
        allPacks: List<StickerPackEntity>
    ): MyPackItemUiModel {
        val isCustom = entity.sourceType == SOURCE_TYPE_CUSTOM
        val prev = allPacks.getOrNull(index - 1)
        val next = allPacks.getOrNull(index + 1)
        val canMoveUp = prev != null && (prev.sourceType == SOURCE_TYPE_CUSTOM) == isCustom
        val canMoveDown = next != null && (next.sourceType == SOURCE_TYPE_CUSTOM) == isCustom
        return MyPackItemUiModel(
            packId = entity.packId,
            name = entity.name,
            sourceType = entity.sourceType,
            isCustom = isCustom,
            sourceLabel = resolveSourceLabel(entity.sourceType),
            stickerCount = entity.stickerCount,
            sizeText = formatSizeBytes(entity.sizeBytes),
            coverModel = resolveLocalFile(entity.coverPath),
            isVisibleOnKeyboard = entity.isVisibleOnKeyboard,
            sortOrder = entity.sortOrder,
            canMoveUp = canMoveUp,
            canMoveDown = canMoveDown
        )
    }

    private fun mapStickerToUiModel(
        entity: StickerEntity,
        index: Int
    ): EditableStickerUiModel {
        val parsedTags = entity.tagsRaw
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val displayLabel = parsedTags.firstOrNull() ?: "Sticker ${index + 1}"
        return EditableStickerUiModel(
            stickerId = entity.stickerId,
            packId = entity.packId,
            imageModel = resolveLocalFile(entity.filePath),
            displayLabel = displayLabel,
            tagsRaw = entity.tagsRaw,
            tags = parsedTags,
            isFavorite = entity.isFavorite,
            sizeText = formatSizeBytes(entity.sizeBytes)
        )
    }

    private fun resolveLocalFile(relativePath: String): File? {
        if (relativePath.isBlank()) {
            return null
        }
        return try {
            stickerFileStore.resolveRelativeFile(relativePath).takeIf { it.isFile }
        } catch (_: SecurityException) {
            null
        }
    }

    private fun resolveSourceLabel(sourceType: String): String {
        return when (sourceType) {
            SOURCE_TYPE_CUSTOM -> "Bộ cá nhân"
            SOURCE_TYPE_BUNDLED -> "Bộ có sẵn"
            else -> "Bộ đã tải"
        }
    }

    private fun formatSizeBytes(sizeBytes: Long): String {
        val safeBytes = sizeBytes.coerceAtLeast(0L)
        if (safeBytes == 0L) {
            return "0 KB"
        }
        return if (safeBytes >= BYTES_PER_MEGABYTE) {
            String.format(Locale.US, "%.1f MB", safeBytes.toDouble() / BYTES_PER_MEGABYTE)
        } else {
            val kb = ((safeBytes + BYTES_PER_KILOBYTE - 1L) / BYTES_PER_KILOBYTE).coerceAtLeast(1L)
            "$kb KB"
        }
    }

    companion object {
        const val MAX_PACK_NAME_LENGTH = StickerRepository.MAX_PACK_NAME_LENGTH
        const val ERROR_PACK_NAME_BLANK = "Tên bộ sticker không được để trống."
        const val ERROR_PACK_NAME_TOO_LONG =
            "Tên bộ sticker tối đa ${StickerRepository.MAX_PACK_NAME_LENGTH} ký tự."
        const val ERROR_PACK_NAME_INVALID_CHARS =
            "Tên bộ chứa ký tự không hợp lệ hoặc không có chữ/số."

        private const val MSG_CREATE_PACK_FAILED = "Không thể tạo bộ sticker mới. Vui lòng thử lại."
        private const val MSG_RENAME_PACK_FAILED = "Không thể đổi tên bộ sticker."
        private const val MSG_DELETE_PACK_SUCCESS = "Đã xóa bộ sticker."
        private const val MSG_DELETE_PACK_FAILED = "Không thể xóa bộ sticker này."
        private const val MSG_UPDATE_TAGS_SUCCESS = "Đã cập nhật từ khóa sticker."
        private const val MSG_UPDATE_TAGS_FAILED = "Không thể cập nhật từ khóa sticker."
        private const val MSG_MOVE_STICKER_SUCCESS = "Đã chuyển sticker sang bộ khác."
        private const val MSG_MOVE_STICKER_FAILED = "Không thể chuyển sticker."
        private const val MSG_DELETE_STICKER_SUCCESS = "Đã xóa sticker."
        private const val MSG_DELETE_STICKER_FAILED = "Không thể xóa sticker này."
        private const val MSG_STICKER_NOT_FOUND = "Không tìm thấy sticker cần chia sẻ."
        private const val MSG_SHARE_OPENED = "Đang mở chia sẻ sticker."

        private val FORBIDDEN_PACK_NAME_CHARS_REGEX = Regex("[/\\\\<>:\"|?*]")
        private val CONTROL_CHARS_REGEX = Regex("[\\u0000-\\u001F\\u007F]+")
        private val MULTI_SPACE_REGEX = Regex("\\s+")

        fun validateAndSanitizePackName(rawName: String): PackNameValidation {
            if (rawName.contains('\u0000') ||
                rawName.contains("..") ||
                FORBIDDEN_PACK_NAME_CHARS_REGEX.containsMatchIn(rawName)
            ) {
                return PackNameValidation.Invalid(ERROR_PACK_NAME_INVALID_CHARS)
            }
            val sanitized = CONTROL_CHARS_REGEX.replace(rawName, " ")
                .replace(MULTI_SPACE_REGEX, " ")
                .trim()
            return when {
                sanitized.isEmpty() -> PackNameValidation.Invalid(ERROR_PACK_NAME_BLANK)
                sanitized.length > MAX_PACK_NAME_LENGTH ->
                    PackNameValidation.Invalid(ERROR_PACK_NAME_TOO_LONG)
                InputSanitizer.sanitizeFtsToken(sanitized).isEmpty() ->
                    PackNameValidation.Invalid(ERROR_PACK_NAME_INVALID_CHARS)
                else -> PackNameValidation.Valid(sanitized)
            }
        }

        fun factory(appContainer: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                MyPacksViewModel(
                    stickerRepository = appContainer.stickerRepository,
                    stickerDeliveryManager = appContainer.stickerDeliveryManager,
                    stickerFileStore = appContainer.stickerFileStore
                )
            }
        }
    }
}
