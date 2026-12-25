package com.kmoji.keyboard

import android.app.Application
import com.kmoji.keyboard.security.AppIntegrityGuard
import com.kmoji.keyboard.security.IntegrityStatus

class KmojiApplication : Application() {

    var integrityStatus: IntegrityStatus = IntegrityStatus.Valid
        private set

    override fun onCreate() {
        super.onCreate()
        integrityStatus = AppIntegrityGuard.verify(
            context = this,
            isDebugBuild = BuildConfig.DEBUG,
            expectedCertSha256 = BuildConfig.EXPECTED_RELEASE_CERT_SHA256
        )
    }
}
