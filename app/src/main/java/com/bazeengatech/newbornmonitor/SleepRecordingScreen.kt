package com.bazeengatech.newbornmonitor

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.sp

object SleepRecordingScreenDestination: NavigationDestination{
    override val route: String
        get() = "sleep_recording_screen"
    override val titleRes: Int
        get() = R.string.sleep_recording_title
}


@Composable
fun SleepRecordingScreen(
    modifier: Modifier = Modifier,
    navigateBack: ()->Unit = {},
    timerViewModel: TimerViewModel = viewModel(factory= AppViewModelProvider.Factory)
){
    val timerValue by timerViewModel.timer.collectAsState()
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            NewBornMonitorAppBar(
                modifier,
                title= stringResource(SleepRecordingScreenDestination.titleRes), navigateBack=navigateBack)
        },
    )
    {innerPadding ->
            SleepRecordingScreenComponents(
                modifier = Modifier.padding(innerPadding),
                timerValue = timerValue,
                onStart = {timerViewModel.startTimer()},
                onStop = { timerViewModel.stopTimer() }
            )
        }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SleepRecordingScreenComponents(
    modifier: Modifier = Modifier,
    timerValue: Long = 0L,
    onStart: () -> Unit = {},
    onStop: () -> Unit ={}
){
    Box(
        modifier = modifier
            .fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Image(
            modifier = Modifier.align(Alignment.Center),
            painter= painterResource(R.drawable.baby_sleep_timer_icon),
            contentDescription = null
        )
        Text(
            text = timerValue.formatTime(),
            modifier = Modifier.align(Alignment.Center).padding(top = 112.dp),
            style = MaterialTheme.typography.titleLargeEmphasized,
            color = Color.Black,
            fontSize = 52.sp
        )
        Button(
            onClick = {onStart()},
            modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(horizontal = 40.dp).padding(bottom=64.dp),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            Text(
                text = "START",
                modifier = Modifier,
                style = MaterialTheme.typography.titleLargeEmphasized,
            )
        }
        Button(
            onClick = {onStop()},
            modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(horizontal = 40.dp),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
        ) {
            Text(
                text = "STOP",
                modifier = Modifier,
                style = MaterialTheme.typography.titleLargeEmphasized,
            )
        }

}
}
