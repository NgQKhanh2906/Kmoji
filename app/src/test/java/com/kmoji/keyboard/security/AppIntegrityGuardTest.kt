package com.kmoji.keyboard.security

import android.content.pm.ApplicationInfo
import android.content.pm.Signature
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.security.MessageDigest
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class AppIntegrityGuardTest {

    @Test
    @Config(sdk = [34])
    fun verifyAlwaysReturnsValidInDebugBuild() {
        val context = RuntimeEnvironment.getApplication()
        context.applicationInfo.flags =
            context.applicationInfo.flags or ApplicationInfo.FLAG_DEBUGGABLE

        val status = AppIntegrityGuard.verify(
            context = context,
            isDebugBuild = true,
            expectedCertSha256 = "DEAD_BEEF",
            actualCertsProvider = { listOf("OTHER") },
            isDebuggerConnected = { true }
        )

        assertThat(status).isEqualTo(IntegrityStatus.Valid)
    }

    @Test
    @Config(sdk = [34])
    fun verifyDetectsDebuggableFlagInReleaseBuild() {
        val context = RuntimeEnvironment.getApplication()
        context.applicationInfo.flags =
            context.applicationInfo.flags or ApplicationInfo.FLAG_DEBUGGABLE

        val status = AppIntegrityGuard.verify(
            context = context,
            isDebugBuild = false,
            expectedCertSha256 = "AABBCC",
            actualCertsProvider = { listOf("AABBCC") },
            isDebuggerConnected = { false }
        )

        assertThat(status).isEqualTo(IntegrityStatus.Tampered(listOf("DEBUGGABLE_FLAG")))
    }

    @Test
    @Config(sdk = [34])
    fun verifyDetectsSignatureMismatchInReleaseBuild() {
        val context = RuntimeEnvironment.getApplication()
        context.applicationInfo.flags =
            context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE.inv()

        val status = AppIntegrityGuard.verify(
            context = context,
            isDebugBuild = false,
            expectedCertSha256 = "AA:BB:CC:DD",
            actualCertsProvider = { listOf("11223344") },
            isDebuggerConnected = { false }
        )

        assertThat(status).isEqualTo(IntegrityStatus.Tampered(listOf("SIGNATURE_MISMATCH")))
    }

    @Test
    @Config(sdk = [34])
    fun verifyReturnsValidWhenReleaseChecksPass() {
        val context = RuntimeEnvironment.getApplication()
        context.applicationInfo.flags =
            context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE.inv()

        val status = AppIntegrityGuard.verify(
            context = context,
            isDebugBuild = false,
            expectedCertSha256 = "aa:bb:cc:dd",
            actualCertsProvider = { listOf("AABBCCDD") },
            isDebuggerConnected = { false }
        )

        assertThat(status).isEqualTo(IntegrityStatus.Valid)
    }

    @Test
    @Config(sdk = [27])
    @Suppress("DEPRECATION")
    fun extractSigningCertSha256ComputesExpectedDigestOnPreApi28() {
        val context = RuntimeEnvironment.getApplication()
        val rawCert = byteArrayOf(1, 2, 3, 4, 5, 6)
        val expectedHex = MessageDigest.getInstance("SHA-256")
            .digest(rawCert)
            .joinToString("") { "%02X".format(Locale.ROOT, it) }

        val pkgInfo = Shadows.shadowOf(context.packageManager)
            .getInternalMutablePackageInfo(context.packageName)
        pkgInfo.signatures = arrayOf(Signature(rawCert))

        val extracted = AppIntegrityGuard.extractSigningCertSha256(context)
        assertThat(extracted).containsExactly(expectedHex)
    }
}
