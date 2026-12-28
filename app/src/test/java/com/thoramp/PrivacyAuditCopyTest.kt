package com.thoramp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * After streaming landed, the About dialog stopped claiming INTERNET was blocked.
 * Instrumented tests and the emulator CI job must keep using the same audit copy.
 */
class PrivacyAuditCopyTest {

    @Test
    fun auditCopyMatchesCurrentNoTelemetryPolicy() {
        assertEquals("USER STREAMS/PODCASTS ONLY", PrivacyAuditCopy.NETWORK_OK)
        assertEquals("ABSENT (DIRECT PCM FFT)", PrivacyAuditCopy.MICROPHONE_OK)
        assertFalse(PrivacyAuditCopy.NETWORK_OK.contains("BLOCKED BY OS"))
    }

    @Test
    fun aboutDialogAndInstrumentedTestUseSharedAuditCopy() {
        val dialog = locate("src/main/java/com/thoramp/ui/decks/ThorDialogs.kt").readText()
        val instrumented = locate("src/androidTest/java/com/thoramp/ThorAmpInstrumentedTest.kt").readText()
        val integration = locate("src/androidTest/java/com/thoramp/ThorAmpIntegrationTest.kt").readText()

        assertTrue(dialog.contains("PrivacyAuditCopy.NETWORK_OK"))
        assertTrue(dialog.contains("PrivacyAuditCopy.MICROPHONE_OK"))
        assertFalse(dialog.contains("BLOCKED BY OS"))
        assertFalse(dialog.contains("ZERO internet"))

        for (source in listOf(instrumented, integration)) {
            assertTrue(source.contains("PrivacyAuditCopy.NETWORK_OK"))
            assertTrue(source.contains("PrivacyAuditCopy.MICROPHONE_OK"))
            assertFalse(
                "Instrumented test still looks for the retired BLOCKED BY OS audit line",
                source.contains("BLOCKED BY OS")
            )
        }
        assertFalse(
            "Instrumented permission test name still claims the package has zero INTERNET permission",
            instrumented.contains("runtimePackageHasZeroInternetOrMicPermissions")
        )
    }

    private fun locate(relativeToApp: String): File {
        val direct = File(relativeToApp)
        if (direct.exists()) return direct
        return File("app", relativeToApp)
    }
}
