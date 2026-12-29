package com.bazeengatech.newbornmonitor

import android.app.Activity
import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONObject

sealed interface BackupState {
    object Idle : BackupState
    object Success : BackupState
    object RestoreSuccess : BackupState
    data class GoogleConnected(val email: String?) : BackupState
    object GoogleBackupSuccess : BackupState
    object GoogleRestoreSuccess : BackupState
    data class CloudMagicLinkSent(val email: String) : BackupState
    data class CloudNotice(val message: String) : BackupState
    data class CloudError(val message: String) : BackupState
    data class GoogleError(val message: String) : BackupState
    data class Error(val message: String) : BackupState
}

enum class PendingDriveAction {
    CONNECT,
    BACKUP,
    RESTORE
}

data class CloudConflictItem(
    val id: String,
    val kind: String,
    val externalId: String?,
    val currentText: String,
    val incomingText: String
)

class BackupSettingsViewModel(
    application: Application,
    private val babyRepository: BabyRepository
) : AndroidViewModel(application) {

    private val backupManager = DatabaseBackupManager(application)
    private val googleAccountManager: GoogleAccountManager =
        (application as? NewBornMonitorApplication)?.container?.googleAccountManager
            ?: GoogleAccountManager(application)

    val googleDriveState: StateFlow<GoogleDriveAccountState> = googleAccountManager.accountState

    private val _cloudSyncSettings = MutableStateFlow(CloudSyncPreferences.get(application))
    val cloudSyncSettings: StateFlow<CloudSyncSettings> = _cloudSyncSettings.asStateFlow()
    private val _cloudConflicts = MutableStateFlow<List<CloudConflictItem>>(emptyList())
    val cloudConflicts: StateFlow<List<CloudConflictItem>> = _cloudConflicts.asStateFlow()
    private val _cloudFamilies = MutableStateFlow<List<CloudFamily>>(emptyList())
    val cloudFamilies: StateFlow<List<CloudFamily>> = _cloudFamilies.asStateFlow()
    private val _familyInvitations = MutableStateFlow<List<CloudFamilyInvitation>>(emptyList())
    val familyInvitations: StateFlow<List<CloudFamilyInvitation>> = _familyInvitations.asStateFlow()
    private val _childShareRequests = MutableStateFlow<List<CloudChildShareRequest>>(emptyList())
    val childShareRequests: StateFlow<List<CloudChildShareRequest>> = _childShareRequests.asStateFlow()

    fun refreshCloudConflicts() {
        viewModelScope.launch {
            val settings = _cloudSyncSettings.value
            val token = settings.accessToken ?: return@launch
            runCatching { CloudSyncApi(settings.apiBaseUrl).conflicts(token) }
                .onSuccess { rows ->
                    _cloudConflicts.value = (0 until rows.length()).map { index ->
                        val row = rows.getJSONObject(index)
                        CloudConflictItem(row.getString("id"), row.optString("kind", "activity"), row.optString("externalId").ifBlank { null }, conflictDescription(row.optJSONObject("current")), conflictDescription(row.optJSONObject("incoming")))
                    }
                }
                .onFailure { _backupState.value = BackupState.CloudError(it.message ?: "Could not load conflicts") }
        }
    }

    fun resolveCloudConflict(id: String, choice: String) {
        viewModelScope.launch {
            val settings = _cloudSyncSettings.value
            val token = settings.accessToken ?: return@launch
            val conflict = _cloudConflicts.value.firstOrNull { it.id == id }
            runCatching { CloudSyncApi(settings.apiBaseUrl).resolveConflict(token, id, choice) }
                .onSuccess { response ->
                    conflict?.externalId?.let { externalId ->
                        if (choice == "current") CloudSyncPreferences.skipNextPush(getApplication(), externalId)
                        else {
                            val record = JSONObject()
                            response.keys().asSequence().filterNot { it in setOf("id", "babyId", "version", "updatedAt", "externalId") }.forEach { key -> record.put(key, response.get(key)) }
                            val previous = CloudSyncPreferences.recordState(getApplication(), externalId)
                            CloudSyncPreferences.saveRecordState(getApplication(), externalId, CloudRecordSyncState(
                                response.optInt("version", 1), record.toString(), record.toString(),
                                previous?.localBabyId ?: 0, previous?.kind ?: "", previous?.localId ?: 0
                            ))
                        }
                    }
                    refreshCloudConflicts()
                    BackendSyncScheduler.enqueue(getApplication())
                }
                .onFailure { _backupState.value = BackupState.CloudError(it.message ?: "Could not resolve conflict") }
        }
    }

    private fun conflictDescription(value: JSONObject?): String {
        if (value == null) return "Unavailable version"
        if (value.optBoolean("deleted")) return "This version deletes the record."
        val record = value.optJSONObject("record") ?: return "Record data unavailable"
        return listOf("title", "side", "kind", "startTime", "recordedAt", "description")
            .mapNotNull { key -> record.optString(key).takeIf(String::isNotBlank) }
            .joinToString(" · ").ifBlank { "Updated record" }
    }

    fun sendCloudMagicLink(email: String) {
        viewModelScope.launch {
            runCatching { CloudSyncApi(_cloudSyncSettings.value.apiBaseUrl).sendMagicLink(email.trim()) }
                .onSuccess { _backupState.value = BackupState.CloudMagicLinkSent(email.trim()) }
                .onFailure { _backupState.value = BackupState.CloudError(it.message ?: "Could not send sign-in link") }
        }
    }

    fun setCloudSyncEnabled(enabled: Boolean) {
        CloudSyncPreferences.setEnabled(getApplication(), enabled)
        _cloudSyncSettings.value = CloudSyncPreferences.get(getApplication())
        if (enabled && _cloudSyncSettings.value.accessToken != null) {
            BackendSyncScheduler.enqueue(getApplication())
        } else {
            BackendSyncScheduler.cancel(getApplication())
        }
    }

    fun signOutOfCloudSync() {
        viewModelScope.launch {
            val settings = _cloudSyncSettings.value
            runCatching {
                settings.accessToken?.let { CloudSyncApi(settings.apiBaseUrl).signOut(it) }
            }
            CloudSyncPreferences.clearSession(getApplication())
            _cloudSyncSettings.value = CloudSyncPreferences.get(getApplication())
            BackendSyncScheduler.cancel(getApplication())
        }
    }

    fun refreshCloudSyncSettings() {
        _cloudSyncSettings.value = CloudSyncPreferences.get(getApplication())
        refreshFamilySettings()
    }

    fun refreshFamilySettings() {
        viewModelScope.launch {
            val settings = _cloudSyncSettings.value
            val token = settings.accessToken ?: return@launch
            runCatching {
                val api = CloudSyncApi(settings.apiBaseUrl)
                val families = api.families(token)
                val selected = families.firstOrNull { it.id == settings.selectedFamilyId }
                    ?: families.firstOrNull { it.isDefault }
                    ?: families.firstOrNull()
                if (selected?.id != settings.selectedFamilyId) {
                    CloudSyncPreferences.setSelectedFamilyId(getApplication(), selected?.id)
                    _cloudSyncSettings.value = CloudSyncPreferences.get(getApplication())
                }
                val invitations = api.familyInvitations(token)
                val requests = api.childShareInbox(token)
                Triple(families, invitations, requests)
            }.onSuccess { familyData ->
                _cloudFamilies.value = familyData.first
                _familyInvitations.value = familyData.second
                _childShareRequests.value = familyData.third
            }.onFailure { _backupState.value = BackupState.CloudError(it.message ?: "Could not load family settings") }
        }
    }

    fun selectCloudFamily(familyId: String) {
        CloudSyncPreferences.setSelectedFamilyId(getApplication(), familyId)
        _cloudSyncSettings.value = CloudSyncPreferences.get(getApplication())
        if (_cloudSyncSettings.value.enabled) BackendSyncScheduler.enqueue(getApplication())
    }

    fun createCloudFamily(name: String) {
        runFamilyAction("Family created.") { api, token ->
            val created = api.createFamily(token, name.trim())
            selectCloudFamily(created.getString("id"))
        }
    }

    fun inviteCloudFamilyMember(email: String) {
        val familyId = _cloudSyncSettings.value.selectedFamilyId ?: return
        runFamilyAction("Invitation sent.") { api, token -> api.inviteFamilyMember(token, familyId, email.trim()) }
    }

    fun acceptCloudFamilyInvitation(invitationId: String) {
        runFamilyAction("Family invitation accepted.") { api, token ->
            val family = api.acceptFamilyInvitation(token, invitationId)
            selectCloudFamily(family.getString("id"))
        }
    }

    fun declineCloudFamilyInvitation(invitationId: String) {
        runFamilyAction("Family invitation declined.") { api, token -> api.declineFamilyInvitation(token, invitationId) }
    }

    fun requestCloudChildShare(creatorEmail: String, childName: String) {
        val familyId = _cloudSyncSettings.value.selectedFamilyId ?: return
        runFamilyAction("Sharing request submitted.") { api, token ->
            api.requestChildShare(token, familyId, creatorEmail.trim(), childName.trim())
        }
    }

    fun approveCloudChildShare(request: CloudChildShareRequest) {
        runFamilyAction("Child shared with the family.") { api, token ->
            val localBaby = babyRepository.getAllBabiesStream().first().firstOrNull {
                it.name.trim().equals(request.childName.trim(), ignoreCase = true)
            } ?: throw IllegalStateException("No local child matches this sharing request.")
            val externalId = CloudSyncPreferences.babyExternalId(getApplication(), localBaby.id)
            val beforePush = api.pull(token).optJSONArray("babies")?.let { rows ->
                (0 until rows.length()).map { rows.getJSONObject(it) }.firstOrNull { it.optString("externalId") == externalId }
            }
            if (beforePush != null && !beforePush.isNull("familyId")) {
                throw IllegalStateException("This child already belongs to a family.")
            }
            api.ensureBabyProfile(token, externalId, localBaby.name)
            CloudSyncPreferences.saveBabyExternalId(getApplication(), localBaby.id, externalId)
            val remoteBaby = api.pull(token).optJSONArray("babies")?.let { rows ->
                (0 until rows.length()).map { rows.getJSONObject(it) }.firstOrNull { it.optString("externalId") == externalId }
            } ?: throw IllegalStateException("Could not find the child in cloud sync.")
            if (!remoteBaby.isNull("familyId")) throw IllegalStateException("This child already belongs to a family.")
            api.approveChildShare(token, request.id, remoteBaby.getString("id"))
        }
    }

    fun declineCloudChildShare(requestId: String) {
        runFamilyAction("Sharing request declined.") { api, token -> api.declineChildShare(token, requestId) }
    }

    private fun runFamilyAction(successMessage: String, action: suspend (CloudSyncApi, String) -> Unit) {
        viewModelScope.launch {
            val settings = _cloudSyncSettings.value
            val token = settings.accessToken ?: return@launch
            _isCloudBusy.value = true
            runCatching { action(CloudSyncApi(settings.apiBaseUrl), token) }
                .onSuccess {
                    _backupState.value = BackupState.CloudNotice(successMessage)
                    refreshFamilySettings()
                }
                .onFailure { _backupState.value = BackupState.CloudError(it.message ?: "Family update failed") }
            _isCloudBusy.value = false
        }
    }

    private val _backupScheduleState =
        MutableStateFlow(BackupSchedulePreferences.getState(application))
    val backupScheduleState: StateFlow<BackupScheduleState> = _backupScheduleState.asStateFlow()

    private val _isCloudBusy = MutableStateFlow(false)
    val isCloudBusy: StateFlow<Boolean> = _isCloudBusy.asStateFlow()

    private val _driveAuthRequest = MutableStateFlow<PendingIntent?>(null)
    val driveAuthRequest: StateFlow<PendingIntent?> = _driveAuthRequest.asStateFlow()

    private val _backupState = MutableStateFlow<BackupState>(BackupState.Idle)
    val backupState: StateFlow<BackupState> = _backupState.asStateFlow()

    private var pendingDriveAction: PendingDriveAction? = null
    private var pendingRestoreBabyId: Int = 0
    private var pendingRestoreCallback: ((Int?) -> Unit)? = null

    fun backupDatabase(uri: Uri) {
        viewModelScope.launch {
            val result = backupManager.backup(uri)
            if (result.isSuccess) {
                _backupState.value = BackupState.Success
            } else {
                _backupState.value = BackupState.Error(
                    result.exceptionOrNull()?.message ?: "Backup failed"
                )
            }
        }
    }

    fun restoreDatabase(uri: Uri, currentBabyId: Int, onResolvedBaby: (Int?) -> Unit) {
        viewModelScope.launch {
            val result = backupManager.restore(uri)
            if (result.isSuccess) {
                _backupState.value = BackupState.RestoreSuccess
                val restoredBabies = babyRepository.getAllBabiesStream().first()
                val restoredBaby = resolveActiveBaby(restoredBabies, currentBabyId)
                onResolvedBaby(restoredBaby?.id)
            } else {
                _backupState.value = BackupState.Error(
                    result.exceptionOrNull()?.message ?: "Restore failed"
                )
            }
        }
    }

    fun connectGoogleDrive() {
        if (_isCloudBusy.value) return
        viewModelScope.launch {
            _isCloudBusy.value = true
            try {
                when (val auth = googleAccountManager.authorizeDrive()) {
                    is DriveAuthorizationResult.Authorized -> {
                        finishDriveConnection(auth.accessToken)
                    }
                    is DriveAuthorizationResult.NeedsResolution -> {
                        pendingDriveAction = PendingDriveAction.CONNECT
                        _driveAuthRequest.value = auth.pendingIntent
                    }
                    is DriveAuthorizationResult.Failure -> {
                        _backupState.value = BackupState.GoogleError(auth.message)
                    }
                }
            } finally {
                _isCloudBusy.value = false
            }
        }
    }

    fun disconnectGoogleDrive() {
        if (_isCloudBusy.value) return
        viewModelScope.launch {
            _isCloudBusy.value = true
            try {
                googleAccountManager.disconnect()
                refreshBackupStatus()
            } finally {
                _isCloudBusy.value = false
            }
        }
    }

    fun setAutoBackupFrequency(frequency: BackupFrequency) {
        val context = getApplication<Application>()
        val current = _backupScheduleState.value
        BackupSchedulePreferences.setFrequency(context, frequency)
        val shouldTriggerInitial =
            frequency != BackupFrequency.OFF &&
                googleDriveState.value.isConnected &&
                googleDriveState.value.lastBackupTimeIso == null
        PeriodicDriveBackupScheduler.applySchedule(
            context = context,
            frequency = frequency,
            wifiOnly = current.wifiOnly,
            triggerImmediateIfNeverBackedUp = shouldTriggerInitial
        )
        _backupScheduleState.value = BackupSchedulePreferences.getState(context)
    }

    fun setAutoBackupWifiOnly(wifiOnly: Boolean) {
        val context = getApplication<Application>()
        val current = _backupScheduleState.value
        BackupSchedulePreferences.setWifiOnly(context, wifiOnly)
        if (current.frequency != BackupFrequency.OFF) {
            PeriodicDriveBackupScheduler.applySchedule(
                context = context,
                frequency = current.frequency,
                wifiOnly = wifiOnly,
                triggerImmediateIfNeverBackedUp = false
            )
        }
        _backupScheduleState.value = BackupSchedulePreferences.getState(context)
    }

    fun refreshBackupStatus() {
        val context = getApplication<Application>()
        googleAccountManager.refreshAccountState()
        _backupScheduleState.value = BackupSchedulePreferences.getState(context)
    }

    fun backupToGoogleDrive() {
        if (_isCloudBusy.value) return
        viewModelScope.launch {
            _isCloudBusy.value = true
            try {
                handleDriveBackupResult(googleAccountManager.backupToGoogleDrive())
            } finally {
                _isCloudBusy.value = false
            }
        }
    }

    fun restoreFromGoogleDrive(currentBabyId: Int, onResolvedBaby: (Int?) -> Unit) {
        if (_isCloudBusy.value) return
        viewModelScope.launch {
            _isCloudBusy.value = true
            try {
                pendingRestoreBabyId = currentBabyId
                pendingRestoreCallback = onResolvedBaby
                handleDriveRestoreResult(
                    result = googleAccountManager.restoreFromGoogleDrive(),
                    currentBabyId = currentBabyId,
                    onResolvedBaby = onResolvedBaby
                )
            } finally {
                _isCloudBusy.value = false
            }
        }
    }

    fun consumeDriveAuthRequest() {
        _driveAuthRequest.value = null
    }

    fun onDriveAuthorizationResult(
        resultCode: Int,
        resultIntent: Intent?,
        cancelledMessage: String
    ) {
        val action = pendingDriveAction ?: return
        val restoreBabyId = pendingRestoreBabyId
        val restoreCallback = pendingRestoreCallback
        pendingDriveAction = null

        val tokenResult = googleAccountManager.extractAccessTokenFromIntent(resultIntent)
        val accessToken = tokenResult.getOrElse { error ->
            pendingRestoreCallback = null
            val message = if (resultCode != Activity.RESULT_OK && error.cause == null) {
                cancelledMessage
            } else {
                error.message ?: cancelledMessage
            }
            _backupState.value = BackupState.GoogleError(message)
            return
        }

        viewModelScope.launch {
            _isCloudBusy.value = true
            try {
                when (action) {
                    PendingDriveAction.CONNECT -> {
                        pendingRestoreCallback = null
                        finishDriveConnection(accessToken)
                    }
                    PendingDriveAction.BACKUP -> {
                        pendingRestoreCallback = null
                        handleDriveBackupResult(
                            googleAccountManager.backupToGoogleDrive(providedToken = accessToken)
                        )
                    }
                    PendingDriveAction.RESTORE -> {
                        handleDriveRestoreResult(
                            result = googleAccountManager.restoreFromGoogleDrive(providedToken = accessToken),
                            currentBabyId = restoreBabyId,
                            onResolvedBaby = restoreCallback ?: {}
                        )
                    }
                }
            } finally {
                _isCloudBusy.value = false
            }
        }
    }

    fun onDriveAuthorizationCancelled(message: String) {
        pendingDriveAction = null
        pendingRestoreCallback = null
        _backupState.value = BackupState.GoogleError(message)
    }

    fun resetBackupState() {
        _backupState.value = BackupState.Idle
    }

    private suspend fun finishDriveConnection(accessToken: String) {
        val result = googleAccountManager.completeConnection(accessToken)
        result.fold(
            onSuccess = { state ->
                refreshBackupStatus()
                _backupState.value = BackupState.GoogleConnected(state.email)
            },
            onFailure = { error ->
                _backupState.value = BackupState.GoogleError(
                    error.message ?: "Failed to connect to Google Drive"
                )
            }
        )
    }

    private fun handleDriveBackupResult(result: DriveOperationResult<DriveFileMetadata>) {
        when (result) {
            is DriveOperationResult.Success -> {
                refreshBackupStatus()
                _backupState.value = BackupState.GoogleBackupSuccess
            }
            is DriveOperationResult.NeedsAuthorization -> {
                pendingDriveAction = PendingDriveAction.BACKUP
                _driveAuthRequest.value = result.pendingIntent
            }
            is DriveOperationResult.Failure -> {
                _backupState.value = BackupState.GoogleError(result.message)
            }
        }
    }

    private suspend fun handleDriveRestoreResult(
        result: DriveOperationResult<DriveFileMetadata>,
        currentBabyId: Int,
        onResolvedBaby: (Int?) -> Unit
    ) {
        when (result) {
            is DriveOperationResult.Success -> {
                pendingRestoreCallback = null
                refreshBackupStatus()
                _backupState.value = BackupState.GoogleRestoreSuccess
                val restoredBabies = babyRepository.getAllBabiesStream().first()
                val restoredBaby = resolveActiveBaby(restoredBabies, currentBabyId)
                onResolvedBaby(restoredBaby?.id)
            }
            is DriveOperationResult.NeedsAuthorization -> {
                pendingDriveAction = PendingDriveAction.RESTORE
                _driveAuthRequest.value = result.pendingIntent
            }
            is DriveOperationResult.Failure -> {
                pendingRestoreCallback = null
                _backupState.value = BackupState.GoogleError(result.message)
            }
        }
    }
}
