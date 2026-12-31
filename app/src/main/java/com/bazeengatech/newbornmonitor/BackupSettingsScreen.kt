package com.bazeengatech.newbornmonitor

import android.app.Activity
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.platform.LocalContext
import com.bazeengatech.newbornmonitor.ui.components.NurseryCard
import com.bazeengatech.newbornmonitor.ui.components.NurseryTopAppBar
import com.bazeengatech.newbornmonitor.ui.theme.NewbornMonitorTheme
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.launch

@Serializable
data class BackupSettingsScreenRoute(val babyID: Int = 0)

@Composable
fun BackupSettingsScreen(
    modifier: Modifier = Modifier,
    currentBabyId: Int = 0,
    navigateBack: () -> Unit = {},
    onRestoreResolved: (Int?) -> Unit = {},
    viewModel: BackupSettingsViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val backupState by viewModel.backupState.collectAsState()
    val googleDriveState by viewModel.googleDriveState.collectAsState()
    val cloudSyncSettings by viewModel.cloudSyncSettings.collectAsState()
    val cloudConflicts by viewModel.cloudConflicts.collectAsState()
    val cloudFamilies by viewModel.cloudFamilies.collectAsState()
    val familyInvitations by viewModel.familyInvitations.collectAsState()
    val childShareRequests by viewModel.childShareRequests.collectAsState()
    val backupScheduleState by viewModel.backupScheduleState.collectAsState()
    val isCloudBusy by viewModel.isCloudBusy.collectAsState()
    val driveAuthRequest by viewModel.driveAuthRequest.collectAsState()
    val context = LocalContext.current
    val reminderScope = rememberCoroutineScope()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshBackupStatus()
        viewModel.refreshCloudSyncSettings()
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
            viewModel.restoreDatabase(it, currentBabyId) { resolvedId ->
                if (resolvedId != currentBabyId) {
                    onRestoreResolved(resolvedId)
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
    val cloudLinkSentMsg = stringResource(R.string.backend_sync_link_sent)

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
            is BackupState.CloudMagicLinkSent -> {
                snackbarHostState.showSnackbar(String.format(cloudLinkSentMsg, state.email))
                viewModel.resetBackupState()
            }
            is BackupState.CloudNotice -> {
                snackbarHostState.showSnackbar(state.message)
                viewModel.resetBackupState()
            }
            is BackupState.CloudError -> {
                snackbarHostState.showSnackbar(state.message)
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
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            NurseryTopAppBar(
                title = stringResource(R.string.backup_settings_title),
                onNavigateBack = navigateBack
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        BackupSettingsContent(
            modifier = Modifier.padding(innerPadding),
            googleDriveState = googleDriveState,
            cloudSyncSettings = cloudSyncSettings,
            cloudFamilies = cloudFamilies,
            familyInvitations = familyInvitations,
            childShareRequests = childShareRequests,
            onSetCloudSyncEnabled = viewModel::setCloudSyncEnabled,
            onCloudSignOut = viewModel::signOutOfCloudSync,
            onSendCloudMagicLink = viewModel::sendCloudMagicLink,
            onSelectCloudFamily = viewModel::selectCloudFamily,
            onCreateCloudFamily = viewModel::createCloudFamily,
            onInviteCloudFamilyMember = viewModel::inviteCloudFamilyMember,
            onAcceptCloudFamilyInvitation = viewModel::acceptCloudFamilyInvitation,
            onDeclineCloudFamilyInvitation = viewModel::declineCloudFamilyInvitation,
            onRequestCloudChildShare = viewModel::requestCloudChildShare,
            onApproveCloudChildShare = viewModel::approveCloudChildShare,
            onDeclineCloudChildShare = viewModel::declineCloudChildShare,
            cloudConflicts = cloudConflicts,
            onLoadCloudConflicts = viewModel::refreshCloudConflicts,
            onResolveCloudConflict = viewModel::resolveCloudConflict,
            backupScheduleState = backupScheduleState,
            reminderBabyId = currentBabyId,
            onReminderSettingsChanged = {
                reminderScope.launch { ActivityReminderScheduler.refreshForBaby(context, currentBabyId) }
            },
            isCloudBusy = isCloudBusy,
            onLocalBackup = {
                val fileName = "newborn_backup_${LocalDate.now()}.db"
                backupLauncher.launch(fileName)
            },
            onLocalRestore = {
                restoreLauncher.launch(arrayOf("application/octet-stream", "*/*"))
            },
            onConnectGoogleDrive = { viewModel.connectGoogleDrive() },
            onDisconnectGoogleDrive = { viewModel.disconnectGoogleDrive() },
            onBackupToGoogle = { viewModel.backupToGoogleDrive() },
            onRestoreFromGoogle = {
                viewModel.restoreFromGoogleDrive(currentBabyId) { resolvedId ->
                    if (resolvedId != currentBabyId) {
                        onRestoreResolved(resolvedId)
                    }
                }
            },
            onSetAutoBackupFrequency = { viewModel.setAutoBackupFrequency(it) },
            onSetAutoBackupWifiOnly = { viewModel.setAutoBackupWifiOnly(it) }
        )
    }
}

@Composable
fun BackupSettingsContent(
    modifier: Modifier = Modifier,
    googleDriveState: GoogleDriveAccountState = GoogleDriveAccountState(),
    cloudSyncSettings: CloudSyncSettings = CloudSyncSettings(),
    cloudFamilies: List<CloudFamily> = emptyList(),
    familyInvitations: List<CloudFamilyInvitation> = emptyList(),
    childShareRequests: List<CloudChildShareRequest> = emptyList(),
    onSetCloudSyncEnabled: (Boolean) -> Unit = {},
    onCloudSignOut: () -> Unit = {},
    onSendCloudMagicLink: (String) -> Unit = {},
    onSelectCloudFamily: (String) -> Unit = {},
    onCreateCloudFamily: (String) -> Unit = {},
    onInviteCloudFamilyMember: (String) -> Unit = {},
    onAcceptCloudFamilyInvitation: (String) -> Unit = {},
    onDeclineCloudFamilyInvitation: (String) -> Unit = {},
    onRequestCloudChildShare: (String, String) -> Unit = { _, _ -> },
    onApproveCloudChildShare: (CloudChildShareRequest) -> Unit = {},
    onDeclineCloudChildShare: (String) -> Unit = {},
    cloudConflicts: List<CloudConflictItem> = emptyList(),
    onLoadCloudConflicts: () -> Unit = {},
    onResolveCloudConflict: (String, String) -> Unit = { _, _ -> },
    backupScheduleState: BackupScheduleState = BackupScheduleState(),
    reminderBabyId: Int = 0,
    onReminderSettingsChanged: () -> Unit = {},
    isCloudBusy: Boolean = false,
    onLocalBackup: () -> Unit = {},
    onLocalRestore: () -> Unit = {},
    onConnectGoogleDrive: () -> Unit = {},
    onDisconnectGoogleDrive: () -> Unit = {},
    onBackupToGoogle: () -> Unit = {},
    onRestoreFromGoogle: () -> Unit = {},
    onSetAutoBackupFrequency: (BackupFrequency) -> Unit = {},
    onSetAutoBackupWifiOnly: (Boolean) -> Unit = {}
) {
    var cloudEmail by remember { mutableStateOf("") }
    var newFamilyName by remember { mutableStateOf("") }
    var inviteEmail by remember { mutableStateOf("") }
    var creatorEmail by remember { mutableStateOf("") }
    var requestedChildName by remember { mutableStateOf("") }
    var showingConflicts by remember { mutableStateOf(false) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = stringResource(R.string.backup_settings_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        ActivityRemindersSettingsCard(
            babyId = reminderBabyId,
            onSettingsChanged = onReminderSettingsChanged
        )

        // Local Phone Storage Backup & Restore
        NurseryCard(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.home_data_section),
                    style = MaterialTheme.typography.titleMedium,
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
                        onClick = onLocalBackup,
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
                        onClick = onLocalRestore,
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
        }

        NurseryCard(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.backend_sync_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        text = if (cloudSyncSettings.email.isNullOrBlank()) stringResource(R.string.backend_sync_subtitle) else stringResource(R.string.backend_sync_connected, cloudSyncSettings.email!!),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (cloudSyncSettings.email != null) {
                        TextButton(onClick = onCloudSignOut) { Text(stringResource(R.string.backend_sync_sign_out)) }
                        TextButton(onClick = { showingConflicts = true; onLoadCloudConflicts() }) {
                            Text(stringResource(R.string.backend_sync_review_conflicts, cloudConflicts.size))
                        }
                    } else {
                        OutlinedTextField(
                            value = cloudEmail,
                            onValueChange = { cloudEmail = it },
                            label = { Text(stringResource(R.string.backend_sync_email_label)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(
                            onClick = { onSendCloudMagicLink(cloudEmail) },
                            enabled = cloudEmail.contains('@'),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(stringResource(R.string.backend_sync_send_link)) }
                    }
                }
                Switch(
                    checked = cloudSyncSettings.enabled && cloudSyncSettings.accessToken != null,
                    enabled = cloudSyncSettings.accessToken != null,
                    onCheckedChange = onSetCloudSyncEnabled
                )
            }
        }

        if (cloudSyncSettings.accessToken != null) {
            NurseryCard(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Family accounts", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text("Choose which family space this phone syncs with. Child activity stays separate between families.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    cloudFamilies.forEach { family ->
                        OutlinedButton(
                            onClick = { onSelectCloudFamily(family.id) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isCloudBusy
                        ) {
                            val selected = family.id == cloudSyncSettings.selectedFamilyId
                            Text(if (selected) "✓ ${family.name} · ${family.role}" else "${family.name} · ${family.role}")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = newFamilyName, onValueChange = { newFamilyName = it }, label = { Text("New family name") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedButton(enabled = newFamilyName.isNotBlank() && !isCloudBusy, onClick = { onCreateCloudFamily(newFamilyName); newFamilyName = "" }) { Text("Create") }
                    }
                    val selectedFamily = cloudFamilies.firstOrNull { it.id == cloudSyncSettings.selectedFamilyId }
                    if (selectedFamily?.role == "admin") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = inviteEmail, onValueChange = { inviteEmail = it }, label = { Text("Invite by email") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedButton(enabled = inviteEmail.contains('@') && !isCloudBusy, onClick = { onInviteCloudFamilyMember(inviteEmail); inviteEmail = "" }) { Text("Invite") }
                        }
                    }

                    familyInvitations.forEach { invitation ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Invitation: ${invitation.familyName}", style = MaterialTheme.typography.bodySmall)
                            Row {
                                TextButton(enabled = !isCloudBusy, onClick = { onAcceptCloudFamilyInvitation(invitation.id) }) { Text("Accept") }
                                TextButton(enabled = !isCloudBusy, onClick = { onDeclineCloudFamilyInvitation(invitation.id) }) { Text("Decline") }
                            }
                        }
                    }

                    if (selectedFamily != null) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        Text("Request a child", style = MaterialTheme.typography.titleSmall)
                        OutlinedTextField(value = creatorEmail, onValueChange = { creatorEmail = it }, label = { Text("Child creator’s email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = requestedChildName, onValueChange = { requestedChildName = it }, label = { Text("Child name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedButton(enabled = creatorEmail.contains('@') && requestedChildName.isNotBlank() && !isCloudBusy, onClick = { onRequestCloudChildShare(creatorEmail, requestedChildName); creatorEmail = ""; requestedChildName = "" }, modifier = Modifier.fillMaxWidth()) { Text("Request sharing") }
                    }

                    if (childShareRequests.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        Text("Child sharing requests", style = MaterialTheme.typography.titleSmall)
                        childShareRequests.forEach { request ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${request.requesterEmail} requested ${request.childName} for ${request.familyName}.", style = MaterialTheme.typography.bodySmall)
                                Row {
                                    TextButton(enabled = !isCloudBusy, onClick = { onApproveCloudChildShare(request) }) { Text("Approve") }
                                    TextButton(enabled = !isCloudBusy, onClick = { onDeclineCloudChildShare(request.id) }) { Text("Decline") }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Google Drive Cloud Backup & Automatic Schedule
        NurseryCard(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.google_account_section),
                    style = MaterialTheme.typography.titleMedium,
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
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (!googleDriveState.email.isNullOrBlank()) {
                                        stringResource(
                                            R.string.google_account_linked,
                                            googleDriveState.email
                                        )
                                    } else {
                                        stringResource(R.string.google_account_linked_generic)
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val formattedLastBackup =
                                    remember(googleDriveState.lastBackupTimeIso) {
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
                                        text = stringResource(
                                            R.string.google_drive_last_backup,
                                            formattedLastBackup
                                        ),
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

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        )

                        AutoBackupScheduleControls(
                            state = backupScheduleState,
                            enabled = !isCloudBusy,
                            onFrequencySelected = onSetAutoBackupFrequency,
                            onWifiOnlyChanged = onSetAutoBackupWifiOnly
                        )
                    }
                }
            }
        }

        val conflict = cloudConflicts.firstOrNull()
        if (showingConflicts && conflict != null) {
            AlertDialog(
                onDismissRequest = { showingConflicts = false },
                title = { Text(stringResource(R.string.backend_sync_conflict_title, conflict.kind)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(stringResource(R.string.backend_sync_current_version, conflict.currentText))
                        Text(stringResource(R.string.backend_sync_incoming_version, conflict.incomingText))
                    }
                },
                confirmButton = {
                    TextButton(onClick = { onResolveCloudConflict(conflict.id, "incoming") }) {
                        Text(stringResource(R.string.backend_sync_keep_incoming))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { onResolveCloudConflict(conflict.id, "current") }) {
                        Text(stringResource(R.string.backend_sync_keep_current))
                    }
                }
            )
        } else if (showingConflicts && cloudConflicts.isEmpty()) {
            AlertDialog(
                onDismissRequest = { showingConflicts = false },
                title = { Text(stringResource(R.string.backend_sync_no_conflicts)) },
                confirmButton = { TextButton(onClick = { showingConflicts = false }) { Text("OK") } }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AutoBackupScheduleControls(
    state: BackupScheduleState,
    enabled: Boolean,
    onFrequencySelected: (BackupFrequency) -> Unit,
    onWifiOnlyChanged: (Boolean) -> Unit
) {
    val options = listOf(
        BackupFrequency.OFF to stringResource(R.string.auto_backup_off),
        BackupFrequency.ONCE_DAILY to stringResource(R.string.auto_backup_daily),
        BackupFrequency.TWICE_DAILY to stringResource(R.string.auto_backup_twice_daily)
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.auto_backup_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, (frequency, label) ->
                SegmentedButton(
                    selected = state.frequency == frequency,
                    onClick = { onFrequencySelected(frequency) },
                    enabled = enabled,
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = options.size
                    ),
                    label = {
                        Text(
                            text = label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }

        if (state.frequency != BackupFrequency.OFF) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.auto_backup_wifi_only),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Switch(
                    checked = state.wifiOnly,
                    onCheckedChange = onWifiOnlyChanged,
                    enabled = enabled
                )
            }
        }

        val hintRes = when (state.frequency) {
            BackupFrequency.OFF -> R.string.auto_backup_hint_off
            BackupFrequency.ONCE_DAILY -> if (state.wifiOnly) {
                R.string.auto_backup_hint_daily_wifi
            } else {
                R.string.auto_backup_hint_daily_any
            }
            BackupFrequency.TWICE_DAILY -> if (state.wifiOnly) {
                R.string.auto_backup_hint_twice_wifi
            } else {
                R.string.auto_backup_hint_twice_any
            }
        }
        Text(
            text = stringResource(hintRes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        when (state.lastAutoBackupStatus) {
            AutoBackupStatus.NEEDS_REAUTH -> {
                Text(
                    text = stringResource(R.string.auto_backup_needs_reauth),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            AutoBackupStatus.FAILED -> {
                val errorText = state.lastAutoBackupError.orEmpty().ifBlank { "Unknown error" }
                Text(
                    text = stringResource(R.string.auto_backup_last_failed, errorText),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            AutoBackupStatus.NONE, AutoBackupStatus.SUCCESS -> Unit
        }
    }
}

@Composable
private fun ActivityRemindersSettingsCard(
    babyId: Int,
    onSettingsChanged: () -> Unit
) {
    val context = LocalContext.current
    var settings by remember(babyId) {
        mutableStateOf(ActivityReminderType.entries.associateWith { ActivityReminderPreferences.get(context, babyId, it) })
    }
    var intervalFor by remember { mutableStateOf<ActivityReminderType?>(null) }
    var pendingEnable by remember { mutableStateOf<ActivityReminderType?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val type = pendingEnable
        pendingEnable = null
        if (granted && type != null) {
            val setting = settings.getValue(type).copy(enabled = true)
            ActivityReminderPreferences.set(context, babyId, type, setting)
            settings = settings + (type to setting)
            onSettingsChanged()
        }
    }

    fun save(type: ActivityReminderType, setting: ActivityReminderSetting) {
        ActivityReminderPreferences.set(context, babyId, type, setting)
        settings = settings + (type to setting)
        onSettingsChanged()
    }

    NurseryCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(stringResource(R.string.reminder_settings_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.reminder_settings_description),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ActivityReminderType.entries.forEach { type ->
                val setting = settings.getValue(type)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            stringResource(
                                when (type) {
                                    ActivityReminderType.FEED -> R.string.reminder_feed_label
                                    ActivityReminderType.SLEEP -> R.string.reminder_sleep_label
                                    ActivityReminderType.DIAPER -> R.string.reminder_diaper_label
                                }
                            ),
                            style = MaterialTheme.typography.bodyLarge
                        )
                        TextButton(onClick = { intervalFor = type }, enabled = setting.enabled) {
                            Text(
                                if (setting.intervalHours == 1) {
                                    stringResource(R.string.reminder_interval_button_one)
                                } else {
                                    stringResource(R.string.reminder_interval_button, setting.intervalHours)
                                }
                            )
                        }
                    }
                    Switch(
                        checked = setting.enabled,
                        onCheckedChange = { enabled ->
                            if (!enabled) {
                                save(type, setting.copy(enabled = false))
                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            ) {
                                pendingEnable = type
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                save(type, setting.copy(enabled = true))
                            }
                        }
                    )
                }
            }
        }
    }

    intervalFor?.let { type ->
        val current = settings.getValue(type)
        AlertDialog(
            onDismissRequest = { intervalFor = null },
            title = { Text(stringResource(R.string.reminder_interval_title)) },
            text = {
                Column {
                    listOf(1, 2, 3, 4, 6, 8, 12, 24).forEach { hours ->
                        TextButton(
                            onClick = {
                                save(type, current.copy(intervalHours = hours))
                                intervalFor = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.reminder_interval_option, hours))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { intervalFor = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Preview(name = "Backup & Cloud (Day)", showSystemUi = true)
@Composable
private fun BackupSettingsLightPreview() {
    NewbornMonitorTheme(darkTheme = false) {
        Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
            BackupSettingsContent(
                modifier = Modifier.padding(padding),
                googleDriveState = GoogleDriveAccountState(
                    isConnected = true,
                    email = "mama@gmail.com",
                    lastBackupTimeIso = "2026-12-27T19:00:00Z"
                ),
                backupScheduleState = BackupScheduleState(
                    frequency = BackupFrequency.ONCE_DAILY,
                    wifiOnly = true
                )
            )
        }
    }
}

@Preview(name = "Backup & Cloud (3 AM Night)", showSystemUi = true)
@Composable
private fun BackupSettingsDarkPreview() {
    NewbornMonitorTheme(darkTheme = true) {
        Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
            BackupSettingsContent(
                modifier = Modifier.padding(padding),
                googleDriveState = GoogleDriveAccountState(
                    isConnected = true,
                    email = "mama@gmail.com"
                ),
                backupScheduleState = BackupScheduleState(
                    frequency = BackupFrequency.TWICE_DAILY,
                    wifiOnly = false,
                    lastAutoBackupStatus = AutoBackupStatus.NEEDS_REAUTH
                )
            )
        }
    }
}
