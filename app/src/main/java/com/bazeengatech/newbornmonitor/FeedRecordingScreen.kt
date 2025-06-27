package com.bazeengatech.newbornmonitor

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonColors
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition
import kotlinx.serialization.Serializable
import java.nio.file.WatchEvent
import java.time.LocalDateTime

@Serializable
data class FeedRecordingScreenRoute(val babyID: Int)

object FeedRecordingScreenOptions: ScreenOptions{
    override val appBarTitle: Int
        get() = R.string.feed_recording_title
}

@Composable
fun FeedRecordingScreen(
    modifier: Modifier = Modifier,
    babyID:Int,
    navigateBack: ()->Unit = {},
    timerViewModel: TimerViewModel = viewModel(factory= AppViewModelProvider.Factory)
){
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            NewBornMonitorAppBar(
                modifier,
                title= stringResource(FeedRecordingScreenOptions.appBarTitle), navigateBack=navigateBack)
        },
    ){innerPadding->
        FeedRecordingScreenComponents(
            modifier = Modifier.padding(innerPadding),
            babyID=babyID,
        )
    }

}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FeedRecordingScreenComponents(
    modifier: Modifier = Modifier,
    babyID: Int,
    timerViewModel: TimerViewModel = viewModel(factory= AppViewModelProvider.Factory),
    feedingViewModel: FeedRecordingScreenViewModel = viewModel(factory = AppViewModelProvider.Factory)
){
    val timerValue by timerViewModel.timer.collectAsState()
    val isTimerPlaying by timerViewModel.isPlaying.collectAsState()
    val breastFeedingRecords by feedingViewModel.breastFeedingRecords.collectAsState()
    val breastSideOptions = listOf("Left", "Right")
    val (selectedOption, onOptionSelected) = remember { mutableStateOf(breastSideOptions[0]) }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.Top),
        horizontalAlignment = Alignment.CenterHorizontally
    ){
        Column(
            modifier = Modifier
                .padding(horizontal = 32.dp, vertical = 16.dp)
                .background(
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(8.dp),
                )
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
           Text(
               text = timerValue.formatTime(),
               style = MaterialTheme.typography.bodyLargeEmphasized,
               fontSize = 52.sp,
               color = MaterialTheme.colorScheme.onPrimary,
           )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                Button(
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    onClick = {
                        timerViewModel.stopTimer()
                        val now = LocalDateTime.now()
                        val record = BreastFeedingRecord(
                            babyId=babyID,
                            startTime = now,
                            stopTime = now,
                            side= BreastSide.valueOf(selectedOption.uppercase())
                        )
                        feedingViewModel.addRecord(record)
                        timerViewModel.startTimer()
                              },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                ) {
                    Text(
                        text = "Start",
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        color = MaterialTheme.colorScheme.onSecondary,
                    )
                }
                Button(
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    onClick = {
                        var record = breastFeedingRecords!!.first<BreastFeedingRecord>()
                        record.stopTime = LocalDateTime.now()
                        feedingViewModel.updateRecord(record)
                        timerViewModel.pauseTimer()
                              },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(
                        text = "Stop",
                        color = MaterialTheme.colorScheme.onPrimary,
                        style = MaterialTheme.typography.titleLargeEmphasized
                    )
                }
            }
            Text(
                text = "Which breast did you use?",
                color = MaterialTheme.colorScheme.onPrimary,
                style = MaterialTheme.typography.titleLargeEmphasized,
                modifier = Modifier.padding(vertical = 8.dp)
            )
            Row(
                modifier = Modifier.selectableGroup(),
                horizontalArrangement = Arrangement.Center
            ){
                breastSideOptions.forEach { text ->
                    Row(
                        Modifier
                            .weight(1f)
                            .padding(horizontal = 48.dp)
                            .padding(bottom=16.dp)
                            .selectable(
                                selected = (text == selectedOption),
                                onClick = { onOptionSelected(text) },
                                role = Role.RadioButton
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = (text == selectedOption),
                            colors = RadioButtonColors(
                                selectedColor = MaterialTheme.colorScheme.onPrimary,
                                unselectedColor = MaterialTheme.colorScheme.onPrimary,
                                disabledSelectedColor = MaterialTheme.colorScheme.onPrimary,
                                disabledUnselectedColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            onClick = null // null recommended for accessibility with screen readers
                        )
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
        }

        val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.baby_feeding))
        LottieAnimation(
            composition = composition,
            iterations = LottieConstants.IterateForever,
            modifier = Modifier.size(350.dp),
            isPlaying = isTimerPlaying
        )
    }
}