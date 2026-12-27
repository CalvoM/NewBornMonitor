package com.bazeengatech.newbornmonitor

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable

@Composable
fun NewBornNavHost(modifier: Modifier = Modifier, navHostController: NavHostController){
    NavHost(navController = navHostController, startDestination = WelcomeScreenRoute,modifier=modifier){
        composable<WelcomeScreenRoute>{
            WelcomeScreen(modifier, onContinue = {
                navHostController.navigate(HomeScreenRoute()){
                    popUpTo(WelcomeScreenRoute){inclusive = true}
                }
            })
        }
        composable<HomeScreenRoute>{ backStackEntry ->
            val viewModel: HomeScreenViewModel = viewModel(factory= AppViewModelProvider.Factory)
            val baby = viewModel.baby
            baby?.let{
                HomeScreen(modifier,
                            it,
                            onRecordFeeding = {
                                navHostController.navigate(FeedingScreenRoute(baby.id)){}
                            },
                            onRecordSleeping = {
                                navHostController.navigate(SleepingScreenRoute(baby.id)){}
                            },
                            onCaptureMilestone = {
                                navHostController.navigate(CaptureMilestoneScreenRoute(baby.id)){}
                            },
                            onViewTimeline = {
                                navHostController.navigate(TimelineScreenRoute(baby.id)){}
                            }
                )
            }
        }
        composable<FeedingScreenRoute>{backStackEntry ->
            val route = backStackEntry.toRoute<FeedingScreenRoute>()
           FeedingScreen(
               modifier, navigateBack = {navHostController.popBackStack()},
               onStartFeeding = {
                   navHostController.navigate(FeedRecordingScreenRoute(route.babyID))
               }
           )
        }
        composable<SleepingScreenRoute>{backStackEntry ->
            val route = backStackEntry.toRoute<SleepingScreenRoute>()
            SleepingScreen(
                modifier,
                navigateBack = {navHostController.popBackStack()},
                onStartSleep = {
                    navHostController.navigate(SleepingRecordScreenRoute(route.babyID))
                }
            )
        }
        composable<CaptureMilestoneScreenRoute>{ backStackEntry ->
            val route = backStackEntry.toRoute<CaptureMilestoneScreenRoute>()
            CaptureMilestoneScreen(
                modifier = modifier,
                babyID = route.babyID,
                navigateBack = { navHostController.popBackStack() }
            )
        }
        composable<SleepingRecordScreenRoute>() {backStackEntry ->
            val route = backStackEntry.toRoute<SleepingRecordScreenRoute>()
            SleepRecordingScreen(babyID = route.babyID, navigateBack = {navHostController.popBackStack()})
        }
        composable<FeedRecordingScreenRoute>{backStackEntry->
            val route = backStackEntry.toRoute<FeedRecordingScreenRoute>()
            FeedRecordingScreen(babyID=route.babyID, navigateBack = {navHostController.popBackStack()})
        }
        composable<TimelineScreenRoute>{ backStackEntry ->
            val route = backStackEntry.toRoute<TimelineScreenRoute>()
            TimelineScreen(
                modifier = modifier,
                navigateBack = { navHostController.popBackStack() }
            )
        }
    }
}