package com.bazeengatech.newbornmonitor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BabyChangingStation
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bazeengatech.newbornmonitor.ui.components.ActiveSessionBanner
import com.bazeengatech.newbornmonitor.ui.components.BabyAvatar
import com.bazeengatech.newbornmonitor.ui.components.BabyChipRow
import com.bazeengatech.newbornmonitor.ui.components.BabySwitcherBottomSheet
import com.bazeengatech.newbornmonitor.ui.components.NurseryCard
import com.bazeengatech.newbornmonitor.ui.components.NurseryNavigationDrawer
import com.bazeengatech.newbornmonitor.ui.components.SideBadge
import com.bazeengatech.newbornmonitor.ui.theme.LocalNurseryColors
import com.bazeengatech.newbornmonitor.ui.theme.NewbornMonitorTheme
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.time.Duration
import java.time.LocalDateTime

@Serializable
data class HomeScreenRoute(val babyID: Int = 0)

object HomeScreenOptions : ScreenOptions {
    override val appBarTitle: Int
        get() = R.string.home_title
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    requestedBabyId: Int = 0,
    isDarkTheme: Boolean = false,
    onToggleNightMode: () -> Unit = {},
    onSwitchBaby: (Int) -> Unit = {},
    onAllBabiesDeleted: () -> Unit = {},
    onRecordFeeding: (Baby) -> Unit,
    onRecordSleeping: (Baby) -> Unit,
    onOpenActiveTimer: (ActiveTimerSnapshot) -> Unit = {},
    onRecordDiaperChange: (Baby, Int) -> Unit = { _, _ -> },
    onCaptureMilestone: (Baby) -> Unit,
    onViewTimeline: (Baby) -> Unit = {},
    onOpenBackupSettings: (Baby) -> Unit = {},
    viewModel: HomeScreenViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val context = LocalContext.current
    val summary by viewModel.summary.collectAsState()
    val allBabies by viewModel.allBabies.collectAsState()
    val activeBaby by viewModel.activeBaby.collectAsState()
    val activeSession by StopWatchService.activeSession.collectAsState()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showSwitcherSheet by remember { mutableStateOf(false) }

    val baby = activeBaby ?: return

    // If the requested ID disappeared (e.g., after DB restore), bounce cleanly to the valid child
    LaunchedEffect(baby.id, requestedBabyId) {
        if (requestedBabyId > 0 && baby.id != requestedBabyId) {
            onSwitchBaby(baby.id)
        }
    }

    val duplicateTemplate = stringResource(R.string.duplicate_baby_name_error)
    val diaperLoggedTemplate = stringResource(R.string.diaper_logged_snackbar)
    val diaperAddNoteLabel = stringResource(R.string.diaper_add_note_action)

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            NurseryNavigationDrawer(
                activeBaby = baby,
                isDarkTheme = isDarkTheme,
                onHomeClick = {
                    scope.launch { drawerState.close() }
                },
                onFeedingClick = {
                    scope.launch {
                        drawerState.close()
                        onRecordFeeding(baby)
                    }
                },
                onSleepClick = {
                    scope.launch {
                        drawerState.close()
                        onRecordSleeping(baby)
                    }
                },
                onDiapersClick = {
                    scope.launch {
                        drawerState.close()
                        onRecordDiaperChange(baby, -1)
                    }
                },
                onMilestonesClick = {
                    scope.launch {
                        drawerState.close()
                        onCaptureMilestone(baby)
                    }
                },
                onTimelineClick = {
                    scope.launch {
                        drawerState.close()
                        onViewTimeline(baby)
                    }
                },
                onManageChildrenClick = {
                    scope.launch {
                        drawerState.close()
                        showSwitcherSheet = true
                    }
                },
                onBackupCloudClick = {
                    scope.launch {
                        drawerState.close()
                        onOpenBackupSettings(baby)
                    }
                },
                onToggleNightMode = {
                    onToggleNightMode()
                }
            )
        }
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = stringResource(R.string.open_navigation_menu),
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    },
                    title = {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { showSwitcherSheet = true }
                                .padding(end = 10.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BabyAvatar(baby = baby, size = 34.dp)
                            Text(
                                text = stringResource(R.string.home_nursery_title, baby.displayName),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.switch_child_cd),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = onToggleNightMode) {
                            Icon(
                                imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = stringResource(
                                    if (isDarkTheme) R.string.switch_to_day_mode else R.string.switch_to_night_mode
                                ),
                                tint = if (isDarkTheme) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.onBackground
                                }
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                )
            }
        ) { innerPadding ->
            HomeScreenContent(
                modifier = modifier.padding(innerPadding),
                babies = allBabies,
                activeBaby = baby,
                summary = summary,
                activeSession = activeSession,
                onSelectBaby = { selected ->
                    if (selected.id != baby.id) {
                        onSwitchBaby(selected.id)
                    }
                },
                onOpenSwitcher = { showSwitcherSheet = true },
                onOpenActiveTimer = { onOpenActiveTimer(activeSession) },
                onToggleActivePause = {
                    if (activeSession.isRunning) {
                        StopWatchService.pauseSession(context)
                    } else {
                        StopWatchService.resumeSession(context)
                    }
                },
                onStopActiveTimer = { StopWatchService.stopAndSaveSession(context) },
                onExtendActiveTimer = { StopWatchService.extendSession(context) },
                onRecordFeeding = {
                    if (activeSession.isMatching(TimerSessionType.FEEDING, baby.id)) {
                        onOpenActiveTimer(activeSession)
                    } else {
                        onRecordFeeding(baby)
                    }
                },
                onRecordSleeping = {
                    if (activeSession.isMatching(TimerSessionType.SLEEPING, baby.id)) {
                        onOpenActiveTimer(activeSession)
                    } else {
                        onRecordSleeping(baby)
                    }
                },
                onOpenDiaperChanges = { onRecordDiaperChange(baby, -1) },
                onQuickLogDiaper = {
                    viewModel.logQuickDiaperChange { saved ->
                        scope.launch {
                            val result = snackbarHostState.showSnackbar(
                                message = String.format(
                                    diaperLoggedTemplate,
                                    formatClockTime(saved.recordedAt)
                                ),
                                actionLabel = diaperAddNoteLabel,
                                duration = SnackbarDuration.Short
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                onRecordDiaperChange(baby, saved.id)
                            }
                        }
                    }
                }
            )
        }
    }

    if (showSwitcherSheet) {
        BabySwitcherBottomSheet(
            babies = allBabies,
            activeBabyId = baby.id,
            onDismiss = { showSwitcherSheet = false },
            onSelectBaby = { selected ->
                showSwitcherSheet = false
                if (selected.id != baby.id) {
                    onSwitchBaby(selected.id)
                }
            },
            onAddBaby = { name, onError, onSuccess ->
                viewModel.addBaby(
                    name = name,
                    onDuplicate = { onError(String.format(duplicateTemplate, name)) },
                    onCreated = { newId ->
                        onSuccess()
                        showSwitcherSheet = false
                        onSwitchBaby(newId)
                    }
                )
            },
            onRenameBaby = { target, newName, onError, onSuccess ->
                viewModel.renameBaby(
                    baby = target,
                    newName = newName,
                    onDuplicate = { onError(String.format(duplicateTemplate, newName)) },
                    onRenamed = onSuccess
                )
            },
            onDeleteBaby = { target ->
                showSwitcherSheet = false
                viewModel.deleteBaby(target) { nextId ->
                    if (nextId == null) {
                        onAllBabiesDeleted()
                    } else if (nextId != requestedBabyId) {
                        onSwitchBaby(nextId)
                    }
                }
            }
        )
    }
}

@Composable
fun HomeScreenContent(
    modifier: Modifier = Modifier,
    babies: List<Baby> = emptyList(),
    activeBaby: Baby = Baby(1, "Maya"),
    summary: HomeSummary,
    activeSession: ActiveTimerSnapshot = ActiveTimerSnapshot(),
    onSelectBaby: (Baby) -> Unit = {},
    onOpenSwitcher: () -> Unit = {},
    onOpenActiveTimer: () -> Unit = {},
    onToggleActivePause: () -> Unit = {},
    onExtendActiveTimer: () -> Unit = {},
    onStopActiveTimer: () -> Unit = {},
    onRecordFeeding: () -> Unit,
    onRecordSleeping: () -> Unit,
    onOpenDiaperChanges: () -> Unit = {},
    onQuickLogDiaper: () -> Unit = {}
) {
    val nurseryColors = LocalNurseryColors.current
    val greeting = remember { greetingForHour(LocalDateTime.now().hour) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Warm Greeting Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp)
        ) {
            Text(
                text = greeting,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.home_encouragement),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Active Timer Session Banner (visible immediately upon returning to app)
        if (activeSession.hasActiveSession) {
            ActiveSessionBanner(
                session = activeSession,
                onOpen = onOpenActiveTimer,
                onTogglePause = onToggleActivePause,
                onExtend = onExtendActiveTimer,
                onStopAndSave = onStopActiveTimer
            )
        }

        // One-tap Sibling Switcher Chips (shown automatically when 2+ children exist)
        if (babies.size > 1) {
            BabyChipRow(
                babies = babies,
                activeBabyId = activeBaby.id,
                onSelectBaby = onSelectBaby,
                onAddClick = onOpenSwitcher
            )
        }

        // Daily Nursing & Sleep Snapshot
        DailySnapshotCard(summary = summary)

        Spacer(modifier = Modifier.height(4.dp))

        // Primary One-Handed Actions (Breastfeed + Sleep)
        val feedIsActive = activeSession.isMatching(TimerSessionType.FEEDING, activeBaby.id)
        val feedSubtitle = if (feedIsActive) {
            when {
                activeSession.isCompleted -> stringResource(R.string.timer_active_subtitle_completed)
                activeSession.isCountdown && activeSession.isRunning -> stringResource(
                    R.string.timer_active_subtitle_countdown_running,
                    activeSession.displaySeconds.formatTime()
                )
                activeSession.isCountdown -> stringResource(
                    R.string.timer_active_subtitle_countdown_paused,
                    activeSession.displaySeconds.formatTime()
                )
                activeSession.isRunning -> stringResource(
                    R.string.timer_active_subtitle_running,
                    activeSession.elapsedSeconds.formatTime()
                )
                else -> stringResource(
                    R.string.timer_active_subtitle_paused,
                    activeSession.elapsedSeconds.formatTime()
                )
            }
        } else {
            stringResource(R.string.home_action_feed_sub)
        }
        FeaturedActionCard(
            title = stringResource(R.string.home_action_feed),
            subtitle = feedSubtitle,
            icon = Icons.Default.ChildCare,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            iconBackgroundColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
            onClick = onRecordFeeding
        )

        val sleepIsActive = activeSession.isMatching(TimerSessionType.SLEEPING, activeBaby.id)
        val sleepSubtitle = if (sleepIsActive) {
            when {
                activeSession.isCompleted -> stringResource(R.string.timer_active_subtitle_completed)
                activeSession.isCountdown && activeSession.isRunning -> stringResource(
                    R.string.timer_active_subtitle_countdown_running,
                    activeSession.displaySeconds.formatTime()
                )
                activeSession.isCountdown -> stringResource(
                    R.string.timer_active_subtitle_countdown_paused,
                    activeSession.displaySeconds.formatTime()
                )
                activeSession.isRunning -> stringResource(
                    R.string.timer_active_subtitle_running,
                    activeSession.elapsedSeconds.formatTime()
                )
                else -> stringResource(
                    R.string.timer_active_subtitle_paused,
                    activeSession.elapsedSeconds.formatTime()
                )
            }
        } else {
            stringResource(R.string.home_action_sleep_sub)
        }
        FeaturedActionCard(
            title = stringResource(R.string.home_action_sleep),
            subtitle = sleepSubtitle,
            icon = Icons.Default.Bedtime,
            containerColor = nurseryColors.sleepContainer,
            contentColor = nurseryColors.onSleepContainer,
            iconBackgroundColor = nurseryColors.sleepAccent.copy(alpha = 0.16f),
            onClick = onRecordSleeping
        )

        DiaperChangeActionCard(
            lastDiaperTime = summary.lastDiaperTime,
            diapersToday = summary.diapersToday,
            onOpen = onOpenDiaperChanges,
            onQuickLog = onQuickLogDiaper
        )

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun DailySnapshotCard(summary: HomeSummary) {
    val nurseryColors = LocalNurseryColors.current

    NurseryCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1.15f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.home_last_feed),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (summary.lastFeedTime != null) {
                    Text(
                        text = formatTimeAgo(summary.lastFeedTime),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    summary.lastBottleContent?.let { content ->
                        Text(
                            text = stringResource(
                                if (content == BottleContent.FORMULA) R.string.bottle_formula else R.string.bottle_pumped_milk
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    } ?: summary.lastFeedSide?.let { side ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SideBadge(side = side)
                        }
                    }
                    summary.suggestedNextSide?.let { nextSide ->
                        val nextLabel = if (nextSide == BreastSide.LEFT) {
                            stringResource(R.string.side_left_short)
                        } else {
                            stringResource(R.string.side_right_short)
                        }
                        Text(
                            text = stringResource(R.string.home_try_next, nextLabel),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                } else {
                    Text(
                        text = stringResource(R.string.home_no_feeds_yet),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            VerticalDivider(
                modifier = Modifier
                    .height(68.dp)
                    .padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )

            Column(
                modifier = Modifier.weight(0.85f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.home_today_sleep),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatCompactDuration(summary.sleepTodayDuration),
                    style = MaterialTheme.typography.titleLarge,
                    color = nurseryColors.sleepAccent
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.home_feeds_count_today, summary.feedsToday),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.home_diapers_count_today, summary.diapersToday),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

@Composable
private fun FeaturedActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    iconBackgroundColor: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(104.dp),
        shape = MaterialTheme.shapes.large,
        color = containerColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(iconBackgroundColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.width(18.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor.copy(alpha = 0.85f)
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = contentColor
            )
        }
    }
}

@Composable
private fun DiaperChangeActionCard(
    lastDiaperTime: LocalDateTime?,
    diapersToday: Int,
    onOpen: () -> Unit,
    onQuickLog: () -> Unit
) {
    val subtitle = if (lastDiaperTime != null) {
        "${formatTimeAgo(lastDiaperTime)} • ${stringResource(R.string.home_diapers_count_today, diapersToday)}"
    } else {
        stringResource(R.string.home_action_diaper_sub)
    }

    Surface(
        onClick = onOpen,
        modifier = Modifier
            .fillMaxWidth()
            .height(104.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.BabyChangingStation,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.width(18.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.home_action_diaper),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Button(
                onClick = onQuickLog,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                )
            ) {
                Text(
                    text = stringResource(R.string.home_diaper_log_now),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Preview(name = "Home Multi-Child (Day)", showSystemUi = true)
@Composable
private fun HomeScreenMultiChildLightPreview() {
    val maya = Baby(1, "Maya")
    val noah = Baby(2, "Noah")
    val sampleSummary = HomeSummary(
        lastFeedTime = LocalDateTime.now().minusMinutes(95),
        lastFeedSide = BreastSide.LEFT,
        feedsToday = 4,
        sleepTodayDuration = Duration.ofMinutes(225)
    )
    NewbornMonitorTheme(darkTheme = false) {
        Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
            HomeScreenContent(
                modifier = Modifier.padding(padding),
                babies = listOf(maya, noah),
                activeBaby = maya,
                summary = sampleSummary,
                onRecordFeeding = {},
                onRecordSleeping = {}
            )
        }
    }
}

@Preview(name = "Home Multi-Child (3 AM Night)", showSystemUi = true)
@Composable
private fun HomeScreenMultiChildDarkPreview() {
    val maya = Baby(1, "Maya")
    val noah = Baby(2, "Noah")
    val sampleSummary = HomeSummary(
        lastFeedTime = LocalDateTime.now().minusMinutes(50),
        lastFeedSide = BreastSide.RIGHT,
        feedsToday = 5,
        sleepTodayDuration = Duration.ofMinutes(310)
    )
    NewbornMonitorTheme(darkTheme = true) {
        Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
            HomeScreenContent(
                modifier = Modifier.padding(padding),
                babies = listOf(maya, noah),
                activeBaby = noah,
                summary = sampleSummary,
                onRecordFeeding = {},
                onRecordSleeping = {}
            )
        }
    }
}
