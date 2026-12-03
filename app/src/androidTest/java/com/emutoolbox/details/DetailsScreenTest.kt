package com.emutoolbox.details

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.net.toUri
import androidx.test.espresso.Espresso
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.intent.matcher.IntentMatchers.hasData
import androidx.test.platform.app.InstrumentationRegistry
import com.emutoolbox.domain.ReleaseAsset
import com.emutoolbox.ui.theme.EmuToolBoxTheme
import org.hamcrest.Matchers.allOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
        show(state(download = DownloadAvailability.NoFile(isDrivers = false)))

        composeRule.onNodeWithText("Download").assertIsNotEnabled()
        composeRule.onNodeWithText("The latest release has no APK.").assertIsDisplayed()
        composeRule.onNodeWithText("Web").assertIsEnabled()
    }

    @Test
    fun driversReleaseWithoutApkOrZipSaysSo() {
        show(state(download = DownloadAvailability.NoFile(isDrivers = true)))

        composeRule.onNodeWithText("Download").assertIsNotEnabled()
        composeRule.onNodeWithText("The latest release has no APK or ZIP.").assertIsDisplayed()
        composeRule.onNodeWithText("Web").assertIsEnabled()
    }

    private val zipA7 = ReleaseAsset("turnip-a7xx.zip", "https://github.com/d/turnip-a7xx.zip")
    private val zipA6 = ReleaseAsset("turnip-a6xx.zip", "https://github.com/d/turnip-a6xx.zip")
    private val chosen = mutableListOf<ReleaseAsset>()

    /** Plays the ViewModel's part: Download opens the list, a choice closes it and reports the start. */
    private fun showChoice() {
        var current by mutableStateOf(state(download = DownloadAvailability.Choose(listOf(zipA7, zipA6))))
        composeRule.setContent {
            EmuToolBoxTheme {
                DetailsContent(
                    state = current,
                    onBack = {},
                    onDownload = { current = current.copy(pickerOpen = true) },
                    onChooseFile = {
                        chosen += it
                        current = current.copy(pickerOpen = false, downloadMessage = DownloadMessage.Started(it.name))
                    },
                    onDismissPicker = { current = current.copy(pickerOpen = false) },
                )
            }
        }
    }

    @Test
    fun severalFilesAreListedInOrder() {
        showChoice()

        composeRule.onNodeWithText("Download").assertIsEnabled().performClick()

        composeRule.onNodeWithText("Choose a file to download").assertIsDisplayed()
        val a7 = composeRule.onNodeWithText("turnip-a7xx.zip").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val a6 = composeRule.onNodeWithText("turnip-a6xx.zip").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("files keep GitHub's order", a7.top < a6.top)
        assertTrue(chosen.isEmpty())
    }

    @Test
    fun choosingAFileClosesTheListAndConfirmsTheDownload() {
        showChoice()
        composeRule.onNodeWithText("Download").performClick()

        composeRule.onNodeWithText("turnip-a6xx.zip").performClick()

        assertEquals(listOf(zipA6), chosen)
        composeRule.onNodeWithText("Choose a file to download").assertDoesNotExist()
        composeRule.onNodeWithText("Download started: turnip-a6xx.zip. Progress is shown in the notification.")
            .assertIsDisplayed()
    }

    @Test
    fun dismissingTheListStartsNothing() {
        showChoice()
        composeRule.onNodeWithText("Download").performClick()

        composeRule.onNodeWithText("Cancel").performClick()

        composeRule.onNodeWithText("Choose a file to download").assertDoesNotExist()
        assertTrue(chosen.isEmpty())
        composeRule.onNodeWithText("Download started", substring = true).assertDoesNotExist()
    }

    @Test
    fun backDismissesTheList() {
        showChoice()
        composeRule.onNodeWithText("Download").performClick()
        // Wait for the list's window before pressing Back; otherwise Back can race the focus change to it.
        composeRule.onNodeWithText("Choose a file to download").assertIsDisplayed()

        Espresso.pressBack()

        composeRule.onNodeWithText("Choose a file to download").assertDoesNotExist()
        assertTrue(chosen.isEmpty())
    }

    @Test
    fun tappingOutsideDismissesTheList() {
        showChoice()
        composeRule.onNodeWithText("Download").performClick()
        composeRule.onNodeWithText("Choose a file to download").assertIsDisplayed()

        tapNearTheTopOfTheScreen()

        composeRule.onNodeWithText("Choose a file to download").assertDoesNotExist()
        assertTrue(chosen.isEmpty())
    }

    /** Taps through the system, so the dialog's window sees a touch outside it. */
    private fun tapNearTheTopOfTheScreen() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val metrics = instrumentation.targetContext.resources.displayMetrics
        val x = metrics.widthPixels / 2f
        val y = metrics.heightPixels * 0.1f
        val downTime = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, x, y, 0)
            event.source = InputDevice.SOURCE_TOUCHSCREEN
            instrumentation.uiAutomation.injectInputEvent(event, true)
            event.recycle()
        }
        composeRule.waitForIdle()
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

    private val edenApks = listOf("chromeos", "legacy", "optimized", "standard").map {
        ReleaseAsset("Eden-Android-v0.2.1-$it.apk", "https://stable.eden-emu.dev/v0.2.1/Eden-Android-v0.2.1-$it.apk")
    }

    @Test
    fun edenReleaseListsItsFourApksInOrder() {
        var current by mutableStateOf(state(download = DownloadAvailability.Choose(edenApks)))
        composeRule.setContent {
            EmuToolBoxTheme {
                DetailsContent(
                    state = current,
                    onBack = {},
                    onDownload = { current = current.copy(pickerOpen = true) },
                    onChooseFile = {
                        chosen += it
                        current = current.copy(pickerOpen = false, downloadMessage = DownloadMessage.Started(it.name))
                    },
                    onDismissPicker = { current = current.copy(pickerOpen = false) },
                )
            }
        }

        composeRule.onNodeWithText("Download").performClick()

        val tops = edenApks.map {
            composeRule.onNodeWithText(it.name).assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top
        }
        assertEquals("files keep the release's order", tops.sorted(), tops)
        assertTrue(chosen.isEmpty())

        composeRule.onNodeWithText("Eden-Android-v0.2.1-standard.apk").performClick()

        assertEquals(listOf(edenApks[3]), chosen)
        composeRule.onNodeWithText(
            "Download started: Eden-Android-v0.2.1-standard.apk. Progress is shown in the notification.",
        ).assertIsDisplayed()
    }

    @Test
    fun webOpensTheEdenReleasePage() {
        val edenRelease = "https://git.eden-emu.dev/eden-emu/eden/releases/tag/v0.2.1"
        val opened = mutableListOf<String>()
        show(state(webUrl = edenRelease), launcher = { opened += it; true })

        composeRule.onNodeWithText("Web").performClick()

        assertEquals(listOf(edenRelease), opened)
    }

    @Test
    fun webOpensTheEdenRepositoryWhenNoReleaseIsKnown() {
        val edenRepo = "https://git.eden-emu.dev/eden-emu/eden"
        val opened = mutableListOf<String>()
        show(state(latest = null, download = DownloadAvailability.NoRelease, webUrl = edenRepo), launcher = { opened += it; true })

        composeRule.onNodeWithText("Web").performClick()

        assertEquals(listOf(edenRepo), opened)
    }
}
