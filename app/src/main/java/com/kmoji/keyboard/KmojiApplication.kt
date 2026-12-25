package com.kmoji.keyboard

import android.app.Application
import com.kmoji.keyboard.di.AppContainer
import com.kmoji.keyboard.security.AppIntegrityGuard
import com.kmoji.keyboard.security.IntegrityStatus

class KmojiApplication : Application() {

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
    }
}
