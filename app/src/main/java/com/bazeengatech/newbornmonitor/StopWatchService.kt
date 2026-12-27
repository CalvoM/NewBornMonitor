package com.bazeengatech.newbornmonitor

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class StopWatchService : Service() {

    private val binder = StopWatchBinder()
    private val serviceScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var timerJob: Job? = null
    private var sessionLabel: String? = null

    private val _timerSeconds = MutableStateFlow(0L)
    val timerSeconds: StateFlow<Long> = _timerSeconds.asStateFlow()

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _isPaused = MutableStateFlow(true)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private val _activeBabyId = MutableStateFlow<Int?>(null)
    val activeBabyId: StateFlow<Int?> = _activeBabyId.asStateFlow()

    private val _activeBabyName = MutableStateFlow<String?>(null)
    val activeBabyName: StateFlow<String?> = _activeBabyName.asStateFlow()

    inner class StopWatchBinder : Binder() {
        fun getService(): StopWatchService = this@StopWatchService
    }

    override fun onBind(intent: Intent): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val babyId = intent.getIntExtra(EXTRA_BABY_ID, -1).takeIf { it > 0 }
                val babyName = intent.getStringExtra(EXTRA_BABY_NAME)
                startTimer(
                    label = intent.getStringExtra(EXTRA_SESSION_LABEL),
                    babyId = babyId,
                    babyName = babyName
                )
            }
            ACTION_PAUSE -> pauseTimer()
            ACTION_STOP -> stopAndReset()
        }
        return START_STICKY
    }

    fun startTimer(
        label: String? = null,
        babyId: Int? = null,
        babyName: String? = null
    ) {
        if (!label.isNullOrBlank()) {
            sessionLabel = label
        }
        if (babyId != null && _activeBabyId.value == null) {
            _activeBabyId.value = babyId
        }
        if (!babyName.isNullOrBlank() && _activeBabyName.value == null) {
            _activeBabyName.value = babyName
        }
        if (_isRunning.value) return
        _isRunning.value = true
        _isPaused.value = false

        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(), fgsType)

        timerJob?.cancel()
        timerJob = serviceScope.launch {
            while (_isRunning.value) {
                delay(1000)
                _timerSeconds.value++
                updateNotification()
            }
        }
    }

    fun refreshNotification() {
        if (_isRunning.value) {
            updateNotification()
        }
    }

    fun pauseTimer() {
        _isRunning.value = false
        _isPaused.value = true
        timerJob?.cancel()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
    }

    fun stopAndReset() {
        _isRunning.value = false
        _isPaused.value = true
        _timerSeconds.value = 0L
        _activeBabyId.value = null
        _activeBabyName.value = null
        sessionLabel = null
        timerJob?.cancel()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val baseTitle = sessionLabel ?: getString(R.string.timer_notification_title)
        val babyName = _activeBabyName.value
        val title = if (!babyName.isNullOrBlank()) "$babyName • $baseTitle" else baseTitle
        val contentText = _timerSeconds.value.formatTime()

        return NotificationCompat.Builder(this, NewBornMonitorApplication.TIMER_CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(contentText)
            .setSmallIcon(R.drawable.ic_timer_notification)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    private fun updateNotification() {
        if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) return
        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, buildNotification())
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    companion object {
        const val NOTIFICATION_ID = 1001
        const val ACTION_START = "ACTION_START"
        const val ACTION_PAUSE = "ACTION_PAUSE"
        const val ACTION_STOP = "ACTION_STOP"
        const val EXTRA_SESSION_LABEL = "EXTRA_SESSION_LABEL"
        const val EXTRA_BABY_ID = "EXTRA_BABY_ID"
        const val EXTRA_BABY_NAME = "EXTRA_BABY_NAME"
    }
}
