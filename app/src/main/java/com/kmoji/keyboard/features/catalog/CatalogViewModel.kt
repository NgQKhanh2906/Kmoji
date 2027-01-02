@file:Suppress("TooManyFunctions")

package com.kmoji.keyboard.features.catalog

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.kmoji.keyboard.data.local.entity.StickerPackEntity
import com.kmoji.keyboard.data.remote.dto.CatalogCategoryDto
import com.kmoji.keyboard.data.remote.dto.CatalogDto
import com.kmoji.keyboard.data.remote.dto.CatalogPackDto
import com.kmoji.keyboard.data.remote.dto.PackManifestDto
import com.kmoji.keyboard.data.repository.CatalogLoadResult
import com.kmoji.keyboard.data.repository.CatalogRepository
import com.kmoji.keyboard.data.repository.StickerRepository
import com.kmoji.keyboard.data.repository.VietnameseTagNormalizer
import com.kmoji.keyboard.di.AppContainer
import com.kmoji.keyboard.ui.components.CatalogPackUiModel
import com.kmoji.keyboard.ui.components.PackDownloadUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import java.util.Locale

private const val BYTES_PER_KILOBYTE = 1024L
private const val BYTES_PER_MEGABYTE = 1024L * 1024L
private const val MAX_PREVIEW_COUNT = 4
private const val MAX_PERCENT = 100

@Immutable
data class CatalogCategoryUiModel(
    val id: String,
    val label: String
)

@Immutable
data class CatalogStickerPreviewUiModel(
    val stickerId: String,
    val imageModel: Any?,
    val label: String,
    val tags: List<String> = emptyList()
)

@Immutable
data class PackDetailUiState(
    val packId: String = "",
    val pack: CatalogPackUiModel? = null,
    val attributionUrl: String = "",
    val sampleTags: List<String> = emptyList(),
    val stickers: List<CatalogStickerPreviewUiModel> = emptyList(),
    val isLoading: Boolean = false,
    val isOfflineCached: Boolean = false,
    val offlineMessage: String? = null,
    val errorMessage: String? = null
)

sealed interface CatalogContentState {
    data object Loading : CatalogContentState
    data class Error(val errorCode: String, val message: String) : CatalogContentState
    data class Loaded(
        val isOfflineCached: Boolean = false,
        val offlineMessage: String? = null
    ) : CatalogContentState
}

@Immutable
data class CatalogUiState(
    val contentState: CatalogContentState = CatalogContentState.Loading,
    val categories: List<CatalogCategoryUiModel> = listOf(
        CatalogCategoryUiModel(
            id = CatalogViewModel.CATEGORY_ALL,
            label = CatalogViewModel.LABEL_ALL
        )
    ),
    val selectedCategoryId: String = CatalogViewModel.CATEGORY_ALL,
    val searchQuery: String = "",
    val allPacks: List<CatalogPackUiModel> = emptyList(),
    val filteredPacks: List<CatalogPackUiModel> = emptyList(),
    val downloadErrorMessage: String? = null,
    val detailState: PackDetailUiState = PackDetailUiState()
)

sealed interface PackDownloadWorkStatus {
    data object Idle : PackDownloadWorkStatus
    data class Enqueued(val progressPercent: Int = 0) : PackDownloadWorkStatus
    data class Running(val progressPercent: Int) : PackDownloadWorkStatus
    data object Succeeded : PackDownloadWorkStatus
    data class Failed(val errorCode: String?, val userMessage: String?) : PackDownloadWorkStatus
}

interface PackDownloadController {
    fun enqueueDownload(pack: CatalogPackDto)
    fun observeDownload(packId: String): Flow<PackDownloadWorkStatus>
}

class WorkManagerPackDownloadController(
    context: Context
) : PackDownloadController {

    private val appContext: Context = context.applicationContext ?: context

    override fun enqueueDownload(pack: CatalogPackDto) {
        val manager = workManagerOrNull() ?: return
        val request = PackDownloadWorker.createWorkRequest(
            packId = pack.packId,
            downloadUrl = pack.downloadUrl,
            expectedSha256 = pack.sha256,
            expectedSizeBytes = pack.sizeBytes
        )
        manager.enqueueUniqueWork(
            PackDownloadWorker.uniqueWorkName(pack.packId),
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    override fun observeDownload(packId: String): Flow<PackDownloadWorkStatus> {
        val manager = workManagerOrNull() ?: return flowOf(PackDownloadWorkStatus.Idle)
        return manager.getWorkInfosForUniqueWorkFlow(PackDownloadWorker.uniqueWorkName(packId))
            .map(::mapWorkInfosToStatus)
    }

    private fun workManagerOrNull(): WorkManager? {
        return try {
            WorkManager.getInstance(appContext)
        } catch (_: IllegalStateException) {
            null
        }
    }

    private fun mapWorkInfosToStatus(workInfos: List<WorkInfo>): PackDownloadWorkStatus {
        val relevant = workInfos.firstOrNull { info ->
            info.state == WorkInfo.State.RUNNING ||
                info.state == WorkInfo.State.ENQUEUED ||
                info.state == WorkInfo.State.BLOCKED
        } ?: workInfos.firstOrNull() ?: return PackDownloadWorkStatus.Idle

        return when (relevant.state) {
            WorkInfo.State.RUNNING -> {
                val progress = relevant.progress
                    .getInt(PackDownloadWorker.KEY_PROGRESS_PERCENT, 0)
                    .coerceIn(0, MAX_PERCENT)
                PackDownloadWorkStatus.Running(progress)
            }
            WorkInfo.State.ENQUEUED,
            WorkInfo.State.BLOCKED -> PackDownloadWorkStatus.Enqueued(0)
            WorkInfo.State.SUCCEEDED -> PackDownloadWorkStatus.Succeeded
            WorkInfo.State.FAILED -> PackDownloadWorkStatus.Failed(
                errorCode = relevant.outputData.getString(PackDownloadWorker.KEY_ERROR_CODE),
                userMessage = relevant.outputData.getString(PackDownloadWorker.KEY_ERROR_MESSAGE)
            )
            WorkInfo.State.CANCELLED -> PackDownloadWorkStatus.Idle
        }
    }
}

private data class DetailLoadSnapshot(
    val packId: String = "",
    val manifest: PackManifestDto? = null,
    val isLoading: Boolean = false,
    val isOfflineCached: Boolean = false,
    val offlineMessage: String? = null,
    val errorMessage: String? = null
)

private data class InternalCatalogData(
    val catalog: CatalogDto? = null,
    val contentState: CatalogContentState = CatalogContentState.Loading,
    val selectedCategoryId: String = CatalogViewModel.CATEGORY_ALL,
    val searchQuery: String = "",
    val installedPacks: Map<String, StickerPackEntity> = emptyMap(),
    val downloadStatuses: Map<String, PackDownloadWorkStatus> = emptyMap(),
    val sessionActiveDownloads: Set<String> = emptySet(),
    val downloadErrorMessage: String? = null,
    val detail: DetailLoadSnapshot = DetailLoadSnapshot()
)

class CatalogViewModel(
    private val catalogRepository: CatalogRepository,
    private val stickerRepository: StickerRepository,
    private val downloadController: PackDownloadController,
    autoLoad: Boolean = true,
    private val overrideScope: CoroutineScope? = null
) : ViewModel() {

    private val scope: CoroutineScope
        get() = overrideScope ?: viewModelScope

    private val internalState = MutableStateFlow(InternalCatalogData())
    private val _uiState = MutableStateFlow(CatalogUiState())
    val uiState: StateFlow<CatalogUiState> = _uiState.asStateFlow()

    private var catalogLoadJob: Job? = null
    private var detailLoadJob: Job? = null
    private var downloadObserverJob: Job? = null
    private var observedPackIds: Set<String> = emptySet()

    init {
        observeInstalledPacks()
        if (autoLoad) {
            loadCatalog(forceRefresh = false)
        }
    }

    fun loadCatalog(forceRefresh: Boolean = false) {
        catalogLoadJob?.cancel()
        catalogLoadJob = scope.launch {
            if (internalState.value.catalog == null) {
                updateState { it.copy(contentState = CatalogContentState.Loading) }
            }
            applyCatalogLoadResult(catalogRepository.loadCatalog(forceRefresh = forceRefresh))
        }
    }

    fun retry() {
        loadCatalog(forceRefresh = true)
    }

    fun selectCategory(categoryId: String) {
        updateState { it.copy(selectedCategoryId = categoryId) }
    }

    fun onSearchQueryChange(query: String) {
        updateState { it.copy(searchQuery = query) }
    }

    fun resetFilters() {
        updateState {
            it.copy(
                selectedCategoryId = CATEGORY_ALL,
                searchQuery = ""
            )
        }
    }

    fun downloadPack(packId: String) {
        val targetPack = internalState.value.catalog?.packs?.firstOrNull { it.packId == packId }
            ?: return
        updateState { current ->
            current.copy(
                sessionActiveDownloads = current.sessionActiveDownloads + packId,
                downloadStatuses = current.downloadStatuses + (packId to PackDownloadWorkStatus.Enqueued(0)),
                downloadErrorMessage = null
            )
        }
        downloadController.enqueueDownload(targetPack)
    }

    fun deletePack(packId: String) {
        scope.launch {
            stickerRepository.deletePack(packId)
        }
    }

    fun dismissDownloadError() {
        updateState { it.copy(downloadErrorMessage = null) }
    }

    fun loadPackDetail(packId: String, forceRefresh: Boolean = false) {
        detailLoadJob?.cancel()
        detailLoadJob = scope.launch {
            updateState {
                it.copy(
                    detail = DetailLoadSnapshot(
                        packId = packId,
                        isLoading = true
                    )
                )
            }
            if (internalState.value.catalog == null) {
                applyCatalogLoadResult(catalogRepository.loadCatalog(forceRefresh = false))
            }
            val catalogPack = internalState.value.catalog?.packs?.firstOrNull { it.packId == packId }
            val result = catalogRepository.loadPackManifest(
                packId = packId,
                manifestPath = catalogPack?.manifestUrl,
                forceRefresh = forceRefresh
            )
            applyDetailLoadResult(packId, result)
        }
    }

    private fun observeInstalledPacks() {
        scope.launch {
            stickerRepository.observeAllPacks().collect { packs ->
                val byId = packs.associateBy { it.packId }
                updateState { it.copy(installedPacks = byId) }
            }
        }
    }

    private fun applyCatalogLoadResult(result: CatalogLoadResult<CatalogDto>) {
        when (result) {
            is CatalogLoadResult.Fresh -> {
                observePackDownloads(result.data.packs.map { it.packId })
                updateState {
                    it.copy(
                        catalog = result.data,
                        contentState = CatalogContentState.Loaded(isOfflineCached = false)
                    )
                }
            }
            is CatalogLoadResult.Cached -> {
                observePackDownloads(result.data.packs.map { it.packId })
                updateState {
                    it.copy(
                        catalog = result.data,
                        contentState = CatalogContentState.Loaded(isOfflineCached = false)
                    )
                }
            }
            is CatalogLoadResult.OfflineCached -> {
                observePackDownloads(result.data.packs.map { it.packId })
                updateState {
                    it.copy(
                        catalog = result.data,
                        contentState = CatalogContentState.Loaded(
                            isOfflineCached = true,
                            offlineMessage = result.userMessage
                        )
                    )
                }
            }
            is CatalogLoadResult.Failure -> {
                updateState {
                    it.copy(
                        contentState = CatalogContentState.Error(
                            errorCode = result.errorCode,
                            message = result.userMessage
                        )
                    )
                }
            }
        }
    }

    private fun applyDetailLoadResult(
        packId: String,
        result: CatalogLoadResult<PackManifestDto>
    ) {
        val nextDetail = when (result) {
            is CatalogLoadResult.Fresh -> DetailLoadSnapshot(
                packId = packId,
                manifest = result.data,
                isLoading = false
            )
            is CatalogLoadResult.Cached -> DetailLoadSnapshot(
                packId = packId,
                manifest = result.data,
                isLoading = false
            )
            is CatalogLoadResult.OfflineCached -> DetailLoadSnapshot(
                packId = packId,
                manifest = result.data,
                isLoading = false,
                isOfflineCached = true,
                offlineMessage = result.userMessage
            )
            is CatalogLoadResult.Failure -> DetailLoadSnapshot(
                packId = packId,
                manifest = null,
                isLoading = false,
                errorMessage = result.userMessage
            )
        }
        updateState { it.copy(detail = nextDetail) }
    }

    private fun observePackDownloads(packIds: List<String>) {
        val nextSet = packIds.toSet()
        if (nextSet == observedPackIds && downloadObserverJob?.isActive == true) {
            return
        }
        observedPackIds = nextSet
        downloadObserverJob?.cancel()
        if (nextSet.isEmpty()) {
            return
        }
        downloadObserverJob = scope.launch {
            nextSet.forEach { packId ->
                launch {
                    downloadController.observeDownload(packId).collect { status ->
                        onDownloadStatusChanged(packId, status)
                    }
                }
            }
        }
    }

    private fun onDownloadStatusChanged(packId: String, status: PackDownloadWorkStatus) {
        updateState { current ->
            if (isStaleInitialIdle(packId, status, current)) {
                return@updateState current
            }
            val updatedStatuses = current.downloadStatuses + (packId to status)
            val wasActive = packId in current.sessionActiveDownloads
            val nextSessionDownloads = when (status) {
                is PackDownloadWorkStatus.Enqueued,
                is PackDownloadWorkStatus.Running -> current.sessionActiveDownloads
                is PackDownloadWorkStatus.Succeeded,
                is PackDownloadWorkStatus.Failed,
                is PackDownloadWorkStatus.Idle -> current.sessionActiveDownloads - packId
            }
            val nextError = if (status is PackDownloadWorkStatus.Failed && wasActive) {
                status.userMessage?.takeIf { it.isNotBlank() } ?: DEFAULT_DOWNLOAD_ERROR_MSG
            } else {
                current.downloadErrorMessage
            }
            current.copy(
                downloadStatuses = updatedStatuses,
                sessionActiveDownloads = nextSessionDownloads,
                downloadErrorMessage = nextError
            )
        }
    }

    private fun isStaleInitialIdle(
        packId: String,
        status: PackDownloadWorkStatus,
        current: InternalCatalogData
    ): Boolean {
        if (status !is PackDownloadWorkStatus.Idle || packId !in current.sessionActiveDownloads) {
            return false
        }
        val previous = current.downloadStatuses[packId]
        return previous is PackDownloadWorkStatus.Enqueued ||
            previous is PackDownloadWorkStatus.Running
    }

    private fun updateState(transform: (InternalCatalogData) -> InternalCatalogData) {
        val snapshot = internalState.updateAndGet(transform)
        _uiState.value = buildCatalogUiState(snapshot)
    }

    private fun buildCatalogUiState(data: InternalCatalogData): CatalogUiState {
        val categories = buildCategoryModels(data.catalog?.categories.orEmpty(), data.catalog?.packs.orEmpty())
        val categoryLabels = categories.associate { it.id to it.label }
        val remotePacks = data.catalog?.packs.orEmpty()
        val uiModelsById = remotePacks.associate { dto ->
            dto.packId to mapPackToUiModel(dto, categoryLabels, data)
        }
        val allPacks = remotePacks.mapNotNull { uiModelsById[it.packId] }
        val filteredPacks = remotePacks
            .filter { dto -> matchesFilters(dto, data.selectedCategoryId, data.searchQuery) }
            .mapNotNull { uiModelsById[it.packId] }

        return CatalogUiState(
            contentState = data.contentState,
            categories = categories,
            selectedCategoryId = data.selectedCategoryId,
            searchQuery = data.searchQuery,
            allPacks = allPacks,
            filteredPacks = filteredPacks,
            downloadErrorMessage = data.downloadErrorMessage,
            detailState = buildDetailUiState(data, uiModelsById)
        )
    }

    private fun buildCategoryModels(
        rawCategories: List<CatalogCategoryDto>,
        packs: List<CatalogPackDto>
    ): List<CatalogCategoryUiModel> {
        val models = rawCategories.map { CatalogCategoryUiModel(id = it.id, label = it.label) }
            .ifEmpty {
                packs.map { it.category }.distinct().map { id ->
                    CatalogCategoryUiModel(id = id, label = id)
                }
            }
        val hasAll = models.any { it.id.equals(CATEGORY_ALL, ignoreCase = true) }
        return if (hasAll) {
            models
        } else {
            listOf(CatalogCategoryUiModel(id = CATEGORY_ALL, label = LABEL_ALL)) + models
        }
    }

    private fun mapPackToUiModel(
        dto: CatalogPackDto,
        categoryLabels: Map<String, String>,
        data: InternalCatalogData
    ): CatalogPackUiModel {
        val previewPaths = dto.previewUrls.ifEmpty { listOf(dto.coverUrl) }.take(MAX_PREVIEW_COUNT)
        val previewModels = previewPaths.map { path -> safeResolveMediaUrl(path) }
        val downloadState = resolveDownloadUiState(
            pack = dto,
            installedPack = data.installedPacks[dto.packId],
            workStatus = data.downloadStatuses[dto.packId]
        )
        return CatalogPackUiModel(
            packId = dto.packId,
            title = dto.name,
            category = categoryLabels[dto.category] ?: dto.category,
            author = dto.author,
            license = dto.license,
            stickerCount = dto.stickerCount,
            sizeText = formatPackSize(dto.sizeBytes),
            previewModels = previewModels,
            downloadState = downloadState
        )
    }

    private fun resolveDownloadUiState(
        pack: CatalogPackDto,
        installedPack: StickerPackEntity?,
        workStatus: PackDownloadWorkStatus?
    ): PackDownloadUiState {
        return when (workStatus) {
            is PackDownloadWorkStatus.Running ->
                PackDownloadUiState.Downloading(workStatus.progressPercent.coerceIn(0, MAX_PERCENT))
            is PackDownloadWorkStatus.Enqueued ->
                PackDownloadUiState.Downloading(workStatus.progressPercent.coerceIn(0, MAX_PERCENT))
            else -> when {
                installedPack == null -> PackDownloadUiState.NotDownloaded
                pack.version > installedPack.version -> PackDownloadUiState.UpdateAvailable
                else -> PackDownloadUiState.Downloaded
            }
        }
    }

    private fun buildDetailUiState(
        data: InternalCatalogData,
        uiModelsById: Map<String, CatalogPackUiModel>
    ): PackDetailUiState {
        val detail = data.detail
        if (detail.packId.isEmpty()) {
            return PackDetailUiState()
        }
        val remotePack = data.catalog?.packs?.firstOrNull { it.packId == detail.packId }
        val packUiModel = uiModelsById[detail.packId]
        val stickers = buildDetailStickerPreviews(detail.packId, detail.manifest, remotePack)
        return PackDetailUiState(
            packId = detail.packId,
            pack = packUiModel,
            attributionUrl = detail.manifest?.attributionUrl?.takeIf { it.isNotBlank() }
                ?: remotePack?.attributionUrl.orEmpty(),
            sampleTags = remotePack?.sampleTags.orEmpty(),
            stickers = stickers,
            isLoading = detail.isLoading,
            isOfflineCached = detail.isOfflineCached,
            offlineMessage = detail.offlineMessage,
            errorMessage = detail.errorMessage
        )
    }

    private fun buildDetailStickerPreviews(
        packId: String,
        manifest: PackManifestDto?,
        remotePack: CatalogPackDto?
    ): List<CatalogStickerPreviewUiModel> {
        if (manifest != null) {
            return manifest.stickers
                .sortedBy { it.position }
                .map { sticker ->
                    val label = sticker.tags.firstOrNull()?.takeIf { it.isNotBlank() }
                        ?: sticker.stickerId
                    CatalogStickerPreviewUiModel(
                        stickerId = sticker.stickerId,
                        imageModel = safeResolveMediaUrl("packs/$packId/previews/${sticker.file}"),
                        label = label,
                        tags = sticker.tags
                    )
                }
        }
        val fallbackPreviews = remotePack?.previewUrls.orEmpty()
        return fallbackPreviews.mapIndexed { index, path ->
            CatalogStickerPreviewUiModel(
                stickerId = "${packId}_preview_$index",
                imageModel = safeResolveMediaUrl(path),
                label = remotePack?.sampleTags?.getOrNull(index) ?: "Sticker ${index + 1}"
            )
        }
    }

    private fun matchesFilters(
        pack: CatalogPackDto,
        selectedCategoryId: String,
        rawQuery: String
    ): Boolean {
        val categoryMatches = selectedCategoryId.equals(CATEGORY_ALL, ignoreCase = true) ||
            pack.category.equals(selectedCategoryId, ignoreCase = true)
        if (!categoryMatches) {
            return false
        }
        val trimmedQuery = rawQuery.trim()
        if (trimmedQuery.isEmpty()) {
            return true
        }
        val normalizedQuery = VietnameseTagNormalizer.normalize(trimmedQuery)
        val lowerQuery = trimmedQuery.lowercase(Locale.ROOT)
        val searchableParts = buildList {
            add(pack.name)
            add(pack.author)
            add(pack.category)
            addAll(pack.sampleTags)
        }
        return searchableParts.any { text ->
            val matchesRaw = text.lowercase(Locale.ROOT).contains(lowerQuery)
            val matchesNormalized = normalizedQuery.isNotEmpty() &&
                VietnameseTagNormalizer.normalize(text).contains(normalizedQuery)
            matchesRaw || matchesNormalized
        }
    }

    private fun safeResolveMediaUrl(relativePath: String): String? {
        if (relativePath.isBlank()) {
            return null
        }
        return try {
            catalogRepository.resolveMediaUrl(relativePath)
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    companion object {
        const val CATEGORY_ALL = "all"
        const val LABEL_ALL = "Tất cả"
        private const val DEFAULT_DOWNLOAD_ERROR_MSG =
            "Không thể tải bộ sticker này. Vui lòng thử lại."

        fun factory(appContainer: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                CatalogViewModel(
                    catalogRepository = appContainer.catalogRepository,
                    stickerRepository = appContainer.stickerRepository,
                    downloadController = WorkManagerPackDownloadController(
                        context = appContainer.applicationContext
                    )
                )
            }
        }
    }
}

internal fun formatPackSize(sizeBytes: Long): String {
    val safeBytes = sizeBytes.coerceAtLeast(0L)
    return if (safeBytes >= BYTES_PER_MEGABYTE) {
        String.format(Locale.US, "%.1f MB", safeBytes.toDouble() / BYTES_PER_MEGABYTE)
    } else {
        val kb = ((safeBytes + BYTES_PER_KILOBYTE - 1L) / BYTES_PER_KILOBYTE).coerceAtLeast(1L)
        "$kb KB"
    }
}
