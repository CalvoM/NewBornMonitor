package com.bazeengatech.newbornmonitor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class WelcomeScreenViewModel(
    private val babyRepository: BabyRepository
): ViewModel() {
    val babiesUIState: StateFlow<BabiesUIState> = babyRepository.getAllBabiesStream()
        .filterNotNull()
        .map{ BabiesUIState(it) }
        .stateIn(
            scope=viewModelScope,
            SharingStarted.WhileSubscribed(0),
            BabiesUIState()
        )

    fun addBaby(baby: Baby){
        viewModelScope.launch {
            babyRepository.addBaby(baby)
        }
    }

}

data class BabiesUIState(val babies: List<Baby> = listOf<Baby>())