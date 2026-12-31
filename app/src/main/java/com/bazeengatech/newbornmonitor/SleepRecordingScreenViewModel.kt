package com.bazeengatech.newbornmonitor

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class SleepRecordingScreenViewModel(
   application: Application,
   savedStateHandle: SavedStateHandle,
    private val sleepingRecordRepository: SleepingRecordRepository,
): AndroidViewModel(application) {
    val babyId: Int = checkNotNull(savedStateHandle["babyID"])

    val sleepingRecords = sleepingRecordRepository.getSleepingRecordsByBabyIdStream(babyId)
        .filterNotNull()
        .stateIn(scope=viewModelScope, SharingStarted.WhileSubscribed(0), null)


    fun addRecord(record: SleepingRecord){
        viewModelScope.launch {
            sleepingRecordRepository.addSleepingRecord(record)
            ActivityReminderScheduler.refreshForBaby(getApplication(), record.babyId)
        }
    }

    fun updateRecord(record: SleepingRecord){
        viewModelScope.launch {
            sleepingRecordRepository.updateSleepingRecord(record)
            ActivityReminderScheduler.refreshForBaby(getApplication(), record.babyId)
        }
    }
}
