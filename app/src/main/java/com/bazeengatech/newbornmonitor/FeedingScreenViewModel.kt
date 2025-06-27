package com.bazeengatech.newbornmonitor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.map

class FeedingScreenViewModel(
   savedStateHandle: SavedStateHandle,
    private val breastFeedingRecordRepository: BreastFeedingRecordRepository
): ViewModel() {
   val babyId: Int = checkNotNull(savedStateHandle["babyID"])
    val feedingRecords = breastFeedingRecordRepository.getBreastFeedingRecordsByBabyIdStream(babyId)
        .filterNotNull()
        .stateIn(scope=viewModelScope, SharingStarted.WhileSubscribed(0), null)
    val groupedRecords = breastFeedingRecordRepository.getBreastFeedingRecordsByBabyIdStream(babyId)
        .filterNotNull()
        .map{ records -> records.groupBy { it.startTime.toLocalDate() }}
        .stateIn(scope=viewModelScope, SharingStarted.WhileSubscribed(0), emptyMap())
}