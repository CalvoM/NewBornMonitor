package com.bazeengatech.newbornmonitor

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

interface RemoteSyncRepository {
    suspend fun ensureBaby(babyId: Int): Result<Unit>
    suspend fun fetchDiaperRecords(babyId: Int, since: LocalDateTime?): Result<List<DiaperChangeRecord>>
    suspend fun uploadDiaperRecord(record: DiaperChangeRecord): Result<Unit>
    suspend fun fetchSleepingRecords(babyId: Int, since: LocalDateTime?): Result<List<SleepingRecord>>
    suspend fun uploadSleepingRecord(record: SleepingRecord): Result<Unit>
    suspend fun fetchFeedingRecords(babyId: Int, since: LocalDateTime?): Result<List<BreastFeedingRecord>>
    suspend fun uploadFeedingRecord(record: BreastFeedingRecord): Result<Unit>
    suspend fun fetchMilestoneRecords(babyId: Int, since: LocalDateTime?): Result<List<MilestoneRecord>>
    suspend fun uploadMilestoneRecord(record: MilestoneRecord): Result<Unit>
    suspend fun deleteRecord(kind: String, babyId: Int, localId: Int): Result<Unit>
    suspend fun fetchDeletedRecordIds(kind: String, babyId: Int): Result<List<Int>>
}

class HttpRemoteSyncRepository(
    private val context: android.content.Context,
    private val baseUrl: String = CloudSyncPreferences.get(context).apiBaseUrl
) : RemoteSyncRepository {
    private val settings get() = CloudSyncPreferences.get(context)
    private val api get() = CloudSyncApi(baseUrl)

    override suspend fun ensureBaby(babyId: Int) = runCatching {
        withContext(Dispatchers.IO) {
            val token = settings.accessToken ?: throw IllegalStateException("Sign in before enabling web sync.")
            val baby = NewBornDatabase.getDB(context).babyDao().getByID(babyId)
                ?: throw IllegalStateException("Baby $babyId was not found locally.")
            val knownBabies = api.pull(token).optJSONArray("babies") ?: JSONArray()
            val allRemoteBabies = (0 until knownBabies.length()).map { knownBabies.getJSONObject(it) }
            val currentExternalId = CloudSyncPreferences.babyExternalId(context, babyId)
            val alreadyMapped = allRemoteBabies.firstOrNull { it.optString("externalId") == currentExternalId }
            val matching = if (alreadyMapped != null) listOf(alreadyMapped) else allRemoteBabies.filter { remote ->
                val familyId = remote.optString("familyId").takeUnless { remote.isNull("familyId") || it.isBlank() }
                val sameFamily = if (settings.selectedFamilyId.isNullOrBlank()) familyId == null else familyId == settings.selectedFamilyId
                sameFamily && remote.optString("name").equals(baby.name.trim(), ignoreCase = true)
            }
            if (matching.size == 1 && matching[0].optString("externalId").isNotBlank()) {
                CloudSyncPreferences.saveBabyExternalId(context, babyId, matching[0].getString("externalId"))
            }
            api.push(token, JSONObject().put("babies", JSONArray().put(JSONObject()
                .put("externalId", CloudSyncPreferences.babyExternalId(context, babyId))
                .put("name", baby.name))).put("changes", JSONArray()))
            Unit
        }
    }

    override suspend fun fetchSleepingRecords(babyId: Int, since: LocalDateTime?) = runCatching {
        fetchRecords(babyId, "sleep") { id, baby, record ->
            SleepingRecord(id, baby, parseTime(record.getString("startTime")), parseTime(record.getString("stopTime")))
        }
    }

    override suspend fun fetchDiaperRecords(babyId: Int, since: LocalDateTime?) = runCatching {
        fetchRecords(babyId, "diaper") { id, baby, record ->
            DiaperChangeRecord(id, baby, parseTime(record.getString("recordedAt")), record.optString("notes").ifBlank { null }, record.optString("kind", "wet"))
        }
    }

    override suspend fun uploadDiaperRecord(record: DiaperChangeRecord) = runCatching {
        val payload = JSONObject().put("recordedAt", toIso(record.recordedAt)).put("kind", record.kind)
        record.notes?.let { payload.put("notes", it) }
        push("diaper", record.babyId, record.id, payload)
    }

    override suspend fun uploadSleepingRecord(record: SleepingRecord) = runCatching {
        val payload = JSONObject().put("startTime", toIso(record.startTime)).put("stopTime", toIso(record.stopTime))
        push("sleep", record.babyId, record.id, payload)
    }

    override suspend fun fetchFeedingRecords(babyId: Int, since: LocalDateTime?) = runCatching {
        fetchRecords(babyId, "feeding") { id, baby, record ->
            val side = runCatching { BreastSide.valueOf(record.optString("side", "left").uppercase(Locale.ROOT)) }.getOrDefault(BreastSide.LEFT)
            BreastFeedingRecord(id, baby, parseTime(record.getString("startTime")), parseTime(record.getString("stopTime")), side)
        }
    }

    override suspend fun uploadFeedingRecord(record: BreastFeedingRecord) = runCatching {
        val payload = JSONObject().put("startTime", toIso(record.startTime)).put("stopTime", toIso(record.stopTime)).put("side", record.side.name.lowercase(Locale.ROOT))
        push("feeding", record.babyId, record.id, payload)
    }

    override suspend fun fetchMilestoneRecords(babyId: Int, since: LocalDateTime?) = runCatching {
        fetchRecords(babyId, "milestone") { id, baby, record ->
            MilestoneRecord(id, baby, record.optString("title", "A little moment"), record.optString("description").ifBlank { null }, record.optString("imageUrl").ifBlank { null }, parseTime(record.getString("recordedAt")))
        }
    }

    override suspend fun uploadMilestoneRecord(record: MilestoneRecord) = runCatching {
        val payload = JSONObject().put("title", record.title).put("recordedAt", toIso(record.recordedAt))
        record.description?.let { payload.put("description", it) }
        record.imagePath?.let { path ->
            val imageUrl = if (path.startsWith("https://") || path.startsWith("http://")) path else {
                val file = java.io.File(path)
                if (file.isFile) {
                    val token = settings.accessToken ?: throw IllegalStateException("Sign in before enabling web sync.")
                    api.uploadImage(token, file)
                } else null
            }
            imageUrl?.let {
                payload.put("imageUrl", it)
                if (it != path) {
                    val database = NewBornDatabase.getDB(context)
                    database.milestoneRecordDao().update(record.copy(imagePath = it))
                }
            }
        }
        push("milestone", record.babyId, record.id, payload)
    }

    override suspend fun deleteRecord(kind: String, babyId: Int, localId: Int) = runCatching {
        val state = CloudSyncPreferences.recordState(context, CloudSyncPreferences.recordExternalId(context, kind, localId, babyId))
            ?: return@runCatching
        push(kind, babyId, localId, JSONObject(state.remotePayload), deleted = true)
    }

    override suspend fun fetchDeletedRecordIds(kind: String, babyId: Int) = runCatching {
        val token = settings.accessToken ?: throw IllegalStateException("Sign in before enabling web sync.")
        val response = api.pull(token)
        val externalBabyId = CloudSyncPreferences.babyExternalId(context, babyId)
        val babies = response.getJSONArray("babies")
        val remoteBabyId = (0 until babies.length()).asSequence().map { babies.getJSONObject(it) }
            .firstOrNull { it.optString("externalId") == externalBabyId }?.optString("id")
            ?: return@runCatching emptyList()
        val changes = response.getJSONArray("changes")
        (0 until changes.length()).mapNotNull { index ->
            val change = changes.getJSONObject(index)
            if (change.optString("kind") != kind || change.optString("babyId") != remoteBabyId || !change.optBoolean("deleted")) return@mapNotNull null
            val externalId = change.optString("externalId")
            val parts = externalId.split(':')
            val localId = if (parts.size == 4 && parts[0] == settings.deviceId && parts[1] == kind) parts[3].toIntOrNull() else null
            val resolvedId = localId ?: -(change.getString("id").hashCode().let { if (it == Int.MIN_VALUE) Int.MAX_VALUE else kotlin.math.abs(it) }.coerceAtLeast(1))
            val state = CloudSyncPreferences.recordState(context, externalId)
            CloudSyncPreferences.saveExternalMapping(context, kind, resolvedId, externalId)
            CloudSyncPreferences.saveRecordState(context, externalId, CloudRecordSyncState(change.optInt("version", 1), "__deleted__", state?.remotePayload ?: "{}", babyId, kind, resolvedId))
            resolvedId
        }
    }

    private suspend fun push(kind: String, babyId: Int, localId: Int, payload: JSONObject, deleted: Boolean = false) = withContext(Dispatchers.IO) {
        val token = settings.accessToken ?: throw IllegalStateException("Sign in before enabling web sync.")
        val baby = NewBornDatabase.getDB(context).babyDao().getByID(babyId)
            ?: throw IllegalStateException("Baby $babyId was not found locally.")
        val externalBabyId = CloudSyncPreferences.babyExternalId(context, babyId)
        val externalId = CloudSyncPreferences.recordExternalId(context, kind, localId, babyId)
        if (CloudSyncPreferences.consumeSkipPush(context, externalId)) return@withContext
        val state = CloudSyncPreferences.recordState(context, externalId)
        val enrichedPayload = JSONObject(state?.remotePayload ?: "{}")
        val keys = payload.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            enrichedPayload.put(key, payload.get(key))
        }
        val fingerprint = if (deleted) "__deleted__" else enrichedPayload.toString()
        if (state?.fingerprint == fingerprint) return@withContext
        val babies = JSONArray().put(JSONObject()
            .put("externalId", externalBabyId)
            .put("name", baby.name))
        val changes = JSONArray().put(JSONObject()
            .put("externalId", externalId)
            .put("babyExternalId", externalBabyId)
            .put("kind", kind)
            .put("baseVersion", state?.version ?: JSONObject.NULL)
            .put("deleted", deleted)
            .put("record", enrichedPayload))
        val result = api.push(token, JSONObject().put("babies", babies).put("changes", changes))
        val conflicts = result.optJSONArray("conflicts") ?: JSONArray()
        if (conflicts.length() > 0) throw IllegalStateException("A sync conflict needs review in Sync settings.")
        CloudSyncPreferences.saveExternalMapping(context, kind, localId, externalId)
        CloudSyncPreferences.saveRecordState(context, externalId, CloudRecordSyncState((state?.version ?: 0) + 1, fingerprint, enrichedPayload.toString(), babyId, kind, localId))
    }

    private suspend fun <T> fetchRecords(babyId: Int, kind: String, map: (Int, Int, JSONObject) -> T): List<T> = withContext(Dispatchers.IO) {
        val token = settings.accessToken ?: throw IllegalStateException("Sign in before enabling web sync.")
        val response = api.pull(token)
        val remoteBaby = CloudSyncPreferences.babyExternalId(context, babyId)
        val babyIds = response.getJSONArray("babies")
        var remoteBabyId: String? = null
        for (index in 0 until babyIds.length()) {
            val item = babyIds.getJSONObject(index)
            if (item.optString("externalId") == remoteBaby) remoteBabyId = item.getString("id")
        }
        if (remoteBabyId == null) return@withContext emptyList()
        val changes = response.getJSONArray("changes")
        val result = mutableListOf<T>()
        for (index in 0 until changes.length()) {
            val change = changes.getJSONObject(index)
            if (change.optString("kind") != kind || change.optString("babyId") != remoteBabyId || change.optBoolean("deleted")) continue
            val externalId = change.optString("externalId")
            val parts = externalId.split(':')
            val localId = if (parts.size == 4 && parts[0] == settings.deviceId && parts[1] == kind && parts[2].toIntOrNull() == babyId) {
                parts[3].toIntOrNull()
            } else null
            val resolvedId = localId ?: -(change.getString("id").hashCode().let { if (it == Int.MIN_VALUE) Int.MAX_VALUE else kotlin.math.abs(it) }.coerceAtLeast(1))
            val record = change.getJSONObject("record")
            result += map(resolvedId, babyId, record)
            if (externalId.isNotBlank()) {
                CloudSyncPreferences.saveExternalMapping(context, kind, resolvedId, externalId)
                CloudSyncPreferences.saveRecordState(
                    context,
                    externalId,
                    CloudRecordSyncState(change.optInt("version", 1), record.toString(), record.toString(), babyId, kind, resolvedId)
                )
            }
        }
        result
    }

    private fun toIso(value: LocalDateTime): String = value.atZone(ZoneId.systemDefault()).toInstant().toString()
    private fun parseTime(value: String): LocalDateTime = Instant.parse(value).atZone(ZoneId.systemDefault()).toLocalDateTime()
}
