package com.bazeengatech.newbornmonitor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import com.bazeengatech.newbornmonitor.ui.components.NurseryTopAppBar
import com.bazeengatech.newbornmonitor.ui.theme.ActiveBabyPreferences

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
    val context = LocalContext.current
    val viewModel: WelcomeScreenViewModel = viewModel(factory = AppViewModelProvider.Factory)
    val babiesUIState by viewModel.babiesUIState.collectAsState()
    val navController = rememberNavController()
    var hasResolvedInitialRoute by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(babiesUIState.isLoaded) {
        if (babiesUIState.isLoaded && !hasResolvedInitialRoute) {
            val savedId = ActiveBabyPreferences.getActiveBabyId(context)
            val initialBaby = resolveActiveBaby(babiesUIState.babies, savedId)
            if (initialBaby != null) {
                ActiveBabyPreferences.setActiveBabyId(context, initialBaby.id)
                navController.navigate(HomeScreenRoute(initialBaby.id)) {
                    popUpTo(navController.graph.id) { inclusive = true }
                }
            }
            hasResolvedInitialRoute = true
        }
    }

    if (!babiesUIState.isLoaded && !hasResolvedInitialRoute) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
    } else {
        NewBornNavHost(
            modifier = Modifier,
            navHostController = navController,
            isDarkTheme = isDarkTheme,
            onToggleNightMode = onToggleNightMode,
            onSwitchBaby = { babyId ->
                ActiveBabyPreferences.setActiveBabyId(context, babyId)
                navController.navigate(HomeScreenRoute(babyId)) {
                    popUpTo(navController.graph.id) { inclusive = true }
                }
            },
            onAllBabiesDeleted = {
                ActiveBabyPreferences.clearActiveBabyId(context)
                navController.navigate(WelcomeScreenRoute) {
                    popUpTo(navController.graph.id) { inclusive = true }
                }
            }
        )
    }
}
