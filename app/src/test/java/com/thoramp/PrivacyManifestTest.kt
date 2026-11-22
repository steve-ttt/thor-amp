package com.thoramp

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Hard privacy verification: Thor-Amp MUST NEVER request network, telemetry,
 * or microphone permissions.
 */
class PrivacyManifestTest {

    private val forbiddenPermissions = listOf(
        "android.permission.INTERNET",
        "android.permission.ACCESS_NETWORK_STATE",
        "android.permission.ACCESS_WIFI_STATE",
        "android.permission.RECORD_AUDIO",
        "com.google.android.gms.permission.AD_ID",
        "android.permission.ACCESS_FINE_LOCATION",
        "android.permission.ACCESS_COARSE_LOCATION"
    )

    @Test
    fun sourceManifestContainsNoActiveForbiddenPermissions() {
        val manifestFile = locateFile("src/main/AndroidManifest.xml")
        assertTrue("AndroidManifest.xml must exist at ${manifestFile.absolutePath}", manifestFile.exists())

        val lines = manifestFile.readLines()
        for (perm in forbiddenPermissions) {
            val activeDeclaration = lines.any { line ->
                line.contains(perm) && !line.contains("tools:node=\"remove\"") && !line.trim().startsWith("<!--")
            }
            assertFalse("Forbidden permission '$perm' must not be actively declared in source manifest", activeDeclaration)
        }
    }

    @Test
    fun mergedManifestIfPresentContainsZeroForbiddenPermissions() {
        val merged = locateFile("build/intermediates/merged_manifest/debug/processDebugMainManifest/AndroidManifest.xml")
        if (merged.exists()) {
            val content = merged.readText()
            for (perm in forbiddenPermissions) {
                assertFalse("PRIVACY VIOLATION: '$perm' leaked into merged manifest!", content.contains(perm))
            }
        }
    }

    private fun locateFile(relativeToApp: String): File {
        val direct = File(relativeToApp)
        if (direct.exists()) return direct
        return File("app", relativeToApp)
    }
}
