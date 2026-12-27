package com.bazeengatech.newbornmonitor

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.serialization.Serializable
import java.time.LocalDateTime

@Serializable
data class SleepingRecordScreenRoute(val babyID: Int)

object SleepRecordingScreenOptions : ScreenOptions {
    override val appBarTitle: Int
        get() = R.string.sleep_recording_title
}

@Composable
fun SleepRecordingScreen(
    modifier: Modifier = Modifier,
    babyID: Int,
    navigateBack: () -> Unit = {},
    sleepingScreenViewModel: SleepRecordingScreenViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val context = LocalContext.current
    var timerService by remember { mutableStateOf<StopWatchService?>(null) }
    var isBound by remember { mutableStateOf(false) }

    val connection = remember {
        object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                val binder = service as StopWatchService.StopWatchBinder
                timerService = binder.getService()
                isBound = true
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                timerService = null
                isBound = false
            }
        }
    }

    DisposableEffect(Unit) {
        val intent = Intent(context, StopWatchService::class.java)
        context.startService(intent)
        context.bindService(intent, connection, Context.BIND_AUTO_CREATE)
        onDispose {
            if (isBound) {
                context.unbindService(connection)
                isBound = false
            }
        }
    }

    val timerValue = timerService?.timerSeconds?.collectAsState()?.value ?: 0L
    val isTimerPaused = timerService?.isPaused?.collectAsState()?.value ?: true
    val sleepingRecords by sleepingScreenViewModel.sleepingRecords.collectAsState()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            NewBornMonitorAppBar(
                modifier,
                title = stringResource(SleepRecordingScreenOptions.appBarTitle),
                navigateBack = navigateBack
            )
        },
    ) { innerPadding ->
        SleepRecordingScreenComponents(
            modifier = Modifier.padding(innerPadding),
            timerValue = timerValue,
            isTimerPaused = isTimerPaused,
            onStart = {
                val record = SleepingRecord(
                    babyId = babyID,
                    startTime = LocalDateTime.now(),
                    stopTime = LocalDateTime.now()
                )
                sleepingScreenViewModel.addRecord(record)
                timerService?.startTimer()
            },
            onStopAndSave = {
                val record = sleepingRecords?.firstOrNull() ?: return@SleepRecordingScreenComponents
                record.stopTime = LocalDateTime.now()
                sleepingScreenViewModel.updateRecord(record)
                timerService?.pauseTimer()
            },
            onReset = {
                timerService?.stopAndReset()
            }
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
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Image(
            modifier = Modifier.align(Alignment.Center),
            painter = painterResource(R.drawable.baby_sleep_timer_icon),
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
            onClick = { onStart() },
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
                style = MaterialTheme.typography.titleLargeEmphasized,
            )
        }
        Button(
            onClick = { onStopAndSave() },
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
                style = MaterialTheme.typography.titleLargeEmphasized,
            )
        }
        Button(
            onClick = { onReset() },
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
                style = MaterialTheme.typography.titleLargeEmphasized,
            )
        }
    }
}
