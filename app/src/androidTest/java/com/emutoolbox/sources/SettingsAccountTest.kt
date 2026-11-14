package com.emutoolbox.sources

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.emutoolbox.data.account.SignInFailure
import com.emutoolbox.details.LocalUrlLauncher
import com.emutoolbox.details.UrlLauncher
import com.emutoolbox.ui.theme.EmuToolBoxTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SettingsAccountTest {
    @get:Rule val composeRule = createComposeRule()

    private val opened = mutableListOf<String>()
    private val launcher = UrlLauncher { opened += it; true }
    private var signInTaps = 0
    private var signOutTaps = 0
    private var closeTaps = 0

    private var account by mutableStateOf(AccountUiState(signInAvailable = true))
    private var signIn by mutableStateOf<SignInUiState>(SignInUiState.Idle)

    private lateinit var clipboard: Clipboard

    private fun show() = composeRule.setContent {
        clipboard = LocalClipboard.current
        EmuToolBoxTheme {
            CompositionLocalProvider(LocalUrlLauncher provides launcher) {
                SettingsContent(
                    sources = emptyList(),
                    onOpenDrawer = {},
                    onAdd = {},
                    onEdit = {},
                    onDelete = {},
                    account = account,
                    signIn = signIn,
                    onSignIn = { signInTaps++ },
                    onSignOut = { signOutTaps++ },
                    onCloseSignIn = { closeTaps++ },
                )
            }
        }
    }

    @Test
    fun signedOutShowsSignIn() {
        show()

        composeRule.onNodeWithText("GitHub account").assertIsDisplayed()
        composeRule.onNodeWithText("Not signed in. GitHub allows 60 checks an hour.").assertIsDisplayed()
        composeRule.onNodeWithText("Sign in").performClick()

        assertEquals(1, signInTaps)
    }

    @Test
    fun accountSectionIsAboveAdd() {
        show()

        val section = composeRule.onNodeWithTag("github_account").fetchSemanticsNode().boundsInRoot
        val add = composeRule.onNodeWithText("Add").fetchSemanticsNode().boundsInRoot
        assertTrue("account section is above Add", section.bottom <= add.top)
    }

    @Test
    fun signedInShowsLoginAndSignOut() {
        account = AccountUiState(signInAvailable = true, signedIn = true, login = "octocat")
        show()

        composeRule.onNodeWithText("Signed in as octocat").assertIsDisplayed()
        composeRule.onNodeWithText("Sign in").assertDoesNotExist()
        composeRule.onNodeWithText("Sign out").performClick()

        assertEquals(1, signOutTaps)
    }

    @Test
    fun loadingShowsNeitherStateNorButton() {
        account = AccountUiState(signInAvailable = true, loading = true)
        show()

        composeRule.onNodeWithText("GitHub account").assertIsDisplayed()
        composeRule.onNodeWithText("Not signed in. GitHub allows 60 checks an hour.").assertDoesNotExist()
        composeRule.onNodeWithText("Sign in").assertDoesNotExist()
        composeRule.onNodeWithText("Sign out").assertDoesNotExist()

        account = AccountUiState(signInAvailable = true, signedIn = true, login = "octocat")
        composeRule.onNodeWithText("Signed in as octocat").assertIsDisplayed()
    }

    @Test
    fun signedInWithoutLogin() {
        account = AccountUiState(signInAvailable = true, signedIn = true, login = null)
        show()

        composeRule.onNodeWithText("Signed in to GitHub").assertIsDisplayed()
    }

    @Test
    fun notSetUpShowsNoButton() {
        account = AccountUiState(signInAvailable = false)
        show()

        composeRule.onNodeWithText("Sign-in is not set up in this build.").assertIsDisplayed()
        composeRule.onNodeWithText("Sign in").assertDoesNotExist()
        composeRule.onNodeWithText("Sign out").assertDoesNotExist()
    }

    @Test
    fun waitingDialogShowsTheCodeAndOpensGitHub() {
        signIn = SignInUiState.Waiting("WDJB-MJHT", "https://github.com/login/device")
        show()

        composeRule.onNodeWithText("Sign in to GitHub").assertIsDisplayed()
        composeRule.onNodeWithTag("github_user_code").assertIsDisplayed()
        composeRule.onNodeWithText("WDJB-MJHT").assertIsDisplayed()
        composeRule.onNodeWithText("Copy code and open GitHub").performClick()
        composeRule.waitUntil { opened.isNotEmpty() }
        assertEquals(listOf("https://github.com/login/device"), opened)
        val copied = runBlocking { clipboard.getClipEntry() }?.clipData?.getItemAt(0)?.text?.toString()
        assertEquals("WDJB-MJHT", copied)

        composeRule.onNodeWithText("Cancel").performClick()
        assertEquals(1, closeTaps)
    }

    @Test
    fun failureShowsReasonAndRetry() {
        signIn = SignInUiState.Failed(SignInFailure.Expired)
        show()

        composeRule.onNodeWithText("The code expired before it was approved.").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").performClick()
        assertEquals(1, signInTaps)
        composeRule.onNodeWithText("Close").performClick()
        assertEquals(1, closeTaps)
    }

    @Test
    fun dialogClosesWhenIdle() {
        signIn = SignInUiState.RequestingCode
        show()
        composeRule.onNodeWithText("Getting a code from GitHub…").assertIsDisplayed()

        signIn = SignInUiState.Idle

        composeRule.onNodeWithText("Sign in to GitHub").assertDoesNotExist()
    }
}
