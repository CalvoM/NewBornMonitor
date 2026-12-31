package com.bazeengatech.newbornmonitor

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

interface RemoteSyncRepository {
    suspend fun syncFamilyChildren(): Result<Unit>
    suspend fun ensureBaby(babyId: Int): Result<Unit>
    suspend fun fetchDiaperRecords(babyId: Int, since: LocalDateTime?): Result<List<DiaperChangeRecord>>
    suspend fun uploadDiaperRecord(record: DiaperChangeRecord): Result<Unit>
    suspend fun fetchSleepingRecords(babyId: Int, since: LocalDateTime?): Result<List<SleepingRecord>>
    suspend fun uploadSleepingRecord(record: SleepingRecord): Result<Unit>
    suspend fun fetchFeedingRecords(babyId: Int, since: LocalDateTime?): Result<List<BreastFeedingRecord>>
    suspend fun uploadFeedingRecord(record: BreastFeedingRecord): Result<Unit>
    suspend fun fetchBottleRecords(babyId: Int): Result<List<BottleFeedingRecord>>
    suspend fun uploadBottleRecord(record: BottleFeedingRecord): Result<Unit>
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

    override suspend fun syncFamilyChildren() = runCatching {
        withContext(Dispatchers.IO) {
            val token = settings.accessToken ?: throw IllegalStateException("Sign in before enabling web sync.")
            val selectedFamilyId = settings.selectedFamilyId ?: return@withContext
            val families = api.families(token)
            val family = families.firstOrNull { it.id == selectedFamilyId } ?: return@withContext
            val response = api.pull(token)
            val remoteBabies = response.optJSONArray("babies") ?: JSONArray()
            val remoteExternalIds = (0 until remoteBabies.length()).map { remoteBabies.getJSONObject(it).optString("externalId") }.toSet()
            val database = NewBornDatabase.getDB(context)
            val localBabies = database.babyDao().getAll().first().toMutableList()
            for (index in 0 until remoteBabies.length()) {
                val remote = remoteBabies.getJSONObject(index)
                if (remote.optString("familyId") != selectedFamilyId) continue
                val externalId = remote.optString("externalId")
                val name = remote.optString("name").trim()
                if (externalId.isBlank() || name.isBlank()) continue
                val mappedLocalId = CloudSyncPreferences.localBabyIdForExternalId(context, externalId)
                val local = mappedLocalId?.let { id -> localBabies.firstOrNull { it.id == id } }
                    ?: localBabies.firstOrNull {
                        it.name.trim().equals(name, ignoreCase = true) &&
                            CloudSyncPreferences.savedBabyExternalId(context, it.id) == null &&
                            CloudSyncPreferences.babyExternalId(context, it.id) !in remoteExternalIds
                    }
                val resolved = if (local != null) {
                    CloudSyncPreferences.saveBabyExternalId(context, local.id, externalId)
                    val updated = local.copy(cloudFamilyName = family.name)
                    if (updated != local) database.babyDao().update(updated)
                    updated
                } else {
                    val rowId = database.babyDao().add(Baby(name = name, cloudFamilyName = family.name))
                    if (rowId <= 0L) continue
                    Baby(id = rowId.toInt(), name = name, cloudFamilyName = family.name)
                        .also { CloudSyncPreferences.saveBabyExternalId(context, it.id, externalId) }
                }
                if (localBabies.none { it.id == resolved.id }) localBabies += resolved
            }
        }
    }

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
                val familyName = matching[0].optString("familyId").takeUnless { matching[0].isNull("familyId") || it.isBlank() }
                    ?.let { familyId -> api.families(token).firstOrNull { it.id == familyId }?.name }
                if (baby.cloudFamilyName != familyName) {
                    NewBornDatabase.getDB(context).babyDao().update(baby.copy(cloudFamilyName = familyName))
                }
            }
            val externalId = CloudSyncPreferences.babyExternalId(context, babyId)
            api.push(token, JSONObject().put("babies", JSONArray().put(JSONObject()
                .put("externalId", externalId)
                .put("name", baby.name))).put("changes", JSONArray()))
            CloudSyncPreferences.saveBabyExternalId(context, babyId, externalId)
            Unit
        }
    }

    override suspend fun fetchSleepingRecords(babyId: Int, since: LocalDateTime?) = runCatching {
        fetchRecords(babyId, "sleep") { id, baby, record ->
            SleepingRecord(
                id,
                baby,
                parseTime(record.getString("startTime")),
                parseTime(record.getString("stopTime")),
                record.optString("notes").takeUnless { it.isBlank() || it == "null" }
            )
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
        val payload = JSONObject()
            .put("startTime", toIso(record.startTime))
            .put("stopTime", toIso(record.stopTime))
            .put("notes", record.notes ?: JSONObject.NULL)
        push("sleep", record.babyId, record.id, payload)
    }

    override suspend fun fetchFeedingRecords(babyId: Int, since: LocalDateTime?) = runCatching {
        fetchRecords(babyId, "feeding") { id, baby, record ->
            val side = runCatching { BreastSide.valueOf(record.optString("side", "left").uppercase(Locale.ROOT)) }.getOrDefault(BreastSide.LEFT)
            BreastFeedingRecord(
                id,
                baby,
                parseTime(record.getString("startTime")),
                parseTime(record.getString("stopTime")),
                side,
                record.optString("notes").takeUnless { it.isBlank() || it == "null" }
            )
        }
    }

    override suspend fun uploadFeedingRecord(record: BreastFeedingRecord) = runCatching {
        val payload = JSONObject()
            .put("startTime", toIso(record.startTime))
            .put("stopTime", toIso(record.stopTime))
            .put("side", record.side.name.lowercase(Locale.ROOT))
            .put("notes", record.notes ?: JSONObject.NULL)
        push("feeding", record.babyId, record.id, payload)
    }

    override suspend fun fetchBottleRecords(babyId: Int) = runCatching {
        fetchRecords(babyId, "bottle") { id, baby, record ->
            val content = runCatching { BottleContent.valueOf(record.optString("content", "FORMULA").uppercase(Locale.ROOT)) }
                .getOrDefault(BottleContent.FORMULA)
            val unit = runCatching { BottleAmountUnit.valueOf(record.optString("unit", "ML").uppercase(Locale.ROOT)) }
                .getOrDefault(BottleAmountUnit.ML)
            val pumpedAtValue = record.optString("pumpedAt")
            BottleFeedingRecord(
                id = id,
                babyId = baby,
                content = content,
                amount = record.optDouble("amount", 0.0),
                unit = unit,
                recordedAt = parseTime(record.getString("recordedAt")),
                pumpedAt = pumpedAtValue.takeUnless { it.isBlank() || it == "null" }?.let(::parseTime),
                notes = record.optString("notes").takeUnless { it.isBlank() || it == "null" }
            )
        }.filter { isValidBottleAmount(it.amount) }
    }

    override suspend fun uploadBottleRecord(record: BottleFeedingRecord) = runCatching {
        if (!isValidBottleAmount(record.amount)) throw IllegalArgumentException("Bottle amount must be greater than zero.")
        val payload = JSONObject()
            .put("content", record.content.name.lowercase(Locale.ROOT))
            .put("amount", record.amount)
            .put("unit", record.unit.name.lowercase(Locale.ROOT))
            .put("recordedAt", toIso(record.recordedAt))
            .put("pumpedAt", record.pumpedAt?.let(::toIso) ?: JSONObject.NULL)
            .put("notes", record.notes ?: JSONObject.NULL)
        push("bottle", record.babyId, record.id, payload)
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
