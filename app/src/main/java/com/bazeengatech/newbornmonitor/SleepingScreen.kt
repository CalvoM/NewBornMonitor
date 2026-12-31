package com.bazeengatech.newbornmonitor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bazeengatech.newbornmonitor.ui.components.ActiveSessionBanner
import com.bazeengatech.newbornmonitor.ui.components.NurseryCard
import com.bazeengatech.newbornmonitor.ui.components.NurseryEmptyState
import com.bazeengatech.newbornmonitor.ui.components.NurserySectionHeader
import com.bazeengatech.newbornmonitor.ui.components.NurseryTopAppBar
import com.bazeengatech.newbornmonitor.ui.theme.LocalNurseryColors
import com.bazeengatech.newbornmonitor.ui.theme.NewbornMonitorTheme
import kotlinx.serialization.Serializable
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

@Serializable
data class SleepingScreenRoute(val babyID: Int)

object SleepingScreenOptions : ScreenOptions {
    override val appBarTitle: Int
        get() = R.string.sleeping_screen_title
}

@Composable
fun SleepingScreen(
    modifier: Modifier = Modifier,
    viewModel: SleepingScreenViewModel = viewModel(factory = AppViewModelProvider.Factory),
    navigateBack: () -> Unit = {},
    onStartSleep: () -> Unit = {}
) {
    val context = LocalContext.current
    val records by viewModel.groupedRecords.collectAsState()
    val activeSession by StopWatchService.activeSession.collectAsState()
    val isSleepActive = activeSession.sessionType == TimerSessionType.SLEEPING
    val nurseryColors = LocalNurseryColors.current
    var editingNotes by remember { mutableStateOf<SleepingRecord?>(null) }
    var showSaveNotes by remember { mutableStateOf(false) }
    var resumeAfterNoteCancel by remember { mutableStateOf(false) }

    val completedRecords = remember(records, activeSession.recordId, isSleepActive) {
        if (!isSleepActive || activeSession.recordId == null) {
            records
        } else {
            records.mapValues { (_, list) ->
                list.filter { it.id.toLong() != activeSession.recordId }
            }.filterValues { it.isNotEmpty() }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            NurseryTopAppBar(
                title = stringResource(SleepingScreenOptions.appBarTitle),
                onNavigateBack = navigateBack
            )
        },
        floatingActionButton = {
            if (completedRecords.isNotEmpty() || isSleepActive) {
                ExtendedFloatingActionButton(
                    onClick = onStartSleep,
                    icon = {
                        Icon(
                            imageVector = if (isSleepActive) Icons.Default.Timer else Icons.Default.Add,
                            contentDescription = null
                        )
                    },
                    text = {
                        Text(
                            stringResource(
                                if (isSleepActive) R.string.timer_open_active else R.string.start_sleep_fab
                            )
                        )
                    },
                    containerColor = nurseryColors.sleepAccent,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = MaterialTheme.shapes.medium
                )
            }
        }
    ) { innerPadding ->
        SleepingScreenContent(
            modifier = modifier.padding(innerPadding),
            groupedRecords = completedRecords,
            activeSession = activeSession.takeIf { isSleepActive },
            onOpenActiveTimer = onStartSleep,
            onToggleActivePause = {
                if (activeSession.isRunning) {
                    StopWatchService.pauseSession(context)
                } else {
                    StopWatchService.resumeSession(context)
                }
            },
            onStopActiveTimer = {
                resumeAfterNoteCancel = activeSession.isRunning
                if (resumeAfterNoteCancel) StopWatchService.pauseSession(context)
                showSaveNotes = true
            },
            onExtendActiveTimer = { StopWatchService.extendSession(context) },
            onStartSleep = onStartSleep,
            onEditNotes = { editingNotes = it }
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

    editingNotes?.let { record ->
        ActivityNotesDialog(
            title = stringResource(R.string.sleep_note_title),
            notesLabel = stringResource(R.string.activity_notes_label),
            saveLabel = stringResource(R.string.save_changes),
            initialNotes = record.notes,
            onDismiss = { editingNotes = null },
            onSave = { notes ->
                viewModel.updateNotes(record, notes)
                editingNotes = null
            }
        )
    }
}

@Composable
fun SleepingScreenContent(
    modifier: Modifier = Modifier,
    groupedRecords: Map<LocalDate, List<SleepingRecord>>,
    activeSession: ActiveTimerSnapshot? = null,
    onOpenActiveTimer: () -> Unit = {},
    onToggleActivePause: () -> Unit = {},
    onExtendActiveTimer: () -> Unit = {},
    onStopActiveTimer: () -> Unit = {},
    onStartSleep: () -> Unit = {},
    onEditNotes: (SleepingRecord) -> Unit = {}
) {
    val nurseryColors = LocalNurseryColors.current

    if (groupedRecords.isEmpty() && activeSession == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.Center
        ) {
            NurseryEmptyState(
                title = stringResource(R.string.no_sleep_title),
                subtitle = stringResource(R.string.no_sleep_subtitle),
                illustrationRes = R.drawable.baby_sleeping_icon,
                actionLabel = stringResource(R.string.log_first_sleep),
                onAction = onStartSleep
            )
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            activeSession?.let { session ->
                item(key = "active_sleep_banner") {
                    ActiveSessionBanner(
                        session = session,
                        onOpen = onOpenActiveTimer,
                        onTogglePause = onToggleActivePause,
                        onExtend = onExtendActiveTimer,
                        onStopAndSave = onStopActiveTimer
                    )
                }
            }

            groupedRecords.forEach { (date, dayRecords) ->
                val totalMillis = dayRecords.sumOf {
                    Duration.between(it.startTime, it.stopTime).toMillis().coerceAtLeast(0L)
                }
                val summaryText = "${dayRecords.size} • ${formatCompactDuration(Duration.ofMillis(totalMillis))}"

                item(key = "header_$date") {
                    NurserySectionHeader(
                        title = formatRelativeDate(date),
                        summary = summaryText,
                        accentColor = nurseryColors.sleepAccent
                    )
                }
                items(dayRecords, key = { it.id }) { record ->
                    SleepRecordCard(record = record, onEditNotes = { onEditNotes(record) })
                }
            }
        }
    }
}

@Composable
fun SleepRecordCard(record: SleepingRecord, onEditNotes: () -> Unit = {}) {
    val nurseryColors = LocalNurseryColors.current
    val duration = Duration.between(record.startTime, record.stopTime)

    NurseryCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEditNotes),
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(nurseryColors.sleepContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Bedtime,
                    contentDescription = null,
                    tint = nurseryColors.onSleepContainer,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = formatCompactDuration(duration),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = formatTimeRange(record.startTime, record.stopTime),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = record.notes ?: stringResource(R.string.activity_tap_to_add_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (record.notes == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = stringResource(R.string.sleep_session_title),
                style = MaterialTheme.typography.labelMedium,
                color = nurseryColors.sleepAccent
            )
        }
    }
}

@Preview(name = "Sleep List (Day)", showSystemUi = true)
@Composable
private fun SleepingScreenLightPreview() {
    val now = LocalDateTime.now()
    val sample = listOf(
        SleepingRecord(1, 1, now.minusHours(2), now.minusMinutes(35)),
        SleepingRecord(2, 1, now.minusHours(5), now.minusHours(3).minusMinutes(45))
    )
    NewbornMonitorTheme(darkTheme = false) {
        Scaffold(topBar = { NurseryTopAppBar(title = "Sleep", onNavigateBack = {}) }) { padding ->
            SleepingScreenContent(
                modifier = Modifier.padding(padding),
                groupedRecords = sample.groupBy { it.startTime.toLocalDate() }
            )
        }
    }
}

@Preview(name = "Sleep Empty (3 AM Night)", showSystemUi = true)
@Composable
private fun SleepingScreenEmptyDarkPreview() {
    NewbornMonitorTheme(darkTheme = true) {
        Scaffold(topBar = { NurseryTopAppBar(title = "Sleep", onNavigateBack = {}) }) { padding ->
            SleepingScreenContent(
                modifier = Modifier.padding(padding),
                groupedRecords = emptyMap()
            )
        }
    }
}
