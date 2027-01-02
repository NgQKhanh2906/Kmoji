package com.kmoji.keyboard.security

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class ManifestSecurityTest {

    private fun resolveMainFile(relativePath: String): File {
        val candidates = listOf(
            File("src/main/$relativePath"),
            File("app/src/main/$relativePath")
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Could not locate src/main/$relativePath from ${File(".").absolutePath}")
    }

    private fun parseXml(file: File): Element {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }
        return factory.newDocumentBuilder().parse(file).documentElement
    }

    @Test
    fun manifestDisablesBackupAndCleartextTraffic() {
        val manifest = parseXml(resolveMainFile("AndroidManifest.xml"))
        val app = manifest.getElementsByTagName("application").item(0) as Element

        assertThat(app.getAttribute("android:allowBackup")).isEqualTo("false")
        assertThat(app.getAttribute("android:usesCleartextTraffic")).isEqualTo("false")
        assertThat(app.getAttribute("android:networkSecurityConfig"))
            .isEqualTo("@xml/network_security_config")
        assertThat(app.getAttribute("android:fullBackupContent"))
            .isEqualTo("@xml/backup_rules")
        assertThat(app.getAttribute("android:dataExtractionRules"))
            .isEqualTo("@xml/data_extraction_rules")
    }

    @Test
    fun onlyMainActivityAndProtectedImeServiceAreExported() {
        val manifest = parseXml(resolveMainFile("AndroidManifest.xml"))
        val componentTags = listOf("activity", "service", "receiver", "provider")
        val exportedNames = mutableListOf<String>()

        for (tag in componentTags) {
            val nodes = manifest.getElementsByTagName(tag)
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as Element
                if (el.getAttribute("android:exported") == "true") {
                    exportedNames += el.getAttribute("android:name")
                }
            }
        }

        assertThat(exportedNames).containsExactly(
            ".MainActivity",
            ".ime.KmojiStickerImeService"
        )
    }

    @Test
    fun imeServiceRequiresBindInputMethodPermissionAndDeclaresInputMethodAction() {
        val manifest = parseXml(resolveMainFile("AndroidManifest.xml"))
        val services = manifest.getElementsByTagName("service")
        var imeService: Element? = null

        for (i in 0 until services.length) {
            val candidate = services.item(i) as Element
            if (candidate.getAttribute("android:name") == ".ime.KmojiStickerImeService") {
                imeService = candidate
                break
            }
        }

        assertThat(imeService).isNotNull()
        val serviceEl = requireNotNull(imeService)
        assertThat(serviceEl.getAttribute("android:exported")).isEqualTo("true")
        assertThat(serviceEl.getAttribute("android:permission"))
            .isEqualTo("android.permission.BIND_INPUT_METHOD")

        val actionNodes = serviceEl.getElementsByTagName("action")
        val actions = (0 until actionNodes.length).map { i ->
            (actionNodes.item(i) as Element).getAttribute("android:name")
        }
        assertThat(actions).contains("android.view.InputMethod")

        val metaDataNodes = serviceEl.getElementsByTagName("meta-data")
        val hasImeMetaData = (0 until metaDataNodes.length).any { i ->
            val meta = metaDataNodes.item(i) as Element
            meta.getAttribute("android:name") == "android.view.im" &&
                meta.getAttribute("android:resource") == "@xml/method"
        }
        assertThat(hasImeMetaData).isTrue()

        val methodXml = parseXml(resolveMainFile("res/xml/method.xml"))
        assertThat(methodXml.getAttribute("android:settingsActivity"))
            .isEqualTo("com.kmoji.keyboard.MainActivity")
        assertThat(methodXml.getElementsByTagName("subtype").length).isAtLeast(1)
    }

    @Test
    fun manifestDeclaresOnlyApprovedNormalPermissions() {
        val manifest = parseXml(resolveMainFile("AndroidManifest.xml"))
        val permissions = manifest.getElementsByTagName("uses-permission")
        val declared = (0 until permissions.length).map { i ->
            (permissions.item(i) as Element).getAttribute("android:name")
        }

        assertThat(declared).containsExactly(
            "android.permission.INTERNET",
            "android.permission.ACCESS_NETWORK_STATE"
        )
    }

    @Test
    fun manifestDeclaresExpectedQueriesForChatAppsCameraAndHyperOs() {
        val manifest = parseXml(resolveMainFile("AndroidManifest.xml"))
        val queries = manifest.getElementsByTagName("queries").item(0) as Element

        val packages = queries.getElementsByTagName("package")
        val packageNames = (0 until packages.length).map { i ->
            (packages.item(i) as Element).getAttribute("android:name")
        }
        assertThat(packageNames).containsAtLeast(
            "org.telegram.messenger",
            "com.facebook.orca",
            "com.instagram.android",
            "com.zing.zalo",
            "com.whatsapp",
            "com.ss.android.ugc.trill"
        )

        val actions = queries.getElementsByTagName("action")
        val actionNames = (0 until actions.length).map { i ->
            (actions.item(i) as Element).getAttribute("android:name")
        }
        assertThat(actionNames).containsAtLeast(
            "android.media.action.IMAGE_CAPTURE",
            "miui.intent.action.OP_AUTO_START"
        )
    }

    @Test
    fun networkSecurityConfigBlocksCleartextTraffic() {
        val root = parseXml(resolveMainFile("res/xml/network_security_config.xml"))
        val baseConfig = root.getElementsByTagName("base-config").item(0) as Element
        assertThat(baseConfig.getAttribute("cleartextTrafficPermitted")).isEqualTo("false")
    }

    @Test
    fun backupAndDataExtractionRulesExcludeSensitiveDomains() {
        val backupRoot = parseXml(resolveMainFile("res/xml/backup_rules.xml"))
        val backupExcludes = backupRoot.getElementsByTagName("exclude")
        val backupDomains = (0 until backupExcludes.length).map { i ->
            (backupExcludes.item(i) as Element).getAttribute("domain")
        }
        assertThat(backupDomains).containsAtLeast("database", "sharedpref", "file")

        val extractionRoot = parseXml(resolveMainFile("res/xml/data_extraction_rules.xml"))
        val cloudBackup = extractionRoot.getElementsByTagName("cloud-backup").item(0) as Element
        val cloudExcludes = cloudBackup.getElementsByTagName("exclude")
        val cloudDomains = (0 until cloudExcludes.length).map { i ->
            (cloudExcludes.item(i) as Element).getAttribute("domain")
        }
        assertThat(cloudDomains).containsAtLeast("database", "sharedpref", "file")
    }
}
