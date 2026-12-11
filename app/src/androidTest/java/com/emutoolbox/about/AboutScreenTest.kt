package com.emutoolbox.about

import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import com.emutoolbox.BuildConfig
import com.emutoolbox.details.LocalUrlLauncher
import com.emutoolbox.details.UrlLauncher
import com.emutoolbox.ui.theme.EmuToolBoxTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AboutScreenTest {
    @get:Rule val composeRule = createComposeRule()

    private val opened = mutableListOf<String>()
    private var browserAvailable = true
    private val launcher = UrlLauncher { url ->
        opened += url
        browserAvailable
    }
    private var licencesOpened = 0

    private val fixedInfo = AboutInfo(
        versionName = "0.2.4",
        versionCode = 26,
        commit = "abc1234",
        buildType = "release",
        lastUpdateYear = 2026,
        copyLine = "EmuToolBox 0.2.4 (26) · abc1234 · release · Android 15 (API 35) · Google Pixel 8a",
    )

    private fun show(info: AboutInfo = fixedInfo) = composeRule.setContent {
        EmuToolBoxTheme {
            CompositionLocalProvider(LocalUrlLauncher provides launcher) {
                AboutContent(info = info, onOpenDrawer = {}, onOpenLicenses = { licencesOpened++ })
            }
        }
    }

    private fun showsText(text: String) = composeRule.onNodeWithText(text).performScrollTo().assertIsDisplayed()

    private fun clipboardText(): String? {
        var text: String? = null
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val clipboard = instrumentation.targetContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            text = clipboard.primaryClip?.getItemAt(0)?.text?.toString()
        }
        return text
    }

    @Test
    fun sectionsAppearInSpecOrder() {
        show()

        val order = listOf(
            "about_header", "about_build", "about_links", "about_technologies",
            "about_licence", "about_privacy", "about_disclaimer",
        )
        val tops = order.map { composeRule.onNodeWithTag(it).getUnclippedBoundsInRoot().top.value }
        assertEquals("sections in order $order", tops.sorted(), tops)
        assertEquals("no two sections share a position", tops.size, tops.toSet().size)
    }

    @Test
    fun headerAndBuildDetailsShowTheGivenInfo() {
        show()

        showsText("EmuToolBox")
        showsText("Version 0.2.4")
        showsText("Last updated in 2026")
        showsText("Version code: 26")
        showsText("Commit: abc1234")
        showsText("Build type: release")
    }

    @Test
    fun realScreenShowsBuildConfigValues() {
        show(currentAboutInfo())

        showsText("Version ${BuildConfig.VERSION_NAME}")
        showsText("Last updated in ${BuildConfig.LAST_UPDATE_YEAR}")
        showsText("Version code: ${BuildConfig.VERSION_CODE}")
        showsText("Commit: ${BuildConfig.GIT_COMMIT}")
        showsText("Build type: ${BuildConfig.BUILD_TYPE}")
    }

    @Test
    fun technologiesAreListedByNameOnly() {
        show()

        val names = listOf(
            "Kotlin", "Jetpack Compose", "Material 3", "Jetpack Navigation", "Hilt", "Room", "Retrofit",
            "OkHttp", "Coil", "kotlinx.serialization", "Kotlin Coroutines",
        )
        names.forEach { showsText("• $it") }
        val section = composeRule.onNodeWithTag("about_technologies", useUnmergedTree = true).fetchSemanticsNode()
        val texts = section.children.flatMap { child ->
            child.config.getOrElseNullable(SemanticsProperties.Text) { null }
                ?.map { it.text }.orEmpty()
        }
        assertTrue("no version numbers in $texts", texts.none { Regex("""\d+\.\d+""").containsMatchIn(it) })
    }

    @Test
    fun copyPutsTheBuildLineOnTheClipboard() {
        show()

        composeRule.onNodeWithText("Copy").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(fixedInfo.copyLine, clipboardText())
        // Android 13+ confirms clipboard writes itself; older versions get the app's own message.
        val copiedShown = composeRule.onAllNodesWithText("Copied").fetchSemanticsNodes().isNotEmpty()
        assertEquals(Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2, copiedShown)
    }

    @Test
    fun linksOpenTheirExactAddresses() {
        show()

        composeRule.onNodeWithText("Source code").performScrollTo().performClick()
        composeRule.onNodeWithText("Report an issue").performScrollTo().performClick()
        composeRule.onNodeWithText("Releases").performScrollTo().performClick()

        assertEquals(
            listOf(
                "https://github.com/yorchmur/EmuToolBox",
                "https://github.com/yorchmur/EmuToolBox/issues",
                "https://github.com/yorchmur/EmuToolBox/releases",
            ),
            opened,
        )
    }

    @Test
    fun noBrowserShowsTheMessageAndStays() {
        browserAvailable = false
        show()

        composeRule.onNodeWithText("Releases").performScrollTo().performClick()

        composeRule.onNodeWithText("No browser available").assertIsDisplayed()
        composeRule.onNodeWithTag("about_content").assertExists()
    }

    @Test
    fun licenceNoticeIsShownAndOpensTheLicences() {
        show()

        showsText("Copyright © 2026 yorchmur")
        showsText("EmuToolBox is free software, licensed under the GNU General Public License version 3.")
        showsText("It comes with no warranty, to the extent permitted by law.")
        composeRule.onNodeWithText("Open-source licences").performScrollTo().performClick()

        assertEquals(1, licencesOpened)
    }

    @Test
    fun privacySummaryAndDisclaimerAreShown() {
        show()

        showsText(
            "Update checks, sign-in and RetroAchievements lookups contact only GitHub, Eden's git server and RetroAchievements.",
        )
        showsText("Downloads come from wherever each release's file is hosted.")
        showsText(
            "Your GitHub token and RetroAchievements Web API key are stored encrypted with keys held in the Android Keystore and are not included in backups.",
        )
        showsText("Your source list never leaves this device unless you export it.")
        showsText(
            "EmuToolBox is not affiliated with or endorsed by Nintendo, RetroAchievements, or any emulator project. " +
                "Product names belong to their owners.",
        )
    }
}
