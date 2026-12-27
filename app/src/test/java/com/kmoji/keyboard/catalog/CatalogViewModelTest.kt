@file:Suppress("TooManyFunctions")

package com.kmoji.keyboard.catalog

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.data.local.GifCacheStore
import com.kmoji.keyboard.data.local.KmojiDatabase
import com.kmoji.keyboard.data.local.PngCacheStore
import com.kmoji.keyboard.data.local.StickerFileStore
import com.kmoji.keyboard.data.local.entity.StickerPackEntity
import com.kmoji.keyboard.data.remote.CatalogApiService
import com.kmoji.keyboard.data.remote.dto.CatalogPackDto
import com.kmoji.keyboard.data.repository.CatalogRepository
import com.kmoji.keyboard.data.repository.StickerRepository
import com.kmoji.keyboard.di.AppContainer
import com.kmoji.keyboard.features.catalog.CatalogContentState
import com.kmoji.keyboard.features.catalog.CatalogScreenContent
import com.kmoji.keyboard.features.catalog.CatalogStickerPreviewUiModel
import com.kmoji.keyboard.features.catalog.CatalogUiState
import com.kmoji.keyboard.features.catalog.CatalogViewModel
import com.kmoji.keyboard.features.catalog.PackDetailScreenContent
import com.kmoji.keyboard.features.catalog.PackDetailUiState
import com.kmoji.keyboard.features.catalog.PackDownloadController
import com.kmoji.keyboard.features.catalog.PackDownloadWorker
import com.kmoji.keyboard.features.catalog.PackDownloadWorkStatus
import com.kmoji.keyboard.ui.components.CatalogPackUiModel
import com.kmoji.keyboard.ui.components.PackDownloadUiState
import com.kmoji.keyboard.ui.theme.KmojiTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
class CatalogViewModelTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var database: KmojiDatabase
    private lateinit var stickerRepository: StickerRepository
    private lateinit var catalogRepository: CatalogRepository
    private lateinit var server: MockWebServer
    private lateinit var downloadController: FakePackDownloadController
    private lateinit var testScope: CoroutineScope

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        database = KmojiDatabase.createInMemory(context)
        server = MockWebServer()
        server.start()
        testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        downloadController = FakePackDownloadController()

        val client = OkHttpClient.Builder()
            .connectTimeout(2, TimeUnit.SECONDS)
            .readTimeout(2, TimeUnit.SECONDS)
            .build()
        val apiService = CatalogApiService(
            baseUrl = server.url("/v1/").toString(),
            okHttpClient = client,
            allowCleartextForTests = true,
            ioDispatcher = Dispatchers.Unconfined
        )
        catalogRepository = CatalogRepository(
            database = database,
            apiService = apiService,
            ioDispatcher = Dispatchers.Unconfined
        )
        stickerRepository = StickerRepository(
            database = database,
            stickerFileStore = StickerFileStore(context),
            gifCacheStore = GifCacheStore.create(context),
            pngCacheStore = PngCacheStore.create(context),
            ioDispatcher = Dispatchers.Unconfined
        )
    }

    @After
    fun tearDown() {
        testScope.cancel()
        server.shutdown()
        database.close()
    }

    @Test
    fun initialStateIsLoadingThenLoadsRealCatalogList(): Unit = runBlocking {
        val viewModel = createViewModel(autoLoad = false)
        assertThat(viewModel.uiState.value.contentState).isEqualTo(CatalogContentState.Loading)

        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("ETag", "\"catalog-v1\"")
                .setBody(SAMPLE_CATALOG_JSON)
        )
        viewModel.loadCatalog()

        val loaded = waitForState(viewModel) { it.contentState is CatalogContentState.Loaded }
        val contentState = loaded.contentState as? CatalogContentState.Loaded
            ?: error("Expected Loaded")
        assertThat(contentState.isOfflineCached).isFalse()
        assertThat(loaded.categories.map { it.id })
            .containsExactly("all", "vn_meme", "daily", "cute")
            .inOrder()
        assertThat(loaded.filteredPacks).hasSize(2)
        assertThat(loaded.filteredPacks[0].packId).isEqualTo("pack_student")
        assertThat(loaded.filteredPacks[0].category).isEqualTo("Meme Việt Nam")
        assertThat(loaded.filteredPacks[0].sizeText).isEqualTo("327 KB")
        assertThat(loaded.filteredPacks[0].downloadState)
            .isEqualTo(PackDownloadUiState.NotDownloaded)
        assertThat(loaded.filteredPacks[1].sizeText).isEqualTo("1.5 MB")
        assertThat(loaded.filteredPacks[0].previewModels.first().toString())
            .endsWith("/v1/packs/pack_student/previews/01.webp")
    }

    @Test
    fun categoryFilterAndResetFiltersWork(): Unit = runBlocking {
        enqueueCatalogOk()
        val viewModel = createViewModel(autoLoad = true)
        waitForState(viewModel) { it.allPacks.size == 2 }

        viewModel.selectCategory("daily")
        assertThat(viewModel.uiState.value.filteredPacks.map { it.packId })
            .containsExactly("pack_food")

        viewModel.selectCategory("cute")
        assertThat(viewModel.uiState.value.filteredPacks).isEmpty()

        viewModel.resetFilters()
        assertThat(viewModel.uiState.value.selectedCategoryId)
            .isEqualTo(CatalogViewModel.CATEGORY_ALL)
        assertThat(viewModel.uiState.value.filteredPacks).hasSize(2)
    }

    @Test
    fun searchQueryMatchesVietnameseAccentInsensitiveAndTags(): Unit = runBlocking {
        enqueueCatalogOk()
        val viewModel = createViewModel(autoLoad = true)
        waitForState(viewModel) { it.allPacks.size == 2 }

        viewModel.onSearchQueryChange("tra sua")
        assertThat(viewModel.uiState.value.filteredPacks.map { it.packId })
            .containsExactly("pack_food")

        viewModel.onSearchQueryChange("deadline")
        assertThat(viewModel.uiState.value.filteredPacks.map { it.packId })
            .containsExactly("pack_student")

        viewModel.onSearchQueryChange("khong_khop_tu_khoa")
        assertThat(viewModel.uiState.value.filteredPacks).isEmpty()

        viewModel.resetFilters()
        assertThat(viewModel.uiState.value.searchQuery).isEmpty()
        assertThat(viewModel.uiState.value.filteredPacks).hasSize(2)
    }

    @Test
    fun offlineLoadFallsBackToCatalogCacheWithOfflineBanner(): Unit = runBlocking {
        enqueueCatalogOk()
        val viewModel = createViewModel(autoLoad = true)
        waitForState(viewModel) { it.allPacks.size == 2 }

        server.shutdown()
        viewModel.loadCatalog(forceRefresh = true)

        val offlineState = waitForState(viewModel) { state ->
            val loaded = state.contentState as? CatalogContentState.Loaded
            loaded?.isOfflineCached == true
        }
        val loaded = offlineState.contentState as? CatalogContentState.Loaded
            ?: error("Expected Loaded")
        assertThat(loaded.isOfflineCached).isTrue()
        assertThat(loaded.offlineMessage).isNotEmpty()
        assertThat(offlineState.filteredPacks).hasSize(2)
    }

    @Test
    fun downloadProgressTransitionsFromPercentToDownloadedAndDeleteReverts(): Unit = runBlocking {
        enqueueCatalogOk()
        val viewModel = createViewModel(autoLoad = true)
        waitForState(viewModel) { it.allPacks.size == 2 }

        viewModel.downloadPack("pack_student")
        assertThat(downloadController.enqueuedPackIds).containsExactly("pack_student")
        assertThat(packState(viewModel, "pack_student"))
            .isEqualTo(PackDownloadUiState.Downloading(0))

        downloadController.emitStatus("pack_student", PackDownloadWorkStatus.Running(35))
        waitForState(viewModel) { state ->
            state.allPacks.firstOrNull { it.packId == "pack_student" }?.downloadState ==
                PackDownloadUiState.Downloading(35)
        }
        assertThat(packState(viewModel, "pack_student"))
            .isEqualTo(PackDownloadUiState.Downloading(35))

        downloadController.emitStatus("pack_student", PackDownloadWorkStatus.Running(85))
        waitForState(viewModel) { state ->
            state.allPacks.firstOrNull { it.packId == "pack_student" }?.downloadState ==
                PackDownloadUiState.Downloading(85)
        }
        assertThat(packState(viewModel, "pack_student"))
            .isEqualTo(PackDownloadUiState.Downloading(85))

        insertInstalledPack(packId = "pack_student", version = 1)
        downloadController.emitStatus("pack_student", PackDownloadWorkStatus.Succeeded)

        val downloadedState = waitForState(viewModel) { state ->
            state.allPacks.firstOrNull { it.packId == "pack_student" }?.downloadState ==
                PackDownloadUiState.Downloaded
        }
        assertThat(downloadedState.downloadErrorMessage).isNull()

        viewModel.deletePack("pack_student")
        val revertedState = waitForState(viewModel) { state ->
            state.allPacks.firstOrNull { it.packId == "pack_student" }?.downloadState ==
                PackDownloadUiState.NotDownloaded
        }
        assertThat(revertedState.allPacks.first { it.packId == "pack_student" }.downloadState)
            .isEqualTo(PackDownloadUiState.NotDownloaded)
    }

    @Test
    fun updateAvailableAppearsWhenRemoteVersionExceedsInstalled(): Unit = runBlocking {
        insertInstalledPack(packId = "pack_student", version = 1)
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(SAMPLE_CATALOG_JSON.replace("\"version\": 1", "\"version\": 2"))
        )

        val viewModel = createViewModel(autoLoad = true)
        val state = waitForState(viewModel) { current ->
            current.allPacks.firstOrNull { it.packId == "pack_student" }?.downloadState ==
                PackDownloadUiState.UpdateAvailable
        }
        assertThat(state.allPacks.first { it.packId == "pack_student" }.downloadState)
            .isEqualTo(PackDownloadUiState.UpdateAvailable)
    }

    @Test
    fun downloadFailureSurfacesErrorAndCanBeDismissed(): Unit = runBlocking {
        enqueueCatalogOk()
        val viewModel = createViewModel(autoLoad = true)
        waitForState(viewModel) { it.allPacks.size == 2 }

        viewModel.downloadPack("pack_student")
        downloadController.emitStatus(
            "pack_student",
            PackDownloadWorkStatus.Failed(
                errorCode = PackDownloadWorker.ERROR_STORAGE_LOW,
                userMessage = "Bộ nhớ máy gần đầy."
            )
        )

        waitForState(viewModel) { it.downloadErrorMessage == "Bộ nhớ máy gần đầy." }
        assertThat(viewModel.uiState.value.downloadErrorMessage).isEqualTo("Bộ nhớ máy gần đầy.")
        assertThat(packState(viewModel, "pack_student"))
            .isEqualTo(PackDownloadUiState.NotDownloaded)

        viewModel.dismissDownloadError()
        assertThat(viewModel.uiState.value.downloadErrorMessage).isNull()
    }

    @Test
    fun errorStateWithoutCacheRecoversOnRetry(): Unit = runBlocking {
        server.enqueue(MockResponse().setResponseCode(500))
        val viewModel = createViewModel(autoLoad = true)

        val errorState = waitForState(viewModel) { it.contentState is CatalogContentState.Error }
        val error = errorState.contentState as? CatalogContentState.Error
            ?: error("Expected Error")
        assertThat(error.message).isNotEmpty()

        enqueueCatalogOk()
        viewModel.retry()

        val recovered = waitForState(viewModel) { it.contentState is CatalogContentState.Loaded }
        assertThat(recovered.filteredPacks).hasSize(2)
    }

    @Test
    fun loadPackDetailLoadsManifestStickersAndTracksDownloadState(): Unit = runBlocking {
        enqueueCatalogOk()
        val viewModel = createViewModel(autoLoad = true)
        waitForState(viewModel) { it.allPacks.size == 2 }

        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("ETag", "\"manifest-v1\"")
                .setBody(SAMPLE_MANIFEST_JSON)
        )
        viewModel.loadPackDetail("pack_student")

        val detailLoaded = waitForState(viewModel) { !it.detailState.isLoading && it.detailState.stickers.size == 2 }
        assertThat(detailLoaded.detailState.pack?.title).isEqualTo("Sinh viên & Deadline")
        assertThat(detailLoaded.detailState.stickers.map { it.label })
            .containsExactly("deadline", "qua môn")
            .inOrder()
        assertThat(detailLoaded.detailState.stickers[0].imageModel.toString())
            .endsWith("/v1/packs/pack_student/previews/01.webp")

        downloadController.emitStatus("pack_student", PackDownloadWorkStatus.Running(60))
        waitForState(viewModel) {
            it.detailState.pack?.downloadState == PackDownloadUiState.Downloading(60)
        }
        assertThat(viewModel.uiState.value.detailState.pack?.downloadState)
            .isEqualTo(PackDownloadUiState.Downloading(60))
    }

    @Test
    fun appContainerPhase5FactoriesInstantiateHelpersCleanly() {
        val container = AppContainer(context)
        val bitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        try {
            assertThat(container.createImageImportHelper()).isNotNull()
            container.createSubjectSegmenterHelper().use { segmenter ->
                assertThat(segmenter).isNotNull()
            }
            val engine = container.createMaskBrushEngine(bitmap)
            assertThat(engine.currentBitmap().width).isEqualTo(16)
            engine.dispose()
            assertThat(container.createStickerOutlineRenderer()).isNotNull()
            assertThat(container.createWebpStickerExporter()).isNotNull()
            assertThat(container.createClipboardMonitor(testScope)).isNotNull()
        } finally {
            bitmap.recycle()
            container.database.close()
        }
    }

    @Test
    fun catalogAndPackDetailScreensRenderStatesAndCallbacks() {
        var retried = false
        var downloadTriggeredFor = ""
        val samplePack = CatalogPackUiModel(
            packId = "pack_student",
            title = "Sinh viên & Deadline",
            category = "Meme Việt Nam",
            author = "Kmoji Original",
            license = "CC0",
            stickerCount = 16,
            sizeText = "327 KB",
            previewModels = listOf(null, null),
            downloadState = PackDownloadUiState.NotDownloaded
        )

        composeTestRule.setContent {
            KmojiTheme(darkTheme = false) {
                CatalogScreenContent(
                    uiState = CatalogUiState(
                        contentState = CatalogContentState.Loaded(
                            isOfflineCached = true,
                            offlineMessage = "Đang xem ngoại tuyến từ bộ nhớ đệm"
                        ),
                        allPacks = listOf(samplePack),
                        filteredPacks = listOf(samplePack)
                    ),
                    onOpenPackDetail = {},
                    onDownloadPack = { downloadTriggeredFor = it },
                    onSelectCategory = {},
                    onSearchQueryChange = {},
                    onResetFilters = {},
                    onRetry = { retried = true },
                    onDismissDownloadError = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("catalog_offline_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Thử lại").performClick()
        assertThat(retried).isTrue()
        composeTestRule.onNodeWithTag("catalog_list")
            .performScrollToNode(hasTestTag("catalog_pack_pack_student"))
        composeTestRule.onNodeWithText("Tải về").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertThat(downloadTriggeredFor).isEqualTo("pack_student")
    }

    @Test
    fun packDetailScreenRendersMetadataStickersAndDownloadProgress() {
        var backClicked = false
        val detailPack = CatalogPackUiModel(
            packId = "pack_student",
            title = "Sinh viên & Deadline",
            category = "Meme Việt Nam",
            author = "Kmoji Original",
            license = "CC0",
            stickerCount = 16,
            sizeText = "327 KB",
            previewModels = emptyList(),
            downloadState = PackDownloadUiState.Downloading(45)
        )

        composeTestRule.setContent {
            KmojiTheme(darkTheme = true) {
                PackDetailScreenContent(
                    detailState = PackDetailUiState(
                        packId = "pack_student",
                        pack = detailPack,
                        sampleTags = listOf("deadline", "qua môn"),
                        stickers = listOf(
                            CatalogStickerPreviewUiModel("s1", null, "deadline"),
                            CatalogStickerPreviewUiModel("s2", null, "qua môn")
                        )
                    ),
                    downloadErrorMessage = null,
                    onBack = { backClicked = true },
                    onDownloadPack = {},
                    onDeletePack = {},
                    onRetry = {},
                    onDismissDownloadError = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Đang tải 45%").assertIsDisplayed()
        composeTestRule.onNodeWithText("Xem trước sticker (2)").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pack_detail_back_button").performClick()
        assertThat(backClicked).isTrue()
    }

    private fun createViewModel(autoLoad: Boolean): CatalogViewModel {
        return CatalogViewModel(
            catalogRepository = catalogRepository,
            stickerRepository = stickerRepository,
            downloadController = downloadController,
            autoLoad = autoLoad,
            overrideScope = testScope
        )
    }

    private fun enqueueCatalogOk() {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("ETag", "\"catalog-v1\"")
                .setBody(SAMPLE_CATALOG_JSON)
        )
    }

    private suspend fun insertInstalledPack(packId: String, version: Int) {
        val now = 1_700_000_000L
        database.stickerDao().insertPack(
            StickerPackEntity(
                packId = packId,
                name = "Installed Pack",
                author = "Kmoji",
                license = "CC0",
                category = "vn_meme",
                sourceType = "CATALOG",
                version = version,
                coverPath = "packs/$packId/cover.webp",
                installedAt = now,
                updatedAt = now
            )
        )
    }

    private suspend fun waitForState(
        viewModel: CatalogViewModel,
        predicate: (CatalogUiState) -> Boolean
    ): CatalogUiState = withTimeout(STATE_TIMEOUT_MS) {
        viewModel.uiState.first(predicate)
    }

    private fun packState(viewModel: CatalogViewModel, packId: String): PackDownloadUiState? {
        return viewModel.uiState.value.allPacks.firstOrNull { it.packId == packId }?.downloadState
    }

    private class FakePackDownloadController : PackDownloadController {
        val enqueuedPackIds = mutableListOf<String>()
        private val flows = mutableMapOf<String, MutableStateFlow<PackDownloadWorkStatus>>()

        override fun enqueueDownload(pack: CatalogPackDto) {
            enqueuedPackIds.add(pack.packId)
            flowFor(pack.packId).value = PackDownloadWorkStatus.Enqueued(0)
        }

        override fun observeDownload(packId: String): Flow<PackDownloadWorkStatus> = flowFor(packId)

        fun emitStatus(packId: String, status: PackDownloadWorkStatus) {
            flowFor(packId).value = status
        }

        private fun flowFor(packId: String): MutableStateFlow<PackDownloadWorkStatus> {
            return flows.getOrPut(packId) { MutableStateFlow(PackDownloadWorkStatus.Idle) }
        }
    }

    private companion object {
        const val STATE_TIMEOUT_MS = 3_000L

        val SAMPLE_CATALOG_JSON = """
            {
              "schema_version": 1,
              "catalog_version": 20261225,
              "updated_at": "2026-12-25T00:00:00Z",
              "categories": [
                {"id": "all", "label": "Tất cả"},
                {"id": "vn_meme", "label": "Meme Việt Nam"},
                {"id": "daily", "label": "Đời sống"},
                {"id": "cute", "label": "Dễ thương"}
              ],
              "packs": [
                {
                  "pack_id": "pack_student",
                  "name": "Sinh viên & Deadline",
                  "author": "Kmoji Original",
                  "license": "CC0",
                  "attribution_url": "https://example.com/kmoji",
                  "category": "vn_meme",
                  "version": 1,
                  "sticker_count": 16,
                  "size_bytes": 334782,
                  "sha256": "b79828dd855808aeb40c63e3c6478ea8ada3830a2ade4df169c937fdcd09b78a",
                  "cover_url": "packs/pack_student/cover.webp",
                  "manifest_url": "packs/pack_student/pack.json",
                  "download_url": "packs/pack_student/pack_student.zip",
                  "preview_urls": [
                    "packs/pack_student/previews/01.webp",
                    "packs/pack_student/previews/02.webp"
                  ],
                  "sample_tags": ["deadline", "qua môn", "hết tiền"]
                },
                {
                  "pack_id": "pack_food",
                  "name": "Ăn vặt & Trà sữa",
                  "author": "OpenMoji Project",
                  "license": "CC-BY-SA-4.0",
                  "attribution_url": "https://openmoji.org/",
                  "category": "daily",
                  "version": 1,
                  "sticker_count": 20,
                  "size_bytes": 1572864,
                  "sha256": "72f8461b0a2d9931568eff358074e8bab70ea2de7bf9d396c1f1365f7bae4519",
                  "cover_url": "packs/pack_food/cover.webp",
                  "manifest_url": "packs/pack_food/pack.json",
                  "download_url": "packs/pack_food/pack_food.zip",
                  "preview_urls": [
                    "packs/pack_food/previews/01.webp"
                  ],
                  "sample_tags": ["trà sữa", "phở", "bánh mì"]
                }
              ]
            }
        """.trimIndent()

        val SAMPLE_MANIFEST_JSON = """
            {
              "schema_version": 1,
              "pack_id": "pack_student",
              "name": "Sinh viên & Deadline",
              "author": "Kmoji Original",
              "license": "CC0",
              "attribution_url": "https://example.com/kmoji",
              "category": "vn_meme",
              "version": 1,
              "cover_file": "cover.webp",
              "stickers": [
                {
                  "sticker_id": "pack_student_01",
                  "file": "01.webp",
                  "sha256": "d5cefafa6b85232c4c1dfc6cd01410afc5d7ecf6cf6d43db99f9e69c0654861a",
                  "position": 1,
                  "tags": ["deadline", "chạy bài"]
                },
                {
                  "sticker_id": "pack_student_02",
                  "file": "02.webp",
                  "sha256": "29635fbde69076a887111688fa997b3d5528e72eac0e8427ff64107bd658835a",
                  "position": 2,
                  "tags": ["qua môn", "điểm cao"]
                }
              ]
            }
        """.trimIndent()
    }
}
