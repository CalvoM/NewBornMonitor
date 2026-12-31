package com.bazeengatech.newbornmonitor

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition
import com.bazeengatech.newbornmonitor.ui.components.NurseryTopAppBar
import com.bazeengatech.newbornmonitor.ui.components.PulsingStatusBadge
import com.bazeengatech.newbornmonitor.ui.components.TimerModeDurationPicker
import com.bazeengatech.newbornmonitor.ui.theme.NewbornMonitorTheme
import com.bazeengatech.newbornmonitor.ui.theme.TimerDisplayTextStyle
import kotlinx.serialization.Serializable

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
    navigateBack: () -> Unit = {},
    onOpenConflictingTimer: (ActiveTimerSnapshot) -> Unit = {},
    feedingViewModel: FeedRecordingScreenViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val context = LocalContext.current
    val activeSession by StopWatchService.activeSession.collectAsState()
    val breastFeedingRecords by feedingViewModel.breastFeedingRecords.collectAsState()

    val isThisSessionActive = activeSession.isMatching(TimerSessionType.FEEDING, babyID)
    val hasConflictingSession = activeSession.hasActiveSession && !isThisSessionActive

    val lastCompletedFeed = remember(breastFeedingRecords, activeSession.recordId, isThisSessionActive) {
        breastFeedingRecords
            ?.filter { !isThisSessionActive || it.id.toLong() != activeSession.recordId }
            ?.maxByOrNull { it.startTime }
    }

    var babyName by remember(babyID) { mutableStateOf<String?>(null) }
    LaunchedEffect(babyID) {
        babyName = NewBornDatabase.getDB(context).babyDao().getByID(babyID)?.name
    }

    val initialDefaults = remember(context) {
        TimerDefaultsPreferences.load(context, TimerSessionType.FEEDING)
    }
    var selectedMode by rememberSaveable { mutableStateOf(initialDefaults.mode) }
    var selectedMinutes by rememberSaveable { mutableIntStateOf(initialDefaults.durationMinutes) }

    var selectedSide by rememberSaveable { mutableStateOf(BreastSide.LEFT) }
    var hasAutoSuggested by rememberSaveable { mutableStateOf(false) }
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

    LaunchedEffect(isThisSessionActive, activeSession.breastSide) {
        if (isThisSessionActive && activeSession.breastSide != null) {
            selectedSide = activeSession.breastSide!!
        }
    }

    LaunchedEffect(lastCompletedFeed, isThisSessionActive) {
        if (!hasAutoSuggested && lastCompletedFeed != null && !isThisSessionActive) {
            selectedSide = if (lastCompletedFeed.side == BreastSide.LEFT) {
                BreastSide.RIGHT
            } else {
                BreastSide.LEFT
            }
            hasAutoSuggested = true
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            NurseryTopAppBar(
                modifier = modifier,
                title = stringResource(FeedRecordingScreenOptions.appBarTitle),
                onNavigateBack = navigateBack
            )
        }
    ) { innerPadding ->
        FeedRecordingScreenContent(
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
            selectedSide = selectedSide,
            lastFeedSide = lastCompletedFeed?.side,
            selectedMode = selectedMode,
            selectedMinutes = selectedMinutes,
            onModeChange = { nextMode ->
                selectedMode = nextMode
                TimerDefaultsPreferences.save(context, TimerSessionType.FEEDING, nextMode, selectedMinutes)
            },
            onDurationChange = { nextMinutes ->
                selectedMinutes = nextMinutes
                TimerDefaultsPreferences.save(context, TimerSessionType.FEEDING, selectedMode, nextMinutes)
            },
            onSelectSide = { if (!isThisSessionActive) selectedSide = it },
            onOpenConflictingTimer = { onOpenConflictingTimer(activeSession) },
            onStopConflictingTimer = { StopWatchService.stopAndSaveSession(context) },
            onStart = {
                TimerDefaultsPreferences.save(
                    context,
                    TimerSessionType.FEEDING,
                    selectedMode,
                    selectedMinutes
                )
                StopWatchService.startSession(
                    context = context,
                    sessionType = TimerSessionType.FEEDING,
                    babyId = babyID,
                    babyName = babyName,
                    breastSide = selectedSide,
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
            title = stringResource(R.string.feeding_note_title),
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
fun FeedRecordingScreenContent(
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
    selectedSide: BreastSide = BreastSide.LEFT,
    lastFeedSide: BreastSide? = null,
    selectedMode: TimerMode = TimerMode.STOPWATCH,
    selectedMinutes: Int = DEFAULT_FEEDING_COUNTDOWN_MINUTES,
    onModeChange: (TimerMode) -> Unit = {},
    onDurationChange: (Int) -> Unit = {},
    onSelectSide: (BreastSide) -> Unit = {},
    onOpenConflictingTimer: () -> Unit = {},
    onStopConflictingTimer: () -> Unit = {},
    onStart: () -> Unit = {},
    onTogglePause: () -> Unit = {},
    onExtend: () -> Unit = {},
    onStopAndSave: () -> Unit = {},
    onReset: () -> Unit = {}
) {
    val sideShort = stringResource(
        if (selectedSide == BreastSide.LEFT) R.string.side_left_short else R.string.side_right_short
    )
    val statusText = when {
        isTimerCompleted -> stringResource(R.string.timer_times_up)
        isTimerRunning -> stringResource(R.string.nursing_active, sideShort)
        isTimerPaused -> stringResource(R.string.timer_paused_format, sideShort)
        else -> stringResource(R.string.nursing_ready)
    }
    val activeAccent = if (isTimerCompleted) {
        MaterialTheme.colorScheme.tertiary
    } else if (selectedSide == BreastSide.LEFT) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.secondary
    }
    val sideContainer = if (selectedSide == BreastSide.LEFT) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val sideOnContainer = if (selectedSide == BreastSide.LEFT) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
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
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)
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
                    .size(176.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow),
                contentAlignment = Alignment.Center
            ) {
                val composition by rememberLottieComposition(
                    LottieCompositionSpec.RawRes(R.raw.baby_feeding)
                )
                LottieAnimation(
                    composition = composition,
                    iterations = LottieConstants.IterateForever,
                    modifier = Modifier.size(156.dp),
                    isPlaying = isTimerRunning
                )
            }

            Text(
                text = timerValue.formatTime(),
                style = TimerDisplayTextStyle,
                color = if (isTimerCompleted) activeAccent else MaterialTheme.colorScheme.onBackground
            )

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
                        .widthIn(max = 260.dp)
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

        // Bottom thumb-zone control deck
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
                        presetsMinutes = FEEDING_COUNTDOWN_PRESETS_MINUTES,
                        accentColor = activeAccent,
                        containerColor = sideContainer,
                        contentColor = sideOnContainer,
                        onModeChange = onModeChange,
                        onDurationChange = onDurationChange
                    )
                }

                Text(
                    text = stringResource(R.string.choose_nursing_side),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BreastSideCard(
                        modifier = Modifier.weight(1f),
                        label = stringResource(R.string.side_left),
                        selected = selectedSide == BreastSide.LEFT,
                        isLastTime = lastFeedSide == BreastSide.LEFT,
                        enabled = !hasActiveSession,
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        accentColor = MaterialTheme.colorScheme.primary,
                        onClick = { onSelectSide(BreastSide.LEFT) }
                    )
                    BreastSideCard(
                        modifier = Modifier.weight(1f),
                        label = stringResource(R.string.side_right),
                        selected = selectedSide == BreastSide.RIGHT,
                        isLastTime = lastFeedSide == BreastSide.RIGHT,
                        enabled = !hasActiveSession,
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        onClick = { onSelectSide(BreastSide.RIGHT) }
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                if (!hasActiveSession) {
                    val startLabel = if (selectedMode == TimerMode.COUNTDOWN) {
                        stringResource(
                            R.string.timer_start_nursing_countdown,
                            formatDurationPreset(selectedMinutes)
                        )
                    } else {
                        stringResource(R.string.start_nursing)
                    }
                    Button(
                        onClick = onStart,
                        enabled = conflictingSession == null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = activeAccent,
                            contentColor = if (selectedSide == BreastSide.LEFT) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSecondary
                            }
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
                                shape = MaterialTheme.shapes.medium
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
                        Text(text = stringResource(R.string.discard_timer))
                    }
                }
            }
        }
    }
}

@Composable
internal fun TimerConflictCard(
    session: ActiveTimerSnapshot,
    onOpen: () -> Unit,
    onStopFirst: () -> Unit
) {
    val name = session.babyName ?: stringResource(R.string.app_name)
    val message = if (session.sessionType == TimerSessionType.FEEDING) {
        stringResource(R.string.timer_other_feed_active, name)
    } else {
        stringResource(R.string.timer_other_sleep_active, name)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.timer_conflict_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
            Text(
                text = "$message • ${session.displaySeconds.formatTime()}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onOpen,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary
                    )
                ) {
                    Text(stringResource(R.string.timer_open_active))
                }
                OutlinedButton(
                    onClick = onStopFirst,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(stringResource(R.string.timer_stop_first))
                }
            }
        }
    }
}

@Composable
private fun BreastSideCard(
    modifier: Modifier = Modifier,
    label: String,
    selected: Boolean,
    isLastTime: Boolean,
    enabled: Boolean,
    selectedContainerColor: androidx.compose.ui.graphics.Color,
    selectedContentColor: androidx.compose.ui.graphics.Color,
    accentColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    val containerColor = if (selected) {
        selectedContainerColor
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val contentColor = if (selected) {
        selectedContentColor
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val borderColor = if (selected) {
        accentColor
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        modifier = modifier
            .height(74.dp)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick
            ),
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
            }
            if (isLastTime) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.last_time_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.72f)
                )
            }
        }
    }
}

@Preview(name = "Nursing Countdown Idle (Day)", showSystemUi = true)
@Composable
private fun FeedRecordingIdlePreview() {
    NewbornMonitorTheme(darkTheme = false) {
        Scaffold(topBar = { NurseryTopAppBar(title = "Nursing Timer", onNavigateBack = {}) }) { padding ->
            FeedRecordingScreenContent(
                modifier = Modifier.padding(padding),
                selectedMode = TimerMode.COUNTDOWN,
                selectedMinutes = 20,
                selectedSide = BreastSide.RIGHT,
                lastFeedSide = BreastSide.LEFT
            )
        }
    }
}

@Preview(name = "Nursing Countdown Active (3 AM Night)", showSystemUi = true)
@Composable
private fun FeedRecordingActiveDarkPreview() {
    NewbornMonitorTheme(darkTheme = true) {
        Scaffold(topBar = { NurseryTopAppBar(title = "Nursing Timer", onNavigateBack = {}) }) { padding ->
            FeedRecordingScreenContent(
                modifier = Modifier.padding(padding),
                timerValue = 945L,
                elapsedSeconds = 255L,
                targetDurationSeconds = 1200L,
                progressFraction = 255f / 1200f,
                isTimerRunning = true,
                hasActiveSession = true,
                selectedSide = BreastSide.LEFT,
                lastFeedSide = BreastSide.RIGHT
            )
        }
    }
}

@Preview(name = "Nursing Countdown Complete (Day)", showSystemUi = true)
@Composable
private fun FeedRecordingCompletePreview() {
    NewbornMonitorTheme(darkTheme = false) {
        Scaffold(topBar = { NurseryTopAppBar(title = "Nursing Timer", onNavigateBack = {}) }) { padding ->
            FeedRecordingScreenContent(
                modifier = Modifier.padding(padding),
                timerValue = 0L,
                elapsedSeconds = 1200L,
                targetDurationSeconds = 1200L,
                progressFraction = 1f,
                isTimerCompleted = true,
                hasActiveSession = true,
                selectedSide = BreastSide.LEFT
            )
        }
    }
}
