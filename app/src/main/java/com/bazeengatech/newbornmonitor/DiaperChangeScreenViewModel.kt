package com.bazeengatech.newbornmonitor

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

class DiaperChangeScreenViewModel(
    application: Application,
    savedStateHandle: SavedStateHandle,
    private val diaperChangeRecordRepository: DiaperChangeRecordRepository
) : AndroidViewModel(application) {
    private val babyId: Int = checkNotNull(savedStateHandle["babyID"])

    @OptIn(ExperimentalCoroutinesApi::class)
    val allRecords: StateFlow<List<DiaperChangeRecord>> = NewBornDatabase.dbGeneration
        .flatMapLatest { diaperChangeRecordRepository.getDiaperChangesByBabyIdStream(babyId) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val groupedRecords: StateFlow<Map<LocalDate, List<DiaperChangeRecord>>> = allRecords
        .map { records ->
            records.sortedByDescending { it.recordedAt }
                .groupBy { it.recordedAt.toLocalDate() }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyMap()
        )

    val latestRecord: StateFlow<DiaperChangeRecord?> = allRecords
        .map { it.maxByOrNull { record -> record.recordedAt } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = null
        )

    val todayCount: StateFlow<Int> = allRecords
        .map { countDiaperChangesOnDate(it, LocalDate.now()) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = 0
        )

    fun logDiaperChangeNow(
        notes: String? = null,
        onLogged: (DiaperChangeRecord) -> Unit = {}
    ) {
        viewModelScope.launch {
            val record = DiaperChangeRecord(
                babyId = babyId,
                recordedAt = LocalDateTime.now(),
                notes = normalizeDiaperNotes(notes)
            )
            val newId = diaperChangeRecordRepository.insertRecord(record)
            ActivityReminderScheduler.reschedule(
                getApplication(), babyId, ActivityReminderType.DIAPER, record.recordedAt
            )
            DiaperChangeWidgetProvider.requestUpdate(getApplication())
            onLogged(record.copy(id = newId.toInt()))
        }
    }

    fun updateNotes(record: DiaperChangeRecord, notes: String) {
        viewModelScope.launch {
            diaperChangeRecordRepository.updateRecord(
                record.copy(notes = normalizeDiaperNotes(notes))
            )
            DiaperChangeWidgetProvider.requestUpdate(getApplication())
        }
    }

    fun deleteRecord(record: DiaperChangeRecord) {
        viewModelScope.launch {
            diaperChangeRecordRepository.deleteRecord(record)
            DiaperChangeWidgetProvider.requestUpdate(getApplication())
        }
    }
}
