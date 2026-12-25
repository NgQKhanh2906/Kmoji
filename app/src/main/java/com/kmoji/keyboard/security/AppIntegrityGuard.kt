package com.kmoji.keyboard.security

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import android.os.Debug
import java.security.MessageDigest
import java.util.Locale

sealed interface IntegrityStatus {
    data object Valid : IntegrityStatus
    data class Tampered(val reasons: List<String>) : IntegrityStatus
}

object AppIntegrityGuard {

    fun verify(
        context: Context,
        isDebugBuild: Boolean,
        expectedCertSha256: String
    ): IntegrityStatus {
        return verify(
            context = context,
            isDebugBuild = isDebugBuild,
            expectedCertSha256 = expectedCertSha256,
            actualCertsProvider = { extractSigningCertSha256(context) },
            isDebuggerConnected = { Debug.isDebuggerConnected() || Debug.waitingForDebugger() }
        )
    }

    internal fun verify(
        context: Context,
        isDebugBuild: Boolean,
        expectedCertSha256: String,
        actualCertsProvider: () -> List<String>,
        isDebuggerConnected: () -> Boolean
    ): IntegrityStatus {
        if (isDebugBuild) {
            return IntegrityStatus.Valid
        }

        val reasons = mutableListOf<String>()

        val isDebuggableFlagSet =
            (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (isDebuggableFlagSet) {
            reasons += "DEBUGGABLE_FLAG"
        }

        if (isDebuggerConnected()) {
            reasons += "DEBUGGER_CONNECTED"
        }

        val normalizedExpected = normalizeSha256(expectedCertSha256)
        if (normalizedExpected.isNotEmpty()) {
            val actualCerts = actualCertsProvider().map(::normalizeSha256)
            if (actualCerts.none { it == normalizedExpected }) {
                reasons += "SIGNATURE_MISMATCH"
            }
        }

        return if (reasons.isEmpty()) {
            IntegrityStatus.Valid
        } else {
            IntegrityStatus.Tampered(reasons)
        }
    }

    fun extractSigningCertSha256(context: Context): List<String> {
        val packageManager = context.packageManager
        val packageName = context.packageName
        val signatures = readSignatures(packageManager, packageName)
        return signatures.map(::sha256Hex)
    }

    private fun readSignatures(
        packageManager: PackageManager,
        packageName: String
    ): List<Signature> {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = packageManager.getPackageInfo(
                    packageName,
                    PackageManager.GET_SIGNING_CERTIFICATES
                )
                val signingInfo = info.signingInfo ?: return emptyList()
                val raw = if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory
                }
                raw?.toList().orEmpty()
            } else {
                @Suppress("DEPRECATION")
                val info = packageManager.getPackageInfo(
                    packageName,
                    PackageManager.GET_SIGNATURES
                )
                @Suppress("DEPRECATION")
                info.signatures?.toList().orEmpty()
            }
        } catch (_: PackageManager.NameNotFoundException) {
            emptyList()
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    private fun sha256Hex(signature: Signature): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(signature.toByteArray())
        return digest.joinToString(separator = "") { byte ->
            "%02X".format(Locale.ROOT, byte)
        }
    }

    private fun normalizeSha256(value: String): String {
        return value.replace(":", "").trim().uppercase(Locale.ROOT)
    }
}
