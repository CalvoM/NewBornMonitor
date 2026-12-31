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
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TipsAndUpdates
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
import com.bazeengatech.newbornmonitor.ui.components.SideBadge
import com.bazeengatech.newbornmonitor.ui.theme.NewbornMonitorTheme
import kotlinx.serialization.Serializable
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

@Serializable
data class FeedingScreenRoute(val babyID: Int)

object FeedingScreenOptions : ScreenOptions {
    override val appBarTitle: Int
        get() = R.string.feeding_screen_title
}

@Composable
fun FeedingScreen(
    modifier: Modifier = Modifier,
    navigateBack: () -> Unit = {},
    onStartFeeding: () -> Unit = {},
    viewModel: FeedingScreenViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val context = LocalContext.current
    val records by viewModel.groupedEntries.collectAsState()
    val lastBreastfeeding by viewModel.lastBreastfeeding.collectAsState()
    val activeSession by StopWatchService.activeSession.collectAsState()
    val isFeedActive = activeSession.sessionType == TimerSessionType.FEEDING
    var showBottleDialog by remember { mutableStateOf(false) }
    var editingBottle by remember { mutableStateOf<BottleFeedingRecord?>(null) }
    var editingBreastfeeding by remember { mutableStateOf<BreastFeedingRecord?>(null) }
    var showSaveNotes by remember { mutableStateOf(false) }
    var resumeAfterNoteCancel by remember { mutableStateOf(false) }

    val completedRecords = remember(records, activeSession.recordId, isFeedActive) {
        if (!isFeedActive || activeSession.recordId == null) {
            records
        } else {
            records.mapValues { (_, list) ->
                list.filterNot {
                    it is FeedingHistoryEntry.Breastfeeding && it.record.id.toLong() == activeSession.recordId
                }
            }.filterValues { it.isNotEmpty() }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            NurseryTopAppBar(
                title = stringResource(FeedingScreenOptions.appBarTitle),
                onNavigateBack = navigateBack
            )
        },
        floatingActionButton = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExtendedFloatingActionButton(
                    onClick = onStartFeeding,
                    icon = {
                        Icon(
                            imageVector = if (isFeedActive) Icons.Default.Timer else Icons.Default.Add,
                            contentDescription = null
                        )
                    },
                    text = {
                        Text(
                            stringResource(
                                if (isFeedActive) R.string.timer_open_active else R.string.start_feed_fab
                            )
                        )
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = MaterialTheme.shapes.medium
                )
                ExtendedFloatingActionButton(
                    onClick = {
                        editingBottle = null
                        showBottleDialog = true
                    },
                    icon = { Icon(Icons.Default.LocalDrink, contentDescription = null) },
                    text = { Text(stringResource(R.string.log_bottle)) },
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = MaterialTheme.shapes.medium
                )
            }
        }
    ) { innerPadding ->
        FeedingScreenContent(
            modifier = modifier.padding(innerPadding),
            groupedEntries = completedRecords,
            lastBreastfeeding = lastBreastfeeding?.takeIf {
                !isFeedActive || it.id.toLong() != activeSession.recordId
            },
            activeSession = activeSession.takeIf { isFeedActive },
            onOpenActiveTimer = onStartFeeding,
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
            onStartFeeding = onStartFeeding,
            onEditBreastfeedingNotes = { editingBreastfeeding = it },
            onEditBottle = { editingBottle = it; showBottleDialog = true }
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

    editingBreastfeeding?.let { record ->
        ActivityNotesDialog(
            title = stringResource(R.string.feeding_note_title),
            notesLabel = stringResource(R.string.activity_notes_label),
            saveLabel = stringResource(R.string.save_changes),
            initialNotes = record.notes,
            onDismiss = { editingBreastfeeding = null },
            onSave = { notes ->
                viewModel.updateBreastfeedingNotes(record, notes)
                editingBreastfeeding = null
            }
        )
    }

    if (showBottleDialog) {
        BottleFeedingDialog(
            babyId = viewModel.babyId,
            initialRecord = editingBottle,
            onDismiss = { showBottleDialog = false; editingBottle = null },
            onSave = { record ->
                if (editingBottle == null) viewModel.addBottle(record) else viewModel.updateBottle(record)
                showBottleDialog = false
                editingBottle = null
            }
        )
    }
}

@Composable
fun FeedingScreenContent(
    modifier: Modifier = Modifier,
    groupedEntries: Map<LocalDate, List<FeedingHistoryEntry>>,
    lastBreastfeeding: BreastFeedingRecord? = null,
    activeSession: ActiveTimerSnapshot? = null,
    onOpenActiveTimer: () -> Unit = {},
    onToggleActivePause: () -> Unit = {},
    onExtendActiveTimer: () -> Unit = {},
    onStopActiveTimer: () -> Unit = {},
    onStartFeeding: () -> Unit = {},
    onEditBreastfeedingNotes: (BreastFeedingRecord) -> Unit = {},
    onEditBottle: (BottleFeedingRecord) -> Unit = {}
) {
    if (groupedEntries.isEmpty() && activeSession == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.Center
        ) {
            NurseryEmptyState(
                title = stringResource(R.string.no_feeds_title),
                subtitle = stringResource(R.string.no_feeds_subtitle),
                illustrationRes = R.drawable.baby_suckling_thumb_icon,
                actionLabel = stringResource(R.string.log_first_feed),
                onAction = onStartFeeding
            )
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            activeSession?.let { session ->
                item(key = "active_feed_banner") {
                    ActiveSessionBanner(
                        session = session,
                        onOpen = onOpenActiveTimer,
                        onTogglePause = onToggleActivePause,
                        onExtend = onExtendActiveTimer,
                        onStopAndSave = onStopActiveTimer
                    )
                }
            }

            lastBreastfeeding?.let { latest ->
                item(key = "next_side_banner") {
                    NextSideBanner(lastFeed = latest)
                }
            }

            groupedEntries.forEach { (date, dayEntries) ->
                val totalMillis = dayEntries.sumOf { entry ->
                    (entry as? FeedingHistoryEntry.Breastfeeding)?.record?.let {
                        Duration.between(it.startTime, it.stopTime).toMillis().coerceAtLeast(0L)
                    } ?: 0L
                }
                item(key = "header_$date") {
                    NurserySectionHeader(
                        title = formatRelativeDate(date),
                        summary = if (totalMillis > 0L) {
                            stringResource(
                                R.string.feeding_day_summary,
                                dayEntries.size,
                                formatCompactDuration(Duration.ofMillis(totalMillis))
                            )
                        } else {
                            stringResource(R.string.feeding_day_count, dayEntries.size)
                        },
                        accentColor = MaterialTheme.colorScheme.primary
                    )
                }
                items(dayEntries, key = { it.stableKey }) { entry ->
                    when (entry) {
                        is FeedingHistoryEntry.Breastfeeding -> FeedingRecordCard(
                            record = entry.record,
                            onEditNotes = { onEditBreastfeedingNotes(entry.record) }
                        )
                        is FeedingHistoryEntry.Bottle -> BottleFeedingRecordCard(
                            record = entry.record,
                            onClick = { onEditBottle(entry.record) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NextSideBanner(lastFeed: BreastFeedingRecord) {
    val lastSideText = stringResource(when (lastFeed.side) {
        BreastSide.LEFT -> R.string.side_left_short
        BreastSide.RIGHT -> R.string.side_right_short
        BreastSide.BOTH -> R.string.side_both_short
        BreastSide.BOTTLE -> R.string.side_bottle_short
    })
    val nextSideText = stringResource(when (lastFeed.side) {
        BreastSide.LEFT -> R.string.side_right_short
        BreastSide.RIGHT -> R.string.side_left_short
        BreastSide.BOTH, BreastSide.BOTTLE -> R.string.side_choose
    })

    NurseryCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.TipsAndUpdates,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = stringResource(
                    R.string.next_side_banner,
                    formatTimeAgo(lastFeed.startTime),
                    lastSideText,
                    nextSideText
                ),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
fun FeedingRecordCard(
    record: BreastFeedingRecord,
    onEditNotes: () -> Unit = {}
) {
    val duration = Duration.between(record.startTime, record.stopTime)
    val isLeft = record.side == BreastSide.LEFT
    val iconBg = if (isLeft) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val iconTint = if (isLeft) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }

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
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.ChildCare,
                    contentDescription = null,
                    tint = iconTint,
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
            Spacer(modifier = Modifier.width(8.dp))
            SideBadge(side = record.side)
        }
    }
}

@Composable
private fun BottleFeedingRecordCard(
    record: BottleFeedingRecord,
    onClick: () -> Unit
) {
    val bottleType = stringResource(
        if (record.content == BottleContent.FORMULA) R.string.bottle_formula else R.string.bottle_pumped_milk
    )
    NurseryCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.LocalDrink,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .padding(10.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(
                        R.string.bottle_amount_format,
                        formatBottleAmount(record.amount),
                        stringResource(if (record.unit == BottleAmountUnit.ML) R.string.bottle_unit_ml else R.string.bottle_unit_oz)
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.bottle_type_and_time, bottleType, formatClockTime(record.recordedAt)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (record.pumpedAt != null) {
                    Text(
                        text = stringResource(R.string.bottle_pumped_at_summary, formatDateTime(record.pumpedAt)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = record.notes ?: stringResource(R.string.activity_tap_to_edit),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (record.notes == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

fun formatBottleAmount(amount: Double): String =
    if (amount % 1.0 == 0.0) amount.toLong().toString() else amount.toString()

@Preview(name = "Feeding List (Day)", showSystemUi = true)
@Composable
private fun FeedingScreenLightPreview() {
    val now = LocalDateTime.now()
    val sample = listOf(
        BreastFeedingRecord(1, 1, now.minusMinutes(95), now.minusMinutes(73), BreastSide.LEFT),
        BreastFeedingRecord(2, 1, now.minusHours(4), now.minusHours(4).plusMinutes(18), BreastSide.RIGHT)
    )
    NewbornMonitorTheme(darkTheme = false) {
        Scaffold(topBar = { NurseryTopAppBar(title = "Feeding", onNavigateBack = {}) }) { padding ->
            FeedingScreenContent(
                modifier = Modifier.padding(padding),
                groupedEntries = sample.map(FeedingHistoryEntry::Breastfeeding)
                    .groupBy { it.timestamp.toLocalDate() },
                lastBreastfeeding = sample.first()
            )
        }
    }
}

@Preview(name = "Feeding Empty (3 AM Night)", showSystemUi = true)
@Composable
private fun FeedingScreenEmptyDarkPreview() {
    NewbornMonitorTheme(darkTheme = true) {
        Scaffold(topBar = { NurseryTopAppBar(title = "Feeding", onNavigateBack = {}) }) { padding ->
            FeedingScreenContent(
                modifier = Modifier.padding(padding),
                groupedEntries = emptyMap()
            )
        }
    }
}
