package com.bazeengatech.newbornmonitor

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

data class HomeSummary(
    val lastFeedTime: LocalDateTime? = null,
    val lastFeedSide: BreastSide? = null,
    val lastBottleContent: BottleContent? = null,
    val feedsToday: Int = 0,
    val sleepTodayDuration: Duration = Duration.ZERO,
    val lastDiaperTime: LocalDateTime? = null,
    val diapersToday: Int = 0
) {
    val suggestedNextSide: BreastSide?
        get() = when (lastFeedSide) {
            BreastSide.LEFT -> BreastSide.RIGHT
            BreastSide.RIGHT -> BreastSide.LEFT
            BreastSide.BOTH, BreastSide.BOTTLE, null -> null
        }
}

class HomeScreenViewModel(
    application: Application,
    savedStateHandle: SavedStateHandle,
    private val babyRepository: BabyRepository,
    private val breastFeedingRecordRepository: BreastFeedingRecordRepository,
    private val sleepingRecordRepository: SleepingRecordRepository,
    private val milestoneRecordRepository: MilestoneRecordRepository,
    private val diaperChangeRecordRepository: DiaperChangeRecordRepository,
    private val bottleFeedingRecordRepository: BottleFeedingRecordRepository
) : AndroidViewModel(application) {
    private val babyId: Int = checkNotNull(savedStateHandle["babyID"])

    @OptIn(ExperimentalCoroutinesApi::class)
    val allBabies: StateFlow<List<Baby>> = NewBornDatabase.dbGeneration
        .flatMapLatest { babyRepository.getAllBabiesStream() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val activeBaby: StateFlow<Baby?> = allBabies
        .combine(MutableStateFlow(babyId)) { babies, id ->
            resolveActiveBaby(babies, id)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = null
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val summary: StateFlow<HomeSummary> = NewBornDatabase.dbGeneration.flatMapLatest {
        combine(
            breastFeedingRecordRepository.getBreastFeedingRecordsByBabyIdStream(babyId),
            sleepingRecordRepository.getSleepingRecordsByBabyIdStream(babyId),
            diaperChangeRecordRepository.getDiaperChangesByBabyIdStream(babyId),
            bottleFeedingRecordRepository.getBottleRecordsByBabyIdStream(babyId)
        ) { feeds, sleeps, diapers, bottles ->
            val today = LocalDate.now()
            val latestBreastFeed = feeds.maxByOrNull { it.startTime }
            val latestBottle = bottles.maxByOrNull { it.recordedAt }
            val latestBottleIsNewest = latestBottle != null &&
                (latestBreastFeed == null || latestBottle.recordedAt.isAfter(latestBreastFeed.startTime))
            val latestFeedTime = if (latestBottleIsNewest) latestBottle.recordedAt else latestBreastFeed?.startTime
            val feedsToday = feeds.count { it.startTime.toLocalDate() == today } +
                bottles.count { it.recordedAt.toLocalDate() == today }
            val totalSleepTodayMillis = sleeps
                .filter { it.startTime.toLocalDate() == today }
                .sumOf { Duration.between(it.startTime, it.stopTime).toMillis().coerceAtLeast(0L) }
            val latestDiaper = diapers.maxByOrNull { it.recordedAt }
            val diapersToday = countDiaperChangesOnDate(diapers, today)
            HomeSummary(
                lastFeedTime = latestFeedTime,
                lastFeedSide = latestBreastFeed?.side,
                lastBottleContent = latestBottle?.content.takeIf { latestBottleIsNewest },
                feedsToday = feedsToday,
                sleepTodayDuration = Duration.ofMillis(totalSleepTodayMillis),
                lastDiaperTime = latestDiaper?.recordedAt,
                diapersToday = diapersToday
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = HomeSummary()
    )

    fun logQuickDiaperChange(onLogged: (DiaperChangeRecord) -> Unit) {
        viewModelScope.launch {
            val activeId = activeBaby.value?.id ?: babyId
            val record = DiaperChangeRecord(
                babyId = activeId,
                recordedAt = LocalDateTime.now(),
                notes = null
            )
            val newId = diaperChangeRecordRepository.insertRecord(record)
            ActivityReminderScheduler.reschedule(
                getApplication(), activeId, ActivityReminderType.DIAPER, record.recordedAt
            )
            DiaperChangeWidgetProvider.requestUpdate(getApplication())
            onLogged(record.copy(id = newId.toInt()))
        }
    }

    fun addBaby(
        name: String,
        onDuplicate: () -> Unit,
        onCreated: (Int) -> Unit
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            if (hasDuplicateBabyName(allBabies.value, trimmed)) {
                onDuplicate()
                return@launch
            }
            val rowId = babyRepository.addBaby(Baby(name = trimmed))
            if (rowId > 0L) {
                onCreated(rowId.toInt())
            } else {
                onDuplicate()
            }
        }
    }

    fun renameBaby(
        baby: Baby,
        newName: String,
        onDuplicate: () -> Unit,
        onRenamed: () -> Unit
    ) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            if (hasDuplicateBabyName(allBabies.value, trimmed, excludeBabyId = baby.id)) {
                onDuplicate()
                return@launch
            }
            val updated = babyRepository.updateBaby(baby.copy(name = trimmed))
            if (updated > 0) {
                DiaperChangeWidgetProvider.requestUpdate(getApplication())
                TimerWidgetHelper.requestAllTimerWidgetsUpdate(getApplication())
                onRenamed()
            } else {
                onDuplicate()
            }
        }
    }

    fun deleteBaby(
        baby: Baby,
        onDeleted: (nextBabyId: Int?) -> Unit
    ) {
        viewModelScope.launch {
            val remaining = allBabies.value.filter { it.id != baby.id }
            breastFeedingRecordRepository.deleteByBabyId(baby.id)
            sleepingRecordRepository.deleteByBabyId(baby.id)
            milestoneRecordRepository.deleteByBabyId(baby.id)
            diaperChangeRecordRepository.deleteByBabyId(baby.id)
            bottleFeedingRecordRepository.deleteByBabyId(baby.id)
            babyRepository.deleteBaby(baby)
            DiaperChangeWidgetProvider.requestUpdate(getApplication())
            TimerWidgetHelper.requestAllTimerWidgetsUpdate(getApplication())
            val nextId = if (baby.id == babyId) {
                remaining.firstOrNull()?.id
            } else {
                babyId
            }
            onDeleted(nextId)
        }
    }
}
