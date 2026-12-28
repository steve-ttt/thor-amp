package com.thoramp

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * gradle.properties previously committed org.gradle.java.home paths for one
 * developer machine. Keep machine-local JDK/SDK paths out of tracked build files.
 */
class MachineLocalBuildConfigTest {

    @Test
    fun gradlePropertiesDoesNotPinAMachineJavaHome() {
        val props = locateRepoFile("gradle.properties")
        assertTrue(props.isFile)
        val text = props.readText()
        assertFalse(
            "gradle.properties must not set org.gradle.java.home; use JAVA_HOME instead",
            text.contains("org.gradle.java.home")
        )
        assertFalse(text.contains("/home/"))
    }

    @Test
    fun trackedDocsDoNotHardcodeADeveloperHomeDirectory() {
        val files = listOf(
            locateRepoFile("README.md"),
            locateRepoFile("walkthrough.md"),
            locateRepoFile("gradle.properties")
        )
        for (file in files) {
            assertTrue("Missing ${file.path}", file.isFile)
            val text = file.readText()
            assertFalse(
                "${file.path} hardcodes a machine home path",
                text.contains("/home/stephen") || text.contains("/home/linuxbrew")
            )
            assertFalse(
                "${file.path} still claims the build is pinned via org.gradle.java.home",
                text.contains("pinned via `org.gradle.java.home`")
            )
        }
    }

    private fun locateRepoFile(relative: String): File {
        val direct = File(relative)
        if (direct.exists()) return direct
        return File("..", relative)
    }
}
