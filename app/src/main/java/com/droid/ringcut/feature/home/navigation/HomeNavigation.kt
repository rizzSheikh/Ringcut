package com.droid.ringcut.feature.home.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptionsBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.droid.ringcut.feature.home.models.HomeError
import kotlinx.serialization.Serializable

/** [error] is a [HomeError] name, or null. */
@Serializable
data class HomeDestination(val error: String? = null)

fun NavController.navigateToHome(error: HomeError? = null, options: NavOptionsBuilder.() -> Unit = {}) =
    navigate(HomeDestination(error?.name), options)

fun NavGraphBuilder.homeDestination(onSongPicked: (uri: String) -> Unit) {
    composable<HomeDestination> { entry ->
        val error = entry.toRoute<HomeDestination>().error
        HomeRoute(error?.let(HomeError::valueOf), onSongPicked)
    }
}
