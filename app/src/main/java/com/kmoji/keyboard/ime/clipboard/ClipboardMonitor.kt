package com.kmoji.keyboard.ime.clipboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.text.InputType
import android.view.inputmethod.EditorInfo
import com.kmoji.keyboard.data.repository.UtilityRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Observes system clipboard changes while strictly filtering out sensitive clips
 * (`EXTRA_IS_SENSITIVE`), non-text URI clips (such as sticker deliveries), and sensitive
 * editor input fields (password, email, URI, numeric OTP).
 */
class ClipboardMonitor(
    context: Context,
    private val utilityRepository: UtilityRepository,
    private val scope: CoroutineScope
) {

    private val clipboardManager: ClipboardManager? =
        context.applicationContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager

    @Volatile
    private var monitoringEnabled: Boolean = true

    @Volatile
    private var sensitiveFieldActive: Boolean = false

    @Volatile
    private var registered: Boolean = false

    private val listener = ClipboardManager.OnPrimaryClipChangedListener {
        val clip = readPrimaryClipSafely()
        scope.launch {
            processClipData(clip)
        }
    }

    fun start() {
        val manager = clipboardManager ?: return
        if (registered) {
            return
        }
        manager.addPrimaryClipChangedListener(listener)
        registered = true
    }

    fun stop() {
        val manager = clipboardManager ?: return
        if (!registered) {
            return
        }
        manager.removePrimaryClipChangedListener(listener)
        registered = false
    }

    fun setMonitoringEnabled(enabled: Boolean) {
        monitoringEnabled = enabled
    }

    fun updateEditorInfo(editorInfo: EditorInfo?) {
        sensitiveFieldActive = isSensitiveEditorInfo(editorInfo)
    }

    suspend fun processClipData(clipData: ClipData?): Boolean {
        val isActive = monitoringEnabled && !sensitiveFieldActive
        if (!isActive || clipData == null || clipData.itemCount <= 0) {
            return false
        }
        val description = clipData.description
        if (isSensitiveClip(description)) {
            return false
        }
        val text = extractPlainText(clipData, description) ?: return false
        val saved = utilityRepository.saveClipboardText(text).getOrNull()
        return saved != null
    }

    private fun readPrimaryClipSafely(): ClipData? {
        val manager = clipboardManager ?: return null
        return try {
            if (manager.hasPrimaryClip()) manager.primaryClip else null
        } catch (_: SecurityException) {
            null
        }
    }

    private fun extractPlainText(clipData: ClipData, description: ClipDescription?): String? {
        val hasTextMime = description == null ||
            description.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) ||
            description.hasMimeType(ClipDescription.MIMETYPE_TEXT_HTML)
        if (!hasTextMime) {
            return null
        }
        val item = clipData.getItemAt(0)
        if (item.uri != null && item.text == null) {
            return null
        }
        return item.text?.toString()?.takeIf { it.isNotBlank() }
    }

    companion object {
        private const val LEGACY_EXTRA_IS_SENSITIVE = "android.content.extra.IS_SENSITIVE"

        private val SENSITIVE_TEXT_VARIATIONS = setOf(
            InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_URI
        )

        fun isSensitiveClip(description: ClipDescription?): Boolean {
            val extras = description?.extras ?: return false
            val platformKey = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ClipDescription.EXTRA_IS_SENSITIVE
            } else {
                LEGACY_EXTRA_IS_SENSITIVE
            }
            return extras.getBoolean(platformKey, false) ||
                extras.getBoolean(LEGACY_EXTRA_IS_SENSITIVE, false)
        }

        fun isSensitiveEditorInfo(editorInfo: EditorInfo?): Boolean {
            val inputType = editorInfo?.inputType ?: return false
            if (inputType == InputType.TYPE_NULL) {
                return false
            }
            val inputClass = inputType and InputType.TYPE_MASK_CLASS
            if (inputClass == InputType.TYPE_CLASS_NUMBER) {
                return true
            }
            val variation = inputType and InputType.TYPE_MASK_VARIATION
            return inputClass == InputType.TYPE_CLASS_TEXT && variation in SENSITIVE_TEXT_VARIATIONS
        }
    }
}
