package com.bazeengatech.newbornmonitor

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

class GoogleDriveClientTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var serverSocket: ServerSocket
    private lateinit var serverThread: Thread
    private lateinit var client: GoogleDriveClient
    private val capturedRequests = CopyOnWriteArrayList<CapturedRequest>()

    @Volatile
    private var handler: (CapturedRequest) -> MockResponse = {
        MockResponse(404, "application/json", """{"error":{"message":"Not found"}}""".toByteArray())
    }

    private data class CapturedRequest(
        val method: String,
        val path: String,
        val query: String?,
        val headers: Map<String, String>,
        val body: ByteArray
    ) {
        fun header(name: String): String? = headers[name.lowercase()]
    }

    private data class MockResponse(
        val statusCode: Int,
        val contentType: String,
        val body: ByteArray
    )

    @Before
    fun setUp() {
        capturedRequests.clear()
        serverSocket = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
        val port = serverSocket.localPort
        client = GoogleDriveClient(baseUrl = "http://127.0.0.1:$port")
        serverThread = thread(isDaemon = true) {
            while (!serverSocket.isClosed) {
                val socket = runCatching { serverSocket.accept() }.getOrNull() ?: break
                thread(isDaemon = true) {
                    socket.use { handleConnection(it) }
                }
            }
        }
    }

    @After
    fun tearDown() {
        runCatching { serverSocket.close() }
        runCatching { serverThread.join(1000) }
    }

    @Test
    fun escapeDriveQueryValue_escapesBackslashesAndQuotes() {
        val escaped = GoogleDriveClient.escapeDriveQueryValue("O'Connor\\Backup")
        assertEquals("O\\'Connor\\\\Backup", escaped)
    }

    @Test
    fun isValidSqliteDatabase_checksMagicHeader() {
        val validDb = tempFolder.newFile("valid.db")
        val header = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)
        validDb.writeBytes(header + ByteArray(64) { 1 })
        assertTrue(DatabaseBackupManager.isValidSqliteDatabase(validDb))

        val invalidDb = tempFolder.newFile("invalid.db")
        invalidDb.writeText("<html>not a sqlite file</html>")
        assertFalse(DatabaseBackupManager.isValidSqliteDatabase(invalidDb))

        val missingDb = File(tempFolder.root, "missing.db")
        assertFalse(DatabaseBackupManager.isValidSqliteDatabase(missingDb))
    }

    @Test
    fun getUserInfo_returnsEmailAndSendsBearerToken() = runBlocking {
        handler = {
            jsonResponse(
                200,
                """{"user":{"emailAddress":"parent@gmail.com","displayName":"Mama"}}"""
            )
        }

        val user = client.getUserInfo("token-123")
        assertNotNull(user)
        assertEquals("parent@gmail.com", user?.emailAddress)
        assertEquals("Mama", user?.displayName)
        assertEquals("/drive/v3/about", capturedRequests.single().path)
        assertEquals("Bearer token-123", capturedRequests.single().header("Authorization"))
    }

    @Test
    fun uploadBackup_createsFolderAndFileWhenMissing() = runBlocking {
        val dbBytes = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII) + byteArrayOf(1, 2, 3, 4, 5)
        val backupFile = tempFolder.newFile("snapshot.db").apply { writeBytes(dbBytes) }

        handler = { req ->
            when {
                req.path == "/drive/v3/files" && req.method == "GET" -> {
                    jsonResponse(200, """{"files":[]}""")
                }
                req.path == "/drive/v3/files" && req.method == "POST" -> {
                    val bodyText = req.body.toString(Charsets.UTF_8)
                    assertTrue(bodyText.contains("Newborn Monitor Backups"))
                    assertTrue(bodyText.contains("application/vnd.google-apps.folder"))
                    jsonResponse(200, """{"id":"folder-1","name":"Newborn Monitor Backups"}""")
                }
                req.path == "/upload/drive/v3/files" && req.method == "POST" -> {
                    assertNull(req.header("X-HTTP-Method-Override"))
                    assertTrue(req.header("Content-Type")?.startsWith("multipart/related; boundary=") == true)
                    val bodyText = req.body.toString(Charsets.ISO_8859_1)
                    assertTrue(bodyText.contains(""""name":"newborn_monitor_backup.db""""))
                    assertTrue(bodyText.contains(""""parents":["folder-1"]"""))
                    assertTrue(bodyText.contains("SQLite format 3\u0000"))
                    jsonResponse(
                        200,
                        """{"id":"file-1","name":"newborn_monitor_backup.db","modifiedTime":"2026-12-27T19:00:00Z","size":"21"}"""
                    )
                }
                else -> jsonResponse(404, """{"error":{"message":"Unexpected ${req.method} ${req.path}"}}""")
            }
        }

        val uploaded = client.uploadBackup("token-abc", backupFile)
        assertEquals("file-1", uploaded.id)
        assertEquals("2026-12-27T19:00:00Z", uploaded.modifiedTime)
    }

    @Test
    fun uploadBackup_updatesExistingFileWithPatchOverride() = runBlocking {
        val dbBytes = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII) + byteArrayOf(9, 8, 7)
        val backupFile = tempFolder.newFile("snapshot_update.db").apply { writeBytes(dbBytes) }

        handler = { req ->
            when {
                req.path == "/drive/v3/files" && req.method == "GET" -> {
                    if (req.query.orEmpty().contains("vnd.google-apps.folder")) {
                        jsonResponse(200, """{"files":[{"id":"folder-existing","name":"Newborn Monitor Backups"}]}""")
                    } else {
                        jsonResponse(200, """{"files":[{"id":"file-existing","name":"newborn_monitor_backup.db"}]}""")
                    }
                }
                req.path == "/upload/drive/v3/files/file-existing" && req.method == "POST" -> {
                    assertEquals("PATCH", req.header("X-HTTP-Method-Override"))
                    val bodyText = req.body.toString(Charsets.ISO_8859_1)
                    assertTrue(bodyText.contains(""""name":"newborn_monitor_backup.db""""))
                    assertFalse("PATCH metadata must not include parents", bodyText.contains("parents"))
                    jsonResponse(
                        200,
                        """{"id":"file-existing","name":"newborn_monitor_backup.db","modifiedTime":"2026-12-27T20:00:00Z"}"""
                    )
                }
                else -> jsonResponse(404, """{"error":{"message":"Unexpected ${req.method} ${req.path}"}}""")
            }
        }

        val updated = client.uploadBackup("token-xyz", backupFile)
        assertEquals("file-existing", updated.id)
        assertEquals("2026-12-27T20:00:00Z", updated.modifiedTime)
    }

    @Test
    fun downloadBackup_writesExactBytesToDestination() = runBlocking {
        val expectedBytes = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII) + ByteArray(32) { it.toByte() }
        val destination = File(tempFolder.root, "downloaded.db")

        handler = { req ->
            assertEquals("/drive/v3/files/file-42", req.path)
            assertEquals("alt=media", req.query)
            MockResponse(200, "application/octet-stream", expectedBytes)
        }

        client.downloadBackup("token-dl", "file-42", destination)
        assertArrayEquals(expectedBytes, destination.readBytes())
    }

    @Test
    fun getUserInfo_throwsDriveApiExceptionWithParsedMessage() = runBlocking {
        handler = {
            jsonResponse(
                401,
                """{"error":{"code":401,"message":"Invalid Credentials","status":"UNAUTHENTICATED"}}"""
            )
        }

        try {
            client.getUserInfo("expired-token")
            fail("Expected DriveApiException")
        } catch (e: DriveApiException) {
            assertEquals(401, e.statusCode)
            assertEquals("Invalid Credentials", e.message)
        }
    }

    private fun jsonResponse(statusCode: Int, jsonBody: String): MockResponse {
        return MockResponse(statusCode, "application/json; charset=UTF-8", jsonBody.toByteArray(Charsets.UTF_8))
    }

    private fun handleConnection(socket: Socket) {
        val input = BufferedInputStream(socket.getInputStream())
        val requestLine = readAsciiLine(input) ?: return
        val parts = requestLine.split(" ")
        if (parts.size < 2) return
        val method = parts[0]
        val rawTarget = parts[1]
        val path = rawTarget.substringBefore('?')
        val query = rawTarget.substringAfter('?', "").ifEmpty { null }

        val headers = mutableMapOf<String, String>()
        while (true) {
            val line = readAsciiLine(input) ?: break
            if (line.isEmpty()) break
            val colon = line.indexOf(':')
            if (colon > 0) {
                headers[line.substring(0, colon).trim().lowercase()] =
                    line.substring(colon + 1).trim()
            }
        }

        val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
        val body = if (contentLength > 0) {
            readExactBytes(input, contentLength)
        } else {
            ByteArray(0)
        }

        val captured = CapturedRequest(method, path, query, headers, body)
        capturedRequests.add(captured)
        val response = handler(captured)

        val output = socket.getOutputStream()
        val statusHeader =
            "HTTP/1.1 ${response.statusCode} OK\r\n" +
                "Content-Type: ${response.contentType}\r\n" +
                "Content-Length: ${response.body.size}\r\n" +
                "Connection: close\r\n\r\n"
        output.write(statusHeader.toByteArray(Charsets.US_ASCII))
        output.write(response.body)
        output.flush()
    }

    private fun readAsciiLine(input: BufferedInputStream): String? {
        val buffer = ByteArrayOutputStream()
        var b = input.read()
        if (b == -1) return null
        while (b != -1) {
            if (b == '\n'.code) break
            if (b != '\r'.code) buffer.write(b)
            b = input.read()
        }
        return buffer.toString(Charsets.US_ASCII.name())
    }

    private fun readExactBytes(input: BufferedInputStream, length: Int): ByteArray {
        val result = ByteArray(length)
        var offset = 0
        while (offset < length) {
            val read = input.read(result, offset, length - offset)
            if (read == -1) break
            offset += read
        }
        return if (offset == length) result else result.copyOf(offset)
    }
}
