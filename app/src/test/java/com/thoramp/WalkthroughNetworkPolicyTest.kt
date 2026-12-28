package com.thoramp

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * walkthrough.md used to describe Thor-Amp as a fully offline player after
 * user-initiated HTTPS streams and podcasts were added. Keep that claim from
 * returning in the current product description.
 */
class WalkthroughNetworkPolicyTest {

    @Test
    fun walkthroughDoesNotClaimThePlayerIsFullyOffline() {
        val walkthrough = locateRepoFile("walkthrough.md")
        assertTrue("walkthrough.md must exist at ${walkthrough.absolutePath}", walkthrough.isFile)
        val text = walkthrough.readText()

        assertFalse(
            "walkthrough.md still claims Thor-Amp is 100% offline",
            text.contains("100% offline", ignoreCase = true)
        )
        assertFalse(
            "walkthrough.md still claims the permission audit proves zero Internet access",
            text.contains("zero Internet", ignoreCase = true)
        )
        assertTrue(
            "walkthrough.md must describe the current local-first design",
            text.contains("local-first", ignoreCase = true)
        )
        assertTrue(
            "walkthrough.md must mention user-initiated HTTPS streams or podcasts",
            text.contains("HTTPS", ignoreCase = true) &&
                text.contains("podcast", ignoreCase = true)
        )
    }

    private fun locateRepoFile(relative: String): File {
        val direct = File(relative)
        if (direct.exists()) return direct
        return File("..", relative)
    }
}
