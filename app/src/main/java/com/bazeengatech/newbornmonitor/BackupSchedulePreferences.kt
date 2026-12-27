package com.bazeengatech.newbornmonitor

import android.content.Context
import androidx.core.content.edit

enum class BackupFrequency(
    val storageKey: String,
    val intervalHours: Long?,
    val flexHours: Long?
) {
    OFF(storageKey = "off", intervalHours = null, flexHours = null),
    ONCE_DAILY(storageKey = "daily", intervalHours = 24L, flexHours = 2L),
    TWICE_DAILY(storageKey = "twice_daily", intervalHours = 12L, flexHours = 1L);

    companion object {
        fun fromStorageKey(key: String?): BackupFrequency =
            entries.firstOrNull { it.storageKey == key } ?: OFF
    }
}

enum class AutoBackupStatus(val storageKey: String) {
    NONE("none"),
    SUCCESS("success"),
    NEEDS_REAUTH("needs_reauth"),
    FAILED("failed");

    companion object {
        fun fromStorageKey(key: String?): AutoBackupStatus =
            entries.firstOrNull { it.storageKey == key } ?: NONE
    }
}

data class BackupScheduleState(
    val frequency: BackupFrequency = BackupFrequency.OFF,
    val wifiOnly: Boolean = true,
    val lastAutoBackupStatus: AutoBackupStatus = AutoBackupStatus.NONE,
    val lastAutoBackupError: String? = null,
    val lastAutoBackupTimeIso: String? = null,
    val reauthNotified: Boolean = false
)

object BackupSchedulePreferences {
    private const val PREFS_NAME = "google_drive_schedule_prefs"
    private const val KEY_FREQUENCY = "backup_frequency"
    private const val KEY_WIFI_ONLY = "wifi_only"
    private const val KEY_LAST_STATUS = "last_auto_backup_status"
    private const val KEY_LAST_ERROR = "last_auto_backup_error"
    private const val KEY_LAST_TIME_ISO = "last_auto_backup_time_iso"
    private const val KEY_REAUTH_NOTIFIED = "reauth_notified"

    fun getState(context: Context): BackupScheduleState {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return BackupScheduleState(
            frequency = BackupFrequency.fromStorageKey(prefs.getString(KEY_FREQUENCY, null)),
            wifiOnly = prefs.getBoolean(KEY_WIFI_ONLY, true),
            lastAutoBackupStatus = AutoBackupStatus.fromStorageKey(
                prefs.getString(KEY_LAST_STATUS, null)
            ),
            lastAutoBackupError = prefs.getString(KEY_LAST_ERROR, null),
            lastAutoBackupTimeIso = prefs.getString(KEY_LAST_TIME_ISO, null),
            reauthNotified = prefs.getBoolean(KEY_REAUTH_NOTIFIED, false)
        )
    }

    fun setFrequency(context: Context, frequency: BackupFrequency) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { putString(KEY_FREQUENCY, frequency.storageKey) }
    }

    fun setWifiOnly(context: Context, wifiOnly: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { putBoolean(KEY_WIFI_ONLY, wifiOnly) }
    }

    fun recordSuccess(context: Context, timestampIso: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit {
            putString(KEY_LAST_STATUS, AutoBackupStatus.SUCCESS.storageKey)
            remove(KEY_LAST_ERROR)
            putString(KEY_LAST_TIME_ISO, timestampIso)
            putBoolean(KEY_REAUTH_NOTIFIED, false)
        }
    }

    fun recordNeedsReauth(context: Context, markNotified: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit {
            putString(KEY_LAST_STATUS, AutoBackupStatus.NEEDS_REAUTH.storageKey)
            remove(KEY_LAST_ERROR)
            if (markNotified) {
                putBoolean(KEY_REAUTH_NOTIFIED, true)
            }
        }
    }

    fun recordFailure(context: Context, errorMessage: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit {
            putString(KEY_LAST_STATUS, AutoBackupStatus.FAILED.storageKey)
            putString(KEY_LAST_ERROR, errorMessage)
        }
    }

    fun clearStatusWarning(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit {
            putString(KEY_LAST_STATUS, AutoBackupStatus.NONE.storageKey)
            remove(KEY_LAST_ERROR)
            putBoolean(KEY_REAUTH_NOTIFIED, false)
        }
    }

    fun resetToOff(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit {
            putString(KEY_FREQUENCY, BackupFrequency.OFF.storageKey)
            putBoolean(KEY_WIFI_ONLY, true)
            putString(KEY_LAST_STATUS, AutoBackupStatus.NONE.storageKey)
            remove(KEY_LAST_ERROR)
            remove(KEY_LAST_TIME_ISO)
            putBoolean(KEY_REAUTH_NOTIFIED, false)
        }
    }
}
