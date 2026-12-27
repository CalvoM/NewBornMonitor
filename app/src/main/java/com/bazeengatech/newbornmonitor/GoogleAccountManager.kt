package com.bazeengatech.newbornmonitor

import android.accounts.Account
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import com.google.android.gms.auth.api.identity.AuthorizationClient
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.RevokeAccessRequest
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class GoogleDriveAccountState(
    val isConnected: Boolean = false,
    val email: String? = null,
    val lastBackupTimeIso: String? = null
)

sealed interface DriveAuthorizationResult {
    data class Authorized(val accessToken: String) : DriveAuthorizationResult
    data class NeedsResolution(val pendingIntent: PendingIntent) : DriveAuthorizationResult
    data class Failure(val message: String) : DriveAuthorizationResult
}

sealed interface DriveOperationResult<out T> {
    data class Success<T>(val value: T) : DriveOperationResult<T>
    data class NeedsAuthorization(val pendingIntent: PendingIntent) : DriveOperationResult<Nothing>
    data class Failure(val message: String) : DriveOperationResult<Nothing>
}

class GoogleAccountManager(
    private val context: Context,
    private val driveClient: GoogleDriveClient = GoogleDriveClient(),
    private val databaseBackupManager: DatabaseBackupManager = DatabaseBackupManager(context)
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val authorizationClient: AuthorizationClient
        get() = Identity.getAuthorizationClient(context)

    private val driveScope: Scope = Scope(GoogleDriveClient.DRIVE_FILE_SCOPE)

    private val _accountState = MutableStateFlow(readAccountState())
    val accountState: StateFlow<GoogleDriveAccountState> = _accountState.asStateFlow()

    @Volatile
    private var cachedAccessToken: String? = null

    fun refreshAccountState() {
        _accountState.value = readAccountState()
    }

    suspend fun authorizeDrive(): DriveAuthorizationResult = withContext(Dispatchers.IO) {
        try {
            val request = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(driveScope))
                .build()
            val result = authorizationClient.authorize(request).awaitResult()
            if (result.hasResolution()) {
                val pendingIntent = result.pendingIntent
                    ?: return@withContext DriveAuthorizationResult.Failure(
                        "Unable to launch Google Drive authorization"
                    )
                DriveAuthorizationResult.NeedsResolution(pendingIntent)
            } else {
                val token = result.accessToken
                if (token.isNullOrBlank()) {
                    DriveAuthorizationResult.Failure("No Google Drive access token received")
                } else {
                    cachedAccessToken = token
                    DriveAuthorizationResult.Authorized(token)
                }
            }
        } catch (e: Exception) {
            DriveAuthorizationResult.Failure(formatAuthError(e))
        }
    }

    fun extractAccessTokenFromIntent(intent: Intent?): Result<String> {
        if (intent == null) {
            return Result.failure(Exception("Google Drive authorization returned no result"))
        }
        return try {
            val result = authorizationClient.getAuthorizationResultFromIntent(intent)
            val token = result.accessToken
            if (token.isNullOrBlank()) {
                Result.failure(Exception("No Google Drive access token received"))
            } else {
                cachedAccessToken = token
                Result.success(token)
            }
        } catch (e: Exception) {
            Result.failure(Exception(formatAuthError(e), e))
        }
    }

    suspend fun completeConnection(accessToken: String): Result<GoogleDriveAccountState> =
        withContext(Dispatchers.IO) {
            try {
                // Verify the token works against Google Drive and fetch the owning account email.
                val userInfo = driveClient.getUserInfo(accessToken)
                val email = userInfo?.emailAddress?.takeIf { it.isNotBlank() }
                    ?: prefs.getString(KEY_LINKED_EMAIL, null)
                val existingBackup = runCatching {
                    driveClient.findLatestBackupFile(accessToken)
                }.getOrNull()

                val editor = prefs.edit().putBoolean(KEY_IS_CONNECTED, true)
                if (email != null) {
                    editor.putString(KEY_LINKED_EMAIL, email)
                }
                if (existingBackup?.modifiedTime != null) {
                    editor.putString(KEY_LAST_BACKUP_ISO, existingBackup.modifiedTime)
                }
                editor.apply()

                val newState = readAccountState()
                _accountState.value = newState
                BackupSchedulePreferences.clearStatusWarning(context)
                Result.success(newState)
            } catch (e: Exception) {
                if (e is DriveApiException && e.statusCode == 401) {
                    clearCachedToken(accessToken)
                }
                Result.failure(e)
            }
        }

    suspend fun disconnect(): Unit = withContext(Dispatchers.IO) {
        val token = cachedAccessToken
        val email = _accountState.value.email
        cachedAccessToken = null

        if (!token.isNullOrBlank()) {
            runCatching { clearCachedToken(token) }
        }
        if (!email.isNullOrBlank()) {
            runCatching {
                val revokeRequest = RevokeAccessRequest.builder()
                    .setAccount(Account(email, GOOGLE_ACCOUNT_TYPE))
                    .setScopes(listOf(driveScope))
                    .build()
                authorizationClient.revokeAccess(revokeRequest).awaitResult()
            }
        }

        runCatching { PeriodicDriveBackupScheduler.cancel(context) }
        BackupSchedulePreferences.resetToOff(context)

        prefs.edit()
            .remove(KEY_IS_CONNECTED)
            .remove(KEY_LINKED_EMAIL)
            .remove(KEY_LAST_BACKUP_ISO)
            .apply()
        _accountState.value = GoogleDriveAccountState()
    }

    suspend fun backupToGoogleDrive(
        providedToken: String? = null
    ): DriveOperationResult<DriveFileMetadata> = backupMutex.withLock {
        withContext(Dispatchers.IO) {
            val token = when (val auth = resolveToken(providedToken)) {
                is DriveAuthorizationResult.Authorized -> auth.accessToken
                is DriveAuthorizationResult.NeedsResolution -> {
                    return@withContext DriveOperationResult.NeedsAuthorization(auth.pendingIntent)
                }
                is DriveAuthorizationResult.Failure -> {
                    return@withContext DriveOperationResult.Failure(auth.message)
                }
            }

            val snapshotFile = File(context.cacheDir, BACKUP_SNAPSHOT_FILE_NAME)
            try {
                val snapshotResult = databaseBackupManager.createSnapshotFile(snapshotFile)
                val fileToUpload = snapshotResult.getOrElse { error ->
                    return@withContext DriveOperationResult.Failure(
                        error.message ?: "Failed to prepare database backup"
                    )
                }

                val uploaded = executeWithTokenRetry(token, allowRetry = providedToken == null) { activeToken ->
                    ensureConnectedMetadata(activeToken)
                    driveClient.uploadBackup(activeToken, fileToUpload)
                }

                val lastBackupIso = uploaded.modifiedTime ?: java.time.Instant.now().toString()
                prefs.edit()
                    .putBoolean(KEY_IS_CONNECTED, true)
                    .putString(KEY_LAST_BACKUP_ISO, lastBackupIso)
                    .apply()
                _accountState.value = readAccountState()
                BackupSchedulePreferences.clearStatusWarning(context)

                DriveOperationResult.Success(uploaded)
            } catch (e: DriveApiException) {
                if (e.statusCode == 401) {
                    clearCachedToken(token)
                    val reauth = authorizeDrive()
                    if (reauth is DriveAuthorizationResult.NeedsResolution) {
                        return@withContext DriveOperationResult.NeedsAuthorization(reauth.pendingIntent)
                    }
                }
                DriveOperationResult.Failure(e.message)
            } catch (e: Exception) {
                DriveOperationResult.Failure(e.message ?: "Google Drive backup failed")
            } finally {
                snapshotFile.delete()
            }
        }
    }

    suspend fun restoreFromGoogleDrive(
        providedToken: String? = null
    ): DriveOperationResult<DriveFileMetadata> = withContext(Dispatchers.IO) {
        val token = when (val auth = resolveToken(providedToken)) {
            is DriveAuthorizationResult.Authorized -> auth.accessToken
            is DriveAuthorizationResult.NeedsResolution -> {
                return@withContext DriveOperationResult.NeedsAuthorization(auth.pendingIntent)
            }
            is DriveAuthorizationResult.Failure -> {
                return@withContext DriveOperationResult.Failure(auth.message)
            }
        }

        val downloadFile = File(context.cacheDir, RESTORE_TEMP_FILE_NAME)
        try {
            val metadata = executeWithTokenRetry(token, allowRetry = providedToken == null) { activeToken ->
                ensureConnectedMetadata(activeToken)
                val latest = driveClient.findLatestBackupFile(activeToken)
                    ?: throw IllegalStateException("No backup found in Google Drive")
                driveClient.downloadBackup(activeToken, latest.id, downloadFile)
                latest
            }

            val restoreResult = databaseBackupManager.replaceDatabaseFromFile(downloadFile)
            restoreResult.getOrElse { error ->
                return@withContext DriveOperationResult.Failure(
                    error.message ?: "Failed to restore downloaded database"
                )
            }

            if (metadata.modifiedTime != null) {
                prefs.edit()
                    .putBoolean(KEY_IS_CONNECTED, true)
                    .putString(KEY_LAST_BACKUP_ISO, metadata.modifiedTime)
                    .apply()
                _accountState.value = readAccountState()
            }

            DriveOperationResult.Success(metadata)
        } catch (e: DriveApiException) {
            if (e.statusCode == 401) {
                clearCachedToken(token)
                val reauth = authorizeDrive()
                if (reauth is DriveAuthorizationResult.NeedsResolution) {
                    return@withContext DriveOperationResult.NeedsAuthorization(reauth.pendingIntent)
                }
            }
            DriveOperationResult.Failure(e.message)
        } catch (e: Exception) {
            DriveOperationResult.Failure(e.message ?: "Google Drive restore failed")
        } finally {
            downloadFile.delete()
        }
    }

    private suspend fun resolveToken(providedToken: String?): DriveAuthorizationResult {
        if (!providedToken.isNullOrBlank()) {
            cachedAccessToken = providedToken
            return DriveAuthorizationResult.Authorized(providedToken)
        }
        return authorizeDrive()
    }

    private suspend fun <T> executeWithTokenRetry(
        initialToken: String,
        allowRetry: Boolean,
        block: suspend (String) -> T
    ): T {
        return try {
            block(initialToken)
        } catch (e: DriveApiException) {
            if (e.statusCode == 401 && allowRetry) {
                clearCachedToken(initialToken)
                when (val retryAuth = authorizeDrive()) {
                    is DriveAuthorizationResult.Authorized -> block(retryAuth.accessToken)
                    else -> throw e
                }
            } else {
                throw e
            }
        }
    }

    private suspend fun ensureConnectedMetadata(accessToken: String) {
        if (!_accountState.value.isConnected || _accountState.value.email == null) {
            val userInfo = runCatching { driveClient.getUserInfo(accessToken) }.getOrNull()
            val email = userInfo?.emailAddress?.takeIf { it.isNotBlank() }
            val editor = prefs.edit().putBoolean(KEY_IS_CONNECTED, true)
            if (email != null) {
                editor.putString(KEY_LINKED_EMAIL, email)
            }
            editor.apply()
            _accountState.value = readAccountState()
        }
    }

    private suspend fun clearCachedToken(token: String) {
        if (cachedAccessToken == token) {
            cachedAccessToken = null
        }
        runCatching {
            val request = ClearTokenRequest.builder()
                .setToken(token)
                .build()
            authorizationClient.clearToken(request).awaitResult()
        }
    }

    private fun readAccountState(): GoogleDriveAccountState {
        return GoogleDriveAccountState(
            isConnected = prefs.getBoolean(KEY_IS_CONNECTED, false),
            email = prefs.getString(KEY_LINKED_EMAIL, null),
            lastBackupTimeIso = prefs.getString(KEY_LAST_BACKUP_ISO, null)
        )
    }

    private fun formatAuthError(e: Exception): String {
        val rawMessage = e.message.orEmpty()
        if (rawMessage.contains("UNREGISTERED_ON_API_CONSOLE", ignoreCase = true)) {
            return "App is not registered in Google Cloud Console (check package name & SHA-1)."
        }
        if (e is ApiException) {
            return when (e.statusCode) {
                CommonStatusCodes.DEVELOPER_ERROR ->
                    "Google Drive OAuth is not configured for this app build (package name / SHA-1)."
                CommonStatusCodes.CANCELED ->
                    "Google Drive sign-in was cancelled."
                CommonStatusCodes.NETWORK_ERROR ->
                    "Network error. Check your internet connection and try again."
                CommonStatusCodes.SIGN_IN_REQUIRED ->
                    "Please connect your Google Drive account first."
                else -> e.localizedMessage ?: "Authorization error (${e.statusCode})"
            }
        }
        return e.localizedMessage ?: e.message ?: "Google Drive authorization failed"
    }

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { exception ->
            if (cont.isActive) cont.resumeWithException(exception)
        }
        addOnCanceledListener {
            cont.cancel()
        }
    }

    companion object {
        private val backupMutex = Mutex()
        private const val PREFS_NAME = "google_account_prefs"
        private const val KEY_IS_CONNECTED = "is_drive_connected"
        private const val KEY_LINKED_EMAIL = "linked_google_email"
        private const val KEY_LAST_BACKUP_ISO = "last_drive_backup_iso"
        private const val GOOGLE_ACCOUNT_TYPE = "com.google"
        private const val BACKUP_SNAPSHOT_FILE_NAME = "drive_backup_snapshot.db"
        private const val RESTORE_TEMP_FILE_NAME = "drive_restore_download.db"
    }
}
