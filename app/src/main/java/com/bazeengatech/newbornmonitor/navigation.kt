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
    onToggleNightMode: () -> Unit = {},
    onSwitchBaby: (Int) -> Unit = {},
    onAllBabiesDeleted: () -> Unit = {}
) {
    NavHost(
        navController = navHostController,
        startDestination = WelcomeScreenRoute,
        modifier = modifier
    ) {
        composable<WelcomeScreenRoute> {
            WelcomeScreen(
                modifier = modifier,
                onContinue = { newBabyId ->
                    onSwitchBaby(newBabyId)
                }
            )
        }
        composable<HomeScreenRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<HomeScreenRoute>()
            val viewModel: HomeScreenViewModel = viewModel(factory = AppViewModelProvider.Factory)
            HomeScreen(
                modifier = modifier,
                requestedBabyId = route.babyID,
                isDarkTheme = isDarkTheme,
                onToggleNightMode = onToggleNightMode,
                onSwitchBaby = onSwitchBaby,
                onAllBabiesDeleted = onAllBabiesDeleted,
                onRecordFeeding = { baby ->
                    navHostController.navigate(FeedingScreenRoute(baby.id))
                },
                onRecordSleeping = { baby ->
                    navHostController.navigate(SleepingScreenRoute(baby.id))
                },
                onOpenActiveTimer = { session ->
                    val targetBabyId = session.babyId ?: route.babyID
                    when (session.sessionType) {
                        TimerSessionType.FEEDING ->
                            navHostController.navigate(FeedRecordingScreenRoute(targetBabyId))
                        TimerSessionType.SLEEPING ->
                            navHostController.navigate(SleepingRecordScreenRoute(targetBabyId))
                        null -> Unit
                    }
                },
                onRecordDiaperChange = { baby, editRecordId ->
                    navHostController.navigate(DiaperChangeScreenRoute(baby.id, editRecordId))
                },
                onCaptureMilestone = { baby ->
                    navHostController.navigate(CaptureMilestoneScreenRoute(baby.id))
                },
                onViewTimeline = { baby ->
                    navHostController.navigate(TimelineScreenRoute(baby.id))
                },
                onOpenBackupSettings = { baby ->
                    navHostController.navigate(BackupSettingsScreenRoute(baby.id))
                },
                viewModel = viewModel
            )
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
        composable<DiaperChangeScreenRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<DiaperChangeScreenRoute>()
            DiaperChangeScreen(
                modifier = modifier,
                editRecordId = route.editRecordId,
                navigateBack = { navHostController.popBackStack() }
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
                modifier = modifier,
                babyID = route.babyID,
                navigateBack = { navHostController.popBackStack() },
                onOpenConflictingTimer = { session ->
                    val targetBabyId = session.babyId ?: route.babyID
                    when (session.sessionType) {
                        TimerSessionType.FEEDING ->
                            navHostController.navigate(FeedRecordingScreenRoute(targetBabyId))
                        TimerSessionType.SLEEPING ->
                            navHostController.navigate(SleepingRecordScreenRoute(targetBabyId))
                        null -> Unit
                    }
                }
            )
        }
        composable<FeedRecordingScreenRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<FeedRecordingScreenRoute>()
            FeedRecordingScreen(
                modifier = modifier,
                babyID = route.babyID,
                navigateBack = { navHostController.popBackStack() },
                onOpenConflictingTimer = { session ->
                    val targetBabyId = session.babyId ?: route.babyID
                    when (session.sessionType) {
                        TimerSessionType.FEEDING ->
                            navHostController.navigate(FeedRecordingScreenRoute(targetBabyId))
                        TimerSessionType.SLEEPING ->
                            navHostController.navigate(SleepingRecordScreenRoute(targetBabyId))
                        null -> Unit
                    }
                }
            )
        }
        composable<TimelineScreenRoute> { _ ->
            TimelineScreen(
                modifier = modifier,
                navigateBack = { navHostController.popBackStack() }
            )
        }
        composable<BackupSettingsScreenRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<BackupSettingsScreenRoute>()
            BackupSettingsScreen(
                modifier = modifier,
                currentBabyId = route.babyID,
                navigateBack = { navHostController.popBackStack() },
                onRestoreResolved = { resolvedId ->
                    if (resolvedId != null) {
                        onSwitchBaby(resolvedId)
                    } else {
                        onAllBabiesDeleted()
                    }
                }
            )
        }
    }
}
