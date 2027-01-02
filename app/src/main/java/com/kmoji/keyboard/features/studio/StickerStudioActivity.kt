package com.kmoji.keyboard.features.studio

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kmoji.keyboard.KmojiApplication
import com.kmoji.keyboard.data.local.KmojiFileProvider
import com.kmoji.keyboard.data.local.KmojiPreferencesData
import com.kmoji.keyboard.di.AppContainer
import com.kmoji.keyboard.security.InputSanitizer
import com.kmoji.keyboard.ui.theme.KmojiTheme
import java.io.File
import java.util.UUID

class StickerStudioActivity : ComponentActivity() {

    private val appContainer: AppContainer by lazy {
        (application as? KmojiApplication)?.appContainer ?: AppContainer(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val launchSource = sanitizeLaunchSource(intent?.getStringExtra(EXTRA_SOURCE))
        val initialPackId = intent?.getStringExtra(EXTRA_PACK_ID)
            ?.takeIf { InputSanitizer.validatePackId(it) }

        setContent {
            StickerStudioActivityContent(
                appContainer = appContainer,
                launchSource = launchSource,
                initialPackId = initialPackId,
                createCameraCapture = ::createTempCameraCapture,
                onSaveCompleteAndClose = ::finishWithSavedSticker,
                onClose = ::finish
            )
        }
    }

    private fun finishWithSavedSticker(stickerId: String?) {
        val resultIntent = Intent().apply {
            putExtra(RESULT_EXTRA_STICKER_ID, stickerId)
        }
        setResult(Activity.RESULT_OK, resultIntent)
        finish()
    }

    private fun createTempCameraCapture(): PendingCameraCapture? {
        return try {
            val fileName = "studio_capture_${UUID.randomUUID().toString().replace("-", "")}.jpg"
            val tempFile = appContainer.stickerFileStore.cameraTempFile(fileName)
            tempFile.parentFile?.mkdirs()
            val uri = KmojiFileProvider.getUriForFile(this, tempFile)
            PendingCameraCapture(file = tempFile, uri = uri)
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    private fun sanitizeLaunchSource(rawSource: String?): String? {
        return when (rawSource) {
            SOURCE_IME_DRAWER -> SOURCE_IME_DRAWER
            SOURCE_COMPANION_APP -> SOURCE_COMPANION_APP
            else -> null
        }
    }

    companion object {
        const val EXTRA_SOURCE = "extra_source"
        const val EXTRA_PACK_ID = "extra_pack_id"
        const val SOURCE_IME_DRAWER = "IME_DRAWER"
        const val SOURCE_COMPANION_APP = "COMPANION_APP"
        const val RESULT_EXTRA_STICKER_ID = "result_sticker_id"

        internal const val THEME_DARK = "DARK"
        internal const val THEME_LIGHT = "LIGHT"

        fun createIntent(
            context: Context,
            source: String = SOURCE_COMPANION_APP,
            packId: String? = null
        ): Intent = Intent(context, StickerStudioActivity::class.java).apply {
            putExtra(EXTRA_SOURCE, source)
            if (!packId.isNullOrBlank() && InputSanitizer.validatePackId(packId)) {
                putExtra(EXTRA_PACK_ID, packId)
            }
        }
    }
}

private data class PendingCameraCapture(
    val file: File,
    val uri: Uri
)

@Suppress("LongParameterList")
@Composable
private fun StickerStudioActivityContent(
    appContainer: AppContainer,
    launchSource: String?,
    initialPackId: String?,
    createCameraCapture: () -> PendingCameraCapture?,
    onSaveCompleteAndClose: (String?) -> Unit,
    onClose: () -> Unit
) {
    val prefs by appContainer.preferences.prefsFlow.collectAsStateWithLifecycle(
        initialValue = KmojiPreferencesData()
    )
    val darkTheme = when (prefs.themeMode) {
        StickerStudioActivity.THEME_DARK -> true
        StickerStudioActivity.THEME_LIGHT -> false
        else -> isSystemInDarkTheme()
    }
    val studioViewModel: StickerStudioViewModel = viewModel(
        factory = StickerStudioViewModel.factory(
            appContainer = appContainer,
            launchSource = launchSource,
            initialPackId = initialPackId
        )
    )
    val uiState by studioViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.closeAfterSave) {
        if (uiState.closeAfterSave) {
            onSaveCompleteAndClose(uiState.savedStickerId)
        }
    }

    StudioActivityHost(
        darkTheme = darkTheme,
        studioViewModel = studioViewModel,
        createCameraCapture = createCameraCapture,
        onClose = onClose
    )
}

@Composable
private fun StudioActivityHost(
    darkTheme: Boolean,
    studioViewModel: StickerStudioViewModel,
    createCameraCapture: () -> PendingCameraCapture?,
    onClose: () -> Unit
) {
    var pendingCapture by remember { mutableStateOf<PendingCameraCapture?>(null) }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { selectedUri ->
        if (selectedUri != null) {
            studioViewModel.importImageFromUri(selectedUri)
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { captured ->
        val currentCapture = pendingCapture
        pendingCapture = null
        if (captured && currentCapture != null) {
            studioViewModel.importImageFromUri(
                uri = currentCapture.uri,
                tempFileToCleanup = currentCapture.file
            )
        } else {
            currentCapture?.file?.delete()
        }
    }

    KmojiTheme(darkTheme = darkTheme) {
        StickerStudioScreen(
            viewModel = studioViewModel,
            onPickFromGallery = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onCaptureCamera = {
                val capture = createCameraCapture() ?: return@StickerStudioScreen
                pendingCapture?.file?.delete()
                pendingCapture = capture
                try {
                    cameraLauncher.launch(capture.uri)
                } catch (_: ActivityNotFoundException) {
                    capture.file.delete()
                    pendingCapture = null
                }
            },
            onClose = onClose
        )
    }
}
