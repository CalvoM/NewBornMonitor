package com.bazeengatech.newbornmonitor

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute

@Composable
fun NewBornNavHost(
    modifier: Modifier = Modifier,
    navHostController: NavHostController,
    isDarkTheme: Boolean = false,
    onToggleNightMode: () -> Unit = {}
) {
    NavHost(
        navController = navHostController,
        startDestination = WelcomeScreenRoute,
        modifier = modifier
    ) {
        composable<WelcomeScreenRoute> {
            WelcomeScreen(
                modifier = modifier,
                onContinue = {
                    navHostController.navigate(HomeScreenRoute()) {
                        popUpTo(WelcomeScreenRoute) { inclusive = true }
                    }
                }
            )
        }
        composable<HomeScreenRoute> {
            val viewModel: HomeScreenViewModel = viewModel(factory = AppViewModelProvider.Factory)
            val baby = viewModel.baby
            baby?.let {
                HomeScreen(
                    modifier = modifier,
                    baby = it,
                    isDarkTheme = isDarkTheme,
                    onToggleNightMode = onToggleNightMode,
                    onRecordFeeding = {
                        navHostController.navigate(FeedingScreenRoute(baby.id)) {}
                    },
                    onRecordSleeping = {
                        navHostController.navigate(SleepingScreenRoute(baby.id)) {}
                    },
                    onCaptureMilestone = {
                        navHostController.navigate(CaptureMilestoneScreenRoute(baby.id)) {}
                    },
                    onViewTimeline = {
                        navHostController.navigate(TimelineScreenRoute(baby.id)) {}
                    }
                )
            }
        }
        composable<FeedingScreenRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<FeedingScreenRoute>()
            FeedingScreen(
                modifier = modifier,
                navigateBack = { navHostController.popBackStack() },
                onStartFeeding = {
                    navHostController.navigate(FeedRecordingScreenRoute(route.babyID))
                }
            )
        }
        composable<SleepingScreenRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<SleepingScreenRoute>()
            SleepingScreen(
                modifier = modifier,
                navigateBack = { navHostController.popBackStack() },
                onStartSleep = {
                    navHostController.navigate(SleepingRecordScreenRoute(route.babyID))
                }
            )
        }
        composable<CaptureMilestoneScreenRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<CaptureMilestoneScreenRoute>()
            CaptureMilestoneScreen(
                modifier = modifier,
                babyID = route.babyID,
                navigateBack = { navHostController.popBackStack() }
            )
        }
        composable<SleepingRecordScreenRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<SleepingRecordScreenRoute>()
            SleepRecordingScreen(
                babyID = route.babyID,
                navigateBack = { navHostController.popBackStack() }
            )
        }
        composable<FeedRecordingScreenRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<FeedRecordingScreenRoute>()
            FeedRecordingScreen(
                babyID = route.babyID,
                navigateBack = { navHostController.popBackStack() }
            )
        }
        composable<TimelineScreenRoute> {
            TimelineScreen(
                modifier = modifier,
                navigateBack = { navHostController.popBackStack() }
            )
        }
    }
}
