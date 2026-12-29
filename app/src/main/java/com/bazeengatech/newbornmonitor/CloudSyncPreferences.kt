package com.bazeengatech.newbornmonitor

import android.content.Context
import androidx.core.content.edit
import java.util.UUID

data class CloudSyncSettings(
    val enabled: Boolean = false,
    val apiBaseUrl: String = BuildConfig.WEB_API_BASE_URL,
    val accessToken: String? = null,
    val email: String? = null,
    val deviceId: String = "",
    val selectedFamilyId: String? = null
)

data class CloudRecordSyncState(
    val version: Int,
    val fingerprint: String,
    val remotePayload: String = "{}",
    val localBabyId: Int = 0,
    val kind: String = "",
    val localId: Int = 0
)

object CloudSyncPreferences {
    private const val FILE = "backend_cloud_sync"
    private const val ENABLED = "enabled"
    private const val ACCESS_TOKEN = "access_token"
    private const val EMAIL = "email"
    private const val DEVICE_ID = "device_id"
    private const val SELECTED_FAMILY_ID = "selected_family_id"

    fun get(context: Context): CloudSyncSettings {
        val values = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val deviceId = values.getString(DEVICE_ID, null) ?: UUID.randomUUID().toString().also {
            values.edit { putString(DEVICE_ID, it) }
        }
        return CloudSyncSettings(
            enabled = values.getBoolean(ENABLED, false),
            apiBaseUrl = BuildConfig.WEB_API_BASE_URL,
            accessToken = values.getString(ACCESS_TOKEN, null),
            email = values.getString(EMAIL, null),
            deviceId = deviceId,
            selectedFamilyId = values.getString(SELECTED_FAMILY_ID, null)
        )
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit { putBoolean(ENABLED, enabled) }
    }

    fun saveSession(context: Context, email: String, accessToken: String) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit {
            putString(EMAIL, email)
            putString(ACCESS_TOKEN, accessToken)
        }
    }

    fun clearSession(context: Context) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit {
            remove(EMAIL)
            remove(ACCESS_TOKEN)
            remove(SELECTED_FAMILY_ID)
            putBoolean(ENABLED, false)
        }
    }

    fun setSelectedFamilyId(context: Context, familyId: String?) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit {
            if (familyId.isNullOrBlank()) remove(SELECTED_FAMILY_ID)
            else putString(SELECTED_FAMILY_ID, familyId)
        }
    }

    fun recordExternalId(context: Context, kind: String, localId: Int, babyId: Int): String {
        val mapped = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString("external:$kind:$localId", null)
        if (mapped != null) return mapped
        val deviceId = get(context).deviceId
        return "$deviceId:$kind:$babyId:$localId"
    }

    fun saveExternalMapping(context: Context, kind: String, localId: Int, externalId: String) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit {
            putString("external:$kind:$localId", externalId)
        }
    }

    fun babyExternalId(context: Context, localId: Int): String {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString("baby_external:$localId", null)?.let { return it }
        val deviceId = get(context).deviceId
        return "$deviceId:baby:$localId"
    }

    fun saveBabyExternalId(context: Context, localId: Int, externalId: String) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit { putString("baby_external:$localId", externalId) }
    }

    fun savedBabyExternalId(context: Context, localId: Int): String? =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString("baby_external:$localId", null)

    fun localBabyIdForExternalId(context: Context, externalId: String): Int? =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).all.entries.firstNotNullOfOrNull { (key, value) ->
            if (key.startsWith("baby_external:") && value == externalId) key.removePrefix("baby_external:").toIntOrNull() else null
        }

    fun recordState(context: Context, externalId: String): CloudRecordSyncState? {
        val values = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val version = values.getInt("version:$externalId", 0)
        val fingerprint = values.getString("fingerprint:$externalId", null) ?: return null
        return CloudRecordSyncState(version, fingerprint, values.getString("payload:$externalId", "{}") ?: "{}")
    }

    fun saveRecordState(context: Context, externalId: String, state: CloudRecordSyncState) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit {
            putInt("version:$externalId", state.version)
            putString("fingerprint:$externalId", state.fingerprint)
            putString("payload:$externalId", state.remotePayload)
            putInt("baby:$externalId", state.localBabyId)
            putString("kind:$externalId", state.kind)
            putInt("local:$externalId", state.localId)
        }
    }

    fun syncedRecords(context: Context, babyId: Int, kind: String): List<Pair<Int, String>> {
        val values = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).all
        return values.keys.asSequence()
            .filter { it.startsWith("version:") }
            .map { it.removePrefix("version:") }
            .filter { values["baby:$it"] == babyId && values["kind:$it"] == kind }
            .mapNotNull { externalId -> (values["local:$externalId"] as? Int)?.let { it to externalId } }
            .toList()
    }

    fun skipNextPush(context: Context, externalId: String) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit { putBoolean("skip:$externalId", true) }
    }

    fun consumeSkipPush(context: Context, externalId: String): Boolean {
        val values = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val shouldSkip = values.getBoolean("skip:$externalId", false)
        if (shouldSkip) values.edit { remove("skip:$externalId") }
        return shouldSkip
    }
}
