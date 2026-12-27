package com.bazeengatech.newbornmonitor

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

object AppViewModelProvider {
    val Factory = viewModelFactory {
        initializer {
            WelcomeScreenViewModel(NewBornMonitorApplication().container.babyRepository)
        }
        initializer {
            val container = NewBornMonitorApplication().container
            HomeScreenViewModel(
                this.NewBornMonitorApplication(),
                this.createSavedStateHandle(),
                container.babyRepository,
                container.breastFeedingRecordRepository,
                container.sleepingRecordRepository,
                container.milestoneRecordRepository
            )
        }
        initializer {
            SleepingScreenViewModel(
                this.createSavedStateHandle(),
                NewBornMonitorApplication().container.sleepingRecordRepository
            )
        }
        initializer {
            SleepRecordingScreenViewModel(
                this.createSavedStateHandle(),
                NewBornMonitorApplication().container.sleepingRecordRepository
            )
        }
        initializer {
            FeedingScreenViewModel(
                this.createSavedStateHandle(),
                NewBornMonitorApplication().container.breastFeedingRecordRepository
            )
        }
        initializer {
            FeedRecordingScreenViewModel(
                this.createSavedStateHandle(),
                NewBornMonitorApplication().container.breastFeedingRecordRepository
            )
        }
        initializer {
            CaptureMilestoneScreenViewModel(
                this.createSavedStateHandle(),
                NewBornMonitorApplication().container.milestoneRecordRepository
            )
        }
        initializer {
            TimelineScreenViewModel(
                this.createSavedStateHandle(),
                NewBornMonitorApplication().container.sleepingRecordRepository,
                NewBornMonitorApplication().container.breastFeedingRecordRepository,
                NewBornMonitorApplication().container.milestoneRecordRepository
            )
        }
        initializer {
            val app = NewBornMonitorApplication()
            BackupSettingsViewModel(
                app,
                app.container.babyRepository
            )
        }
    }
}

fun CreationExtras.NewBornMonitorApplication(): NewBornMonitorApplication =
    (this[AndroidViewModelFactory.APPLICATION_KEY] as NewBornMonitorApplication)
