package com.bazeengatech.newbornmonitor

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDateTime

class StopWatchService : Service() {

    private val binder = StopWatchBinder()
    private val serviceScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val stateMutex = Mutex()
    private var timerJob: Job? = null

    private var currentType: TimerSessionType? = null
    private var currentRecordId: Long? = null
    private var currentBabyId: Int? = null
    private var currentBabyName: String? = null
    private var currentSide: BreastSide? = null
    private var startTime: LocalDateTime? = null
    private var accumulatedMs: Long = 0L
    private var runStartedElapsedMs: Long = 0L
    private var isRunningInternal: Boolean = false

    inner class StopWatchBinder : Binder() {
        fun getService(): StopWatchService = this@StopWatchService
    }

    override fun onBind(intent: Intent): IBinder = binder

    override fun onCreate() {
        super.onCreate()
        restoreFromPrefsIfIdle()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val typeName = intent.getStringExtra(EXTRA_SESSION_TYPE)
                val type = typeName?.let { runCatching { TimerSessionType.valueOf(it) }.getOrNull() }
                    ?: return START_STICKY
                val babyId = intent.getIntExtra(EXTRA_BABY_ID, -1).takeIf { it > 0 }
                val babyName = intent.getStringExtra(EXTRA_BABY_NAME)
                val side = intent.getStringExtra(EXTRA_BREAST_SIDE)
                    ?.let { runCatching { BreastSide.valueOf(it) }.getOrNull() }
                handleStart(type, babyId, babyName, side)
            }
            ACTION_PAUSE -> handlePause()
            ACTION_RESUME -> handleResume()
            ACTION_TOGGLE_PAUSE -> if (isRunningInternal) handlePause() else handleResume()
            ACTION_STOP_AND_SAVE -> handleStopAndSave()
            ACTION_DISCARD -> handleDiscard()
            else -> {
                // Sticky restart or explicit refresh
                if (currentType == null) {
                    restoreFromPrefsIfIdle()
                }
                if (currentType != null) {
                    startInForeground()
                    if (isRunningInternal) startTickLoop()
                    TimerWidgetHelper.requestAllTimerWidgetsUpdate(this)
                }
            }
        }
        return START_STICKY
    }

    private fun restoreFromPrefsIfIdle() {
        if (currentType != null) return
        val persisted = ActiveTimerPreferences.load(this) ?: return
        currentType = persisted.sessionType
        currentRecordId = persisted.recordId
        currentBabyId = persisted.babyId
        currentBabyName = persisted.babyName
        currentSide = persisted.breastSide
        startTime = runCatching { LocalDateTime.parse(persisted.startTimeIso) }.getOrNull()
            ?: LocalDateTime.now()
        accumulatedMs = persisted.accumulatedMs.coerceAtLeast(0L)
        runStartedElapsedMs = persisted.runStartedElapsedMs
        isRunningInternal = persisted.isRunning
        publishSnapshot()
    }

    private fun handleStart(
        type: TimerSessionType,
        requestedBabyId: Int?,
        requestedBabyName: String?,
        side: BreastSide?
    ) {
        // Avoid silently clobbering an already-active session
        if (currentType != null) {
            if (isRunningInternal) {
                startInForeground()
            } else {
                updateNotification()
            }
            publishSnapshot()
            TimerWidgetHelper.requestAllTimerWidgetsUpdate(this)
            return
        }

        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = LocalDateTime.now()

        currentType = type
        currentBabyId = requestedBabyId
        currentBabyName = requestedBabyName
        currentSide = if (type == TimerSessionType.FEEDING) side ?: BreastSide.LEFT else null
        startTime = nowWall
        accumulatedMs = 0L
        runStartedElapsedMs = nowElapsed
        isRunningInternal = true
        currentRecordId = null

        // Promote to foreground immediately to satisfy Android 12+ FGS deadline
        publishSnapshot()
        startInForeground()
        startTickLoop()

        serviceScope.launch(Dispatchers.IO) {
            stateMutex.withLock {
                val db = NewBornDatabase.getDB(applicationContext)
                val baby = if (currentBabyId != null) {
                    db.babyDao().getByID(currentBabyId!!)
                } else {
                    val all = db.babyDao().getAll().firstOrNull().orEmpty()
                    val savedId = com.bazeengatech.newbornmonitor.ui.theme.ActiveBabyPreferences
                        .getActiveBabyId(applicationContext)
                    resolveActiveBaby(all, savedId)
                }

                if (baby == null) {
                    clearSessionStateLocked(removeForeground = true)
                    return@withLock
                }

                currentBabyId = baby.id
                currentBabyName = baby.name
                val recordStart = startTime ?: nowWall
                val insertedId = when (type) {
                    TimerSessionType.FEEDING -> db.breastFeedingRecordDao().add(
                        BreastFeedingRecord(
                            babyId = baby.id,
                            startTime = recordStart,
                            stopTime = recordStart,
                            side = currentSide ?: BreastSide.LEFT
                        )
                    )
                    TimerSessionType.SLEEPING -> db.sleepingRecordDao().add(
                        SleepingRecord(
                            babyId = baby.id,
                            startTime = recordStart,
                            stopTime = recordStart
                        )
                    )
                }
                currentRecordId = insertedId.takeIf { it > 0L }
                persistCurrentState()
                publishSnapshot()
                updateNotification()
                TimerWidgetHelper.requestAllTimerWidgetsUpdate(applicationContext)
            }
        }
    }

    private fun handlePause() {
        if (currentType == null || !isRunningInternal) return
        val nowElapsed = SystemClock.elapsedRealtime()
        accumulatedMs = computeElapsedMillis(accumulatedMs, runStartedElapsedMs, nowElapsed, true)
        runStartedElapsedMs = 0L
        isRunningInternal = false
        timerJob?.cancel()

        persistCurrentState()
        publishSnapshot()
        // Keep ongoing notification visible on the lock screen with Resume & Stop buttons
        startInForeground()
        TimerWidgetHelper.requestAllTimerWidgetsUpdate(this)
    }

    private fun handleResume() {
        if (currentType == null || isRunningInternal) return
        runStartedElapsedMs = SystemClock.elapsedRealtime()
        isRunningInternal = true

        persistCurrentState()
        publishSnapshot()
        startInForeground()
        startTickLoop()
        TimerWidgetHelper.requestAllTimerWidgetsUpdate(this)
    }

    private fun handleStopAndSave() {
        val snapshotType = currentType ?: run {
            stopSelf()
            return
        }
        val nowElapsed = SystemClock.elapsedRealtime()
        val finalElapsedMs = computeElapsedMillis(
            accumulatedMs,
            runStartedElapsedMs,
            nowElapsed,
            isRunningInternal
        )
        val finalElapsedSeconds = finalElapsedMs / 1000L
        val recordIdToFinalize = currentRecordId
        val recordStart = startTime ?: LocalDateTime.now()
        val savedStop = computeSavedStopTime(recordStart, finalElapsedSeconds)

        timerJob?.cancel()
        clearSessionStateImmediately()

        serviceScope.launch(Dispatchers.IO) {
            stateMutex.withLock {
                if (recordIdToFinalize != null && recordIdToFinalize > 0L) {
                    val db = NewBornDatabase.getDB(applicationContext)
                    when (snapshotType) {
                        TimerSessionType.FEEDING -> {
                            val existing = db.breastFeedingRecordDao().getById(recordIdToFinalize.toInt())
                            if (existing != null) {
                                existing.stopTime = savedStop
                                db.breastFeedingRecordDao().update(existing)
                            }
                        }
                        TimerSessionType.SLEEPING -> {
                            val existing = db.sleepingRecordDao().getById(recordIdToFinalize.toInt())
                            if (existing != null) {
                                existing.stopTime = savedStop
                                db.sleepingRecordDao().update(existing)
                            }
                        }
                    }
                }
                TimerWidgetHelper.requestAllTimerWidgetsUpdate(applicationContext)
                stopSelf()
            }
        }
    }

    private fun handleDiscard() {
        val snapshotType = currentType ?: run {
            stopSelf()
            return
        }
        val recordIdToDelete = currentRecordId
        timerJob?.cancel()
        clearSessionStateImmediately()

        serviceScope.launch(Dispatchers.IO) {
            stateMutex.withLock {
                if (recordIdToDelete != null && recordIdToDelete > 0L) {
                    val db = NewBornDatabase.getDB(applicationContext)
                    when (snapshotType) {
                        TimerSessionType.FEEDING ->
                            db.breastFeedingRecordDao().deleteById(recordIdToDelete.toInt())
                        TimerSessionType.SLEEPING ->
                            db.sleepingRecordDao().deleteById(recordIdToDelete.toInt())
                    }
                }
                TimerWidgetHelper.requestAllTimerWidgetsUpdate(applicationContext)
                stopSelf()
            }
        }
    }

    private fun clearSessionStateLocked(removeForeground: Boolean) {
        currentType = null
        currentRecordId = null
        currentBabyId = null
        currentBabyName = null
        currentSide = null
        startTime = null
        accumulatedMs = 0L
        runStartedElapsedMs = 0L
        isRunningInternal = false
        timerJob?.cancel()
        ActiveTimerPreferences.clear(applicationContext)
        _activeSession.value = ActiveTimerSnapshot()
        if (removeForeground) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        TimerWidgetHelper.requestAllTimerWidgetsUpdate(applicationContext)
    }

    private fun clearSessionStateImmediately() {
        currentType = null
        currentRecordId = null
        currentBabyId = null
        currentBabyName = null
        currentSide = null
        startTime = null
        accumulatedMs = 0L
        runStartedElapsedMs = 0L
        isRunningInternal = false
        ActiveTimerPreferences.clear(applicationContext)
        _activeSession.value = ActiveTimerSnapshot()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        TimerWidgetHelper.requestAllTimerWidgetsUpdate(applicationContext)
    }

    private fun startTickLoop() {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            while (isRunningInternal && currentType != null) {
                publishSnapshot()
                delay(1000L)
            }
        }
    }

    private fun persistCurrentState() {
        val type = currentType ?: return
        val recordId = currentRecordId ?: return
        val babyId = currentBabyId ?: return
        val startIso = (startTime ?: LocalDateTime.now()).toString()
        ActiveTimerPreferences.save(
            applicationContext,
            PersistedTimerSession(
                sessionType = type,
                recordId = recordId,
                babyId = babyId,
                babyName = currentBabyName,
                breastSide = currentSide,
                accumulatedMs = accumulatedMs,
                runStartedElapsedMs = runStartedElapsedMs,
                isRunning = isRunningInternal,
                startTimeIso = startIso
            )
        )
    }

    private fun publishSnapshot() {
        val type = currentType
        if (type == null) {
            _activeSession.value = ActiveTimerSnapshot()
            return
        }
        val nowElapsed = SystemClock.elapsedRealtime()
        val elapsedMs = computeElapsedMillis(
            accumulatedMs = accumulatedMs,
            runStartedElapsedMs = runStartedElapsedMs,
            nowElapsedMs = nowElapsed,
            isRunning = isRunningInternal
        )
        _activeSession.value = ActiveTimerSnapshot(
            sessionType = type,
            recordId = currentRecordId,
            babyId = currentBabyId,
            babyName = currentBabyName,
            breastSide = currentSide,
            elapsedSeconds = elapsedMs / 1000L,
            isRunning = isRunningInternal,
            isPaused = !isRunningInternal,
            chronometerBaseMs = if (isRunningInternal) {
                computeChronometerBaseMs(nowElapsed, elapsedMs)
            } else {
                null
            },
            startTimeIso = startTime?.toString()
        )
    }

    private fun startInForeground() {
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(), fgsType)
    }

    fun refreshNotification() {
        if (currentType != null) {
            updateNotification()
        }
    }

    private fun buildNotification(): Notification {
        val type = currentType
        val babyId = currentBabyId ?: -1
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            when (type) {
                TimerSessionType.FEEDING -> if (babyId > 0) {
                    putExtra(EXTRA_OPEN_FEEDING_BABY_ID, babyId)
                }
                TimerSessionType.SLEEPING -> if (babyId > 0) {
                    putExtra(EXTRA_OPEN_SLEEPING_BABY_ID, babyId)
                }
                null -> Unit
            }
        }
        val contentPi = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val baseTitle = when (type) {
            TimerSessionType.FEEDING -> {
                val sideLabel = if (currentSide == BreastSide.RIGHT) {
                    getString(R.string.side_right_short)
                } else {
                    getString(R.string.side_left_short)
                }
                getString(R.string.nursing_active, sideLabel)
            }
            TimerSessionType.SLEEPING -> getString(R.string.sleep_timer_active)
            null -> getString(R.string.timer_notification_title)
        }
        val title = if (!currentBabyName.isNullOrBlank()) "$currentBabyName • $baseTitle" else baseTitle

        val nowElapsed = SystemClock.elapsedRealtime()
        val elapsedMs = computeElapsedMillis(accumulatedMs, runStartedElapsedMs, nowElapsed, isRunningInternal)
        val elapsedSeconds = elapsedMs / 1000L

        val toggleActionIntent = Intent(this, StopWatchService::class.java).apply {
            action = if (isRunningInternal) ACTION_PAUSE else ACTION_RESUME
        }
        val togglePi = PendingIntent.getService(
            this,
            1,
            toggleActionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopActionIntent = Intent(this, StopWatchService::class.java).apply {
            action = ACTION_STOP_AND_SAVE
        }
        val stopPi = PendingIntent.getService(
            this,
            2,
            stopActionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, NewBornMonitorApplication.TIMER_CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(
                if (isRunningInternal) {
                    getString(R.string.timer_running_label)
                } else {
                    getString(R.string.timer_paused_format, elapsedSeconds.formatTime())
                }
            )
            .setSmallIcon(R.drawable.ic_timer_notification)
            .setContentIntent(contentPi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(
                if (isRunningInternal) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                getString(if (isRunningInternal) R.string.timer_pause else R.string.timer_resume),
                togglePi
            )
            .addAction(
                android.R.drawable.ic_menu_save,
                getString(R.string.stop_and_save),
                stopPi
            )

        if (isRunningInternal) {
            builder
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setWhen(System.currentTimeMillis() - elapsedMs)
        } else {
            builder
                .setShowWhen(false)
                .setUsesChronometer(false)
        }

        return builder.build()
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
        const val ACTION_RESUME = "ACTION_RESUME"
        const val ACTION_TOGGLE_PAUSE = "ACTION_TOGGLE_PAUSE"
        const val ACTION_STOP_AND_SAVE = "ACTION_STOP_AND_SAVE"
        const val ACTION_DISCARD = "ACTION_DISCARD"

        const val EXTRA_SESSION_TYPE = "EXTRA_SESSION_TYPE"
        const val EXTRA_BABY_ID = "EXTRA_BABY_ID"
        const val EXTRA_BABY_NAME = "EXTRA_BABY_NAME"
        const val EXTRA_BREAST_SIDE = "EXTRA_BREAST_SIDE"

        const val EXTRA_OPEN_FEEDING_BABY_ID = "extra_open_feeding_baby_id"
        const val EXTRA_OPEN_SLEEPING_BABY_ID = "extra_open_sleeping_baby_id"

        private val _activeSession = MutableStateFlow(ActiveTimerSnapshot())
        val activeSession: StateFlow<ActiveTimerSnapshot> = _activeSession.asStateFlow()

        fun hydrateFromPrefs(context: Context) {
            if (_activeSession.value.hasActiveSession) return
            val persisted = ActiveTimerPreferences.load(context) ?: return
            val nowElapsed = SystemClock.elapsedRealtime()
            val elapsedMs = computeElapsedMillis(
                accumulatedMs = persisted.accumulatedMs,
                runStartedElapsedMs = persisted.runStartedElapsedMs,
                nowElapsedMs = nowElapsed,
                isRunning = persisted.isRunning
            )
            _activeSession.value = ActiveTimerSnapshot(
                sessionType = persisted.sessionType,
                recordId = persisted.recordId,
                babyId = persisted.babyId,
                babyName = persisted.babyName,
                breastSide = persisted.breastSide,
                elapsedSeconds = elapsedMs / 1000L,
                isRunning = persisted.isRunning,
                isPaused = !persisted.isRunning,
                chronometerBaseMs = if (persisted.isRunning) {
                    computeChronometerBaseMs(nowElapsed, elapsedMs)
                } else {
                    null
                },
                startTimeIso = persisted.startTimeIso
            )
        }

        fun startSession(
            context: Context,
            sessionType: TimerSessionType,
            babyId: Int,
            babyName: String? = null,
            breastSide: BreastSide? = null
        ) {
            val intent = Intent(context, StopWatchService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_SESSION_TYPE, sessionType.name)
                putExtra(EXTRA_BABY_ID, babyId)
                if (!babyName.isNullOrBlank()) {
                    putExtra(EXTRA_BABY_NAME, babyName)
                }
                if (breastSide != null) {
                    putExtra(EXTRA_BREAST_SIDE, breastSide.name)
                }
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun pauseSession(context: Context) {
            val intent = Intent(context, StopWatchService::class.java).apply {
                action = ACTION_PAUSE
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun resumeSession(context: Context) {
            val intent = Intent(context, StopWatchService::class.java).apply {
                action = ACTION_RESUME
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopAndSaveSession(context: Context) {
            val intent = Intent(context, StopWatchService::class.java).apply {
                action = ACTION_STOP_AND_SAVE
            }
            context.startService(intent)
        }

        fun discardSession(context: Context) {
            val intent = Intent(context, StopWatchService::class.java).apply {
                action = ACTION_DISCARD
            }
            context.startService(intent)
        }
    }
}
