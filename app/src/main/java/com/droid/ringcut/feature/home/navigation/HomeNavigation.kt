package com.droid.ringcut.feature.home.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptionsBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.droid.ringcut.feature.home.models.HomeError
import kotlinx.serialization.Serializable

/** [error] is a [HomeError] name, or null. [pickSong] opens the song picker at once. */
@Serializable
data class HomeDestination(val error: String? = null, val pickSong: Boolean = false)

fun NavController.navigateToHome(error: HomeError? = null, options: NavOptionsBuilder.() -> Unit = {}) =
    navigate(HomeDestination(error?.name), options)

fun NavGraphBuilder.homeDestination(onSongPicked: (uri: String) -> Unit) {
    composable<HomeDestination> { entry ->
        val (error, pickSong) = entry.toRoute<HomeDestination>()
        HomeRoute(error?.let(HomeError::valueOf), pickSong, onSongPicked)
    }
}
