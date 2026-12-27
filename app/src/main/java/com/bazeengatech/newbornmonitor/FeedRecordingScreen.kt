package com.bazeengatech.newbornmonitor

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonColors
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition
import kotlinx.serialization.Serializable
import java.time.LocalDateTime

@Serializable
data class FeedRecordingScreenRoute(val babyID: Int)

object FeedRecordingScreenOptions : ScreenOptions {
    override val appBarTitle: Int
        get() = R.string.feed_recording_title
}

@Composable
fun FeedRecordingScreen(
    modifier: Modifier = Modifier,
    babyID: Int,
    navigateBack: () -> Unit = {}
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

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            NewBornMonitorAppBar(
                modifier,
                title = stringResource(FeedRecordingScreenOptions.appBarTitle),
                navigateBack = navigateBack
            )
        },
    ) { innerPadding ->
        FeedRecordingScreenComponents(
            modifier = Modifier.padding(innerPadding),
            babyID = babyID,
            timerValue = timerValue,
            isTimerRunning = isTimerRunning,
            onStart = { timerService?.startTimer() },
            onStop = { timerService?.pauseTimer() }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FeedRecordingScreenComponents(
    modifier: Modifier = Modifier,
    babyID: Int,
    timerValue: Long = 0L,
    isTimerRunning: Boolean = false,
    onStart: () -> Unit = {},
    onStop: () -> Unit = {},
    feedingViewModel: FeedRecordingScreenViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val breastFeedingRecords by feedingViewModel.breastFeedingRecords.collectAsState()
    val breastSideOptions = listOf("Left", "Right")
    val (selectedOption, onOptionSelected) = remember { mutableStateOf(breastSideOptions[0]) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.Top),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Select nursing side & tap Start",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = timerValue.formatTime(),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    fontSize = 56.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp),
                        onClick = {
                            val now = LocalDateTime.now()
                            val record = BreastFeedingRecord(
                                babyId = babyID,
                                startTime = now,
                                stopTime = now,
                                side = BreastSide.valueOf(selectedOption.uppercase())
                            )
                            feedingViewModel.addRecord(record)
                            onStart()
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text(
                            text = "Start",
                            style = MaterialTheme.typography.titleLargeEmphasized,
                        )
                    }
                    Button(
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp),
                        onClick = {
                            val record = breastFeedingRecords?.firstOrNull() ?: return@Button
                            record.stopTime = LocalDateTime.now()
                            feedingViewModel.updateRecord(record)
                            onStop()
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text(
                            text = "Stop & Save",
                            style = MaterialTheme.typography.titleLargeEmphasized
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Which breast did you use?",
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.selectableGroup(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    breastSideOptions.forEach { text ->
                        Row(
                            Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp)
                                .selectable(
                                    selected = (text == selectedOption),
                                    onClick = { onOptionSelected(text) },
                                    role = Role.RadioButton
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            RadioButton(
                                selected = (text == selectedOption),
                                colors = RadioButtonColors(
                                    selectedColor = MaterialTheme.colorScheme.primary,
                                    unselectedColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    disabledSelectedColor = MaterialTheme.colorScheme.primary,
                                    disabledUnselectedColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                                onClick = null
                            )
                            Text(
                                text = text,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }
        }

        val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.baby_feeding))
        LottieAnimation(
            composition = composition,
            iterations = LottieConstants.IterateForever,
            modifier = Modifier.size(260.dp),
            isPlaying = isTimerRunning
        )
    }
}
