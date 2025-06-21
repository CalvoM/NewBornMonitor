package com.bazeengatech.newbornmonitor

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController

interface ScreenOptions {
    val appBarTitle: Int
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewBornMonitorAppBar(
    modifier: Modifier = Modifier,
    title: String = "",
    navigateBack: ()->Unit = {}
){
    TopAppBar(
       title = { Text(title)},
        modifier = modifier,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        navigationIcon = {
            IconButton(onClick = navigateBack) {
                Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Here")
            }
        },
    )
}

@Composable
fun NewBornMonitorApp(){
    val viewModel: WelcomeScreenViewModel = viewModel(factory= AppViewModelProvider.Factory)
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
        NewBornNavHost(modifier = Modifier,navController)
}