package com.emutoolbox.sources

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.emutoolbox.data.account.RaSignInFailure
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
    private var backTaps = 0
    private var signInTaps = 0
    private var signOutTaps = 0
    private var closeTaps = 0
    private var raSignInOpenTaps = 0
    private var raSubmitTaps = 0
    private var raSignOutTaps = 0
    private var raCloseTaps = 0

    private var account by mutableStateOf(AccountUiState(signInAvailable = true))
    private var signIn by mutableStateOf<SignInUiState>(SignInUiState.Idle)
    private var raAccount by mutableStateOf(RaAccountUiState())
    private var raSignIn by mutableStateOf(RaSignInUiState())

    private lateinit var clipboard: Clipboard

    private fun inGitHub(text: String) =
        composeRule.onNode(hasText(text) and hasAnyAncestor(hasTestTag("github_account")))

    private fun inRa(text: String) =
        composeRule.onNode(hasText(text) and hasAnyAncestor(hasTestTag("retroachievements_account")))

    private fun show() = composeRule.setContent {
        clipboard = LocalClipboard.current
        EmuToolBoxTheme {
            CompositionLocalProvider(LocalUrlLauncher provides launcher) {
                CredentialsSettingsContent(
                    onBack = { backTaps++ },
                    account = account,
                    signIn = signIn,
                    onSignIn = { signInTaps++ },
                    onSignOut = { signOutTaps++ },
                    onCloseSignIn = { closeTaps++ },
                    raAccount = raAccount,
                    raSignIn = raSignIn,
                    onOpenRaSignIn = { raSignInOpenTaps++ },
                    onRaUsernameChange = { raSignIn = raSignIn.copy(username = it) },
                    onRaApiKeyChange = { raSignIn = raSignIn.copy(apiKey = it) },
                    onSubmitRaSignIn = { raSubmitTaps++ },
                    onCloseRaSignIn = { raCloseTaps++ },
                    onSignOutRa = { raSignOutTaps++ },
                )
            }
        }
    }

    @Test
    fun signedOutShowsSignIn() {
        show()

        inGitHub("GitHub account").assertIsDisplayed()
        inGitHub("Not signed in. GitHub allows 60 checks an hour.").assertIsDisplayed()
        inGitHub("Sign in").performClick()

        assertEquals(1, signInTaps)
    }

    @Test
    fun accountSectionsAreOrderedWithoutAddButton() {
        show()

        composeRule.onNodeWithText("Credentials").assertIsDisplayed()
        composeRule.onNodeWithText("Add").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("More options").assertDoesNotExist()
        val github = composeRule.onNodeWithTag("github_account").fetchSemanticsNode().boundsInRoot
        val ra = composeRule.onNodeWithTag("retroachievements_account").fetchSemanticsNode().boundsInRoot
        assertTrue("GitHub section is above RetroAchievements section", github.bottom <= ra.top)

        composeRule.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, backTaps)
    }

    @Test
    fun signedInShowsLoginAndSignOut() {
        account = AccountUiState(signInAvailable = true, signedIn = true, login = "octocat")
        show()

        inGitHub("Signed in as octocat").assertIsDisplayed()
        inGitHub("Sign in").assertDoesNotExist()
        inGitHub("Sign out").performClick()

        assertEquals(1, signOutTaps)
    }

    @Test
    fun loadingShowsNeitherStateNorButton() {
        account = AccountUiState(signInAvailable = true, loading = true)
        show()

        inGitHub("GitHub account").assertIsDisplayed()
        inGitHub("Not signed in. GitHub allows 60 checks an hour.").assertDoesNotExist()
        inGitHub("Sign in").assertDoesNotExist()
        inGitHub("Sign out").assertDoesNotExist()

        account = AccountUiState(signInAvailable = true, signedIn = true, login = "octocat")
        inGitHub("Signed in as octocat").assertIsDisplayed()
    }

    @Test
    fun signedInWithoutLogin() {
        account = AccountUiState(signInAvailable = true, signedIn = true, login = null)
        show()

        inGitHub("Signed in to GitHub").assertIsDisplayed()
    }

    @Test
    fun notSetUpShowsNoButton() {
        account = AccountUiState(signInAvailable = false)
        show()

        inGitHub("Sign-in is not set up in this build.").assertIsDisplayed()
        inGitHub("Sign in").assertDoesNotExist()
        inGitHub("Sign out").assertDoesNotExist()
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

    @Test
    fun retroAchievementsSignedOutAndSignedInStates() {
        show()

        inRa("RetroAchievements account").assertIsDisplayed()
        inRa("Not signed in.").assertIsDisplayed()
        inRa("Sign in").performClick()
        assertEquals(1, raSignInOpenTaps)

        raAccount = RaAccountUiState(signedIn = true, username = "RetroPlayer")
        inRa("Signed in as RetroPlayer").assertIsDisplayed()
        inRa("Sign in").assertDoesNotExist()
        inRa("Sign out").performClick()
        assertEquals(1, raSignOutTaps)
    }

    @Test
    fun retroAchievementsDialogRequiresBothFieldsAndShowsErrors() {
        raSignIn = RaSignInUiState(open = true, username = "RetroPlayer", apiKey = "")
        show()

        composeRule.onNodeWithText("Sign in to RetroAchievements").assertIsDisplayed()
        composeRule.onNodeWithTag("ra_sign_in_submit").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Show Web API key").performClick()
        composeRule.onNodeWithContentDescription("Hide Web API key").assertIsDisplayed()

        raSignIn = raSignIn.copy(apiKey = "secret_key", error = RaSignInFailure.InvalidCredentials)
        composeRule.onNodeWithTag("ra_sign_in_submit").assertIsEnabled()
        composeRule.onNodeWithText("Invalid username or Web API key.").assertIsDisplayed()
        composeRule.onNodeWithTag("ra_sign_in_submit").performClick()
        assertEquals(1, raSubmitTaps)

        composeRule.onNodeWithTag("ra_sign_in_cancel").performClick()
        assertEquals(1, raCloseTaps)
    }
}
