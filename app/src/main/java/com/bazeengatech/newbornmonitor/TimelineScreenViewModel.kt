package com.bazeengatech.newbornmonitor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.LocalDateTime

sealed class TimelineEntry {
    abstract val timestamp: LocalDateTime

    data class Sleep(val record: SleepingRecord) : TimelineEntry() {
        override val timestamp: LocalDateTime get() = record.startTime
    }

    data class Feed(val record: BreastFeedingRecord) : TimelineEntry() {
        override val timestamp: LocalDateTime get() = record.startTime
    }

    data class Bottle(val record: BottleFeedingRecord) : TimelineEntry() {
        override val timestamp: LocalDateTime get() = record.recordedAt
    }

    data class DiaperChange(val record: DiaperChangeRecord) : TimelineEntry() {
        override val timestamp: LocalDateTime get() = record.recordedAt
    }

    data class Milestone(val record: MilestoneRecord) : TimelineEntry() {
        override val timestamp: LocalDateTime get() = record.recordedAt
    }
}

class TimelineScreenViewModel(
    savedStateHandle: SavedStateHandle,
    sleepingRepo: SleepingRecordRepository,
    feedingRepo: BreastFeedingRecordRepository,
    milestoneRepo: MilestoneRecordRepository,
    diaperChangeRepo: DiaperChangeRecordRepository,
    bottleRepo: BottleFeedingRecordRepository
) : ViewModel() {
    private val babyId: Int = checkNotNull(savedStateHandle["babyID"])

    @OptIn(ExperimentalCoroutinesApi::class)
    val timelineEntries: StateFlow<Map<LocalDate, List<TimelineEntry>>> =
        NewBornDatabase.dbGeneration.flatMapLatest {
            combine(
                sleepingRepo.getSleepingRecordsByBabyIdStream(babyId),
                feedingRepo.getBreastFeedingRecordsByBabyIdStream(babyId),
                milestoneRepo.getMilestoneRecordsStream(babyId),
                diaperChangeRepo.getDiaperChangesByBabyIdStream(babyId),
                bottleRepo.getBottleRecordsByBabyIdStream(babyId)
            ) { sleeps, feeds, milestones, diapers, bottles ->
                val allEntries = mutableListOf<TimelineEntry>()
                allEntries.addAll(sleeps.map { TimelineEntry.Sleep(it) })
                allEntries.addAll(feeds.map { TimelineEntry.Feed(it) })
                allEntries.addAll(bottles.map { TimelineEntry.Bottle(it) })
                allEntries.addAll(milestones.map { TimelineEntry.Milestone(it) })
                allEntries.addAll(diapers.map { TimelineEntry.DiaperChange(it) })

                allEntries.sortedByDescending { it.timestamp }
                    .groupBy { it.timestamp.toLocalDate() }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyMap()
        )
}
