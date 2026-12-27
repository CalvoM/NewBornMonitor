package com.bazeengatech.newbornmonitor

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

class DriveApiException(
    val statusCode: Int,
    override val message: String
) : Exception(message)

@Serializable
data class DriveUserInfo(
    val emailAddress: String? = null,
    val displayName: String? = null
)

@Serializable
data class DriveAboutResponse(
    val user: DriveUserInfo? = null
)

@Serializable
data class DriveFileMetadata(
    val id: String,
    val name: String = "",
    val mimeType: String? = null,
    val modifiedTime: String? = null,
    val size: String? = null
)

@Serializable
private data class DriveFileListResponse(
    val files: List<DriveFileMetadata> = emptyList()
)

@Serializable
private data class CreateFolderRequest(
    val name: String,
    val mimeType: String
)

@Serializable
private data class CreateFileMetadata(
    val name: String,
    val parents: List<String>
)

@Serializable
private data class UpdateFileMetadata(
    val name: String
)

@Serializable
private data class GoogleApiErrorEnvelope(
    val error: GoogleApiErrorBody? = null
)

@Serializable
private data class GoogleApiErrorBody(
    val message: String? = null,
    val status: String? = null
)

class GoogleDriveClient(
    private val baseUrl: String = DEFAULT_BASE_URL
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun getUserInfo(accessToken: String): DriveUserInfo? = withContext(Dispatchers.IO) {
        val url = "$baseUrl/drive/v3/about?fields=user(emailAddress,displayName)"
        val body = executeJsonRequest(url = url, method = "GET", accessToken = accessToken)
        json.decodeFromString<DriveAboutResponse>(body).user
    }

    suspend fun findBackupFolderId(accessToken: String): String? = withContext(Dispatchers.IO) {
        val query = "name = '${escapeDriveQueryValue(BACKUP_FOLDER_NAME)}' " +
            "and mimeType = '$FOLDER_MIME_TYPE' and trashed = false"
        findFirstMatchingFile(accessToken, query)?.id
    }

    suspend fun findOrCreateBackupFolderId(accessToken: String): String = withContext(Dispatchers.IO) {
        findBackupFolderId(accessToken)?.let { return@withContext it }

        val url = "$baseUrl/drive/v3/files?fields=id,name,mimeType"
        val payload = json.encodeToString(
            CreateFolderRequest(
                name = BACKUP_FOLDER_NAME,
                mimeType = FOLDER_MIME_TYPE
            )
        )
        val body = executeJsonRequest(
            url = url,
            method = "POST",
            accessToken = accessToken,
            jsonBody = payload
        )
        json.decodeFromString<DriveFileMetadata>(body).id
    }

    suspend fun findLatestBackupFile(accessToken: String): DriveFileMetadata? =
        withContext(Dispatchers.IO) {
            val folderId = findBackupFolderId(accessToken) ?: return@withContext null
            findBackupFileInFolder(accessToken, folderId)
        }

    suspend fun uploadBackup(
        accessToken: String,
        backupFile: File
    ): DriveFileMetadata = withContext(Dispatchers.IO) {
        if (!backupFile.exists() || backupFile.length() == 0L) {
            throw IllegalArgumentException("Backup file is missing or empty")
        }

        val folderId = findOrCreateBackupFolderId(accessToken)
        val existingFile = findBackupFileInFolder(accessToken, folderId)

        val url = if (existingFile != null) {
            "$baseUrl/upload/drive/v3/files/${existingFile.id}?uploadType=multipart&fields=id,name,modifiedTime,size"
        } else {
            "$baseUrl/upload/drive/v3/files?uploadType=multipart&fields=id,name,modifiedTime,size"
        }
        val metadataJson = if (existingFile != null) {
            json.encodeToString(UpdateFileMetadata(name = BACKUP_FILE_NAME))
        } else {
            json.encodeToString(
                CreateFileMetadata(
                    name = BACKUP_FILE_NAME,
                    parents = listOf(folderId)
                )
            )
        }

        val responseBody = executeMultipartUpload(
            url = url,
            isPatch = existingFile != null,
            accessToken = accessToken,
            metadataJson = metadataJson,
            file = backupFile,
            fileMimeType = BACKUP_MIME_TYPE
        )
        json.decodeFromString<DriveFileMetadata>(responseBody)
    }

    suspend fun downloadBackup(
        accessToken: String,
        fileId: String,
        destination: File
    ): Unit = withContext(Dispatchers.IO) {
        val url = "$baseUrl/drive/v3/files/${URLEncoder.encode(fileId, "UTF-8")}?alt=media"
        val connection = openConnection(url, method = "GET", accessToken = accessToken, readTimeoutMs = TRANSFER_TIMEOUT_MS)
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw createDriveApiException(code, readErrorBody(connection))
            }
            destination.parentFile?.mkdirs()
            connection.inputStream.use { input ->
                FileOutputStream(destination).use { output ->
                    input.copyTo(output, bufferSize = BUFFER_SIZE)
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun findBackupFileInFolder(
        accessToken: String,
        folderId: String
    ): DriveFileMetadata? {
        val query = "name = '${escapeDriveQueryValue(BACKUP_FILE_NAME)}' " +
            "and '${escapeDriveQueryValue(folderId)}' in parents and trashed = false"
        return findFirstMatchingFile(accessToken, query)
    }

    private fun findFirstMatchingFile(
        accessToken: String,
        query: String
    ): DriveFileMetadata? {
        val encodedQuery = URLEncoder.encode(query, "UTF-8")
        val url = "$baseUrl/drive/v3/files?q=$encodedQuery&spaces=drive&pageSize=1" +
            "&orderBy=modifiedTime%20desc&fields=files(id,name,mimeType,modifiedTime,size)"
        val body = executeJsonRequest(url = url, method = "GET", accessToken = accessToken)
        return json.decodeFromString<DriveFileListResponse>(body).files.firstOrNull()
    }

    private fun executeJsonRequest(
        url: String,
        method: String,
        accessToken: String,
        jsonBody: String? = null
    ): String {
        val connection = openConnection(url, method = method, accessToken = accessToken)
        try {
            if (jsonBody != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                connection.outputStream.use { output ->
                    output.write(jsonBody.toByteArray(Charsets.UTF_8))
                }
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                throw createDriveApiException(code, readErrorBody(connection))
            }
            return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun executeMultipartUpload(
        url: String,
        isPatch: Boolean,
        accessToken: String,
        metadataJson: String,
        file: File,
        fileMimeType: String
    ): String {
        val boundary = "newborn_drive_${UUID.randomUUID().toString().replace("-", "")}"
        val connection = openConnection(
            url = url,
            method = "POST",
            accessToken = accessToken,
            readTimeoutMs = TRANSFER_TIMEOUT_MS
        )
        try {
            if (isPatch) {
                // HttpURLConnection on some Android/JVM versions rejects literal PATCH.
                connection.setRequestProperty("X-HTTP-Method-Override", "PATCH")
            }
            connection.doOutput = true
            connection.setRequestProperty(
                "Content-Type",
                "multipart/related; boundary=$boundary"
            )
            connection.outputStream.use { output ->
                output.write(
                    (
                        "--$boundary\r\n" +
                            "Content-Type: application/json; charset=UTF-8\r\n\r\n" +
                            metadataJson +
                            "\r\n--$boundary\r\n" +
                            "Content-Type: $fileMimeType\r\n\r\n"
                        ).toByteArray(Charsets.UTF_8)
                )
                FileInputStream(file).use { input ->
                    input.copyTo(output, bufferSize = BUFFER_SIZE)
                }
                output.write("\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8))
                output.flush()
            }

            val code = connection.responseCode
            if (code !in 200..299) {
                throw createDriveApiException(code, readErrorBody(connection))
            }
            return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun openConnection(
        url: String,
        method: String,
        accessToken: String,
        readTimeoutMs: Int = DEFAULT_READ_TIMEOUT_MS
    ): HttpURLConnection {
        return (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = readTimeoutMs
            useCaches = false
            setRequestProperty("Authorization", "Bearer $accessToken")
        }
    }

    private fun readErrorBody(connection: HttpURLConnection): String {
        val stream = connection.errorStream ?: return ""
        return runCatching {
            stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrDefault("")
    }

    private fun createDriveApiException(statusCode: Int, rawBody: String): DriveApiException {
        val parsedMessage = runCatching {
            json.decodeFromString<GoogleApiErrorEnvelope>(rawBody).error?.message
        }.getOrNull()?.takeIf { it.isNotBlank() }

        val message = parsedMessage ?: when (statusCode) {
            401 -> "Google Drive authorization expired. Please reconnect and try again."
            403 -> "Access to Google Drive was denied. Check Drive API permissions and scopes."
            404 -> "Backup file not found in Google Drive."
            else -> "HTTP $statusCode"
        }
        return DriveApiException(statusCode = statusCode, message = message)
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://www.googleapis.com"
        const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
        const val BACKUP_FOLDER_NAME = "Newborn Monitor Backups"
        const val BACKUP_FILE_NAME = "newborn_monitor_backup.db"
        const val FOLDER_MIME_TYPE = "application/vnd.google-apps.folder"
        const val BACKUP_MIME_TYPE = "application/octet-stream"

        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val DEFAULT_READ_TIMEOUT_MS = 30_000
        private const val TRANSFER_TIMEOUT_MS = 60_000
        private const val BUFFER_SIZE = 8 * 1024

        internal fun escapeDriveQueryValue(value: String): String {
            return value.replace("\\", "\\\\").replace("'", "\\'")
        }
    }
}
