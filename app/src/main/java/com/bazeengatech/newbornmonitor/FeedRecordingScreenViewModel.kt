package com.bazeengatech.newbornmonitor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FeedRecordingScreenViewModel(
    savedStateHandle: SavedStateHandle,
    private val breastFeedingRecordRepository: BreastFeedingRecordRepository
): ViewModel() {
    val babyId: Int = checkNotNull(savedStateHandle["babyID"])

    val breastFeedingRecords = breastFeedingRecordRepository.getBreastFeedingRecordsByBabyIdStream(babyId)
        .filterNotNull()
        .stateIn(scope=viewModelScope, SharingStarted.WhileSubscribed(0),null)

    fun addRecord(record: BreastFeedingRecord){
        viewModelScope.launch {
            breastFeedingRecordRepository.addBreastFeedingRecord(record)
        }
    }

    fun updateRecord(record: BreastFeedingRecord){
        viewModelScope.launch {
            breastFeedingRecordRepository.updateBreastFeedingRecord(record)
        }
    }
}