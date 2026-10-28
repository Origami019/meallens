package io.github.origami019.meallens.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Today
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.origami019.meallens.R

enum class TopLevelDestination(
    val route: String,
    @param:StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    TODAY("today", R.string.nav_today, Icons.Outlined.Today),
    PLAN("plan", R.string.nav_plan, Icons.Outlined.Restaurant),
    HISTORY("history", R.string.nav_history, Icons.Outlined.CalendarMonth),
    PROFILE("profile", R.string.nav_profile, Icons.Outlined.Person),
}
