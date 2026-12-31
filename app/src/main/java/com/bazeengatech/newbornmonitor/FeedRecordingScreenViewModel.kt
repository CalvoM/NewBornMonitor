package com.bazeengatech.newbornmonitor

import androidx.lifecycle.SavedStateHandle
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FeedRecordingScreenViewModel(
    application: Application,
    savedStateHandle: SavedStateHandle,
    private val breastFeedingRecordRepository: BreastFeedingRecordRepository
): AndroidViewModel(application) {
    val babyId: Int = checkNotNull(savedStateHandle["babyID"])

    val breastFeedingRecords = breastFeedingRecordRepository.getBreastFeedingRecordsByBabyIdStream(babyId)
        .filterNotNull()
        .stateIn(scope=viewModelScope, SharingStarted.WhileSubscribed(0),null)

    fun addRecord(record: BreastFeedingRecord){
        viewModelScope.launch {
            breastFeedingRecordRepository.addBreastFeedingRecord(record)
            ActivityReminderScheduler.reschedule(
                getApplication(), record.babyId, ActivityReminderType.FEED, record.startTime
            )
        }
    }

    fun updateRecord(record: BreastFeedingRecord){
        viewModelScope.launch {
            breastFeedingRecordRepository.updateBreastFeedingRecord(record)
            ActivityReminderScheduler.refreshForBaby(getApplication(), record.babyId)
        }
    }
}
