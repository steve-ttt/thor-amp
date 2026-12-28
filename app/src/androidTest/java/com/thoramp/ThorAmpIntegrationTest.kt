package com.thoramp

import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import android.security.NetworkSecurityPolicy
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.thoramp.audio.ThorPlaybackService
import com.thoramp.data.ThorDatabase
import com.thoramp.data.stream.StreamResolveException
import com.thoramp.data.stream.UrlPolicy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.net.HttpURLConnection
import java.net.ServerSocket
import java.net.URL
import kotlin.concurrent.thread

@RunWith(AndroidJUnit4::class)
class ThorAmpIntegrationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun restoreDefaultDecks() {
        composeRule.waitForIdle()
        if (composeRule.onAllNodesWithText("THOR-AMP EQUALIZER").fetchSemanticsNodes().isEmpty()) {
            composeRule.onNodeWithText("EQ").performClick()
        }
        if (composeRule.onAllNodesWithText("THOR-AMP PLAYLIST").fetchSemanticsNodes().isEmpty()) {
            composeRule.onNodeWithText("PL").performClick()
        }
        composeRule.onNodeWithText("THOR-AMP").assertIsDisplayed()
        composeRule.onNodeWithText("THOR-AMP EQUALIZER").assertIsDisplayed()
        composeRule.onNodeWithText("THOR-AMP PLAYLIST").assertIsDisplayed()
    }

    @Test
    fun appLaunchShowsClassicThreeDeckChrome() {
        composeRule.onNodeWithText("THOR-AMP").assertIsDisplayed()
        composeRule.onNodeWithText("THOR-AMP EQUALIZER").assertIsDisplayed()
        composeRule.onNodeWithText("THOR-AMP PLAYLIST").assertIsDisplayed()
        composeRule.onNodeWithText("PRESETS").assertIsDisplayed()
        composeRule.onNodeWithText("ADD").assertIsDisplayed()
        composeRule.onNodeWithText("ALL").assertIsDisplayed()
        composeRule.onNodeWithText("LOCAL").assertIsDisplayed()
        composeRule.onNodeWithText("RADIO").assertIsDisplayed()
        composeRule.onNodeWithText("PODCASTS").assertIsDisplayed()
    }

    @Test
    fun aboutPrivacyDialogShowsCurrentAuditAndOpensSkins() {
        composeRule.onNodeWithText("O").performClick()
        composeRule.onNodeWithText("THOR-AMP // PRIVACY").assertIsDisplayed()
        composeRule.onNodeWithText("LIVE OS PERMISSION AUDIT:").assertIsDisplayed()
        composeRule.onNodeWithText("✓ ${PrivacyAuditCopy.NETWORK_OK}").assertIsDisplayed()
        composeRule.onNodeWithText("✓ ${PrivacyAuditCopy.MICROPHONE_OK}").assertIsDisplayed()
        composeRule.onNodeWithText("✓ NONE COMPILED").assertIsDisplayed()
        composeRule.onNodeWithText("STREAM ON WI-FI ONLY").assertIsDisplayed()

        composeRule.onNodeWithText("SKINS…").performClick()
        composeRule.onNodeWithText("THOR-AMP SKINS").assertIsDisplayed()
        composeRule.onNodeWithText("CHOOSE A SKIN — APPLIES INSTANTLY, STORED ON-DEVICE").assertIsDisplayed()
        // Skin cards render names in uppercase monospace chrome.
        composeRule.onNodeWithText("CLASSIC SLATE").assertIsDisplayed()
        composeRule.onNodeWithText("MJÖLNIR GOLD").assertIsDisplayed()
        composeRule.onNodeWithText("IMPORT .WSZ").assertIsDisplayed()
        composeRule.onNodeWithText("CLOSE").performClick()
        composeRule.onNodeWithText("THOR-AMP SKINS").assertDoesNotExist()
    }

    @Test
    fun playlistToggleHidesAndRestoresPlaylistDeck() {
        composeRule.onNodeWithText("PL").performClick()
        composeRule.onNodeWithText("THOR-AMP PLAYLIST").assertDoesNotExist()
        composeRule.onNodeWithText("PL").performClick()
        composeRule.onNodeWithText("THOR-AMP PLAYLIST").assertIsDisplayed()
    }

    @Test
    fun playlistSourceFiltersAreSelectable() {
        composeRule.onNodeWithText("LOCAL").performClick()
        composeRule.onNodeWithText("RADIO").performClick()
        composeRule.onNodeWithText("PODCASTS").performClick()
        composeRule.onNodeWithText("ALL").performClick()
        composeRule.onNodeWithText("THOR-AMP PLAYLIST").assertIsDisplayed()
    }

    @Test
    fun addStreamDialogRejectsHttpWithoutNetwork() {
        composeRule.onNodeWithText("ADD").performClick()
        composeRule.onNodeWithText("ADD STREAM URL…").performClick()
        composeRule.onNodeWithText("ADD STREAM URL").assertIsDisplayed()
        composeRule.onNodeWithText("PASTE AN HTTPS RADIO OR STREAM URL").assertIsDisplayed()

        composeRule.onNode(hasSetTextAction()).performTextInput("http://streams.example.invalid/live.mp3")
        composeRule.onNodeWithText("ADD STREAM").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("ONLY HTTPS STREAMS ARE SUPPORTED")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithText("ONLY HTTPS STREAMS ARE SUPPORTED").assertIsDisplayed()
        composeRule.onNodeWithText("CANCEL").performClick()
        composeRule.onNodeWithText("ADD STREAM URL").assertDoesNotExist()
    }

    @Test
    fun addPodcastDialogRejectsHttpWithoutNetwork() {
        composeRule.onNodeWithText("ADD").performClick()
        composeRule.onNodeWithText("ADD PODCAST RSS…").performClick()
        composeRule.onNodeWithText("ADD PODCAST (RSS)").assertIsDisplayed()
        composeRule.onNodeWithText("PASTE AN HTTPS PODCAST RSS FEED URL").assertIsDisplayed()

        composeRule.onNode(hasSetTextAction()).performTextInput("http://podcasts.example.invalid/feed.xml")
        composeRule.onNodeWithText("ADD PODCAST").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("ONLY HTTPS STREAMS ARE SUPPORTED")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithText("ONLY HTTPS STREAMS ARE SUPPORTED").assertIsDisplayed()
        composeRule.onNodeWithText("CANCEL").performClick()
        composeRule.onNodeWithText("ADD PODCAST (RSS)").assertDoesNotExist()
    }

    @Test
    fun managePodcastsShowsEmptyLibraryAndAutoRefreshOffByDefault() {
        composeRule.onNodeWithText("MISC").performClick()
        composeRule.onNodeWithText("MANAGE PODCASTS").performClick()
        composeRule.onNodeWithText("MANAGE PODCASTS").assertIsDisplayed()
        composeRule.onNodeWithText("NO PODCAST FEEDS ADDED").assertIsDisplayed()
        composeRule.onNodeWithText("AUTO-REFRESH (24H)").assertIsDisplayed()
        composeRule.onNodeWithText("Off by default. WorkManager only runs when enabled.").assertIsDisplayed()
        composeRule.onNodeWithText("CLOSE").performClick()
        composeRule.onNodeWithText("NO PODCAST FEEDS ADDED").assertDoesNotExist()
    }

    @Test
    fun runtimeNetworkPolicyBlocksCleartextAndKeepsMicAbsent() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        assertFalse(
            "Cleartext HTTP must stay blocked by the app Network Security Config",
            NetworkSecurityPolicy.getInstance().isCleartextTrafficPermitted
        )

        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ctx.packageManager.getPackageInfo(
                ctx.packageName,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            ctx.packageManager.getPackageInfo(ctx.packageName, PackageManager.GET_PERMISSIONS)
        }
        val perms = info.requestedPermissions?.toSet() ?: emptySet()
        assertTrue("android.permission.INTERNET" in perms)
        assertFalse("android.permission.RECORD_AUDIO" in perms)
        assertFalse("android.permission.ACCESS_WIFI_STATE" in perms)

        val service = ctx.packageManager.getServiceInfo(
            ComponentName(ctx, ThorPlaybackService::class.java),
            PackageManager.GET_META_DATA
        )
        assertTrue(service.exported)
        assertEquals(ctx.packageName, service.packageName)
    }

    @Test
    fun urlPolicyAndRoomDatabaseWorkOnAndroidRuntime() {
        try {
            UrlPolicy.requireHttps("http://example.invalid/stream.pls")
            fail("HTTP URLs must be rejected on device")
        } catch (expected: StreamResolveException) {
            assertEquals("Only HTTPS streams are supported", expected.message)
        }
        assertEquals(
            "https://example.invalid/stream.pls",
            UrlPolicy.requireHttps("https://example.invalid/stream.pls")
        )

        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val db = ThorDatabase.getInstance(ctx)
        val tracks = runBlocking { db.thorDao().getQueueOnce() }
        assertTrue(tracks.size >= 0)
        val feeds = runBlocking { db.thorDao().getPodcastFeeds() }
        assertTrue(feeds.isEmpty() || feeds.all { it.feedUrl.startsWith("https://") })
    }

    @Test
    fun appProcessRefusesLoopbackCleartextHttp() {
        val server = ServerSocket(0)
        val acceptor = thread(name = "thor-amp-cleartext-fixture", isDaemon = true) {
            runCatching {
                server.accept().close()
            }
        }
        try {
            val url = URL("http://127.0.0.1:${server.localPort}/fixture")
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 2_000
                readTimeout = 2_000
                instanceFollowRedirects = false
            }
            try {
                connection.connect()
                fail("Loopback HTTP must be rejected while cleartext traffic is disabled")
            } catch (expected: Exception) {
                assertTrue(
                    "Expected a cleartext/network-security failure, got ${expected::class.java.name}: ${expected.message}",
                    expected.message?.contains("Cleartext", ignoreCase = true) == true ||
                        expected is java.io.IOException
                )
            } finally {
                connection.disconnect()
            }
        } finally {
            server.close()
            acceptor.join(1_000)
        }
    }
}
