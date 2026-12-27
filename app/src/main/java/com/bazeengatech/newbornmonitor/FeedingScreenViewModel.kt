package com.bazeengatech.newbornmonitor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class FeedingScreenViewModel(
    savedStateHandle: SavedStateHandle,
    breastFeedingRecordRepository: BreastFeedingRecordRepository
) : ViewModel() {
    val babyId: Int = checkNotNull(savedStateHandle["babyID"])

    val feedingRecords: StateFlow<List<BreastFeedingRecord>> =
        breastFeedingRecordRepository.getBreastFeedingRecordsByBabyIdStream(babyId)
            .filterNotNull()
            .stateIn(scope = viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val groupedRecords = feedingRecords
        .map { records -> records.groupBy { it.startTime.toLocalDate() } }
        .stateIn(scope = viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val lastFeed: StateFlow<BreastFeedingRecord?> = feedingRecords
        .map { records -> records.maxByOrNull { it.startTime } }
        .stateIn(scope = viewModelScope, SharingStarted.WhileSubscribed(5000L), null)
}
