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

sealed interface BackupState {
    object Idle : BackupState
    object Success : BackupState
    object RestoreSuccess : BackupState
    data class GoogleConnected(val email: String?) : BackupState
    object GoogleBackupSuccess : BackupState
    object GoogleRestoreSuccess : BackupState
    data class GoogleError(val message: String) : BackupState
    data class Error(val message: String) : BackupState
}

enum class PendingDriveAction {
    CONNECT,
    BACKUP,
    RESTORE
}

class BackupSettingsViewModel(
    application: Application,
    private val babyRepository: BabyRepository
) : AndroidViewModel(application) {

    private val backupManager = DatabaseBackupManager(application)
    private val googleAccountManager: GoogleAccountManager =
        (application as? NewBornMonitorApplication)?.container?.googleAccountManager
            ?: GoogleAccountManager(application)

    val googleDriveState: StateFlow<GoogleDriveAccountState> = googleAccountManager.accountState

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
