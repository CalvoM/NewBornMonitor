package com.bazeengatech.newbornmonitor

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.io.File

data class CloudSession(val email: String, val accessToken: String)
data class CloudFamily(val id: String, val name: String, val role: String, val isDefault: Boolean)
data class CloudFamilyInvitation(val id: String, val familyId: String, val familyName: String)
data class CloudChildShareRequest(val id: String, val familyId: String, val familyName: String, val requesterEmail: String, val childName: String)

class CloudSyncApi(private val baseUrl: String) {
    suspend fun sendMagicLink(email: String) = withContext(Dispatchers.IO) {
        request("POST", "/api/v1/auth/magic-link", body = JSONObject()
            .put("email", email)
            .put("redirectUri", "newbornmonitor://auth/callback")
            .toString())
        Unit
    }

    suspend fun exchange(code: String): CloudSession = withContext(Dispatchers.IO) {
        val result = request("POST", "/api/v1/auth/exchange", body = JSONObject()
            .put("code", code)
            .put("clientType", "android")
            .toString())
        val json = JSONObject(result)
        val user = json.getJSONObject("user")
        CloudSession(user.getString("email"), json.getString("accessToken"))
    }

    suspend fun signOut(token: String) = withContext(Dispatchers.IO) {
        request("DELETE", "/api/v1/auth/session", token = token)
        Unit
    }

    suspend fun push(token: String, payload: JSONObject): JSONObject = withContext(Dispatchers.IO) {
        JSONObject(request("POST", "/api/v1/sync/push", token = token, body = payload.toString()))
    }

    suspend fun ensureBabyProfile(token: String, externalId: String, name: String) = withContext(Dispatchers.IO) {
        push(token, JSONObject().put("babies", JSONArray().put(JSONObject()
            .put("externalId", externalId).put("name", name))).put("changes", JSONArray()))
        Unit
    }

    suspend fun pull(token: String, cursor: String? = null): JSONObject = withContext(Dispatchers.IO) {
        fun path(next: String?) = next?.let { "?cursor=${java.net.URLEncoder.encode(it, "UTF-8")}" }.orEmpty()
        val result = JSONObject(request("GET", "/api/v1/sync/pull${path(cursor)}", token = token))
        val allChanges = result.optJSONArray("changes") ?: org.json.JSONArray()
        var nextCursor = result.optString("nextCursor").takeUnless { result.isNull("nextCursor") || it.isBlank() }
        while (nextCursor != null) {
            val page = JSONObject(request("GET", "/api/v1/sync/pull${path(nextCursor)}", token = token))
            val changes = page.optJSONArray("changes") ?: org.json.JSONArray()
            for (index in 0 until changes.length()) allChanges.put(changes.get(index))
            nextCursor = page.optString("nextCursor").takeUnless { page.isNull("nextCursor") || it.isBlank() }
        }
        result.put("changes", allChanges)
        result
    }

    suspend fun conflicts(token: String): org.json.JSONArray = withContext(Dispatchers.IO) {
        org.json.JSONArray(request("GET", "/api/v1/sync/conflicts", token = token))
    }

    suspend fun families(token: String): List<CloudFamily> = withContext(Dispatchers.IO) {
        val rows = org.json.JSONArray(request("GET", "/api/v1/families", token = token))
        (0 until rows.length()).map { index ->
            val row = rows.getJSONObject(index)
            CloudFamily(row.getString("id"), row.getString("name"), row.optString("role", "member"), row.optBoolean("isDefault"))
        }
    }

    suspend fun createFamily(token: String, name: String): JSONObject = withContext(Dispatchers.IO) {
        JSONObject(request("POST", "/api/v1/families", token = token, body = JSONObject().put("name", name).toString()))
    }

    suspend fun familyInvitations(token: String): List<CloudFamilyInvitation> = withContext(Dispatchers.IO) {
        val rows = org.json.JSONArray(request("GET", "/api/v1/family-invitations", token = token))
        (0 until rows.length()).map { index ->
            val row = rows.getJSONObject(index)
            CloudFamilyInvitation(row.getString("id"), row.getString("familyId"), row.getString("familyName"))
        }
    }

    suspend fun inviteFamilyMember(token: String, familyId: String, email: String) = withContext(Dispatchers.IO) {
        request("POST", "/api/v1/families/$familyId/invitations", token = token, body = JSONObject().put("email", email).toString())
        Unit
    }

    suspend fun acceptFamilyInvitation(token: String, invitationId: String): JSONObject = withContext(Dispatchers.IO) {
        JSONObject(request("POST", "/api/v1/family-invitations/$invitationId/accept", token = token, body = "{}"))
    }

    suspend fun declineFamilyInvitation(token: String, invitationId: String) = withContext(Dispatchers.IO) {
        request("POST", "/api/v1/family-invitations/$invitationId/decline", token = token, body = "{}")
        Unit
    }

    suspend fun requestChildShare(token: String, familyId: String, creatorEmail: String, childName: String) = withContext(Dispatchers.IO) {
        request("POST", "/api/v1/families/$familyId/child-share-requests", token = token,
            body = JSONObject().put("creatorEmail", creatorEmail).put("childName", childName).toString())
        Unit
    }

    suspend fun childShareInbox(token: String): List<CloudChildShareRequest> = withContext(Dispatchers.IO) {
        val rows = org.json.JSONArray(request("GET", "/api/v1/child-share-requests/inbox", token = token))
        (0 until rows.length()).map { index ->
            val row = rows.getJSONObject(index)
            CloudChildShareRequest(row.getString("id"), row.getString("familyId"), row.getString("familyName"), row.getString("requesterEmail"), row.getString("childName"))
        }
    }

    suspend fun approveChildShare(token: String, requestId: String, babyId: String) = withContext(Dispatchers.IO) {
        request("POST", "/api/v1/child-share-requests/$requestId/approve", token = token,
            body = JSONObject().put("babyId", babyId).toString())
        Unit
    }

    suspend fun declineChildShare(token: String, requestId: String) = withContext(Dispatchers.IO) {
        request("POST", "/api/v1/child-share-requests/$requestId/decline", token = token, body = "{}")
        Unit
    }

    suspend fun resolveConflict(token: String, conflictId: String, choice: String): JSONObject = withContext(Dispatchers.IO) {
        JSONObject(request("POST", "/api/v1/sync/conflicts/$conflictId/resolve", token = token,
            body = JSONObject().put("choice", choice).toString()))
    }

    suspend fun uploadImage(token: String, file: File): String = withContext(Dispatchers.IO) {
        if (!file.isFile || file.length() > 8L * 1024 * 1024) throw IllegalArgumentException("Image is missing or exceeds 8 MB.")
        val mime = when (file.extension.lowercase()) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            else -> throw IllegalArgumentException("Use a JPEG, PNG, or WebP image.")
        }
        val boundary = "newborn-${java.util.UUID.randomUUID()}"
        val connection = URL(baseUrl.trimEnd('/') + "/api/v1/uploads").openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        connection.doOutput = true
        connection.setRequestProperty("Authorization", "Bearer $token")
        connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        try {
            connection.outputStream.use { output ->
                val safeFileName = file.name.replace("\"", "")
                val header = "--$boundary\r\n" +
                    "Content-Disposition: form-data; name=\"file\"; filename=\"$safeFileName\"\r\n" +
                    "Content-Type: $mime\r\n\r\n"
                output.write(header.toByteArray())
                file.inputStream().use { it.copyTo(output) }
                output.write("\r\n--$boundary--\r\n".toByteArray())
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IllegalStateException(runCatching { JSONObject(response).getJSONObject("error").getString("message") }.getOrDefault("Image upload failed ($code)"))
            JSONObject(response).getString("url")
        } finally {
            connection.disconnect()
        }
    }

    private fun request(method: String, path: String, token: String? = null, body: String? = null): String {
        val connection = URL(baseUrl.trimEnd('/') + path).openConnection() as HttpURLConnection
        connection.requestMethod = method
        connection.connectTimeout = 15_000
        connection.readTimeout = 20_000
        connection.setRequestProperty("Accept", "application/json")
        if (token != null) connection.setRequestProperty("Authorization", "Bearer $token")
        if (body != null) {
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        }
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val message = runCatching {
                    JSONObject(text).getJSONObject("error").getString("message")
                }.getOrDefault("Cloud request failed ($code)")
                throw IllegalStateException(message)
            }
            return text
        } finally {
            connection.disconnect()
        }
    }
}
