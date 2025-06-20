package com.bazeengatech.newbornmonitor

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource

object FeedingScreenDestination: NavigationDestination{
    override val route = "feeding_screen"
    override val titleRes = R.string.feeding_screen_title
}

@Composable
fun FeedingScreen(modifier: Modifier = Modifier, navigateBack: ()->Unit = {}){
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                NewBornMonitorAppBar(modifier, title= stringResource(FeedingScreenDestination.titleRes),navigateBack=navigateBack)
            })
        {innerPadding ->
        FeedingScreenComponents(modifier.padding(innerPadding))
    }
}

@Composable
fun FeedingScreenComponents(modifier: Modifier = Modifier){
    Column(modifier) {
        Text("Feeding Screen")
    }
}
