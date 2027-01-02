package com.kmoji.keyboard.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.data.local.KmojiPreferences
import com.kmoji.keyboard.data.local.KmojiPreferencesData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class KmojiPreferencesTest {

    @Rule
    @JvmField
    val tempFolder = TemporaryFolder()

    private lateinit var testScope: CoroutineScope
    private lateinit var preferences: KmojiPreferences

    @Before
    fun setUp() {
        testScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = PreferenceDataStoreFactory.create(
            scope = testScope,
            produceFile = { tempFolder.newFile("kmoji_prefs.preferences_pb") }
        )
        preferences = KmojiPreferences(dataStore)
    }

    @After
    fun tearDown() {
        testScope.cancel()
    }

    @Test
    fun emitsExpectedDefaultValues() = runBlocking {
        val initial = preferences.prefsFlow.first()
        assertThat(initial).isEqualTo(KmojiPreferencesData())
    }

    @Test
    fun clampsDrawerHeightAndHorizontalMarginOutOfRangeValues() = runBlocking {
        preferences.setDrawerHeightDp(200)
        assertThat(preferences.prefsFlow.first().imeDrawerHeightDp).isEqualTo(260)

        preferences.setDrawerHeightDp(500)
        assertThat(preferences.prefsFlow.first().imeDrawerHeightDp).isEqualTo(340)

        preferences.setHorizontalMarginDp(-5)
        assertThat(preferences.prefsFlow.first().horizontalMarginDp).isEqualTo(0)

        preferences.setHorizontalMarginDp(99)
        assertThat(preferences.prefsFlow.first().horizontalMarginDp).isEqualTo(12)
    }

    @Test
    fun persistsThemeModeAndBooleanFlags() = runBlocking {
        preferences.setThemeMode("dark")
        preferences.setAutoReturnPreviousIme(true)
        preferences.setClipboardMonitorEnabled(false)
        preferences.markOnboardingCompleted(true)
        preferences.markRedmiChecklistAcknowledged(true)
        preferences.setBundledSeedVersion(1)

        val updated = preferences.prefsFlow.first()
        assertThat(updated.themeMode).isEqualTo("DARK")
        assertThat(updated.autoReturnPreviousIme).isTrue()
        assertThat(updated.enableClipboardMonitor).isFalse()
        assertThat(updated.onboardingCompleted).isTrue()
        assertThat(updated.redmiChecklistAcknowledged).isTrue()
        assertThat(updated.bundledSeedVersion).isEqualTo(1)

        preferences.setThemeMode("INVALID_MODE")
        assertThat(preferences.prefsFlow.first().themeMode).isEqualTo("SYSTEM")
    }
}
