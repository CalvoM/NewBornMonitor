package com.bazeengatech.newbornmonitor

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewBornMonitorAppBar(modifier: Modifier = Modifier){
    TopAppBar(
       title = { Text("NewBorn Monitor ")},
        modifier = modifier,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            titleContentColor = MaterialTheme.colorScheme.primary,
        ),
        navigationIcon = {
            IconButton(onClick = {}) {
                Icon(imageVector = Icons.Filled.Menu, contentDescription = "Here")
            }
        }
    )
}

@Composable
fun NewBornMonitorApp(){
    val viewModel: WelcomeScreenViewModel = viewModel(factory= AppViewModelProvider.Factory)
    val babiesUIState by viewModel.babiesUIState.collectAsState()
    val navController = rememberNavController()
    LaunchedEffect(babiesUIState.babies) {
        if (babiesUIState.babies.isEmpty()) {
            navController.navigate(WelcomeScreenDestination.route) {
                popUpTo(navController.graph.startDestinationId) { inclusive = true }
            }
        } else {
            val firstBaby: Baby = babiesUIState.babies.first()
            val homeRoute: String = "${HomeScreenDestination.route}/${firstBaby.id}"
            navController.navigate(homeRoute) {
                popUpTo(navController.graph.startDestinationId) { inclusive = true }
            }
        }
    }
    Scaffold(modifier = Modifier.fillMaxSize(), topBar = {NewBornMonitorAppBar()} ){
            innerPadding ->
//        if(babiesUIState.babies.isEmpty()){
//            WelcomeScreen(modifier = Modifier.padding(innerPadding))
//        }else{
//            HomeScreen(modifier = Modifier.padding(innerPadding))
//        }
        NewBornNavHost(modifier = Modifier.padding(innerPadding),navController)
    }
}