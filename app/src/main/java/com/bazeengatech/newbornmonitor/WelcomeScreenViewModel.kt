package com.bazeengatech.newbornmonitor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class WelcomeScreenViewModel(
    private val babyRepository: BabyRepository
) : ViewModel() {
    val babiesUIState: StateFlow<BabiesUIState> = babyRepository.getAllBabiesStream()
        .map { BabiesUIState(babies = it, isLoaded = true) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = BabiesUIState()
        )

    fun addBaby(
        name: String,
        onResult: (insertedId: Int?) -> Unit
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            onResult(null)
            return
        }
        viewModelScope.launch {
            if (hasDuplicateBabyName(babiesUIState.value.babies, trimmed)) {
                onResult(null)
                return@launch
            }
            val rowId = babyRepository.addBaby(Baby(name = trimmed))
            onResult(if (rowId > 0L) rowId.toInt() else null)
        }
    }
}

data class BabiesUIState(
    val babies: List<Baby> = emptyList(),
    val isLoaded: Boolean = false
)
