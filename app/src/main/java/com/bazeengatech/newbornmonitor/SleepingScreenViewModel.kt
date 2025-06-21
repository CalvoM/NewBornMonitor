package com.bazeengatech.newbornmonitor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SleepingScreenViewModel(
    savedStateHandle: SavedStateHandle,
    private val sleepingRecordRepository: SleepingRecordRepository,
): ViewModel() {
    private val babyId: Int = checkNotNull(savedStateHandle["babyID"])
    var sleepingRecords = sleepingRecordRepository.getSleepingRecordsByBabyIdStream(babyId)
        .filterNotNull()
        .stateIn(scope=viewModelScope, SharingStarted.WhileSubscribed(0), null)

    fun addRecord(record: SleepingRecord){
        viewModelScope.launch {
            sleepingRecordRepository.addSleepingRecord(record)
        }
    }

    fun updateRecord(record: SleepingRecord){
        viewModelScope.launch {
            sleepingRecordRepository.updateSleepingRecord(record)
        }
    }
}