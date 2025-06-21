package com.bazeengatech.newbornmonitor

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.serialization.Serializable

@Serializable
data class SleepingScreenRoute(val babyID: Int)

object SleepingScreenOptions: ScreenOptions{
    override val appBarTitle: Int
        get() = R.string.sleeping_screen_title
}
@Composable
fun SleepingScreen(
    modifier: Modifier = Modifier,
    viewModel: SleepingScreenViewModel = viewModel(factory = AppViewModelProvider.Factory),
    navigateBack: ()->Unit = {},
    onStartSleep: ()->Unit = {},
){
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            NewBornMonitorAppBar(
                modifier,
                title= stringResource(SleepingScreenOptions.appBarTitle), navigateBack=navigateBack)
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onStartSleep,
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Default.Add, contentDescription = "Start Sleep")
            }
        }
    )
    {innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            SleepingScreenComponents(Modifier.padding(innerPadding))
        }
    }
}
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SleepingScreenComponents(
    modifier: Modifier = Modifier,
    viewModel: SleepingScreenViewModel = viewModel(factory = AppViewModelProvider.Factory),
){
    val records by viewModel.sleepingRecords.collectAsState()
    if (records?.isEmpty() != false){
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.Top),
        horizontalAlignment = Alignment.CenterHorizontally
    ){
            Image(
                modifier = Modifier
                    .size(200.dp)
                ,
                painter= painterResource(R.drawable.baby_sleeping_icon),
                contentDescription = null,
            )
        Text(
            text = "No sleep records yet!",
            style = MaterialTheme.typography.titleLarge,
//            modifier = Modifier.padding(top = 16.dp)
        )
        Text(
            text = "Tap the + button to record your baby's sleep time.",
            style = MaterialTheme.typography.bodyLargeEmphasized,
//            modifier = Modifier.padding(top = 8.dp),
            textAlign = TextAlign.Center
        )
        }
    } else {
        Text("Good reports")
    }
}
