package com.bazeengatech.newbornmonitor

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
    breastFeedingRecordRepository: BreastFeedingRecordRepository,
    sleepingRecordRepository: SleepingRecordRepository
) : AndroidViewModel(application) {
    private val babyId: Int = checkNotNull(savedStateHandle["babyID"])
    var baby by mutableStateOf<Baby?>(null)

    private val backupManager = DatabaseBackupManager(application)
    private val _backupState = MutableStateFlow<BackupState>(BackupState.Idle)
    val backupState: StateFlow<BackupState> = _backupState.asStateFlow()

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

    init {
        viewModelScope.launch {
            baby = babyRepository.getSingleBabyStream(babyId)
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

    fun restoreDatabase(uri: Uri) {
        viewModelScope.launch {
            val result = backupManager.restore(uri)
            if (result.isSuccess) {
                _backupState.value = BackupState.RestoreSuccess
                baby = babyRepository.getSingleBabyStream(babyId)
            } else {
                _backupState.value = BackupState.Error(result.exceptionOrNull()?.message ?: "Restore failed")
            }
        }
    }

    fun resetBackupState() {
        _backupState.value = BackupState.Idle
    }
}
