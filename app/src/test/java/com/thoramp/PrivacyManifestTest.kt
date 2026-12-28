package com.thoramp

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Privacy verification: INTERNET is allowed for user-added streams/podcasts.
 * Telemetry, location, mic, ad-ID and ACCESS_WIFI_STATE stay forbidden.
 */
class PrivacyManifestTest {

    private val forbiddenPermissions = listOf(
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
    fun manifestDeclaresInternetForUserInitiatedStreams() {
        val manifestFile = locateFile("src/main/AndroidManifest.xml")
        val lines = manifestFile.readLines()
        val internet = lines.any { line ->
            line.contains("android.permission.INTERNET") && !line.contains("tools:node=\"remove\"")
        }
        assertTrue("INTERNET must be declared for user-added streams/podcasts", internet)
    }

    @Test
    fun mergedManifestContainsInternetAndNoForbiddenPermissions() {
        val merged = locateFile("build/intermediates/merged_manifest/debug/processDebugMainManifest/AndroidManifest.xml")
        assertTrue(
            "Merged debug manifest must exist at ${merged.absolutePath} so privacy checks cannot silently skip",
            merged.exists()
        )
        val content = merged.readText()
        assertTrue("INTERNET must be present in the merged manifest", content.contains("android.permission.INTERNET"))
        for (perm in forbiddenPermissions) {
            assertFalse("PRIVACY VIOLATION: '$perm' leaked into merged manifest!", content.contains(perm))
        }
    }

    private fun locateFile(relativeToApp: String): File {
        val direct = File(relativeToApp)
        if (direct.exists()) return direct
        return File("app", relativeToApp)
    }
}
