package com.thoramp

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The telemetry/privacy gate is a documented build check. CI must run it;
 * unit tests alone do not invoke verifyNoForbiddenPermissions.
 */
class PrivacyGateCiTest {

    @Test
    fun githubAndForgejoTestWorkflowsRunThePrivacyGate() {
        val workflows = listOf(
            locateRepoFile(".github/workflows/tests.yml"),
            locateRepoFile(".forgejo/workflows/tests.yml")
        )
        for (workflow in workflows) {
            assertTrue("Missing workflow ${workflow.path}", workflow.isFile)
            val text = workflow.readText()
            assertTrue(
                "${workflow.path} must run verifyNoForbiddenPermissions so a forbidden permission fails CI",
                text.contains("verifyNoForbiddenPermissions")
            )
        }
    }

    private fun locateRepoFile(relative: String): File {
        val direct = File(relative)
        if (direct.exists()) return direct
        return File("..", relative)
    }
}
