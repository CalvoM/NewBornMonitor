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
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface BackupState {
    object Idle : BackupState
    object Success : BackupState
    object RestoreSuccess : BackupState
    data class Error(val message: String) : BackupState
}

class HomeScreenViewModel(
    application: Application,
    savedStateHandle: SavedStateHandle,
    private val babyRepository: BabyRepository
) : AndroidViewModel(application) {
    private val babyId: Int = checkNotNull(savedStateHandle["babyID"])
    var baby by mutableStateOf<Baby?>(null)

    private val backupManager = DatabaseBackupManager(application)
    private val _backupState = MutableStateFlow<BackupState>(BackupState.Idle)
    val backupState: StateFlow<BackupState> = _backupState.asStateFlow()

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
