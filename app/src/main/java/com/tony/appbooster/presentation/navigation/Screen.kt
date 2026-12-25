package com.tony.appbooster.presentation.navigation

/** Destinations of the main section, in the order they are reached. */
sealed class Screen(val route: String) {
    data object Dashboard : Screen("dashboard")
    data object Settings : Screen("settings")
    data object ActivityLog : Screen("activity_log")
}
