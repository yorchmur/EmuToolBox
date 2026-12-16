package com.emutoolbox.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.emutoolbox.R
import com.emutoolbox.about.AboutScreen
import com.emutoolbox.about.LicensesScreen
import com.emutoolbox.details.DetailsScreen
import com.emutoolbox.retroachievements.AchievementTrackingScreen
import com.emutoolbox.retroachievements.GameDetailsScreen
import com.emutoolbox.retroachievements.RetroAchievementsScreen
import com.emutoolbox.sources.AddSourceScreen
import com.emutoolbox.sources.CredentialsSettingsScreen
import com.emutoolbox.sources.SettingsScreen
import com.emutoolbox.sources.SourcesSettingsScreen
import com.emutoolbox.updates.AppsScreen
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** Drawer navigation between the top-level screens, plus the app-wide snackbar. */
@Composable
fun AppShell(messages: Flow<UserMessage>) {
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val onApps = destination?.hasRoute<Apps>() == true
    val onRetroAchievements = destination?.hasRoute<RetroAchievements>() == true
    val onSettings = destination?.hasRoute<Settings>() == true
    val onAbout = destination?.hasRoute<About>() == true

    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    LaunchedEffect(messages) {
        messages.collect { message ->
            val text = when (message) {
                is UserMessage.DownloadIncomplete ->
                    resources.getString(R.string.message_download_incomplete, message.appName)
            }
            snackbarHostState.showSnackbar(text)
        }
    }

    val openDrawer: () -> Unit = { scope.launch { drawerState.open() } }
    val goToTopLevel: (Any) -> Unit = { route ->
        scope.launch { drawerState.close() }
        navController.navigateTopLevel(route, destination)
    }

    // The current entry is highlighted in frame grey with ink text and icon.
    val drawerItemColors = NavigationDrawerItemDefaults.colors(
        selectedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
        selectedTextColor = MaterialTheme.colorScheme.onSurface,
        selectedIconColor = MaterialTheme.colorScheme.onSurface,
    )

    BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = onApps || onRetroAchievements || onSettings || onAbout,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.testTag("drawer"),
                drawerShape = MaterialTheme.shapes.large,
                drawerContainerColor = MaterialTheme.colorScheme.background,
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 20.dp),
                )
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.nav_apps)) },
                    icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                    selected = onApps,
                    onClick = { goToTopLevel(Apps) },
                    colors = drawerItemColors,
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                )
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.nav_retroachievements)) },
                    icon = { Icon(painterResource(R.drawable.ic_retroachievements), contentDescription = null) },
                    selected = onRetroAchievements,
                    onClick = { goToTopLevel(RetroAchievements) },
                    colors = drawerItemColors,
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                )
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.nav_settings)) },
                    icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                    selected = onSettings,
                    onClick = { goToTopLevel(Settings) },
                    colors = drawerItemColors,
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                )
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.nav_about)) },
                    icon = { Icon(Icons.Filled.Info, contentDescription = null) },
                    selected = onAbout,
                    onClick = { goToTopLevel(About) },
                    colors = drawerItemColors,
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                )
            }
        },
    ) {
        Box(Modifier.fillMaxSize()) {
            NavHost(navController = navController, startDestination = Apps) {
                composable<Apps> {
                    AppsScreen(
                        onOpenDrawer = openDrawer,
                        onOpenSettings = { navController.openSettingsSubScreen(SettingsSources, destination) },
                        onOpenDetails = { sourceId -> navController.navigate(Details(sourceId)) },
                    )
                }
                composable<RetroAchievements> {
                    RetroAchievementsScreen(
                        onOpenDrawer = openDrawer,
                        onOpenSettings = { navController.openSettingsSubScreen(SettingsCredentials, destination) },
                        onOpenGame = { gameId ->
                            navController.navigate(RetroAchievementsGame(gameId)) { launchSingleTop = true }
                        },
                        onTrackAchievement = { fav ->
                            navController.navigate(
                                RetroAchievementsTrack(
                                    achievementId = fav.achievementId,
                                    gameId = fav.gameId,
                                    title = fav.title,
                                    description = fav.description,
                                    badgeName = fav.badgeName,
                                ),
                            ) { launchSingleTop = true }
                        },
                    )
                }
                composable<RetroAchievementsGame> {
                    GameDetailsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenSettings = { navController.openSettingsSubScreen(SettingsCredentials, destination) },
                        onTrackAchievement = { gameId, ach ->
                            navController.navigate(
                                RetroAchievementsTrack(
                                    achievementId = ach.id,
                                    gameId = gameId,
                                    title = ach.title,
                                    description = ach.description,
                                    badgeName = ach.badgeName,
                                ),
                            ) { launchSingleTop = true }
                        },
                    )
                }
                composable<RetroAchievementsTrack> {
                    AchievementTrackingScreen(
                        onBack = { navController.popBackStack() },
                        onOpenSettings = { navController.openSettingsSubScreen(SettingsCredentials, destination) },
                    )
                }
                composable<Settings> {
                    SettingsScreen(
                        onOpenDrawer = openDrawer,
                        onOpenCredentials = { navController.navigate(SettingsCredentials) { launchSingleTop = true } },
                        onOpenSources = { navController.navigate(SettingsSources) { launchSingleTop = true } },
                    )
                }
                composable<SettingsCredentials> {
                    CredentialsSettingsScreen(onBack = { navController.popBackStack() })
                }
                composable<SettingsSources> {
                    SourcesSettingsScreen(
                        onBack = { navController.popBackStack() },
                        onAdd = { navController.navigate(AddSource()) { launchSingleTop = true } },
                        onEdit = { sourceId -> navController.navigate(AddSource(sourceId)) { launchSingleTop = true } },
                    )
                }
                composable<AddSource> {
                    AddSourceScreen(onClose = { navController.popBackStack() })
                }
                composable<Details> {
                    DetailsScreen(onBack = { navController.popBackStack() })
                }
                composable<About> {
                    AboutScreen(
                        onOpenDrawer = openDrawer,
                        onOpenLicenses = { navController.navigate(Licenses) { launchSingleTop = true } },
                    )
                }
                composable<Licenses> {
                    LicensesScreen(onBack = { navController.popBackStack() })
                }
            }
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
            )
        }
    }
}

/** Top-level moves keep Apps at the bottom of the stack, so back from Settings returns to Apps. */
private fun NavHostController.navigateTopLevel(route: Any, current: NavDestination?) {
    if (current?.hasRoute(route::class) == true) return
    navigate(route) {
        popUpTo<Apps>()
        launchSingleTop = true
    }
}

/** Opens a Settings sub-screen with the first-level Settings hub beneath it on the back stack. */
private fun NavHostController.openSettingsSubScreen(subRoute: Any, current: NavDestination?) {
    navigateTopLevel(Settings, current)
    navigate(subRoute) {
        launchSingleTop = true
    }
}
