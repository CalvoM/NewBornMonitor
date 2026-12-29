package com.bazeengatech.newbornmonitor

import androidx.compose.foundation.background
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
import androidx.compose.runtime.remember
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
    val records by viewModel.groupedRecords.collectAsState()
    val lastFeed by viewModel.lastFeed.collectAsState()
    val activeSession by StopWatchService.activeSession.collectAsState()
    val isFeedActive = activeSession.sessionType == TimerSessionType.FEEDING

    val completedRecords = remember(records, activeSession.recordId, isFeedActive) {
        if (!isFeedActive || activeSession.recordId == null) {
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
                title = stringResource(FeedingScreenOptions.appBarTitle),
                onNavigateBack = navigateBack
            )
        },
        floatingActionButton = {
            if (completedRecords.isNotEmpty() || isFeedActive) {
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
            }
        }
    ) { innerPadding ->
        FeedingScreenContent(
            modifier = modifier.padding(innerPadding),
            groupedRecords = completedRecords,
            lastFeed = lastFeed?.takeIf { !isFeedActive || it.id.toLong() != activeSession.recordId },
            activeSession = activeSession.takeIf { isFeedActive },
            onOpenActiveTimer = onStartFeeding,
            onToggleActivePause = {
                if (activeSession.isRunning) {
                    StopWatchService.pauseSession(context)
                } else {
                    StopWatchService.resumeSession(context)
                }
            },
            onStopActiveTimer = { StopWatchService.stopAndSaveSession(context) },
            onExtendActiveTimer = { StopWatchService.extendSession(context) },
            onStartFeeding = onStartFeeding
        )
    }
}

@Composable
fun FeedingScreenContent(
    modifier: Modifier = Modifier,
    groupedRecords: Map<LocalDate, List<BreastFeedingRecord>>,
    lastFeed: BreastFeedingRecord? = null,
    activeSession: ActiveTimerSnapshot? = null,
    onOpenActiveTimer: () -> Unit = {},
    onToggleActivePause: () -> Unit = {},
    onExtendActiveTimer: () -> Unit = {},
    onStopActiveTimer: () -> Unit = {},
    onStartFeeding: () -> Unit = {}
) {
    if (groupedRecords.isEmpty() && activeSession == null) {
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

            lastFeed?.let { latest ->
                item(key = "next_side_banner") {
                    NextSideBanner(lastFeed = latest)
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
                        accentColor = MaterialTheme.colorScheme.primary
                    )
                }
                items(dayRecords, key = { it.id }) { record ->
                    FeedingRecordCard(record = record)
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
fun FeedingRecordCard(record: BreastFeedingRecord) {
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
        modifier = Modifier.fillMaxWidth(),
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
            }
            Spacer(modifier = Modifier.width(8.dp))
            SideBadge(side = record.side)
        }
    }
}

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
                groupedRecords = sample.groupBy { it.startTime.toLocalDate() },
                lastFeed = sample.first()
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
                groupedRecords = emptyMap()
            )
        }
    }
}
