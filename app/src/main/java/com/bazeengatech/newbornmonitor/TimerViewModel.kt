package com.bazeengatech.newbornmonitor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class TimerViewModel: ViewModel() {
    private val _timer = MutableStateFlow(0L)
    val timer = _timer.asStateFlow()

    private val _isPaused = MutableStateFlow(true)
    private val _isPlaying = MutableStateFlow(false)
    val isPaused = _isPaused.asStateFlow()
    val isPlaying = _isPlaying.asStateFlow()
    private var timerJob: Job? = null

    fun startTimer() {
        timerJob?.cancel()
        _isPaused.value = false
        _isPlaying.value = true
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                _timer.value++
            }
        }
    }

    fun pauseTimer() {
        _isPaused.value = true
        _isPlaying.value = false
        timerJob?.cancel()
    }

    fun stopTimer() {
        _isPaused.value = true
        _isPlaying.value = false
        _timer.value = 0
        timerJob?.cancel()
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
    }
}