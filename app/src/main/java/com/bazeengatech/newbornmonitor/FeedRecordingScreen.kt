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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Pause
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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

    var selectedSide by rememberSaveable { mutableStateOf(BreastSide.LEFT) }
    var hasAutoSuggested by rememberSaveable { mutableStateOf(false) }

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

    // Sync selected side with active session when returning to it
    LaunchedEffect(isThisSessionActive, activeSession.breastSide) {
        if (isThisSessionActive && activeSession.breastSide != null) {
            selectedSide = activeSession.breastSide!!
        }
    }

    // Pre-select the opposite side of the last completed feed for balanced supply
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
            timerValue = if (isThisSessionActive) activeSession.elapsedSeconds else 0L,
            isTimerRunning = isThisSessionActive && activeSession.isRunning,
            isTimerPaused = isThisSessionActive && activeSession.isPaused,
            hasActiveSession = isThisSessionActive,
            conflictingSession = activeSession.takeIf { hasConflictingSession },
            selectedSide = selectedSide,
            lastFeedSide = lastCompletedFeed?.side,
            onSelectSide = { if (!isThisSessionActive) selectedSide = it },
            onOpenConflictingTimer = { onOpenConflictingTimer(activeSession) },
            onStopConflictingTimer = { StopWatchService.stopAndSaveSession(context) },
            onStart = {
                StopWatchService.startSession(
                    context = context,
                    sessionType = TimerSessionType.FEEDING,
                    babyId = babyID,
                    babyName = babyName,
                    breastSide = selectedSide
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
            onStopAndSave = {
                StopWatchService.stopAndSaveSession(context)
            },
            onReset = {
                StopWatchService.discardSession(context)
            }
        )
    }
}

@Composable
fun FeedRecordingScreenContent(
    modifier: Modifier = Modifier,
    timerValue: Long = 0L,
    isTimerRunning: Boolean = false,
    isTimerPaused: Boolean = false,
    hasActiveSession: Boolean = false,
    conflictingSession: ActiveTimerSnapshot? = null,
    selectedSide: BreastSide = BreastSide.LEFT,
    lastFeedSide: BreastSide? = null,
    onSelectSide: (BreastSide) -> Unit = {},
    onOpenConflictingTimer: () -> Unit = {},
    onStopConflictingTimer: () -> Unit = {},
    onStart: () -> Unit = {},
    onTogglePause: () -> Unit = {},
    onStopAndSave: () -> Unit = {},
    onReset: () -> Unit = {}
) {
    val sideShort = stringResource(
        if (selectedSide == BreastSide.LEFT) R.string.side_left_short else R.string.side_right_short
    )
    val statusText = when {
        isTimerRunning -> stringResource(R.string.nursing_active, sideShort)
        isTimerPaused -> stringResource(R.string.timer_paused_format, sideShort)
        else -> stringResource(R.string.nursing_ready)
    }
    val activeAccent = if (selectedSide == BreastSide.LEFT) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.secondary
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Scrollable visual & timer section
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically)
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
                isActive = isTimerRunning,
                activeColor = activeAccent
            )

            Box(
                modifier = Modifier
                    .size(192.dp)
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
                    modifier = Modifier.size(172.dp),
                    isPlaying = isTimerRunning
                )
            }

            Text(
                text = timerValue.formatTime(),
                style = TimerDisplayTextStyle,
                color = MaterialTheme.colorScheme.onBackground
            )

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
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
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
                            text = stringResource(R.string.start_nursing),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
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
                text = "$message • ${session.elapsedSeconds.formatTime()}",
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

@Preview(name = "Nursing Timer Idle (Day)", showSystemUi = true)
@Composable
private fun FeedRecordingIdlePreview() {
    NewbornMonitorTheme(darkTheme = false) {
        Scaffold(topBar = { NurseryTopAppBar(title = "Nursing Timer", onNavigateBack = {}) }) { padding ->
            FeedRecordingScreenContent(
                modifier = Modifier.padding(padding),
                timerValue = 0L,
                isTimerRunning = false,
                selectedSide = BreastSide.RIGHT,
                lastFeedSide = BreastSide.LEFT
            )
        }
    }
}

@Preview(name = "Nursing Timer Active (3 AM Night)", showSystemUi = true)
@Composable
private fun FeedRecordingActiveDarkPreview() {
    NewbornMonitorTheme(darkTheme = true) {
        Scaffold(topBar = { NurseryTopAppBar(title = "Nursing Timer", onNavigateBack = {}) }) { padding ->
            FeedRecordingScreenContent(
                modifier = Modifier.padding(padding),
                timerValue = 754L,
                isTimerRunning = true,
                hasActiveSession = true,
                selectedSide = BreastSide.LEFT,
                lastFeedSide = BreastSide.RIGHT
            )
        }
    }
}
