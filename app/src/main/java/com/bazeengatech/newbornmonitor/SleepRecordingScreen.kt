package com.bazeengatech.newbornmonitor

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.bazeengatech.newbornmonitor.ui.components.NurseryTopAppBar
import com.bazeengatech.newbornmonitor.ui.components.PulsingStatusBadge
import com.bazeengatech.newbornmonitor.ui.components.TimerModeDurationPicker
import com.bazeengatech.newbornmonitor.ui.theme.CompactTimerTextStyle
import com.bazeengatech.newbornmonitor.ui.theme.LocalNurseryColors
import com.bazeengatech.newbornmonitor.ui.theme.NewbornMonitorTheme
import com.bazeengatech.newbornmonitor.ui.theme.dialFaceInk
import kotlinx.serialization.Serializable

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
    onOpenConflictingTimer: (ActiveTimerSnapshot) -> Unit = {}
) {
    val context = LocalContext.current
    val activeSession by StopWatchService.activeSession.collectAsState()

    val isThisSessionActive = activeSession.isMatching(TimerSessionType.SLEEPING, babyID)
    val hasConflictingSession = activeSession.hasActiveSession && !isThisSessionActive

    var babyName by remember(babyID) { mutableStateOf<String?>(null) }
    LaunchedEffect(babyID) {
        babyName = NewBornDatabase.getDB(context).babyDao().getByID(babyID)?.name
    }

    val initialDefaults = remember(context) {
        TimerDefaultsPreferences.load(context, TimerSessionType.SLEEPING)
    }
    var selectedMode by rememberSaveable { mutableStateOf(initialDefaults.mode) }
    var selectedMinutes by rememberSaveable { mutableIntStateOf(initialDefaults.durationMinutes) }
    var showSaveNotes by rememberSaveable { mutableStateOf(false) }
    var resumeAfterNoteCancel by rememberSaveable { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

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
            timerValue = if (isThisSessionActive) activeSession.displaySeconds else 0L,
            elapsedSeconds = if (isThisSessionActive) activeSession.elapsedSeconds else 0L,
            targetDurationSeconds = if (isThisSessionActive) activeSession.targetDurationSeconds else null,
            progressFraction = if (isThisSessionActive) activeSession.progressFraction else null,
            isTimerRunning = isThisSessionActive && activeSession.isRunning,
            isTimerPaused = isThisSessionActive && activeSession.isPaused,
            isTimerCompleted = isThisSessionActive && activeSession.isCompleted,
            hasActiveSession = isThisSessionActive,
            conflictingSession = activeSession.takeIf { hasConflictingSession },
            selectedMode = selectedMode,
            selectedMinutes = selectedMinutes,
            onModeChange = { nextMode ->
                selectedMode = nextMode
                TimerDefaultsPreferences.save(context, TimerSessionType.SLEEPING, nextMode, selectedMinutes)
            },
            onDurationChange = { nextMinutes ->
                selectedMinutes = nextMinutes
                TimerDefaultsPreferences.save(context, TimerSessionType.SLEEPING, selectedMode, nextMinutes)
            },
            onOpenConflictingTimer = { onOpenConflictingTimer(activeSession) },
            onStopConflictingTimer = { StopWatchService.stopAndSaveSession(context) },
            onStart = {
                TimerDefaultsPreferences.save(
                    context,
                    TimerSessionType.SLEEPING,
                    selectedMode,
                    selectedMinutes
                )
                StopWatchService.startSession(
                    context = context,
                    sessionType = TimerSessionType.SLEEPING,
                    babyId = babyID,
                    babyName = babyName,
                    mode = selectedMode,
                    targetDurationSeconds = if (selectedMode == TimerMode.COUNTDOWN) {
                        selectedMinutes * 60L
                    } else {
                        null
                    }
                )
                requestNotificationPermissionIfNeeded()
            },
            onTogglePause = {
                if (activeSession.isRunning) {
                    StopWatchService.pauseSession(context)
                } else {
                    StopWatchService.resumeSession(context)
                }
            },
            onExtend = { StopWatchService.extendSession(context) },
            onStopAndSave = {
                resumeAfterNoteCancel = activeSession.isRunning
                if (resumeAfterNoteCancel) StopWatchService.pauseSession(context)
                showSaveNotes = true
            },
            onReset = { StopWatchService.discardSession(context) }
        )
    }

    if (showSaveNotes) {
        ActivityNotesDialog(
            title = stringResource(R.string.sleep_note_title),
            notesLabel = stringResource(R.string.activity_notes_label),
            saveLabel = stringResource(R.string.save_session),
            skipLabel = stringResource(R.string.skip_note),
            onDismiss = {
                showSaveNotes = false
                if (resumeAfterNoteCancel) StopWatchService.resumeSession(context)
            },
            onSave = { notes ->
                showSaveNotes = false
                StopWatchService.stopAndSaveSession(context, notes)
            },
            onSkip = {
                showSaveNotes = false
                StopWatchService.stopAndSaveSession(context)
            }
        )
    }
}

@Composable
fun SleepRecordingScreenContent(
    modifier: Modifier = Modifier,
    timerValue: Long = 0L,
    elapsedSeconds: Long = 0L,
    targetDurationSeconds: Long? = null,
    progressFraction: Float? = null,
    isTimerRunning: Boolean = false,
    isTimerPaused: Boolean = false,
    isTimerCompleted: Boolean = false,
    hasActiveSession: Boolean = false,
    conflictingSession: ActiveTimerSnapshot? = null,
    selectedMode: TimerMode = TimerMode.STOPWATCH,
    selectedMinutes: Int = DEFAULT_SLEEP_COUNTDOWN_MINUTES,
    onModeChange: (TimerMode) -> Unit = {},
    onDurationChange: (Int) -> Unit = {},
    onOpenConflictingTimer: () -> Unit = {},
    onStopConflictingTimer: () -> Unit = {},
    onStart: () -> Unit = {},
    onTogglePause: () -> Unit = {},
    onExtend: () -> Unit = {},
    onStopAndSave: () -> Unit = {},
    onReset: () -> Unit = {}
) {
    val nurseryColors = LocalNurseryColors.current
    val statusText = when {
        isTimerCompleted -> stringResource(R.string.timer_times_up)
        isTimerRunning -> stringResource(R.string.sleep_timer_active)
        isTimerPaused -> stringResource(R.string.timer_paused_label)
        else -> stringResource(R.string.sleep_timer_ready)
    }
    val activeAccent = if (isTimerCompleted) {
        MaterialTheme.colorScheme.tertiary
    } else {
        nurseryColors.sleepAccent
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
        ) {
            conflictingSession?.let { other ->
                TimerConflictCard(
                    session = other,
                    onOpen = onOpenConflictingTimer,
                    onStopFirst = onStopConflictingTimer
                )
            }

            PulsingStatusBadge(
                text = statusText,
                isActive = isTimerRunning || isTimerCompleted,
                activeColor = activeAccent
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 260.dp)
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

            if (targetDurationSeconds != null && targetDurationSeconds > 0L) {
                Text(
                    text = stringResource(
                        R.string.timer_remaining_caption,
                        formatDurationPreset((targetDurationSeconds / 60L).toInt()),
                        elapsedSeconds.formatTime()
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            progressFraction?.let { progress ->
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 240.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(50)),
                    color = activeAccent,
                    trackColor = activeAccent.copy(alpha = 0.16f)
                )
            }

            if (hasActiveSession) {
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
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!hasActiveSession && conflictingSession == null) {
                    TimerModeDurationPicker(
                        mode = selectedMode,
                        selectedMinutes = selectedMinutes,
                        presetsMinutes = SLEEP_COUNTDOWN_PRESETS_MINUTES,
                        accentColor = nurseryColors.sleepAccent,
                        containerColor = nurseryColors.sleepContainer,
                        contentColor = nurseryColors.onSleepContainer,
                        onModeChange = onModeChange,
                        onDurationChange = onDurationChange
                    )
                }

                if (!hasActiveSession) {
                    val startLabel = if (selectedMode == TimerMode.COUNTDOWN) {
                        stringResource(
                            R.string.timer_start_sleep_countdown,
                            formatDurationPreset(selectedMinutes)
                        )
                    } else {
                        stringResource(R.string.start_sleep)
                    }
                    Button(
                        onClick = onStart,
                        enabled = conflictingSession == null,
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
                            text = startLabel,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (isTimerCompleted) {
                            OutlinedButton(
                                onClick = onExtend,
                                modifier = Modifier
                                    .weight(0.46f)
                                    .height(58.dp),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.timer_extend_5m),
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                        } else {
                            OutlinedButton(
                                onClick = onTogglePause,
                                modifier = Modifier
                                    .weight(0.46f)
                                    .height(58.dp),
                                shape = MaterialTheme.shapes.medium,
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                )
                            ) {
                                Icon(
                                    imageVector = if (isTimerRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(
                                        if (isTimerRunning) R.string.timer_pause else R.string.timer_resume
                                    ),
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                        }
                        Button(
                            onClick = onStopAndSave,
                            modifier = Modifier
                                .weight(0.54f)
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

                    TextButton(
                        onClick = onReset,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = stringResource(R.string.reset_timer))
                    }
                }
            }
        }
    }
}

@Preview(name = "Sleep Countdown Idle (Day)", showSystemUi = true)
@Composable
private fun SleepRecordingIdlePreview() {
    NewbornMonitorTheme(darkTheme = false) {
        Scaffold(topBar = { NurseryTopAppBar(title = "Sleep Timer", onNavigateBack = {}) }) { padding ->
            SleepRecordingScreenContent(
                modifier = Modifier.padding(padding),
                selectedMode = TimerMode.COUNTDOWN,
                selectedMinutes = 90
            )
        }
    }
}

@Preview(name = "Sleep Countdown Active (3 AM Night)", showSystemUi = true)
@Composable
private fun SleepRecordingActiveDarkPreview() {
    NewbornMonitorTheme(darkTheme = true) {
        Scaffold(topBar = { NurseryTopAppBar(title = "Sleep Timer", onNavigateBack = {}) }) { padding ->
            SleepRecordingScreenContent(
                modifier = Modifier.padding(padding),
                timerValue = 2700L,
                elapsedSeconds = 900L,
                targetDurationSeconds = 3600L,
                progressFraction = 0.25f,
                isTimerRunning = true,
                hasActiveSession = true
            )
        }
    }
}
