package com.bazeengatech.newbornmonitor

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BabyChangingStation
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.bazeengatech.newbornmonitor.ui.components.NurseryCard
import com.bazeengatech.newbornmonitor.ui.components.NurseryEmptyState
import com.bazeengatech.newbornmonitor.ui.components.NurserySectionHeader
import com.bazeengatech.newbornmonitor.ui.components.NurseryTopAppBar
import com.bazeengatech.newbornmonitor.ui.components.SideBadge
import com.bazeengatech.newbornmonitor.ui.theme.LocalNurseryColors
import com.bazeengatech.newbornmonitor.ui.theme.NewbornMonitorTheme
import kotlinx.serialization.Serializable
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

@Serializable
data class TimelineScreenRoute(val babyID: Int)

object TimelineScreenOptions : ScreenOptions {
    override val appBarTitle: Int
        get() = R.string.timeline_screen_title
}

private enum class TimelineFilter {
    ALL, FEEDS, SLEEP, DIAPERS, MILESTONES
}

@Composable
fun TimelineScreen(
    modifier: Modifier = Modifier,
    navigateBack: () -> Unit = {},
    viewModel: TimelineScreenViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val timelineEntries by viewModel.timelineEntries.collectAsState()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            NurseryTopAppBar(
                title = stringResource(TimelineScreenOptions.appBarTitle),
                onNavigateBack = navigateBack
            )
        }
    ) { innerPadding ->
        TimelineScreenContent(
            modifier = modifier.padding(innerPadding),
            timelineEntries = timelineEntries
        )
    }
}

@Composable
fun TimelineScreenContent(
    modifier: Modifier = Modifier,
    timelineEntries: Map<LocalDate, List<TimelineEntry>>
) {
    var selectedFilter by remember { mutableStateOf(TimelineFilter.ALL) }

    val filteredEntries = remember(timelineEntries, selectedFilter) {
        if (selectedFilter == TimelineFilter.ALL) {
            timelineEntries
        } else {
            timelineEntries.mapValues { (_, entries) ->
                entries.filter { entry ->
                    when (selectedFilter) {
                        TimelineFilter.ALL -> true
                        TimelineFilter.FEEDS -> entry is TimelineEntry.Feed || entry is TimelineEntry.Bottle
                        TimelineFilter.SLEEP -> entry is TimelineEntry.Sleep
                        TimelineFilter.DIAPERS -> entry is TimelineEntry.DiaperChange
                        TimelineFilter.MILESTONES -> entry is TimelineEntry.Milestone
                    }
                }
            }.filterValues { it.isNotEmpty() }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (timelineEntries.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TimelineFilterChip(
                    label = stringResource(R.string.timeline_filter_all),
                    selected = selectedFilter == TimelineFilter.ALL,
                    onClick = { selectedFilter = TimelineFilter.ALL }
                )
                TimelineFilterChip(
                    label = stringResource(R.string.timeline_filter_feeds),
                    selected = selectedFilter == TimelineFilter.FEEDS,
                    onClick = { selectedFilter = TimelineFilter.FEEDS }
                )
                TimelineFilterChip(
                    label = stringResource(R.string.timeline_filter_sleep),
                    selected = selectedFilter == TimelineFilter.SLEEP,
                    onClick = { selectedFilter = TimelineFilter.SLEEP }
                )
                TimelineFilterChip(
                    label = stringResource(R.string.timeline_filter_diapers),
                    selected = selectedFilter == TimelineFilter.DIAPERS,
                    onClick = { selectedFilter = TimelineFilter.DIAPERS }
                )
                TimelineFilterChip(
                    label = stringResource(R.string.timeline_filter_milestones),
                    selected = selectedFilter == TimelineFilter.MILESTONES,
                    onClick = { selectedFilter = TimelineFilter.MILESTONES }
                )
            }
        }

        if (filteredEntries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.Center
            ) {
                NurseryEmptyState(
                    title = stringResource(R.string.timeline_empty_title),
                    subtitle = stringResource(R.string.timeline_empty_subtitle),
                    icon = Icons.Default.Timeline,
                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    iconContainerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp)
            ) {
                filteredEntries.forEach { (date, entries) ->
                    item(key = "header_$date") {
                        NurserySectionHeader(
                            title = formatRelativeDate(date),
                            summary = "${entries.size}",
                            accentColor = MaterialTheme.colorScheme.primary
                        )
                    }
                    itemsIndexed(entries) { index, entry ->
                        TimelineRowItem(
                            entry = entry,
                            isLastInGroup = index == entries.lastIndex
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        shape = MaterialTheme.shapes.small,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    )
}

@Composable
private fun TimelineRowItem(
    entry: TimelineEntry,
    isLastInGroup: Boolean
) {
    val nurseryColors = LocalNurseryColors.current
    val dotColor: Color = when (entry) {
        is TimelineEntry.Feed -> MaterialTheme.colorScheme.primary
        is TimelineEntry.Bottle -> MaterialTheme.colorScheme.secondary
        is TimelineEntry.Sleep -> nurseryColors.sleepAccent
        is TimelineEntry.DiaperChange -> MaterialTheme.colorScheme.secondary
        is TimelineEntry.Milestone -> MaterialTheme.colorScheme.tertiary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        // Subtle vertical timeline dot & rail
        Column(
            modifier = Modifier
                .width(24.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(22.dp))
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            if (!isLastInGroup) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .weight(1f)
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 10.dp)
        ) {
            TimelineEntryCard(entry = entry)
        }
    }
}

@Composable
fun TimelineEntryCard(entry: TimelineEntry) {
    val nurseryColors = LocalNurseryColors.current

    NurseryCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (entry) {
                is TimelineEntry.Sleep -> {
                    val duration = Duration.between(entry.record.startTime, entry.record.stopTime)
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
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${stringResource(R.string.sleep_session_title)} • ${formatCompactDuration(duration)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = formatTimeRange(entry.record.startTime, entry.record.stopTime),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        entry.record.notes?.let { note ->
                            Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                is TimelineEntry.Feed -> {
                    val duration = Duration.between(entry.record.startTime, entry.record.stopTime)
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ChildCare,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = formatCompactDuration(duration),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = formatTimeRange(entry.record.startTime, entry.record.stopTime),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        entry.record.notes?.let { note ->
                            Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    SideBadge(side = entry.record.side)
                }
                is TimelineEntry.Bottle -> {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalDrink,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(
                                R.string.bottle_amount_format,
                                formatBottleAmount(entry.record.amount),
                                stringResource(if (entry.record.unit == BottleAmountUnit.ML) R.string.bottle_unit_ml else R.string.bottle_unit_oz)
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val bottleType = stringResource(
                            if (entry.record.content == BottleContent.FORMULA) R.string.bottle_formula else R.string.bottle_pumped_milk
                        )
                        Text(
                            text = stringResource(R.string.bottle_type_and_time, bottleType, formatClockTime(entry.record.recordedAt)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        entry.record.pumpedAt?.let { pumpedAt ->
                            Text(
                                text = stringResource(R.string.bottle_pumped_at_summary, formatDateTime(pumpedAt)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        entry.record.notes?.let { note ->
                            Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                is TimelineEntry.DiaperChange -> {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.BabyChangingStation,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.diaper_entry_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        entry.record.notes?.let { notes ->
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = notes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = formatClockTime(entry.record.recordedAt),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                is TimelineEntry.Milestone -> {
                    if (!entry.record.imagePath.isNullOrEmpty()) {
                        AsyncImage(
                            model = entry.record.imagePath,
                            contentDescription = entry.record.title,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(MaterialTheme.shapes.small),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.record.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        entry.record.description?.let { desc ->
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = formatClockTime(entry.record.recordedAt),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            }
        }
    }
}

@Preview(name = "Timeline (Day)", showSystemUi = true)
@Composable
private fun TimelineLightPreview() {
    val now = LocalDateTime.now()
    val sampleEntries = mapOf(
        now.toLocalDate() to listOf(
            TimelineEntry.Feed(BreastFeedingRecord(1, 1, now.minusMinutes(45), now.minusMinutes(23), BreastSide.LEFT)),
            TimelineEntry.Milestone(MilestoneRecord(1, 1, "First big grin", "Right after waking up!", null, now.minusHours(2))),
            TimelineEntry.Sleep(SleepingRecord(1, 1, now.minusHours(4), now.minusHours(2).minusMinutes(10)))
        )
    )
    NewbornMonitorTheme(darkTheme = false) {
        Scaffold(topBar = { NurseryTopAppBar(title = "Timeline", onNavigateBack = {}) }) { padding ->
            TimelineScreenContent(
                modifier = Modifier.padding(padding),
                timelineEntries = sampleEntries
            )
        }
    }
}

@Preview(name = "Timeline (3 AM Night)", showSystemUi = true)
@Composable
private fun TimelineDarkPreview() {
    val now = LocalDateTime.now()
    val sampleEntries = mapOf(
        now.toLocalDate() to listOf(
            TimelineEntry.Feed(BreastFeedingRecord(1, 1, now.minusMinutes(30), now.minusMinutes(12), BreastSide.RIGHT)),
            TimelineEntry.Sleep(SleepingRecord(1, 1, now.minusHours(3), now.minusMinutes(40)))
        )
    )
    NewbornMonitorTheme(darkTheme = true) {
        Scaffold(topBar = { NurseryTopAppBar(title = "Timeline", onNavigateBack = {}) }) { padding ->
            TimelineScreenContent(
                modifier = Modifier.padding(padding),
                timelineEntries = sampleEntries
            )
        }
    }
}
