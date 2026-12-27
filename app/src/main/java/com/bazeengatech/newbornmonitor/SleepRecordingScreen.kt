package com.bazeengatech.newbornmonitor

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bazeengatech.newbornmonitor.ui.components.NurseryTopAppBar
import com.bazeengatech.newbornmonitor.ui.components.PulsingStatusBadge
import com.bazeengatech.newbornmonitor.ui.theme.CompactTimerTextStyle
import com.bazeengatech.newbornmonitor.ui.theme.LocalNurseryColors
import com.bazeengatech.newbornmonitor.ui.theme.NewbornMonitorTheme
import com.bazeengatech.newbornmonitor.ui.theme.dialFaceInk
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
    val isTimerRunning = timerService?.isRunning?.collectAsState()?.value ?: false
    val sleepingRecords by sleepingScreenViewModel.sleepingRecords.collectAsState()
    var sessionStarted by rememberSaveable { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            timerService?.refreshNotification()
        }
    }

    val requestNotificationPermissionIfNeeded = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            NurseryTopAppBar(
                modifier = modifier,
                title = stringResource(SleepRecordingScreenOptions.appBarTitle),
                onNavigateBack = navigateBack
            )
        }
    ) { innerPadding ->
        SleepRecordingScreenContent(
            modifier = Modifier.padding(innerPadding),
            timerValue = timerValue,
            isTimerRunning = isTimerRunning,
            hasActiveSession = sessionStarted || timerValue > 0L,
            onStart = {
                val record = SleepingRecord(
                    babyId = babyID,
                    startTime = LocalDateTime.now(),
                    stopTime = LocalDateTime.now()
                )
                sleepingScreenViewModel.addRecord(record)
                sessionStarted = true
                val startIntent = Intent(context, StopWatchService::class.java).apply {
                    action = StopWatchService.ACTION_START
                    putExtra(
                        StopWatchService.EXTRA_SESSION_LABEL,
                        context.getString(R.string.sleep_timer_active)
                    )
                }
                ContextCompat.startForegroundService(context, startIntent)
                requestNotificationPermissionIfNeeded()
            },
            onStopAndSave = {
                val record = sleepingRecords?.maxByOrNull { it.startTime }
                if (record != null && (sessionStarted || isTimerRunning || timerValue > 0L)) {
                    record.stopTime = LocalDateTime.now()
                    sleepingScreenViewModel.updateRecord(record)
                }
                sessionStarted = false
                timerService?.stopAndReset()
            },
            onReset = {
                sessionStarted = false
                timerService?.stopAndReset()
            }
        )
    }
}

@Composable
fun SleepRecordingScreenContent(
    modifier: Modifier = Modifier,
    timerValue: Long = 0L,
    isTimerRunning: Boolean = false,
    hasActiveSession: Boolean = false,
    onStart: () -> Unit = {},
    onStopAndSave: () -> Unit = {},
    onReset: () -> Unit = {}
) {
    val nurseryColors = LocalNurseryColors.current
    val statusText = if (isTimerRunning) {
        stringResource(R.string.sleep_timer_active)
    } else {
        stringResource(R.string.sleep_timer_ready)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Scrollable Stopwatch Dial Section
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
        ) {
            PulsingStatusBadge(
                text = statusText,
                isActive = isTimerRunning,
                activeColor = nurseryColors.sleepAccent
            )

            // Fixed-aspect-ratio container keeps timer centered inside the cream dial face
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 280.dp)
                    .aspectRatio(1024f / 1536f),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.baby_sleep_timer_icon),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )

                Text(
                    text = timerValue.formatTime(),
                    style = CompactTimerTextStyle,
                    color = dialFaceInk,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(BiasAlignment(horizontalBias = 0f, verticalBias = 0.26f))
                )
            }

            if (isTimerRunning) {
                Text(
                    text = stringResource(R.string.timer_running_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        // Bottom Thumb-Zone Control Deck
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentWidth(Alignment.CenterHorizontally)
                    .widthIn(max = 560.dp)
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!isTimerRunning && !hasActiveSession) {
                    Button(
                        onClick = onStart,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = nurseryColors.sleepAccent,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.start_sleep),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onReset,
                            modifier = Modifier
                                .weight(0.42f)
                                .height(58.dp),
                            shape = MaterialTheme.shapes.medium,
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.onSurface
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.RestartAlt,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.reset_timer),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        Button(
                            onClick = onStopAndSave,
                            modifier = Modifier
                                .weight(0.58f)
                                .height(58.dp),
                            shape = MaterialTheme.shapes.medium,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.Stop,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.stop_and_save),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "Sleep Timer Idle (Day)", showSystemUi = true)
@Composable
private fun SleepRecordingIdlePreview() {
    NewbornMonitorTheme(darkTheme = false) {
        Scaffold(topBar = { NurseryTopAppBar(title = "Sleep Timer", onNavigateBack = {}) }) { padding ->
            SleepRecordingScreenContent(
                modifier = Modifier.padding(padding),
                timerValue = 0L,
                isTimerRunning = false
            )
        }
    }
}

@Preview(name = "Sleep Timer Active (3 AM Night)", showSystemUi = true)
@Composable
private fun SleepRecordingActiveDarkPreview() {
    NewbornMonitorTheme(darkTheme = true) {
        Scaffold(topBar = { NurseryTopAppBar(title = "Sleep Timer", onNavigateBack = {}) }) { padding ->
            SleepRecordingScreenContent(
                modifier = Modifier.padding(padding),
                timerValue = 4235L,
                isTimerRunning = true,
                hasActiveSession = true
            )
        }
    }
}
