package com.emutoolbox.details

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.net.toUri
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.intent.matcher.IntentMatchers.hasData
import com.emutoolbox.domain.ReleaseAsset
import com.emutoolbox.ui.theme.EmuToolBoxTheme
import org.hamcrest.Matchers.allOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class DetailsScreenTest {
    @get:Rule val composeRule = createComposeRule()

    private var downloads = 0
    private val releaseUrl = "https://github.com/hrydgard/ppsspp/releases/tag/v1.19"
    private val apk = ReleaseAsset("PPSSPP-arm64.apk", "https://github.com/d/PPSSPP-arm64.apk")

    private fun show(state: DetailsUiState, launcher: UrlLauncher? = null) = composeRule.setContent {
        CompositionLocalProvider(LocalUrlLauncher provides launcher) {
            EmuToolBoxTheme {
                DetailsContent(state = state, onBack = {}, onDownload = { downloads++ })
            }
        }
    }

    private fun state(
        previous: String? = null,
        latest: String? = "v1.19",
        download: DownloadAvailability = DownloadAvailability.Available(apk),
        message: DownloadMessage? = null,
        webUrl: String? = releaseUrl,
    ) = DetailsUiState(
        isLoaded = true,
        name = "PPSSPP",
        previousTag = previous,
        latestTag = latest,
        webUrl = webUrl,
        download = download,
        downloadMessage = message,
    )

    @Test
    fun neverDownloadedShowsNoneAndTheNewVersion() {
        show(state())

        composeRule.onNodeWithText("Details of PPSSPP").assertIsDisplayed()
        composeRule.onNodeWithTag("previous_version").assertTextContains("None")
        composeRule.onNodeWithTag("new_version").assertTextContains("v1.19")
        composeRule.onNodeWithText("Web").assertIsEnabled()
        composeRule.onNodeWithText("Download").assertIsEnabled().performClick()
        assertEquals(1, downloads)
    }

    @Test
    fun downloadedShowsPreviousVersion() {
        show(state(previous = "v1.18"))

        composeRule.onNodeWithTag("previous_version").assertTextContains("v1.18")
    }

    @Test
    fun neverCheckedShowsUnknownAndDisablesDownload() {
        show(state(latest = null, download = DownloadAvailability.NoRelease, webUrl = "https://github.com/hrydgard/ppsspp"))

        composeRule.onNodeWithTag("new_version").assertTextContains("Unknown")
        composeRule.onNodeWithText("Download").assertIsNotEnabled()
        composeRule.onNodeWithText("No release is known yet. Refresh on the Apps screen first.").assertIsDisplayed()
        composeRule.onNodeWithText("Web").assertIsEnabled()
    }

    @Test
    fun releaseWithoutApkDisablesDownloadButKeepsWeb() {
        show(state(download = DownloadAvailability.NoApk))

        composeRule.onNodeWithText("Download").assertIsNotEnabled()
        composeRule.onNodeWithText("The latest release has no APK.").assertIsDisplayed()
        composeRule.onNodeWithText("Web").assertIsEnabled()
    }

    @Test
    fun confirmsThatTheDownloadStarted() {
        show(state(message = DownloadMessage.Started("PPSSPP-arm64.apk")))

        composeRule.onNodeWithText("Download started: PPSSPP-arm64.apk. Progress is shown in the notification.")
            .assertIsDisplayed()
    }

    @Test
    fun reportsADownloadThatCouldNotStart() {
        show(state(message = DownloadMessage.Failed))

        composeRule.onNodeWithText("The download could not be started.").assertIsDisplayed()
    }

    @Test
    fun noBrowserShowsAMessage() {
        show(state(), launcher = { false })

        composeRule.onNodeWithText("Web").performClick()

        composeRule.onNodeWithText("No browser available").assertIsDisplayed()
    }

    @Test
    fun webOpensTheReleasePageInTheBrowser() {
        Intents.init()
        try {
            Intents.intending(hasAction(Intent.ACTION_VIEW))
                .respondWith(Instrumentation.ActivityResult(Activity.RESULT_OK, null))
            show(state())

            composeRule.onNodeWithText("Web").performClick()

            Intents.intended(allOf(hasAction(Intent.ACTION_VIEW), hasData(releaseUrl.toUri())))
        } finally {
            Intents.release()
        }
    }
}
