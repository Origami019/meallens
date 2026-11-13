package io.github.origami019.meallens.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.origami019.meallens.R
import io.github.origami019.meallens.domain.settings.WeightUnit
import io.github.origami019.meallens.ui.feature.about.AboutRoute
import io.github.origami019.meallens.ui.feature.disclaimer.DisclaimerRoute
import io.github.origami019.meallens.ui.feature.history.HistoryRoute
import io.github.origami019.meallens.ui.feature.manual.ManualEntryRoute
import io.github.origami019.meallens.ui.feature.backup.BackupRoute
import io.github.origami019.meallens.ui.feature.camera.CameraRoute
import io.github.origami019.meallens.ui.feature.onboarding.OnboardingRoute
import io.github.origami019.meallens.ui.feature.plan.PlanRoute
import io.github.origami019.meallens.ui.feature.settings.ModelSettingsRoute
import io.github.origami019.meallens.ui.feature.startup.StartupRoute
import io.github.origami019.meallens.ui.feature.today.TodayRoute
import io.github.origami019.meallens.ui.navigation.TopLevelDestination
import io.github.origami019.meallens.ui.feature.trend.TrendRoute
import io.github.origami019.meallens.ui.screens.ProfileScreen

private const val STARTUP_ROUTE = "startup"
private const val CAMERA_ROUTE = "camera"
private const val DISCLAIMER_ROUTE = "disclaimer"
private const val MODEL_SETTINGS_ROUTE = "model_settings"
private const val ONBOARDING_ROUTE = "onboarding"
private const val MANUAL_ENTRY_ROUTE = "manual_entry"
private const val TREND_ROUTE = "trend"
private const val BACKUP_ROUTE = "backup"
private const val ABOUT_ROUTE = "about"
private const val MANUAL_ENTRY_ID_ARG = "entryId"
private const val MANUAL_ENTRY_PATTERN = "$MANUAL_ENTRY_ROUTE?$MANUAL_ENTRY_ID_ARG={$MANUAL_ENTRY_ID_ARG}"

@Composable
fun MealLensRoot(
    darkTheme: Boolean,
    dynamicColor: Boolean,
    onToggleDarkTheme: () -> Unit,
    onToggleDynamicColor: () -> Unit,
    onSelectWeightUnit: (WeightUnit) -> Unit,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val topLevelRoutes = remember { TopLevelDestination.entries.map { it.route }.toSet() }
    val showNavigation = currentRoute != null && topLevelRoutes.contains(currentRoute)
    val showFab = currentRoute == TopLevelDestination.TODAY.route

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompact = maxWidth < 600.dp

        if (isCompact) {
            Scaffold(
                bottomBar = {
                    if (showNavigation) {
                        MealLensNavigationBar(
                            currentRoute = currentRoute,
                            onSelect = { navController.navigateTopLevel(it) },
                        )
                    }
                },
                floatingActionButton = {
                    if (showFab) {
                        CameraFab(onClick = { navController.navigate(CAMERA_ROUTE) })
                    }
                },
            ) { innerPadding ->
                MealLensNavHost(
                    navController = navController,
                    darkTheme = darkTheme,
                    dynamicColor = dynamicColor,
                    onToggleDarkTheme = onToggleDarkTheme,
                    onToggleDynamicColor = onToggleDynamicColor,
                    onSelectWeightUnit = onSelectWeightUnit,
                    modifier = Modifier.padding(innerPadding),
                )
            }
        } else {
            Row(modifier = Modifier.fillMaxSize()) {
                if (showNavigation) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        TopLevelDestination.entries.forEach { destination ->
                            NavigationRailItem(
                                selected = currentRoute == destination.route,
                                onClick = { navController.navigateTopLevel(destination) },
                                icon = { Icon(destination.icon, contentDescription = null) },
                                label = { Text(stringResource(destination.labelRes)) },
                                alwaysShowLabel = true,
                            )
                        }
                    }
                }
                Scaffold(
                    modifier = Modifier.weight(1f),
                    floatingActionButton = {
                        if (showFab) {
                            CameraFab(onClick = { navController.navigate(CAMERA_ROUTE) })
                        }
                    },
                ) { innerPadding ->
                    MealLensNavHost(
                        navController = navController,
                        darkTheme = darkTheme,
                        dynamicColor = dynamicColor,
                        onToggleDarkTheme = onToggleDarkTheme,
                        onToggleDynamicColor = onToggleDynamicColor,
                        onSelectWeightUnit = onSelectWeightUnit,
                        modifier = Modifier.padding(innerPadding),
                    )
                }
            }
        }
    }
}

@Composable
private fun MealLensNavigationBar(
    currentRoute: String?,
    onSelect: (TopLevelDestination) -> Unit,
) {
    NavigationBar {
        TopLevelDestination.entries.forEach { destination ->
            NavigationBarItem(
                selected = currentRoute == destination.route,
                onClick = { onSelect(destination) },
                icon = { Icon(destination.icon, contentDescription = null) },
                label = { Text(stringResource(destination.labelRes)) },
                alwaysShowLabel = true,
            )
        }
    }
}

@Composable
private fun CameraFab(onClick: () -> Unit) {
    FloatingActionButton(onClick = onClick) {
        Icon(
            imageVector = Icons.Outlined.PhotoCamera,
            contentDescription = stringResource(R.string.cd_take_photo),
        )
    }
}

@Composable
private fun MealLensNavHost(
    navController: NavHostController,
    darkTheme: Boolean,
    dynamicColor: Boolean,
    onToggleDarkTheme: () -> Unit,
    onToggleDynamicColor: () -> Unit,
    onSelectWeightUnit: (WeightUnit) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = STARTUP_ROUTE,
        modifier = modifier,
    ) {
        composable(STARTUP_ROUTE) {
            StartupRoute(
                onReady = {
                    navController.navigate(TopLevelDestination.TODAY.route) {
                        popUpTo(STARTUP_ROUTE) { inclusive = true }
                    }
                },
                onNeedsOnboarding = {
                    navController.navigate(ONBOARDING_ROUTE) {
                        popUpTo(STARTUP_ROUTE) { inclusive = true }
                    }
                },
            )
        }
        composable(TopLevelDestination.TODAY.route) {
            TodayRoute(
                onAddMeal = { navController.navigate(MANUAL_ENTRY_ROUTE) },
                onEditMeal = { id ->
                    navController.navigate("$MANUAL_ENTRY_ROUTE?$MANUAL_ENTRY_ID_ARG=$id")
                },
                onOpenOnboarding = { navController.navigate(DISCLAIMER_ROUTE) },
                onOpenTrend = { navController.navigate(TREND_ROUTE) },
            )
        }
        composable(TopLevelDestination.PLAN.route) {
            PlanRoute(
                onOpenProfile = { navController.navigate(DISCLAIMER_ROUTE) },
            )
        }
        composable(TopLevelDestination.HISTORY.route) {
            HistoryRoute(
                onEditMeal = { id ->
                    navController.navigate("$MANUAL_ENTRY_ROUTE?$MANUAL_ENTRY_ID_ARG=$id")
                },
            )
        }
        composable(TopLevelDestination.PROFILE.route) {
            ProfileScreen(
                darkTheme = darkTheme,
                dynamicColor = dynamicColor,
                onToggleDarkTheme = onToggleDarkTheme,
                onToggleDynamicColor = onToggleDynamicColor,
                onOpenOnboarding = { navController.navigate(DISCLAIMER_ROUTE) },
                onOpenModelSettings = { navController.navigate(MODEL_SETTINGS_ROUTE) },
                onOpenBackup = { navController.navigate(BACKUP_ROUTE) },
                onSelectWeightUnit = onSelectWeightUnit,
                onOpenAbout = { navController.navigate(ABOUT_ROUTE) },
            )
        }
        composable(TREND_ROUTE) {
            TrendRoute(onBack = { navController.popBackStack() })
        }

        composable(MODEL_SETTINGS_ROUTE) {
            ModelSettingsRoute(onBack = { navController.popBackStack() })
        }
        composable(BACKUP_ROUTE) {
            BackupRoute(onBack = { navController.popBackStack() })
        }
        composable(ABOUT_ROUTE) {
            AboutRoute(onBack = { navController.popBackStack() })
        }
        composable(CAMERA_ROUTE) {
            CameraRoute(
                onBack = { navController.popBackStack() },
                onDone = { navController.popBackStack() },
            )
        }
        composable(DISCLAIMER_ROUTE) {
            DisclaimerRoute(
                onExit = { navController.popBackStack() },
                onAccepted = {
                    navController.navigate(ONBOARDING_ROUTE) {
                        popUpTo(DISCLAIMER_ROUTE) { inclusive = true }
                    }
                },
            )
        }
        composable(ONBOARDING_ROUTE) {
            OnboardingRoute(
                onBack = { navController.popBackStack() },
                onDone = {
                    if (!navController.popBackStack(
                            route = TopLevelDestination.TODAY.route,
                            inclusive = false,
                        )
                    ) {
                        navController.navigate(TopLevelDestination.TODAY.route) {
                            popUpTo(0)
                        }
                    }
                },
            )
        }
        composable(
            route = MANUAL_ENTRY_PATTERN,
            arguments = listOf(
                navArgument(MANUAL_ENTRY_ID_ARG) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) {
            ManualEntryRoute(
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
            )
        }
    }
}

private fun NavHostController.navigateTopLevel(destination: TopLevelDestination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
