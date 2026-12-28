package com.thoramp

import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.thoramp.audio.ThorDspBus
import com.thoramp.PrivacyAuditCopy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ThorAmpInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun runtimePackageHasInternetForUserStreamsAndNoMicPermissions() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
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
        assertTrue("INTERNET is required for user-added streams", "android.permission.INTERNET" in perms)
        assertFalse("ACCESS_WIFI_STATE must NEVER exist", "android.permission.ACCESS_WIFI_STATE" in perms)
        assertFalse("RECORD_AUDIO must NEVER exist", "android.permission.RECORD_AUDIO" in perms)
        assertFalse("AD_ID must NEVER exist", "com.google.android.gms.permission.AD_ID" in perms)
    }

    @Test
    fun allThreeClassicWinampDecksRenderAndEqPresetsWork() {
        composeRule.onNodeWithText("THOR-AMP").assertIsDisplayed()
        composeRule.onNodeWithText("THOR-AMP EQUALIZER").assertIsDisplayed()
        composeRule.onNodeWithText("THOR-AMP PLAYLIST").assertIsDisplayed()

        // Open EQ Presets dialog and apply Mjölnir Thunder
        composeRule.onNodeWithText("PRESETS").performClick()
        composeRule.onNodeWithText("EQ PRESETS").assertIsDisplayed()
        composeRule.onNodeWithText("Mjölnir Thunder").performClick()

        // Toggle EQ off and back on
        composeRule.onNodeWithText("EQ").performClick()
        composeRule.onNodeWithText("THOR-AMP EQUALIZER").assertDoesNotExist()
        composeRule.onNodeWithText("EQ").performClick()
        composeRule.onNodeWithText("THOR-AMP EQUALIZER").assertIsDisplayed()
    }

    @Test
    fun aboutPrivacyAuditDialogDisplaysCurrentNetworkAndMicPolicy() {
        composeRule.onNodeWithText("O").performClick()
        composeRule.onNodeWithText("THOR-AMP // PRIVACY").assertIsDisplayed()
        composeRule.onNodeWithText("✓ ${PrivacyAuditCopy.NETWORK_OK}").assertIsDisplayed()
        composeRule.onNodeWithText("✓ ${PrivacyAuditCopy.MICROPHONE_OK}").assertIsDisplayed()
        composeRule.onNodeWithText("CLOSE").performClick()
    }

    @Test
    fun visualizerWorkIsGatedByActivityVisibility() {
        composeRule.waitForIdle()
        assertTrue("UI should be marked active while resumed", ThorDspBus.uiActive.value)

        composeRule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        composeRule.waitForIdle()
        assertFalse("UI should be inactive after backgrounding", ThorDspBus.uiActive.value)
    }
}
