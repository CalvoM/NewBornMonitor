package com.bazeengatech.newbornmonitor

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument

/**
 * Interface to describe the navigation destinations for the app
 */
interface NavigationDestination {
    /**
     * Unique name to define the path for a composable
     */
    val route: String

    /**
     * String resource id to that contains title to be displayed for the screen.
     */
    val titleRes: Int
}

@Composable
fun NewBornNavHost(modifier: Modifier = Modifier, navHostController: NavHostController){
    NavHost(navController = navHostController, startDestination = WelcomeScreenDestination.route,modifier=modifier){
        composable(route= WelcomeScreenDestination.route) {
            WelcomeScreen(modifier, onContinue = {
                navHostController.navigate(HomeScreenDestination.route){
                    popUpTo(WelcomeScreenDestination.route){inclusive = true}
                }
            })
        }
        composable(
            route= "${HomeScreenDestination.route}?babyID={babyID}",
            arguments = listOf(
                navArgument("babyID") {
                    type = NavType.IntType
                    defaultValue = 0
                }))
        { backStackEntry ->
            val viewModel: HomeScreenViewModel = viewModel(factory= AppViewModelProvider.Factory)
            val baby = viewModel.baby
            baby?.let{
                HomeScreen(modifier,
                            it,
                            onRecordFeeding = {
                                navHostController.navigate("${FeedingScreenDestination.route}/${baby.id}"){}
                            },
                            onRecordSleeping = {
                                navHostController.navigate("${SleepingScreenDestination.route}/${baby.id}"){}
                            },
                            onCaptureMilestone = {
                                navHostController.navigate("${CaptureMilestoneScreenDestination.route}/${baby.id}"){}
                            },
                )
            }
        }
        composable(route="${FeedingScreenDestination.route}/{babyID}", arguments = listOf(navArgument("babyID") { type = NavType.IntType  }))
        {
           FeedingScreen(modifier, navigateBack = {navHostController.popBackStack()})
        }
        composable(route="${SleepingScreenDestination.route}/{babyID}", arguments = listOf(navArgument("babyID") { type = NavType.IntType  }))
        {
            SleepingScreen(
                modifier,
                navigateBack = {navHostController.popBackStack()},
                onStartSleep = {
                    navHostController.navigate(SleepRecordingScreenDestination.route)
                }
            )
        }
        composable(route="${CaptureMilestoneScreenDestination.route}/{babyID}", arguments = listOf(navArgument("babyID") { type = NavType.IntType  }))
        {
            CaptureMilestoneScreen(modifier,navigateBack = {navHostController.popBackStack()})
        }
        composable(route = SleepRecordingScreenDestination.route) {
            SleepRecordingScreen(navigateBack = {navHostController.popBackStack()})
        }
    }
}