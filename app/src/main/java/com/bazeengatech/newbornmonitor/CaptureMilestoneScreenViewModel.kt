package com.bazeengatech.newbornmonitor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class CaptureMilestoneScreenViewModel(
    savedStateHandle: SavedStateHandle,
    private val milestoneRecordRepository: MilestoneRecordRepository
) : ViewModel() {
    private val babyId: Int = checkNotNull(savedStateHandle["babyID"])

    val groupedMilestones: StateFlow<Map<LocalDate, List<MilestoneRecord>>> =
        milestoneRecordRepository.getMilestoneRecordsStream(babyId)
            .map { list ->
                list.groupBy { record -> record.recordedAt.toLocalDate() }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptyMap()
            )

    fun addMilestone(record: MilestoneRecord) {
        viewModelScope.launch {
            milestoneRecordRepository.insertRecord(record)
        }
    }
}
