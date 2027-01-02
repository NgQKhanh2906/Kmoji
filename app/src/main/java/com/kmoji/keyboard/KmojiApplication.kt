package com.kmoji.keyboard

import android.app.Application
import android.util.Log
import com.kmoji.keyboard.di.AppContainer
import com.kmoji.keyboard.security.AppIntegrityGuard
import com.kmoji.keyboard.security.IntegrityStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.IOException

class KmojiApplication : Application() {

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var appContainer: AppContainer
        private set

    var integrityStatus: IntegrityStatus = IntegrityStatus.Valid
        private set

    override fun onCreate() {
        super.onCreate()
        appContainer = AppContainer(this)
        integrityStatus = AppIntegrityGuard.verify(
            context = this,
            isDebugBuild = BuildConfig.DEBUG,
            expectedCertSha256 = BuildConfig.EXPECTED_RELEASE_CERT_SHA256
        )
        applicationScope.launch {
            try {
                appContainer.bundledPackSeeder.seedIfNeeded()
            } catch (ignoreIo: IOException) {
                Log.w(TAG, "Bundled pack seeding failed", ignoreIo)
            }
        }
    }

    private companion object {
        const val TAG = "KmojiApplication"
    }
}
