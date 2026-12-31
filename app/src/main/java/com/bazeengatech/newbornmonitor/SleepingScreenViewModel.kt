package com.bazeengatech.newbornmonitor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SleepingScreenViewModel(
    savedStateHandle: SavedStateHandle,
    private val sleepingRecordRepository: SleepingRecordRepository,
): ViewModel() {
    val babyId: Int = checkNotNull(savedStateHandle["babyID"])
    val sleepingRecords = sleepingRecordRepository.getSleepingRecordsByBabyIdStream(babyId)
        .filterNotNull()
        .stateIn(scope=viewModelScope, SharingStarted.WhileSubscribed(0), null)
    val groupedRecords = sleepingRecordRepository.getSleepingRecordsByBabyIdStream(babyId)
        .filterNotNull()
        .map { records -> records.groupBy { it.startTime.toLocalDate() } }
        .stateIn(scope = viewModelScope, SharingStarted.WhileSubscribed(0), emptyMap())

    fun updateNotes(record: SleepingRecord, notes: String?) {
        viewModelScope.launch {
            sleepingRecordRepository.updateSleepingRecord(
                record.copy(notes = normalizeActivityNotes(notes))
            )
        }
    }
}
