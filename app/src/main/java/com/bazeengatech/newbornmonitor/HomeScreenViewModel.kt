package com.bazeengatech.newbornmonitor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

class HomeScreenViewModel(
    savedStateHandle: SavedStateHandle,
    private val babyRepository: BabyRepository
): ViewModel() {
    private val babyId: Int = checkNotNull(savedStateHandle["babyID"])
    var baby by mutableStateOf<Baby?>(null)
    init {
        viewModelScope.launch {
            baby = babyRepository.getSingleBabyStream(babyId)
        }
    }
}