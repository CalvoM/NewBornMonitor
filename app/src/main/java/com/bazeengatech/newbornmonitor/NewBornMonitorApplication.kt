package com.bazeengatech.newbornmonitor

import android.app.Application
import android.content.Context

interface AppContainer{
    val babyRepository: BabyRepository
}

class AppDataContainer(private val context: Context): AppContainer {
    override val babyRepository: BabyRepository by lazy{
        OfflineBabyRepository(NewBornDatabase.getDB(context).babyDao())
    }
}

class NewBornMonitorApplication: Application() {
    lateinit var container: AppContainer
    override fun onCreate() {
        super.onCreate()
        container = AppDataContainer(this)
    }
}