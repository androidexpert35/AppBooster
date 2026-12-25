package com.tony.appbooster.presentation.screen.main

import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.tony.appbooster.presentation.navigation.Screen
import com.tony.appbooster.presentation.screen.dashboard.DashboardScreen
import com.tony.appbooster.presentation.screen.settings.ActivityLogScreen
import com.tony.appbooster.presentation.screen.settings.SettingsScreen
import com.tony.appbooster.presentation.viewmodel.main.MainViewModel

private const val SlideMillis = 350

/**
 * Root of the main section: Dashboard, then Settings, then the activity log, each sliding in over
 * the previous one. There is no bottom bar, rail or drawer; system Back walks the same path
 * backwards, and the open screen survives recreation.
 *
 * @param viewModel Shared [MainViewModel] driving the dashboard and the activity log.
 */
@Composable
fun MainAppScreen(viewModel: MainViewModel) {
    val navController = rememberNavController()

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        NavHost(
            navController = navController,
            startDestination = Screen.Dashboard.route,
            enterTransition = { slideInHorizontally(tween(SlideMillis)) { it } },
            exitTransition = { slideOutHorizontally(tween(SlideMillis)) { -it } },
            popEnterTransition = { slideInHorizontally(tween(SlideMillis)) { -it } },
            popExitTransition = { slideOutHorizontally(tween(SlideMillis)) { it } }
        ) {
            composable(Screen.Dashboard.route) {
                // dropUnlessResumed ignores taps made while a transition is running.
                DashboardScreen(
                    viewModel = viewModel,
                    onOpenSettings = dropUnlessResumed { navController.navigate(Screen.Settings.route) }
                )
            }
            composable(Screen.Settings.route) {
                SettingsScreen(
                    onBack = dropUnlessResumed { navController.popBackStack() },
                    onOpenActivityLog = dropUnlessResumed { navController.navigate(Screen.ActivityLog.route) }
                )
            }
            composable(Screen.ActivityLog.route) {
                ActivityLogScreen(
                    viewModel = viewModel,
                    onBack = dropUnlessResumed { navController.popBackStack() }
                )
            }
        }
    }
}
