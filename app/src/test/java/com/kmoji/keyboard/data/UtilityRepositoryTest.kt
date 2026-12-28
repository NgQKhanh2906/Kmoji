package com.kmoji.keyboard.data

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.PersistableBundle
import android.text.InputType
import android.view.inputmethod.EditorInfo
import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.data.local.KmojiDatabase
import com.kmoji.keyboard.data.local.StickerFileStore
import com.kmoji.keyboard.data.repository.UtilityRepository
import com.kmoji.keyboard.ime.clipboard.ClipboardMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UtilityRepositoryTest {

    private lateinit var context: Context
    private lateinit var database: KmojiDatabase
    private lateinit var repository: UtilityRepository
    private var fakeNowMs: Long = 1_700_000_000L

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        database = KmojiDatabase.createInMemory(context)
        fakeNowMs = 1_700_000_000L
        repository = UtilityRepository(
            context = context,
            database = database,
            stickerFileStore = StickerFileStore(context),
            ioDispatcher = Dispatchers.Unconfined,
            clockMs = { fakeNowMs }
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun saveClipboardTextDeduplicatesByHashCaps4000CharsAndTrimsFifo30(): Unit = runBlocking {
        assertThat(repository.saveClipboardText("   ").getOrThrow()).isNull()

        val longText = "a".repeat(4500)
        val savedLong = requireNotNull(repository.saveClipboardText(longText).getOrThrow())
        assertThat(savedLong.content.length).isEqualTo(4000)

        fakeNowMs += 1000L
        val duplicate = requireNotNull(repository.saveClipboardText(longText).getOrThrow())
        assertThat(duplicate.id).isEqualTo(savedLong.id)
        assertThat(duplicate.lastUsedAt).isEqualTo(fakeNowMs)
        assertThat(repository.observeClipboardItems().first()).hasSize(1)

        for (index in 1..35) {
            fakeNowMs += 1000L
            repository.saveClipboardText("clip_$index").getOrThrow()
        }

        val items = repository.observeClipboardItems().first()
        assertThat(items).hasSize(UtilityRepository.MAX_UNPINNED_CLIPBOARD_ITEMS)
        assertThat(items.first().content).isEqualTo("clip_35")
        assertThat(items.last().content).isEqualTo("clip_6")
    }

    @Test
    fun setClipboardPinnedBlocks21stPinnedItemAndPreservesPinnedOnClear(): Unit = runBlocking {
        val ids = mutableListOf<Long>()
        for (index in 1..22) {
            fakeNowMs += 1000L
            val saved = requireNotNull(repository.saveClipboardText("item_$index").getOrThrow())
            ids.add(saved.id)
        }

        for (index in 0 until UtilityRepository.MAX_PINNED_CLIPBOARD_ITEMS) {
            assertThat(repository.setClipboardPinned(ids[index], true).isSuccess).isTrue()
        }

        val twentyFirst = repository.setClipboardPinned(ids[20], true)
        assertThat(twentyFirst.isFailure).isTrue()
        assertThat(twentyFirst.exceptionOrNull()?.message)
            .isEqualTo(UtilityRepository.ERROR_CLIPBOARD_PIN_LIMIT)

        // Re-pinning an already-pinned item stays idempotent.
        assertThat(repository.setClipboardPinned(ids[0], true).isSuccess).isTrue()

        repository.clearUnpinnedClipboard()
        val remaining = repository.observeClipboardItems().first()
        assertThat(remaining).hasSize(UtilityRepository.MAX_PINNED_CLIPBOARD_ITEMS)
        assertThat(remaining.all { it.isPinned }).isTrue()
    }

    @Test
    fun clipboardMonitorSkipsSensitiveClipsImageUrisAndSensitiveEditorFields(): Unit = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val monitor = ClipboardMonitor(context, repository, scope)
        monitor.start()
        try {
            val clipboard = requireNotNull(
                context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            )

            // Sensitive clip with EXTRA_IS_SENSITIVE = true MUST be ignored.
            val sensitiveClip = ClipData.newPlainText("OTP", "123456").apply {
                description.extras = PersistableBundle().apply {
                    putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                }
            }
            clipboard.setPrimaryClip(sensitiveClip)
            assertThat(repository.observeClipboardItems().first()).isEmpty()

            // Sticker image URI clip MUST be ignored.
            val uriClip = ClipData.newUri(
                context.contentResolver,
                "Kmoji Sticker",
                Uri.parse("content://com.kmoji.keyboard.fileprovider/transcoded_png_cache/demo.png")
            )
            assertThat(monitor.processClipData(uriClip)).isFalse()
            assertThat(repository.observeClipboardItems().first()).isEmpty()

            // Sensitive EditorInfo (password/number/email/uri) MUST pause recording.
            monitor.updateEditorInfo(
                EditorInfo().apply {
                    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                }
            )
            clipboard.setPrimaryClip(ClipData.newPlainText("secret", "my_pass_123"))
            assertThat(repository.observeClipboardItems().first()).isEmpty()

            // Normal text field resumes recording cleanly.
            monitor.updateEditorInfo(EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT })
            clipboard.setPrimaryClip(ClipData.newPlainText("normal", "Xin chào Kmoji"))
            val recorded = withTimeout(3_000L) {
                repository.observeClipboardItems().first { it.isNotEmpty() }
            }
            assertThat(recorded).hasSize(1)
            assertThat(recorded.first().content).isEqualTo("Xin chào Kmoji")

            // Disabled monitoring ignores clips.
            monitor.setMonitoringEnabled(false)
            assertThat(monitor.processClipData(ClipData.newPlainText("disabled", "Should not save"))).isFalse()
            clipboard.setPrimaryClip(ClipData.newPlainText("disabled", "Should not save"))
            assertThat(repository.observeClipboardItems().first()).hasSize(1)
        } finally {
            monitor.stop()
        }
    }

    @Test
    fun kaomojiRecentCapsAt24AndQuickPhrasesSupportCrud(): Unit = runBlocking {
        val catalog = repository.loadKaomojiCatalog()
        assertThat(catalog).containsKey("happy")
        assertThat(catalog.values.sumOf { it.size }).isEqualTo(45)

        for (index in 1..28) {
            fakeNowMs += 1000L
            repository.recordKaomojiUsage("(^_^)_$index", "happy")
        }
        val recents = repository.observeRecentKaomoji().first()
        assertThat(recents).hasSize(UtilityRepository.MAX_RECENT_KAOMOJI)
        assertThat(recents.first().kaomojiText).isEqualTo("(^_^)_28")

        assertThat(repository.addQuickPhrase("", "valid").isFailure).isTrue()
        assertThat(repository.addQuickPhrase("x".repeat(25), "valid").isFailure).isTrue()
        assertThat(repository.addQuickPhrase("Valid", "y".repeat(501)).isFailure).isTrue()

        val p1 = repository.addQuickPhrase("Lời chào", "Chào bạn!").getOrThrow()
        val p2 = repository.addQuickPhrase("Địa chỉ", "123 Lê Lợi").getOrThrow()
        assertThat(repository.observeQuickPhrases().first().map { it.id })
            .containsExactly(p1.id, p2.id).inOrder()

        assertThat(repository.updateQuickPhrase(p1.id, "Chào nhanh", "Hello nha!", 1).isSuccess).isTrue()
        repository.updateQuickPhraseOrder(listOf(p2.id, p1.id))
        val reordered = repository.observeQuickPhrases().first()
        assertThat(reordered.map { it.label }).containsExactly("Địa chỉ", "Chào nhanh").inOrder()

        repository.deleteQuickPhrase(p2.id)
        assertThat(repository.observeQuickPhrases().first().map { it.id }).containsExactly(p1.id)
    }
}
