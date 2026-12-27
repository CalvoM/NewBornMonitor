package com.bazeengatech.newbornmonitor

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bazeengatech.newbornmonitor.ui.components.BabyAvatar
import com.bazeengatech.newbornmonitor.ui.components.BabyChipRow
import com.bazeengatech.newbornmonitor.ui.components.BabySwitcherBottomSheet
import com.bazeengatech.newbornmonitor.ui.components.NurseryCard
import com.bazeengatech.newbornmonitor.ui.components.SideBadge
import com.bazeengatech.newbornmonitor.ui.theme.LocalNurseryColors
import com.bazeengatech.newbornmonitor.ui.theme.NewbornMonitorTheme
import kotlinx.serialization.Serializable
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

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
    onCaptureMilestone: (Baby) -> Unit,
    onViewTimeline: (Baby) -> Unit = {},
    viewModel: HomeScreenViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val backupState by viewModel.backupState.collectAsState()
    val summary by viewModel.summary.collectAsState()
    val allBabies by viewModel.allBabies.collectAsState()
    val activeBaby by viewModel.activeBaby.collectAsState()
    val googleDriveState by viewModel.googleDriveState.collectAsState()
    val isCloudBusy by viewModel.isCloudBusy.collectAsState()
    val driveAuthRequest by viewModel.driveAuthRequest.collectAsState()
    var showSwitcherSheet by remember { mutableStateOf(false) }

    val baby = activeBaby ?: return

    // If the requested ID disappeared (e.g., after DB restore), bounce cleanly to the valid child
    LaunchedEffect(baby.id, requestedBabyId) {
        if (requestedBabyId > 0 && baby.id != requestedBabyId) {
            onSwitchBaby(baby.id)
        }
    }

    val backupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        uri?.let { viewModel.backupDatabase(it) }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            viewModel.restoreDatabase(it) { resolvedId ->
                if (resolvedId != null && resolvedId != requestedBabyId) {
                    onSwitchBaby(resolvedId)
                } else if (resolvedId == null) {
                    onAllBabiesDeleted()
                }
            }
        }
    }

    val backupSuccessMsg = stringResource(R.string.backup_success)
    val restoreSuccessMsg = stringResource(R.string.restore_success)
    val backupErrorMsg = stringResource(R.string.backup_error)
    val googleConnectSuccessMsg = stringResource(R.string.google_connect_success)
    val googleConnectSuccessEmailMsg = stringResource(R.string.google_connect_success_with_email)
    val googleBackupSuccessMsg = stringResource(R.string.google_backup_success)
    val googleRestoreSuccessMsg = stringResource(R.string.google_restore_success)
    val googleBackupErrorMsg = stringResource(R.string.google_backup_error)
    val googleAuthCancelledMsg = stringResource(R.string.google_auth_cancelled)
    val duplicateTemplate = stringResource(R.string.duplicate_baby_name_error)

    val driveAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK || result.data != null) {
            viewModel.onDriveAuthorizationResult(
                resultCode = result.resultCode,
                resultIntent = result.data,
                cancelledMessage = googleAuthCancelledMsg
            )
        } else {
            viewModel.onDriveAuthorizationCancelled(googleAuthCancelledMsg)
        }
    }

    LaunchedEffect(driveAuthRequest) {
        driveAuthRequest?.let { pendingIntent ->
            viewModel.consumeDriveAuthRequest()
            driveAuthLauncher.launch(
                IntentSenderRequest.Builder(pendingIntent.intentSender).build()
            )
        }
    }

    LaunchedEffect(backupState) {
        when (val state = backupState) {
            is BackupState.Success -> {
                snackbarHostState.showSnackbar(backupSuccessMsg)
                viewModel.resetBackupState()
            }
            is BackupState.RestoreSuccess -> {
                snackbarHostState.showSnackbar(restoreSuccessMsg)
                viewModel.resetBackupState()
            }
            is BackupState.GoogleConnected -> {
                val msg = if (!state.email.isNullOrBlank()) {
                    String.format(googleConnectSuccessEmailMsg, state.email)
                } else {
                    googleConnectSuccessMsg
                }
                snackbarHostState.showSnackbar(msg)
                viewModel.resetBackupState()
            }
            is BackupState.GoogleBackupSuccess -> {
                snackbarHostState.showSnackbar(googleBackupSuccessMsg)
                viewModel.resetBackupState()
            }
            is BackupState.GoogleRestoreSuccess -> {
                snackbarHostState.showSnackbar(googleRestoreSuccessMsg)
                viewModel.resetBackupState()
            }
            is BackupState.GoogleError -> {
                snackbarHostState.showSnackbar(String.format(googleBackupErrorMsg, state.message))
                viewModel.resetBackupState()
            }
            is BackupState.Error -> {
                snackbarHostState.showSnackbar(String.format(backupErrorMsg, state.message))
                viewModel.resetBackupState()
            }
            BackupState.Idle -> {}
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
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
                            text = stringResource(R.string.home_nursery_title, baby.name),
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
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        HomeScreenContent(
            modifier = modifier.padding(innerPadding),
            babies = allBabies,
            activeBaby = baby,
            summary = summary,
            onSelectBaby = { selected ->
                if (selected.id != baby.id) {
                    onSwitchBaby(selected.id)
                }
            },
            onOpenSwitcher = { showSwitcherSheet = true },
            onRecordFeeding = { onRecordFeeding(baby) },
            onRecordSleeping = { onRecordSleeping(baby) },
            onCaptureMilestone = { onCaptureMilestone(baby) },
            onViewTimeline = { onViewTimeline(baby) },
            onBackup = {
                val fileName = "newborn_backup_${LocalDate.now()}.db"
                backupLauncher.launch(fileName)
            },
            onRestore = {
                restoreLauncher.launch(arrayOf("application/octet-stream", "*/*"))
            },
            googleDriveState = googleDriveState,
            isCloudBusy = isCloudBusy,
            onConnectGoogleDrive = { viewModel.connectGoogleDrive() },
            onDisconnectGoogleDrive = { viewModel.disconnectGoogleDrive() },
            onBackupToGoogle = { viewModel.backupToGoogleDrive() },
            onRestoreFromGoogle = {
                viewModel.restoreFromGoogleDrive { resolvedId ->
                    if (resolvedId != null && resolvedId != requestedBabyId) {
                        onSwitchBaby(resolvedId)
                    } else if (resolvedId == null) {
                        onAllBabiesDeleted()
                    }
                }
            }
        )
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
    onSelectBaby: (Baby) -> Unit = {},
    onOpenSwitcher: () -> Unit = {},
    onRecordFeeding: () -> Unit,
    onRecordSleeping: () -> Unit,
    onCaptureMilestone: () -> Unit,
    onViewTimeline: () -> Unit = {},
    onBackup: () -> Unit = {},
    onRestore: () -> Unit = {},
    googleDriveState: GoogleDriveAccountState = GoogleDriveAccountState(),
    isCloudBusy: Boolean = false,
    onConnectGoogleDrive: () -> Unit = {},
    onDisconnectGoogleDrive: () -> Unit = {},
    onBackupToGoogle: () -> Unit = {},
    onRestoreFromGoogle: () -> Unit = {}
) {
    val nurseryColors = LocalNurseryColors.current
    val greeting = remember { greetingForHour(LocalDateTime.now().hour) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Warm Greeting Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
        ) {
            Text(
                text = greeting,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.home_encouragement),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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

        // Nursing & Daily Snapshot Card
        DailySnapshotCard(summary = summary)

        // Featured One-Handed Nursing Action
        FeaturedActionCard(
            title = stringResource(R.string.home_action_feed),
            subtitle = stringResource(R.string.home_action_feed_sub),
            icon = Icons.Default.ChildCare,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            iconBackgroundColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
            onClick = onRecordFeeding
        )

        // Secondary 2-Column Soft Action Tiles
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SquareActionCard(
                modifier = Modifier.weight(1f),
                title = stringResource(R.string.home_action_sleep),
                subtitle = stringResource(R.string.home_action_sleep_sub),
                icon = Icons.Default.Bedtime,
                containerColor = nurseryColors.sleepContainer,
                contentColor = nurseryColors.onSleepContainer,
                iconBackgroundColor = nurseryColors.sleepAccent.copy(alpha = 0.16f),
                onClick = onRecordSleeping
            )
            SquareActionCard(
                modifier = Modifier.weight(1f),
                title = stringResource(R.string.home_action_milestones),
                subtitle = stringResource(R.string.home_action_milestones_sub),
                icon = Icons.Default.AutoAwesome,
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                iconBackgroundColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f),
                onClick = onCaptureMilestone
            )
        }

        // Timeline Review Card
        Surface(
            onClick = onViewTimeline,
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Timeline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.home_action_timeline),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.home_action_timeline_sub),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Separated Data & Backup Section (avoids accidental taps while holding baby)
        NurseryCard(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Local Phone Storage Backup & Restore
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.home_data_section),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.home_data_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onBackup,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(
                                imageVector = Icons.Default.Save,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.backup_database))
                        }

                        OutlinedButton(
                            onClick = onRestore,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(
                                imageVector = Icons.Default.Restore,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.restore_database))
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Google Drive Cloud Backup & Restore (Optional)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.google_account_section),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.google_account_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (!googleDriveState.isConnected) {
                        OutlinedButton(
                            onClick = onConnectGoogleDrive,
                            enabled = !isCloudBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = MaterialTheme.shapes.small
                        ) {
                            if (isCloudBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.AccountCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.link_google_account))
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (!googleDriveState.email.isNullOrBlank()) {
                                            stringResource(R.string.google_account_linked, googleDriveState.email)
                                        } else {
                                            stringResource(R.string.google_account_linked_generic)
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val formattedLastBackup = remember(googleDriveState.lastBackupTimeIso) {
                                        googleDriveState.lastBackupTimeIso?.let { iso ->
                                            runCatching {
                                                val localDateTime = Instant.parse(iso)
                                                    .atZone(ZoneId.systemDefault())
                                                    .toLocalDateTime()
                                                formatDateTime(localDateTime)
                                            }.getOrNull()
                                        }
                                    }
                                    if (formattedLastBackup != null) {
                                        Text(
                                            text = stringResource(R.string.google_drive_last_backup, formattedLastBackup),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = onDisconnectGoogleDrive,
                                    enabled = !isCloudBusy
                                ) {
                                    Text(stringResource(R.string.unlink_google_account))
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onBackupToGoogle,
                                    enabled = !isCloudBusy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp),
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    if (isCloudBusy) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.CloudUpload,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.backup_to_google),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                OutlinedButton(
                                    onClick = onRestoreFromGoogle,
                                    enabled = !isCloudBusy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp),
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CloudDownload,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.restore_from_google),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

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
                .padding(horizontal = 20.dp, vertical = 18.dp),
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
                if (summary.lastFeedTime != null && summary.lastFeedSide != null) {
                    Text(
                        text = formatTimeAgo(summary.lastFeedTime),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SideBadge(side = summary.lastFeedSide)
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
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = containerColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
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
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor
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
private fun SquareActionCard(
    modifier: Modifier = Modifier,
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
        modifier = modifier.height(132.dp),
        shape = MaterialTheme.shapes.large,
        color = containerColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(iconBackgroundColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor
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
                onRecordSleeping = {},
                onCaptureMilestone = {}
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
                onRecordSleeping = {},
                onCaptureMilestone = {}
            )
        }
    }
}
