package com.bazeengatech.newbornmonitor

import android.app.AlarmManager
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
import com.bazeengatech.newbornmonitor.ui.theme.ActiveBabyPreferences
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
    private var currentMode: TimerMode = TimerMode.STOPWATCH
    private var targetDurationMs: Long? = null
    private var currentRecordId: Long? = null
    private var currentBabyId: Int? = null
    private var currentBabyName: String? = null
    private var currentSide: BreastSide? = null
    private var startTime: LocalDateTime? = null
    private var accumulatedMs: Long = 0L
    private var runStartedElapsedMs: Long = 0L
    private var isRunningInternal: Boolean = false
    private var isCompletedInternal: Boolean = false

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
                val defaults = TimerDefaultsPreferences.load(this, type)
                val mode = intent.getStringExtra(EXTRA_TIMER_MODE)
                    ?.let { runCatching { TimerMode.valueOf(it) }.getOrNull() }
                    ?: defaults.mode
                val targetSecondsExtra = intent.getLongExtra(EXTRA_TARGET_DURATION_SECONDS, -1L)
                val targetSeconds = when {
                    mode != TimerMode.COUNTDOWN -> null
                    targetSecondsExtra > 0L -> targetSecondsExtra
                    else -> defaults.durationMinutes * 60L
                }
                handleStart(type, babyId, babyName, side, mode, targetSeconds)
            }
            ACTION_PAUSE -> handlePause()
            ACTION_RESUME -> handleResume()
            ACTION_TOGGLE_PAUSE -> if (isRunningInternal) handlePause() else handleResume()
            ACTION_EXTEND -> {
                val extendSeconds = intent.getLongExtra(EXTRA_EXTEND_SECONDS, DEFAULT_EXTEND_SECONDS)
                    .coerceAtLeast(60L)
                handleExtend(extendSeconds)
            }
            ACTION_CHECK_COMPLETION -> checkAndHandleCountdownCompletion()
            ACTION_STOP_AND_SAVE -> handleStopAndSave(intent?.getStringExtra(EXTRA_NOTES))
            ACTION_DISCARD -> handleDiscard()
            else -> {
                if (currentType == null) {
                    restoreFromPrefsIfIdle()
                }
                if (currentType != null) {
                    startInForeground()
                    if (isRunningInternal) {
                        scheduleCompletionAlarmIfNeeded()
                        startTickLoop()
                    }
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
        currentMode = persisted.mode
        targetDurationMs = persisted.targetDurationMs
        currentRecordId = persisted.recordId
        currentBabyId = persisted.babyId
        currentBabyName = persisted.babyName
        currentSide = persisted.breastSide
        startTime = runCatching { LocalDateTime.parse(persisted.startTimeIso) }.getOrNull()
            ?: LocalDateTime.now()
        accumulatedMs = persisted.accumulatedMs.coerceAtLeast(0L)
        runStartedElapsedMs = persisted.runStartedElapsedMs
        isRunningInternal = persisted.isRunning
        isCompletedInternal = persisted.isCompleted
        publishSnapshot()
    }

    private fun handleStart(
        type: TimerSessionType,
        requestedBabyId: Int?,
        requestedBabyName: String?,
        side: BreastSide?,
        mode: TimerMode,
        targetDurationSeconds: Long?
    ) {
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
        currentMode = mode
        targetDurationMs = if (mode == TimerMode.COUNTDOWN && targetDurationSeconds != null && targetDurationSeconds > 0L) {
            targetDurationSeconds * 1000L
        } else {
            null
        }
        currentBabyId = requestedBabyId
        currentBabyName = requestedBabyName
        currentSide = if (type == TimerSessionType.FEEDING) side ?: BreastSide.LEFT else null
        startTime = nowWall
        accumulatedMs = 0L
        runStartedElapsedMs = nowElapsed
        isRunningInternal = true
        isCompletedInternal = false
        currentRecordId = null

        dismissCompletionAlert()
        publishSnapshot()
        startInForeground()
        scheduleCompletionAlarmIfNeeded()
        startTickLoop()

        serviceScope.launch(Dispatchers.IO) {
            stateMutex.withLock {
                val db = NewBornDatabase.getDB(applicationContext)
                val baby = if (currentBabyId != null) {
                    db.babyDao().getByID(currentBabyId!!)
                } else {
                    val all = db.babyDao().getAll().firstOrNull().orEmpty()
                    val savedId = ActiveBabyPreferences.getActiveBabyId(applicationContext)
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
                ActivityReminderScheduler.refreshForBaby(applicationContext, baby.id)
                persistCurrentState()
                publishSnapshot()
                updateNotification()
                TimerWidgetHelper.requestAllTimerWidgetsUpdate(applicationContext)
            }
        }
    }

    private fun handlePause() {
        if (currentType == null || !isRunningInternal || isCompletedInternal) return
        val nowElapsed = SystemClock.elapsedRealtime()
        accumulatedMs = computeElapsedMillis(accumulatedMs, runStartedElapsedMs, nowElapsed, true)
        runStartedElapsedMs = 0L
        isRunningInternal = false
        timerJob?.cancel()
        cancelCompletionAlarm()

        persistCurrentState()
        publishSnapshot()
        startInForeground()
        TimerWidgetHelper.requestAllTimerWidgetsUpdate(this)
    }

    private fun handleResume() {
        if (currentType == null || isRunningInternal || isCompletedInternal) return
        runStartedElapsedMs = SystemClock.elapsedRealtime()
        isRunningInternal = true
        dismissCompletionAlert()

        persistCurrentState()
        publishSnapshot()
        startInForeground()
        scheduleCompletionAlarmIfNeeded()
        startTickLoop()
        TimerWidgetHelper.requestAllTimerWidgetsUpdate(this)
    }

    private fun handleExtend(extraSeconds: Long) {
        if (currentType == null) return
        val extraMs = extraSeconds * 1000L
        val currentTarget = targetDurationMs
        if (currentMode != TimerMode.COUNTDOWN || currentTarget == null || currentTarget <= 0L) {
            return
        }

        val nowElapsed = SystemClock.elapsedRealtime()
        val elapsedMs = computeElapsedMillis(accumulatedMs, runStartedElapsedMs, nowElapsed, isRunningInternal)
        targetDurationMs = maxOf(currentTarget, elapsedMs) + extraMs
        val wasCompleted = isCompletedInternal
        isCompletedInternal = false
        dismissCompletionAlert()

        if (wasCompleted) {
            accumulatedMs = elapsedMs
            runStartedElapsedMs = nowElapsed
            isRunningInternal = true
        }

        persistCurrentState()
        publishSnapshot()
        startInForeground()
        if (isRunningInternal) {
            scheduleCompletionAlarmIfNeeded()
            startTickLoop()
        }
        TimerWidgetHelper.requestAllTimerWidgetsUpdate(this)
    }

    private fun checkAndHandleCountdownCompletion() {
        if (currentType == null || isCompletedInternal) return
        val nowElapsed = SystemClock.elapsedRealtime()
        val elapsedMs = computeElapsedMillis(accumulatedMs, runStartedElapsedMs, nowElapsed, isRunningInternal)
        if (isCountdownComplete(currentMode, targetDurationMs, elapsedMs)) {
            handleCountdownCompleted()
        } else if (isRunningInternal) {
            scheduleCompletionAlarmIfNeeded()
        }
    }

    private fun handleCountdownCompleted() {
        if (currentType == null || isCompletedInternal) return
        val target = targetDurationMs ?: return
        accumulatedMs = target
        runStartedElapsedMs = 0L
        isRunningInternal = false
        isCompletedInternal = true
        timerJob?.cancel()
        cancelCompletionAlarm()

        persistCurrentState()
        publishSnapshot()
        startInForeground()
        showCompletionAlertNotification(target)
        TimerWidgetHelper.requestAllTimerWidgetsUpdate(this)
    }

    private fun handleStopAndSave(notes: String?) {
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
        val clampedElapsedMs = if (currentMode == TimerMode.COUNTDOWN && targetDurationMs != null && isCompletedInternal) {
            targetDurationMs!!
        } else {
            finalElapsedMs
        }
        val finalElapsedSeconds = clampedElapsedMs / 1000L
        val recordIdToFinalize = currentRecordId
        val babyIdToRefresh = currentBabyId
        val recordStart = startTime ?: LocalDateTime.now()
        val savedStop = computeSavedStopTime(recordStart, finalElapsedSeconds)

        timerJob?.cancel()
        cancelCompletionAlarm()
        dismissCompletionAlert()
        clearSessionStateImmediately()

        serviceScope.launch(Dispatchers.IO) {
            stateMutex.withLock {
                if (recordIdToFinalize != null && recordIdToFinalize > 0L) {
                    val db = NewBornDatabase.getDB(applicationContext)
                    when (snapshotType) {
                        TimerSessionType.FEEDING -> {
                            val existing = db.breastFeedingRecordDao().getById(recordIdToFinalize.toInt())
                            if (existing != null) {
                                db.breastFeedingRecordDao().update(
                                    existing.copy(stopTime = savedStop, notes = normalizeActivityNotes(notes))
                                )
                            }
                        }
                        TimerSessionType.SLEEPING -> {
                            val existing = db.sleepingRecordDao().getById(recordIdToFinalize.toInt())
                            if (existing != null) {
                                db.sleepingRecordDao().update(
                                    existing.copy(stopTime = savedStop, notes = normalizeActivityNotes(notes))
                                )
                            }
                        }
                    }
                }
                babyIdToRefresh?.let { ActivityReminderScheduler.refreshForBaby(applicationContext, it) }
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
        val babyIdToRefresh = currentBabyId
        timerJob?.cancel()
        cancelCompletionAlarm()
        dismissCompletionAlert()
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
                babyIdToRefresh?.let { ActivityReminderScheduler.refreshForBaby(applicationContext, it) }
                TimerWidgetHelper.requestAllTimerWidgetsUpdate(applicationContext)
                stopSelf()
            }
        }
    }

    private fun clearSessionStateLocked(removeForeground: Boolean) {
        currentType = null
        currentMode = TimerMode.STOPWATCH
        targetDurationMs = null
        currentRecordId = null
        currentBabyId = null
        currentBabyName = null
        currentSide = null
        startTime = null
        accumulatedMs = 0L
        runStartedElapsedMs = 0L
        isRunningInternal = false
        isCompletedInternal = false
        timerJob?.cancel()
        cancelCompletionAlarm()
        dismissCompletionAlert()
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
        currentMode = TimerMode.STOPWATCH
        targetDurationMs = null
        currentRecordId = null
        currentBabyId = null
        currentBabyName = null
        currentSide = null
        startTime = null
        accumulatedMs = 0L
        runStartedElapsedMs = 0L
        isRunningInternal = false
        isCompletedInternal = false
        ActiveTimerPreferences.clear(applicationContext)
        _activeSession.value = ActiveTimerSnapshot()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        TimerWidgetHelper.requestAllTimerWidgetsUpdate(applicationContext)
    }

    private fun startTickLoop() {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            while (isRunningInternal && currentType != null) {
                val nowElapsed = SystemClock.elapsedRealtime()
                val elapsedMs = computeElapsedMillis(accumulatedMs, runStartedElapsedMs, nowElapsed, true)
                if (isCountdownComplete(currentMode, targetDurationMs, elapsedMs)) {
                    handleCountdownCompleted()
                    break
                }
                publishSnapshot()
                delay(1000L)
            }
        }
    }

    private fun scheduleCompletionAlarmIfNeeded() {
        val target = targetDurationMs
        if (currentMode != TimerMode.COUNTDOWN || target == null || target <= 0L || !isRunningInternal || isCompletedInternal) {
            cancelCompletionAlarm()
            return
        }
        val nowElapsed = SystemClock.elapsedRealtime()
        val elapsedMs = computeElapsedMillis(accumulatedMs, runStartedElapsedMs, nowElapsed, true)
        val remainingMs = computeRemainingMillis(target, elapsedMs)
        if (remainingMs <= 0L) {
            handleCountdownCompleted()
            return
        }
        val alarmManager = getSystemService(ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, StopWatchService::class.java).apply {
            action = ACTION_CHECK_COMPLETION
        }
        val pi = PendingIntent.getService(
            this,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            nowElapsed + remainingMs,
            pi
        )
    }

    private fun cancelCompletionAlarm() {
        val alarmManager = getSystemService(ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, StopWatchService::class.java).apply {
            action = ACTION_CHECK_COMPLETION
        }
        val pi = PendingIntent.getService(
            this,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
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
                mode = currentMode,
                targetDurationMs = targetDurationMs,
                recordId = recordId,
                babyId = babyId,
                babyName = currentBabyName,
                breastSide = currentSide,
                accumulatedMs = accumulatedMs,
                runStartedElapsedMs = runStartedElapsedMs,
                isRunning = isRunningInternal,
                isCompleted = isCompletedInternal,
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
        val rawElapsedMs = computeElapsedMillis(
            accumulatedMs = accumulatedMs,
            runStartedElapsedMs = runStartedElapsedMs,
            nowElapsedMs = nowElapsed,
            isRunning = isRunningInternal
        )
        val target = targetDurationMs
        val isCountdown = currentMode == TimerMode.COUNTDOWN && target != null && target > 0L
        val elapsedMs = if (isCountdown && isCompletedInternal) target!! else rawElapsedMs
        val remainingMs = if (isCountdown) computeRemainingMillis(target!!, elapsedMs) else null
        val baseMs = when {
            !isRunningInternal -> null
            isCountdown && remainingMs != null -> computeCountdownChronometerBaseMs(nowElapsed, remainingMs)
            else -> computeChronometerBaseMs(nowElapsed, elapsedMs)
        }

        _activeSession.value = ActiveTimerSnapshot(
            sessionType = type,
            mode = currentMode,
            targetDurationSeconds = target?.div(1000L),
            recordId = currentRecordId,
            babyId = currentBabyId,
            babyName = currentBabyName,
            breastSide = currentSide,
            elapsedSeconds = elapsedMs / 1000L,
            isRunning = isRunningInternal,
            isPaused = !isRunningInternal && !isCompletedInternal,
            isCompleted = isCompletedInternal,
            chronometerBaseMs = baseMs,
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

    private fun buildOpenTimerPendingIntent(): PendingIntent {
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
        return PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildSessionTitle(): String {
        val baseTitle = when (currentType) {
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
        return if (!currentBabyName.isNullOrBlank()) "$currentBabyName • $baseTitle" else baseTitle
    }

    private fun buildExtendPendingIntent(requestCode: Int): PendingIntent {
        val intent = Intent(this, StopWatchService::class.java).apply {
            action = ACTION_EXTEND
            putExtra(EXTRA_EXTEND_SECONDS, DEFAULT_EXTEND_SECONDS)
        }
        return PendingIntent.getForegroundService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildStopPendingIntent(requestCode: Int): PendingIntent {
        val intent = Intent(this, StopWatchService::class.java).apply {
            action = ACTION_STOP_AND_SAVE
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildNotification(): Notification {
        val contentPi = buildOpenTimerPendingIntent()
        val title = buildSessionTitle()
        val nowElapsed = SystemClock.elapsedRealtime()
        val elapsedMs = computeElapsedMillis(accumulatedMs, runStartedElapsedMs, nowElapsed, isRunningInternal)
        val target = targetDurationMs
        val isCountdown = currentMode == TimerMode.COUNTDOWN && target != null && target > 0L
        val remainingMs = if (isCountdown) computeRemainingMillis(target!!, elapsedMs) else null
        val elapsedSeconds = elapsedMs / 1000L
        val remainingSeconds = remainingMs?.div(1000L)

        val contentText = when {
            isCompletedInternal -> getString(R.string.timer_times_up)
            isCountdown && isRunningInternal && target != null ->
                getString(R.string.timer_counting_down_label, formatDurationPreset((target / 60_000L).toInt()))
            isCountdown && remainingSeconds != null ->
                getString(R.string.timer_paused_left_format, remainingSeconds.formatTime())
            isRunningInternal -> getString(R.string.timer_running_label)
            else -> getString(R.string.timer_paused_format, elapsedSeconds.formatTime())
        }

        val builder = NotificationCompat.Builder(this, NewBornMonitorApplication.TIMER_CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(contentText)
            .setSmallIcon(R.drawable.ic_timer_notification)
            .setContentIntent(contentPi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)

        if (isCompletedInternal) {
            builder
                .addAction(
                    android.R.drawable.ic_input_add,
                    getString(R.string.timer_extend_5m),
                    buildExtendPendingIntent(3)
                )
                .addAction(
                    android.R.drawable.ic_menu_save,
                    getString(R.string.stop_and_save),
                    buildStopPendingIntent(2)
                )
        } else {
            val toggleActionIntent = Intent(this, StopWatchService::class.java).apply {
                action = if (isRunningInternal) ACTION_PAUSE else ACTION_RESUME
            }
            val togglePi = PendingIntent.getService(
                this,
                1,
                toggleActionIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder
                .addAction(
                    if (isRunningInternal) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                    getString(if (isRunningInternal) R.string.timer_pause else R.string.timer_resume),
                    togglePi
                )
                .addAction(
                    android.R.drawable.ic_menu_save,
                    getString(R.string.stop_and_save),
                    buildStopPendingIntent(2)
                )
        }

        if (isRunningInternal) {
            if (isCountdown && remainingMs != null) {
                builder
                    .setShowWhen(true)
                    .setUsesChronometer(true)
                    .setChronometerCountDown(true)
                    .setWhen(System.currentTimeMillis() + remainingMs)
            } else {
                builder
                    .setShowWhen(true)
                    .setUsesChronometer(true)
                    .setChronometerCountDown(false)
                    .setWhen(System.currentTimeMillis() - elapsedMs)
            }
        } else {
            builder
                .setShowWhen(false)
                .setUsesChronometer(false)
        }

        return builder.build()
    }

    private fun showCompletionAlertNotification(targetMs: Long) {
        if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) return
        val formattedTarget = formatDurationPreset((targetMs / 60_000L).toInt())
        val alert = NotificationCompat.Builder(this, NewBornMonitorApplication.TIMER_ALERT_CHANNEL_ID)
            .setContentTitle("${buildSessionTitle()} • ${getString(R.string.timer_times_up)}")
            .setContentText(getString(R.string.timer_complete_alert_body, formattedTarget))
            .setSmallIcon(R.drawable.ic_timer_notification)
            .setContentIntent(buildOpenTimerPendingIntent())
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .addAction(
                android.R.drawable.ic_input_add,
                getString(R.string.timer_extend_5m),
                buildExtendPendingIntent(13)
            )
            .addAction(
                android.R.drawable.ic_menu_save,
                getString(R.string.stop_and_save),
                buildStopPendingIntent(12)
            )
            .build()
        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(ALERT_NOTIFICATION_ID, alert)
    }

    private fun dismissCompletionAlert() {
        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel(ALERT_NOTIFICATION_ID)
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
        const val ALERT_NOTIFICATION_ID = 1002
        private const val ALARM_REQUEST_CODE = 1099

        const val ACTION_START = "ACTION_START"
        const val ACTION_PAUSE = "ACTION_PAUSE"
        const val ACTION_RESUME = "ACTION_RESUME"
        const val ACTION_TOGGLE_PAUSE = "ACTION_TOGGLE_PAUSE"
        const val ACTION_EXTEND = "ACTION_EXTEND"
        const val ACTION_CHECK_COMPLETION = "ACTION_CHECK_COMPLETION"
        const val ACTION_STOP_AND_SAVE = "ACTION_STOP_AND_SAVE"
        const val ACTION_DISCARD = "ACTION_DISCARD"

        const val EXTRA_SESSION_TYPE = "EXTRA_SESSION_TYPE"
        const val EXTRA_TIMER_MODE = "EXTRA_TIMER_MODE"
        const val EXTRA_TARGET_DURATION_SECONDS = "EXTRA_TARGET_DURATION_SECONDS"
        const val EXTRA_EXTEND_SECONDS = "EXTRA_EXTEND_SECONDS"
        const val EXTRA_BABY_ID = "EXTRA_BABY_ID"
        const val EXTRA_BABY_NAME = "EXTRA_BABY_NAME"
        const val EXTRA_BREAST_SIDE = "EXTRA_BREAST_SIDE"
        const val EXTRA_NOTES = "EXTRA_NOTES"

        const val EXTRA_OPEN_FEEDING_BABY_ID = "extra_open_feeding_baby_id"
        const val EXTRA_OPEN_SLEEPING_BABY_ID = "extra_open_sleeping_baby_id"

        private val _activeSession = MutableStateFlow(ActiveTimerSnapshot())
        val activeSession: StateFlow<ActiveTimerSnapshot> = _activeSession.asStateFlow()

        fun hydrateFromPrefs(context: Context) {
            if (_activeSession.value.hasActiveSession) return
            val persisted = ActiveTimerPreferences.load(context) ?: return
            val nowElapsed = SystemClock.elapsedRealtime()
            val rawElapsedMs = computeElapsedMillis(
                accumulatedMs = persisted.accumulatedMs,
                runStartedElapsedMs = persisted.runStartedElapsedMs,
                nowElapsedMs = nowElapsed,
                isRunning = persisted.isRunning
            )
            val target = persisted.targetDurationMs
            val isCountdown = persisted.mode == TimerMode.COUNTDOWN && target != null && target > 0L
            val completed = persisted.isCompleted || isCountdownComplete(persisted.mode, target, rawElapsedMs)
            val elapsedMs = if (isCountdown && completed) target!! else rawElapsedMs
            val remainingMs = if (isCountdown) computeRemainingMillis(target!!, elapsedMs) else null
            val running = persisted.isRunning && !completed
            val baseMs = when {
                !running -> null
                isCountdown && remainingMs != null -> computeCountdownChronometerBaseMs(nowElapsed, remainingMs)
                else -> computeChronometerBaseMs(nowElapsed, elapsedMs)
            }
            _activeSession.value = ActiveTimerSnapshot(
                sessionType = persisted.sessionType,
                mode = persisted.mode,
                targetDurationSeconds = target?.div(1000L),
                recordId = persisted.recordId,
                babyId = persisted.babyId,
                babyName = persisted.babyName,
                breastSide = persisted.breastSide,
                elapsedSeconds = elapsedMs / 1000L,
                isRunning = running,
                isPaused = !running && !completed,
                isCompleted = completed,
                chronometerBaseMs = baseMs,
                startTimeIso = persisted.startTimeIso
            )
        }

        fun startSession(
            context: Context,
            sessionType: TimerSessionType,
            babyId: Int,
            babyName: String? = null,
            breastSide: BreastSide? = null,
            mode: TimerMode = TimerMode.STOPWATCH,
            targetDurationSeconds: Long? = null
        ) {
            val intent = Intent(context, StopWatchService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_SESSION_TYPE, sessionType.name)
                putExtra(EXTRA_BABY_ID, babyId)
                putExtra(EXTRA_TIMER_MODE, mode.name)
                if (mode == TimerMode.COUNTDOWN && targetDurationSeconds != null && targetDurationSeconds > 0L) {
                    putExtra(EXTRA_TARGET_DURATION_SECONDS, targetDurationSeconds)
                }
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

        fun extendSession(context: Context, extraSeconds: Long = DEFAULT_EXTEND_SECONDS) {
            val intent = Intent(context, StopWatchService::class.java).apply {
                action = ACTION_EXTEND
                putExtra(EXTRA_EXTEND_SECONDS, extraSeconds)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopAndSaveSession(context: Context, notes: String? = null) {
            val intent = Intent(context, StopWatchService::class.java).apply {
                action = ACTION_STOP_AND_SAVE
                if (notes != null) putExtra(EXTRA_NOTES, notes)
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
