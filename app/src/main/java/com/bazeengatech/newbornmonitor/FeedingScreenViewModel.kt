package com.bazeengatech.newbornmonitor

import androidx.lifecycle.SavedStateHandle
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

sealed class FeedingHistoryEntry {
    abstract val timestamp: LocalDateTime
    abstract val stableKey: String

    data class Breastfeeding(val record: BreastFeedingRecord) : FeedingHistoryEntry() {
        override val timestamp: LocalDateTime get() = record.startTime
        override val stableKey: String get() = "breast-${record.id}"
    }

    data class Bottle(val record: BottleFeedingRecord) : FeedingHistoryEntry() {
        override val timestamp: LocalDateTime get() = record.recordedAt
        override val stableKey: String get() = "bottle-${record.id}"
    }
}

class FeedingScreenViewModel(
    application: Application,
    savedStateHandle: SavedStateHandle,
    private val breastFeedingRecordRepository: BreastFeedingRecordRepository,
    private val bottleFeedingRecordRepository: BottleFeedingRecordRepository
) : AndroidViewModel(application) {
    val babyId: Int = checkNotNull(savedStateHandle["babyID"])

    @OptIn(ExperimentalCoroutinesApi::class)
    val feedingRecords: StateFlow<List<BreastFeedingRecord>> = NewBornDatabase.dbGeneration
        .flatMapLatest { breastFeedingRecordRepository.getBreastFeedingRecordsByBabyIdStream(babyId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val bottleRecords: StateFlow<List<BottleFeedingRecord>> = NewBornDatabase.dbGeneration
        .flatMapLatest { bottleFeedingRecordRepository.getBottleRecordsByBabyIdStream(babyId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val lastBreastfeeding: StateFlow<BreastFeedingRecord?> = feedingRecords
        .map { it.maxByOrNull(BreastFeedingRecord::startTime) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val entries: StateFlow<List<FeedingHistoryEntry>> = combine(feedingRecords, bottleRecords) { breastfeeds, bottles ->
        (breastfeeds.map(FeedingHistoryEntry::Breastfeeding) + bottles.map(FeedingHistoryEntry::Bottle))
            .sortedByDescending(FeedingHistoryEntry::timestamp)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val groupedEntries: StateFlow<Map<LocalDate, List<FeedingHistoryEntry>>> = entries
        .map { it.groupBy { entry -> entry.timestamp.toLocalDate() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    fun addBottle(record: BottleFeedingRecord, onSaved: (BottleFeedingRecord) -> Unit = {}) {
        if (!isValidBottleAmount(record.amount)) return
        viewModelScope.launch {
            val id = bottleFeedingRecordRepository.addBottleRecord(
                record.copy(notes = normalizeActivityNotes(record.notes))
            )
            if (id > 0L) ActivityReminderScheduler.reschedule(
                getApplication(), record.babyId, ActivityReminderType.FEED, record.recordedAt
            )
            if (id > 0L) onSaved(record.copy(id = id.toInt()))
        }
    }

    fun updateBottle(record: BottleFeedingRecord) {
        if (!isValidBottleAmount(record.amount)) return
        viewModelScope.launch {
            bottleFeedingRecordRepository.updateBottleRecord(
                record.copy(notes = normalizeActivityNotes(record.notes))
            )
            ActivityReminderScheduler.refreshForBaby(getApplication(), record.babyId)
        }
    }

    fun updateBreastfeedingNotes(record: BreastFeedingRecord, notes: String?) {
        viewModelScope.launch {
            breastFeedingRecordRepository.updateBreastFeedingRecord(
                record.copy(notes = normalizeActivityNotes(notes))
            )
        }
    }

}
