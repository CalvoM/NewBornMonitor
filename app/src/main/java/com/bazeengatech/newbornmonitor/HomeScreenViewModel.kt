package com.bazeengatech.newbornmonitor

import android.app.Activity
import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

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

data class HomeSummary(
    val lastFeedTime: LocalDateTime? = null,
    val lastFeedSide: BreastSide? = null,
    val feedsToday: Int = 0,
    val sleepTodayDuration: Duration = Duration.ZERO
) {
    val suggestedNextSide: BreastSide?
        get() = lastFeedSide?.let { if (it == BreastSide.LEFT) BreastSide.RIGHT else BreastSide.LEFT }
}

class HomeScreenViewModel(
    application: Application,
    savedStateHandle: SavedStateHandle,
    private val babyRepository: BabyRepository,
    private val breastFeedingRecordRepository: BreastFeedingRecordRepository,
    private val sleepingRecordRepository: SleepingRecordRepository,
    private val milestoneRecordRepository: MilestoneRecordRepository
) : AndroidViewModel(application) {
    private val babyId: Int = checkNotNull(savedStateHandle["babyID"])

    private val backupManager = DatabaseBackupManager(application)
    private val googleAccountManager = GoogleAccountManager(application)
    val googleDriveState: StateFlow<GoogleDriveAccountState> = googleAccountManager.accountState
    private val _isCloudBusy = MutableStateFlow(false)
    val isCloudBusy: StateFlow<Boolean> = _isCloudBusy.asStateFlow()
    private val _driveAuthRequest = MutableStateFlow<PendingIntent?>(null)
    val driveAuthRequest: StateFlow<PendingIntent?> = _driveAuthRequest.asStateFlow()
    private var pendingDriveAction: PendingDriveAction? = null
    private var pendingRestoreCallback: ((Int?) -> Unit)? = null
    private val _backupState = MutableStateFlow<BackupState>(BackupState.Idle)
    val backupState: StateFlow<BackupState> = _backupState.asStateFlow()
    private val dbGeneration = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val allBabies: StateFlow<List<Baby>> = dbGeneration
        .flatMapLatest { babyRepository.getAllBabiesStream() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val activeBaby: StateFlow<Baby?> = allBabies
        .combine(MutableStateFlow(babyId)) { babies, id ->
            resolveActiveBaby(babies, id)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = null
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val summary: StateFlow<HomeSummary> = dbGeneration.flatMapLatest {
        combine(
            breastFeedingRecordRepository.getBreastFeedingRecordsByBabyIdStream(babyId),
            sleepingRecordRepository.getSleepingRecordsByBabyIdStream(babyId)
        ) { feeds, sleeps ->
            val today = LocalDate.now()
            val latestFeed = feeds.maxByOrNull { it.startTime }
            val feedsToday = feeds.count { it.startTime.toLocalDate() == today }
            val totalSleepTodayMillis = sleeps
                .filter { it.startTime.toLocalDate() == today }
                .sumOf { Duration.between(it.startTime, it.stopTime).toMillis().coerceAtLeast(0L) }
            HomeSummary(
                lastFeedTime = latestFeed?.startTime,
                lastFeedSide = latestFeed?.side,
                feedsToday = feedsToday,
                sleepTodayDuration = Duration.ofMillis(totalSleepTodayMillis)
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = HomeSummary()
    )

    fun addBaby(
        name: String,
        onDuplicate: () -> Unit,
        onCreated: (Int) -> Unit
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            if (hasDuplicateBabyName(allBabies.value, trimmed)) {
                onDuplicate()
                return@launch
            }
            val rowId = babyRepository.addBaby(Baby(name = trimmed))
            if (rowId > 0L) {
                onCreated(rowId.toInt())
            } else {
                onDuplicate()
            }
        }
    }

    fun renameBaby(
        baby: Baby,
        newName: String,
        onDuplicate: () -> Unit,
        onRenamed: () -> Unit
    ) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            if (hasDuplicateBabyName(allBabies.value, trimmed, excludeBabyId = baby.id)) {
                onDuplicate()
                return@launch
            }
            val updated = babyRepository.updateBaby(baby.copy(name = trimmed))
            if (updated > 0) {
                onRenamed()
            } else {
                onDuplicate()
            }
        }
    }

    fun deleteBaby(
        baby: Baby,
        onDeleted: (nextBabyId: Int?) -> Unit
    ) {
        viewModelScope.launch {
            val remaining = allBabies.value.filter { it.id != baby.id }
            breastFeedingRecordRepository.deleteByBabyId(baby.id)
            sleepingRecordRepository.deleteByBabyId(baby.id)
            milestoneRecordRepository.deleteByBabyId(baby.id)
            babyRepository.deleteBaby(baby)
            val nextId = if (baby.id == babyId) {
                remaining.firstOrNull()?.id
            } else {
                babyId
            }
            onDeleted(nextId)
        }
    }

    fun backupDatabase(uri: Uri) {
        viewModelScope.launch {
            val result = backupManager.backup(uri)
            if (result.isSuccess) {
                _backupState.value = BackupState.Success
            } else {
                _backupState.value = BackupState.Error(result.exceptionOrNull()?.message ?: "Backup failed")
            }
        }
    }

    fun restoreDatabase(uri: Uri, onResolvedBaby: (Int?) -> Unit) {
        viewModelScope.launch {
            val result = backupManager.restore(uri)
            if (result.isSuccess) {
                dbGeneration.value += 1
                _backupState.value = BackupState.RestoreSuccess
                val restoredBabies = babyRepository.getAllBabiesStream().first()
                val restoredBaby = resolveActiveBaby(restoredBabies, babyId)
                onResolvedBaby(restoredBaby?.id)
            } else {
                _backupState.value = BackupState.Error(result.exceptionOrNull()?.message ?: "Restore failed")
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
            } finally {
                _isCloudBusy.value = false
            }
        }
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

    fun restoreFromGoogleDrive(onResolvedBaby: (Int?) -> Unit) {
        if (_isCloudBusy.value) return
        viewModelScope.launch {
            _isCloudBusy.value = true
            try {
                pendingRestoreCallback = onResolvedBaby
                handleDriveRestoreResult(
                    googleAccountManager.restoreFromGoogleDrive(),
                    onResolvedBaby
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
        val restoreCallback = pendingRestoreCallback
        pendingDriveAction = null

        val tokenResult = googleAccountManager.extractAccessTokenFromIntent(resultIntent)
        val accessToken = tokenResult.getOrElse { error ->
            pendingRestoreCallback = null
            val message = if (resultCode != Activity.RESULT_OK && error.message.isNullOrBlank()) {
                cancelledMessage
            } else if (resultCode != Activity.RESULT_OK && error.cause == null) {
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
                            googleAccountManager.restoreFromGoogleDrive(providedToken = accessToken),
                            restoreCallback ?: {}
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

    private suspend fun finishDriveConnection(accessToken: String) {
        val result = googleAccountManager.completeConnection(accessToken)
        result.fold(
            onSuccess = { state ->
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
        onResolvedBaby: (Int?) -> Unit
    ) {
        when (result) {
            is DriveOperationResult.Success -> {
                pendingRestoreCallback = null
                dbGeneration.value += 1
                _backupState.value = BackupState.GoogleRestoreSuccess
                // Query the newly reopened database directly (old Flow values may be stale).
                val restoredBabies = babyRepository.getAllBabiesStream().first()
                val restoredBaby = resolveActiveBaby(restoredBabies, babyId)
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

    fun resetBackupState() {
        _backupState.value = BackupState.Idle
    }
}
