package com.kmoji.keyboard

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kmoji.keyboard.data.local.KmojiPreferencesData
import com.kmoji.keyboard.di.AppContainer
import com.kmoji.keyboard.navigation.KmojiNavHost
import com.kmoji.keyboard.ui.demo.DebugDemoEntry
import com.kmoji.keyboard.ui.theme.KmojiTheme

class MainActivity : ComponentActivity() {

    private val appContainer: AppContainer by lazy {
        (application as? KmojiApplication)?.appContainer ?: AppContainer(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val onOpenDemoHub: (() -> Unit)? = if (BuildConfig.DEBUG && DebugDemoEntry.IS_AVAILABLE) {
            { DebugDemoEntry.launchDemoHub(this) }
        } else {
            null
        }
        setContent {
            val prefs by appContainer.preferences.prefsFlow.collectAsStateWithLifecycle(
                initialValue = KmojiPreferencesData()
            )
            val darkTheme = when (prefs.themeMode) {
                THEME_DARK -> true
                THEME_LIGHT -> false
                else -> isSystemInDarkTheme()
            }
            KmojiTheme(darkTheme = darkTheme) {
                KmojiNavHost(
                    appContainer = appContainer,
                    onOpenDemoHub = onOpenDemoHub
                )
            }
        }
    }

    private companion object {
        const val THEME_DARK = "DARK"
        const val THEME_LIGHT = "LIGHT"
    }
}
