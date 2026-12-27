package com.bazeengatech.newbornmonitor

import androidx.work.NetworkType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class BackupScheduleTest {

    @Test
    fun backupFrequency_storageKeyRoundTripAndIntervals() {
        assertEquals(BackupFrequency.OFF, BackupFrequency.fromStorageKey("off"))
        assertEquals(BackupFrequency.ONCE_DAILY, BackupFrequency.fromStorageKey("daily"))
        assertEquals(BackupFrequency.TWICE_DAILY, BackupFrequency.fromStorageKey("twice_daily"))
        assertEquals(BackupFrequency.OFF, BackupFrequency.fromStorageKey(null))
        assertEquals(BackupFrequency.OFF, BackupFrequency.fromStorageKey("unknown"))

        assertNull(BackupFrequency.OFF.intervalHours)
        assertNull(BackupFrequency.OFF.flexHours)
        assertEquals(24L, BackupFrequency.ONCE_DAILY.intervalHours)
        assertEquals(2L, BackupFrequency.ONCE_DAILY.flexHours)
        assertEquals(12L, BackupFrequency.TWICE_DAILY.intervalHours)
        assertEquals(1L, BackupFrequency.TWICE_DAILY.flexHours)
    }

    @Test
    fun autoBackupStatus_storageKeyRoundTrip() {
        assertEquals(AutoBackupStatus.NONE, AutoBackupStatus.fromStorageKey(null))
        assertEquals(AutoBackupStatus.NONE, AutoBackupStatus.fromStorageKey("bogus"))
        assertEquals(AutoBackupStatus.SUCCESS, AutoBackupStatus.fromStorageKey("success"))
        assertEquals(AutoBackupStatus.NEEDS_REAUTH, AutoBackupStatus.fromStorageKey("needs_reauth"))
        assertEquals(AutoBackupStatus.FAILED, AutoBackupStatus.fromStorageKey("failed"))
    }

    @Test
    fun buildConstraints_appliesWifiOnlyAndBatteryNotLow() {
        val wifiConstraints = PeriodicDriveBackupScheduler.buildConstraints(wifiOnly = true)
        assertEquals(NetworkType.UNMETERED, wifiConstraints.requiredNetworkType)
        assertTrue(wifiConstraints.requiresBatteryNotLow())

        val anyNetworkConstraints = PeriodicDriveBackupScheduler.buildConstraints(wifiOnly = false)
        assertEquals(NetworkType.CONNECTED, anyNetworkConstraints.requiredNetworkType)
        assertTrue(anyNetworkConstraints.requiresBatteryNotLow())
    }

    @Test
    fun buildPeriodicRequest_returnsNullWhenOffAndConfiguresIntervalsOtherwise() {
        assertNull(PeriodicDriveBackupScheduler.buildPeriodicRequest(BackupFrequency.OFF, true))

        val daily = PeriodicDriveBackupScheduler.buildPeriodicRequest(
            BackupFrequency.ONCE_DAILY,
            wifiOnly = true
        )
        assertNotNull(daily)
        assertEquals(TimeUnit.HOURS.toMillis(24), daily!!.workSpec.intervalDuration)
        assertEquals(TimeUnit.HOURS.toMillis(2), daily.workSpec.flexDuration)
        assertEquals(NetworkType.UNMETERED, daily.workSpec.constraints.requiredNetworkType)

        val twice = PeriodicDriveBackupScheduler.buildPeriodicRequest(
            BackupFrequency.TWICE_DAILY,
            wifiOnly = false
        )
        assertNotNull(twice)
        assertEquals(TimeUnit.HOURS.toMillis(12), twice!!.workSpec.intervalDuration)
        assertEquals(TimeUnit.HOURS.toMillis(1), twice.workSpec.flexDuration)
        assertEquals(NetworkType.CONNECTED, twice.workSpec.constraints.requiredNetworkType)
    }

    @Test
    fun decideBackupWorkerOutcome_skipsWhenDisconnectedOrOff() {
        val success = DriveOperationResult.Success(DriveFileMetadata(id = "f1"))
        assertEquals(
            WorkerOutcome.SKIP,
            decideBackupWorkerOutcome(
                isConnected = false,
                frequency = BackupFrequency.ONCE_DAILY,
                operationResult = success,
                runAttemptCount = 0
            )
        )
        assertEquals(
            WorkerOutcome.SKIP,
            decideBackupWorkerOutcome(
                isConnected = true,
                frequency = BackupFrequency.OFF,
                operationResult = success,
                runAttemptCount = 0
            )
        )
    }

    @Test
    fun decideBackupWorkerOutcome_handlesSuccessAndRetriesAndPermanentFailures() {
        val success = DriveOperationResult.Success(DriveFileMetadata(id = "f1"))
        assertEquals(
            WorkerOutcome.SUCCESS,
            decideBackupWorkerOutcome(
                isConnected = true,
                frequency = BackupFrequency.TWICE_DAILY,
                operationResult = success,
                runAttemptCount = 0
            )
        )

        val transientFailure = DriveOperationResult.Failure("Network error. Check connection.")
        assertEquals(
            WorkerOutcome.RETRY,
            decideBackupWorkerOutcome(
                isConnected = true,
                frequency = BackupFrequency.ONCE_DAILY,
                operationResult = transientFailure,
                runAttemptCount = 1,
                maxRetries = 3
            )
        )
        assertEquals(
            WorkerOutcome.FAILURE,
            decideBackupWorkerOutcome(
                isConnected = true,
                frequency = BackupFrequency.ONCE_DAILY,
                operationResult = transientFailure,
                runAttemptCount = 3,
                maxRetries = 3
            )
        )

        val permanentFailure = DriveOperationResult.Failure("Access to Google Drive was denied.")
        assertEquals(
            WorkerOutcome.FAILURE,
            decideBackupWorkerOutcome(
                isConnected = true,
                frequency = BackupFrequency.ONCE_DAILY,
                operationResult = permanentFailure,
                runAttemptCount = 0,
                maxRetries = 3
            )
        )
    }

    @Test
    fun isTransientBackupError_classifiesErrorsAccurately() {
        assertTrue(isTransientBackupError("Network error. Check your internet connection."))
        assertTrue(isTransientBackupError("Connection timed out"))
        assertTrue(isTransientBackupError("HTTP 503"))
        assertTrue(isTransientBackupError("HTTP 429"))
        assertFalse(isTransientBackupError("Access to Google Drive was denied."))
        assertFalse(isTransientBackupError("App is not registered in Google Cloud Console"))
    }
}
