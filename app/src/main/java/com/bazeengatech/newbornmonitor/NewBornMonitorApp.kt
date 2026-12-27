package com.bazeengatech.newbornmonitor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import com.bazeengatech.newbornmonitor.ui.components.NurseryTopAppBar

interface ScreenOptions {
    val appBarTitle: Int
}

@Composable
fun NewBornMonitorAppBar(
    modifier: Modifier = Modifier,
    title: String = "",
    navigateBack: () -> Unit = {}
) {
    NurseryTopAppBar(
        title = title,
        modifier = modifier,
        onNavigateBack = navigateBack
    )
}

@Composable
fun NewBornMonitorApp(
    isDarkTheme: Boolean = false,
    onToggleNightMode: () -> Unit = {}
) {
    val viewModel: WelcomeScreenViewModel = viewModel(factory = AppViewModelProvider.Factory)
    val babiesUIState by viewModel.babiesUIState.collectAsState()
    val navController = rememberNavController()
    LaunchedEffect(babiesUIState.babies) {
        if (babiesUIState.babies.isEmpty()) {
            navController.navigate(WelcomeScreenRoute) {
                popUpTo(navController.graph.startDestinationId) { inclusive = true }
            }
        } else {
            val firstBaby: Baby = babiesUIState.babies.first()
            val homeRoute = HomeScreenRoute(firstBaby.id)
            navController.navigate(homeRoute) {
                popUpTo(navController.graph.startDestinationId) { inclusive = true }
            }
        }
    }
    NewBornNavHost(
        modifier = Modifier,
        navHostController = navController,
        isDarkTheme = isDarkTheme,
        onToggleNightMode = onToggleNightMode
    )
}
