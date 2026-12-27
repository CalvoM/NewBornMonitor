package com.bazeengatech.newbornmonitor

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

sealed interface BackupState {
    object Idle : BackupState
    object Success : BackupState
    object RestoreSuccess : BackupState
    data class Error(val message: String) : BackupState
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
    private val _backupState = MutableStateFlow<BackupState>(BackupState.Idle)
    val backupState: StateFlow<BackupState> = _backupState.asStateFlow()

    val allBabies: StateFlow<List<Baby>> = babyRepository.getAllBabiesStream()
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

    val summary: StateFlow<HomeSummary> = combine(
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
                _backupState.value = BackupState.RestoreSuccess
                val restoredBaby = resolveActiveBaby(allBabies.value, babyId)
                onResolvedBaby(restoredBaby?.id)
            } else {
                _backupState.value = BackupState.Error(result.exceptionOrNull()?.message ?: "Restore failed")
            }
        }
    }

    fun resetBackupState() {
        _backupState.value = BackupState.Idle
    }
}
