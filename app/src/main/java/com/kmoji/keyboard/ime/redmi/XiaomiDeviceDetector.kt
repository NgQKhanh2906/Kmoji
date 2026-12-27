package com.kmoji.keyboard.ime.redmi

import android.annotation.SuppressLint
import android.os.Build
import java.util.Locale

/**
 * Detects Xiaomi/Redmi/POCO hardware and HyperOS/MIUI builds via [Build] metadata and system
 * properties (`ro.mi.os.version.name`, `ro.miui.ui.version.name`).
 */
class XiaomiDeviceDetector(
    private val manufacturer: String = Build.MANUFACTURER.orEmpty(),
    private val brand: String = Build.BRAND.orEmpty(),
    private val systemPropertyProvider: (String) -> String? = ::readSystemProperty
) {

    fun isXiaomiFamily(): Boolean {
        val normalizedManufacturer = manufacturer.trim().lowercase(Locale.ROOT)
        val normalizedBrand = brand.trim().lowercase(Locale.ROOT)
        return normalizedManufacturer in XIAOMI_BRANDS || normalizedBrand in XIAOMI_BRANDS
    }

    fun hyperOsVersion(): String? {
        return systemPropertyProvider(PROP_HYPER_OS_VERSION)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }

    fun miuiVersion(): String? {
        return systemPropertyProvider(PROP_MIUI_VERSION)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }

    fun isHyperOs(): Boolean {
        if (hyperOsVersion() != null) {
            return true
        }
        val miui = miuiVersion() ?: return false
        return miui.uppercase(Locale.ROOT).startsWith(HYPER_OS_MIUI_PREFIX)
    }

    fun isMiui(): Boolean {
        return !isHyperOs() && miuiVersion() != null
    }

    fun osVersionLabel(): String {
        val hyperOs = hyperOsVersion()
        if (hyperOs != null) {
            return "HyperOS $hyperOs"
        }
        val miui = miuiVersion()
        return when {
            miui != null && miui.uppercase(Locale.ROOT).startsWith(HYPER_OS_MIUI_PREFIX) ->
                "HyperOS ($miui)"
            miui != null -> "MIUI $miui"
            isXiaomiFamily() -> "Xiaomi Android"
            else -> "Android"
        }
    }

    companion object {
        const val PROP_HYPER_OS_VERSION = "ro.mi.os.version.name"
        const val PROP_MIUI_VERSION = "ro.miui.ui.version.name"

        private const val HYPER_OS_MIUI_PREFIX = "V816"
        private val XIAOMI_BRANDS = setOf("xiaomi", "redmi", "poco", "blackshark")

        @SuppressLint("PrivateApi")
        fun readSystemProperty(key: String): String? {
            return try {
                val systemPropertiesClass = Class.forName("android.os.SystemProperties")
                val getMethod = systemPropertiesClass.getMethod(
                    "get",
                    String::class.java,
                    String::class.java
                )
                val result = getMethod.invoke(null, key, "") as? String
                result?.trim()?.takeIf { it.isNotEmpty() }
            } catch (_: ReflectiveOperationException) {
                null
            } catch (_: SecurityException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }
    }
}
