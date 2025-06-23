package com.bazeengatech.newbornmonitor

import android.util.Log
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
import kotlinx.serialization.Serializable
import java.time.LocalDateTime

@Serializable
data class SleepingRecordScreenRoute(val babyID: Int)

object SleepRecordingScreenOptions: ScreenOptions{
    override val appBarTitle: Int
        get() = R.string.sleep_recording_title
}


@Composable
fun SleepRecordingScreen(
    modifier: Modifier = Modifier,
    babyID: Int,
    navigateBack: ()->Unit = {},
    timerViewModel: TimerViewModel = viewModel(factory= AppViewModelProvider.Factory),
    sleepingScreenViewModel: SleepRecordingScreenViewModel = viewModel(factory = AppViewModelProvider.Factory)
){
    val timerValue by timerViewModel.timer.collectAsState()
    val timerIsPaused by timerViewModel.isPaused.collectAsState()
    val sleepingRecords by sleepingScreenViewModel.sleepingRecords.collectAsState()
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            NewBornMonitorAppBar(
                modifier,
                title= stringResource(SleepRecordingScreenOptions.appBarTitle), navigateBack=navigateBack)
        },
    )
    {innerPadding ->
            SleepRecordingScreenComponents(
                modifier = Modifier.padding(innerPadding),
                timerValue = timerValue,
                isTimerPaused = timerIsPaused,
                onStart = {
                    val record = SleepingRecord(babyId=babyID, startTime = LocalDateTime.now(), stopTime = LocalDateTime.now())
                    sleepingScreenViewModel.addRecord(record)
                    timerViewModel.startTimer()
                          },
                onStopAndSave = {
                    var record = sleepingRecords!!.first<SleepingRecord>()
                    record.stopTime = LocalDateTime.now()
                    sleepingScreenViewModel.updateRecord(record)
                    timerViewModel.pauseTimer()
                                },
                onReset = {timerViewModel.stopTimer()}
            )
        }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SleepRecordingScreenComponents(
    modifier: Modifier = Modifier,
    timerValue: Long = 0L,
    isTimerPaused: Boolean = true,
    onStart: () -> Unit = {},
    onStopAndSave: () -> Unit = {},
    onReset: () -> Unit = {},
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
            modifier = Modifier
                .align(Alignment.Center)
                .padding(top = 112.dp),
            style = MaterialTheme.typography.titleLargeEmphasized,
            color = Color.Black,
            fontSize = 52.sp
        )
        Button(
            onClick = {onStart()},
            enabled = isTimerPaused,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 40.dp)
                .padding(bottom = 108.dp),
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
            onClick = {onStopAndSave()},
            enabled = timerValue > 0,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 40.dp)
                .padding(bottom = 56.dp),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
        ) {
            Text(
                text = "STOP & SAVE",
                modifier = Modifier,
                style = MaterialTheme.typography.titleLargeEmphasized,
            )
        }
        Button(
            onClick = {onReset()},
            enabled = timerValue > 0,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 40.dp)
                .padding(bottom = 4.dp),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.errorContainer)
        ) {
            Text(
                text = "RESET",
                modifier = Modifier,
                style = MaterialTheme.typography.titleLargeEmphasized,
            )
        }

}
}
