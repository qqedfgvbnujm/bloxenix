package com.bloxenix.player.data.local

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.bloxenix.player.BloxenixApp
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.util.Constants
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.util.UUID

/**
 * ==============================================================================
 * TEMPORARY LOCAL STORAGE FILE / ВРЕМЕННЫЙ ФАЙЛ ЛОКАЛЬНОГО СОХРАНЕНИЯ
 * ==============================================================================
 *
 * Этот файл перехватывает все онлайн-запросы к базе данных и сетевые вызовы,
 * сохраняя и загружая данные локально на устройстве (в SharedPreferences).
 *
 * ЧТОБЫ ВЕРНУТЬ ОТПРАВКУ ЗАПРОСОВ ОНЛАЙН:
 * 1. Установите [IS_LOCAL_STORE_ENABLED] = false
 *    ИЛИ
 * 2. Удалите этот файл (LocalOfflineStore.kt) и хуки в:
 *    - com.bloxenix.player.data.firebase.FirebaseClient
 *    - com.bloxenix.player.data.supabase.SupabaseClient
 *    - com.bloxenix.player.data.remote.ApiClient
 *    - com.bloxenix.player.data.DatabaseManager
 *    - com.bloxenix.player.util.GroqApiClient
 * ==============================================================================
 */
object LocalOfflineStore {

    /**
     * Глобальный флаг включения локального сохранения.
     * Установите в false, чтобы отключить локальный режим.
     */
    const val IS_LOCAL_STORE_ENABLED = false

    private const val PREFS_NAME = "bloxenix_local_offline_db"
    private val gson = Gson()
    private val mainHandler = Handler(Looper.getMainLooper())

    private fun getContext(): Context? {
        return try {
            BloxenixApp.instance
        } catch (_: Throwable) {
            null
        }
    }

    private fun getCollectionKey(collection: String): String = "col_$collection"

    @Synchronized
    fun getCollectionRecords(collection: String): MutableList<JsonObject> {
        val ctx = getContext() ?: return getInitialSeedData(collection)
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = getCollectionKey(collection)
        if (!prefs.contains(key)) {
            val seed = getInitialSeedData(collection)
            saveCollectionRecords(collection, seed)
            return seed
        }
        val jsonStr = prefs.getString(key, "[]") ?: "[]"
        val records = try {
            val jsonArray = JsonParser.parseString(jsonStr).asJsonArray
            jsonArray.mapNotNull { if (it.isJsonObject) it.asJsonObject else null }.toMutableList()
        } catch (_: Throwable) {
            getInitialSeedData(collection)
        }

        // Remove the legacy built-in system account's embedded credentials and elevated role
        // from data already saved by older offline builds.
        if (collection == Constants.COLLECTION_USERS) {
            val legacySystemUser = records.firstOrNull {
                it.get("id")?.takeIf { value -> !value.isJsonNull }?.asString == "us000000000000000"
            }
            if (legacySystemUser != null) {
                legacySystemUser.remove("password")
                legacySystemUser.remove("passwordConfirm")
                legacySystemUser.addProperty("isAdmin", false)
                legacySystemUser.addProperty("isModerator", false)
                legacySystemUser.addProperty("isBloxysUnlimited", false)
                saveCollectionRecords(collection, records)
            }
        }
        return records
    }

    @Synchronized
    fun saveCollectionRecords(collection: String, records: List<JsonObject>) {
        val ctx = getContext() ?: return
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = getCollectionKey(collection)
        val jsonStr = gson.toJson(records)
        prefs.edit().putString(key, jsonStr).apply()
    }

    fun getRecordsList(
        collection: String,
        filter: String? = null,
        sort: String? = null,
        page: Int = 1,
        perPage: Int = 50,
        onSuccess: (List<JsonObject>) -> Unit,
        onError: (String) -> Unit
    ) {
        val records = getCollectionRecords(collection)
        var filteredList = records.toList()

        if (!filter.isNullOrEmpty()) {
            filteredList = filteredList.filter { record ->
                matchesFilter(record, filter)
            }
        }

        if (!sort.isNullOrEmpty()) {
            filteredList = sortRecords(filteredList, sort)
        }

        val fromIndex = ((page - 1) * perPage).coerceAtLeast(0)
        val paginatedResult = if (fromIndex < filteredList.size) {
            val toIndex = (fromIndex + perPage).coerceAtMost(filteredList.size)
            filteredList.subList(fromIndex, toIndex)
        } else {
            emptyList()
        }

        mainHandler.post {
            onSuccess(paginatedResult)
        }
    }

    fun getRecord(
        collection: String,
        id: String,
        onSuccess: (JsonObject) -> Unit,
        onError: (String) -> Unit
    ) {
        val records = getCollectionRecords(collection)
        val found = records.firstOrNull { it.get("id")?.takeIf { !it.isJsonNull }?.asString == id }
        if (found != null) {
            mainHandler.post { onSuccess(found) }
        } else {
            val fallback = JsonObject().apply {
                addProperty("id", id)
                addProperty("created", FirebaseClient.formatIsoDate(System.currentTimeMillis()))
                addProperty("updated", FirebaseClient.formatIsoDate(System.currentTimeMillis()))
            }
            mainHandler.post { onSuccess(fallback) }
        }
    }

    fun createRecord(
        collection: String,
        dataMap: Map<String, Any?>,
        onSuccess: (JsonObject) -> Unit,
        onError: (String) -> Unit
    ) {
        val records = getCollectionRecords(collection)
        val sanitized = FirebaseClient.sanitizeDataMap(dataMap)
        val recordJson = gson.toJsonTree(sanitized).asJsonObject

        val id = if (recordJson.has("id") && !recordJson.get("id").isJsonNull && recordJson.get("id").asString.isNotBlank()) {
            recordJson.get("id").asString
        } else {
            val prefix = com.bloxenix.player.util.IdGenerator.getPrefixForCollection(collection)
            val newId = com.bloxenix.player.util.IdGenerator.generate(prefix)
            recordJson.addProperty("id", newId)
            newId
        }

        val nowIso = FirebaseClient.formatIsoDate(System.currentTimeMillis())
        if (!recordJson.has("created") || recordJson.get("created").asString.isNullOrEmpty()) {
            recordJson.addProperty("created", nowIso)
        }
        if (!recordJson.has("updated") || recordJson.get("updated").asString.isNullOrEmpty()) {
            recordJson.addProperty("updated", nowIso)
        }

        val existingIndex = records.indexOfFirst { it.get("id")?.asString == id }
        if (existingIndex >= 0) {
            records[existingIndex] = recordJson
        } else {
            records.add(recordJson)
        }

        saveCollectionRecords(collection, records)
        mainHandler.post { onSuccess(recordJson) }
    }

    fun updateRecord(
        collection: String,
        id: String,
        dataMap: Map<String, Any?>,
        onSuccess: (JsonObject) -> Unit,
        onError: (String) -> Unit
    ) {
        val records = getCollectionRecords(collection)
        val existingIndex = records.indexOfFirst { it.get("id")?.asString == id }

        val recordJson = if (existingIndex >= 0) {
            records[existingIndex]
        } else {
            JsonObject().apply {
                addProperty("id", id)
                addProperty("created", FirebaseClient.formatIsoDate(System.currentTimeMillis()))
            }
        }

        val sanitized = FirebaseClient.sanitizeDataMap(dataMap)
        val updateEntries = gson.toJsonTree(sanitized).asJsonObject
        for ((key, value) in updateEntries.entrySet()) {
            recordJson.add(key, value)
        }
        recordJson.addProperty("updated", FirebaseClient.formatIsoDate(System.currentTimeMillis()))

        if (existingIndex >= 0) {
            records[existingIndex] = recordJson
        } else {
            records.add(recordJson)
        }

        saveCollectionRecords(collection, records)
        mainHandler.post { onSuccess(recordJson) }
    }

    fun deleteRecord(
        collection: String,
        id: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val records = getCollectionRecords(collection)
        val removed = records.removeAll { it.get("id")?.asString == id }
        if (removed) {
            saveCollectionRecords(collection, records)
        }
        mainHandler.post { onSuccess() }
    }

    private fun matchesFilter(record: JsonObject, filter: String): Boolean {
        val cleanFilter = filter.trim()
        if (cleanFilter.isEmpty()) return true

        try {
            val orGroups = cleanFilter.split(Regex("(?i)\\|\\||\\bor\\b")).map { it.trim() }
            for (group in orGroups) {
                if (group.isEmpty()) continue
                val conditions = group.split(Regex("(?i)&&|\\band\\b")).map { it.trim() }
                var groupMatches = true
                for (cond in conditions) {
                    if (!evalCondition(record, cond)) {
                        groupMatches = false
                        break
                    }
                }
                if (groupMatches) return true
            }
            return false
        } catch (_: Throwable) {
            return true
        }
    }

    private fun evalCondition(record: JsonObject, cond: String): Boolean {
        val cleanCond = cond.trim()
        if (cleanCond.isEmpty()) return true

        val operators = listOf(">=", "<=", "!=", "=", "~", ">", "<")
        for (op in operators) {
            if (cleanCond.contains(op)) {
                val parts = cleanCond.split(op, limit = 2)
                if (parts.size == 2) {
                    val key = parts[0].trim()
                    val targetVal = parts[1].trim().trim('\'', '"')
                    val prop = record.get(key)?.takeIf { !it.isJsonNull } ?: return false
                    val actualVal = when {
                        prop.isJsonPrimitive -> prop.asString
                        else -> prop.toString()
                    }

                    return when (op) {
                        "=" -> actualVal.equals(targetVal, ignoreCase = true)
                        "~" -> actualVal.contains(targetVal, ignoreCase = true)
                        "!=" -> !actualVal.equals(targetVal, ignoreCase = true)
                        ">" -> (actualVal.toDoubleOrNull() ?: 0.0) > (targetVal.toDoubleOrNull() ?: 0.0)
                        "<" -> (actualVal.toDoubleOrNull() ?: 0.0) < (targetVal.toDoubleOrNull() ?: 0.0)
                        ">=" -> (actualVal.toDoubleOrNull() ?: 0.0) >= (targetVal.toDoubleOrNull() ?: 0.0)
                        "<=" -> (actualVal.toDoubleOrNull() ?: 0.0) <= (targetVal.toDoubleOrNull() ?: 0.0)
                        else -> true
                    }
                }
            }
        }
        return true
    }

    private fun sortRecords(records: List<JsonObject>, sort: String): List<JsonObject> {
        val cleanSort = sort.trim()
        val isDesc = cleanSort.startsWith("-")
        val field = if (isDesc) cleanSort.substring(1).trim() else cleanSort

        return records.sortedWith { o1, o2 ->
            val v1 = o1.get(field)?.asString ?: ""
            val v2 = o2.get(field)?.asString ?: ""
            val cmp = v1.compareTo(v2, ignoreCase = true)
            if (isDesc) -cmp else cmp
        }
    }

    private fun getInitialSeedData(collection: String): MutableList<JsonObject> {
        val list = mutableListOf<JsonObject>()
        val nowIso = FirebaseClient.formatIsoDate(System.currentTimeMillis())

        when (collection) {
            Constants.COLLECTION_USERS -> {
                list.add(JsonObject().apply {
                    addProperty("id", "us000000000000000")
                    addProperty("username", "bloxenix")
                    addProperty("nickname", "Bloxenix")
                    addProperty("email", "bloxenix@bloxenix.app")
                    addProperty("bloxys", 999999999L)
                    addProperty("experience", 100000L)
                    addProperty("isGuest", false)
                    addProperty("isAdmin", false)
                    addProperty("isModerator", false)
                    addProperty("isSubscribed", true)
                    addProperty("spinPasses", 999)
                    addProperty("createdAt", nowIso)
                    addProperty("created", nowIso)
                    addProperty("updated", nowIso)
                })
                list.add(JsonObject().apply {
                    addProperty("id", com.bloxenix.player.util.IdGenerator.DEFAULT_GUEST_USER_ID)
                    addProperty("username", "guest_player")
                    addProperty("nickname", "Guest Player")
                    addProperty("email", "guest@bloxenix.local")
                    addProperty("bloxys", 1000L)
                    addProperty("experience", 500L)
                    addProperty("isGuest", false)
                    addProperty("spinPasses", 10)
                    addProperty("createdAt", nowIso)
                    addProperty("created", nowIso)
                    addProperty("updated", nowIso)
                })
            }
            Constants.COLLECTION_WORLDS, Constants.COLLECTION_GAMES -> {
                list.add(JsonObject().apply {
                    addProperty("id", com.bloxenix.player.util.IdGenerator.DEFAULT_SANDBOX_GAME_ID)
                    addProperty("title", "Local Offline Sandbox")
                    addProperty("name", "Local Offline Sandbox")
                    addProperty("description", "A local sandbox world created for offline testing.")
                    addProperty("authorId", "us000000000000000")
                    addProperty("authorUsername", "bloxenix")
                    addProperty("authorName", "Bloxenix")
                    addProperty("published", true)
                    addProperty("likes", 10L)
                    addProperty("dislikes", 0L)
                    addProperty("createdAt", nowIso)
                    addProperty("created", nowIso)
                    addProperty("updated", nowIso)
                })
            }
            Constants.COLLECTION_SYSTEM -> {
                list.add(JsonObject().apply {
                    addProperty("id", "current_db_provider")
                    addProperty("activeProvider", "Firebase")
                    addProperty("updatedAt", System.currentTimeMillis())
                })
            }
            Constants.COLLECTION_ANNOUNCEMENTS -> {
                list.add(JsonObject().apply {
                    addProperty("id", com.bloxenix.player.util.IdGenerator.DEFAULT_ANNOUNCEMENT_ID)
                    addProperty("text", "Welcome to Bloxenix Offline Mode!")
                    addProperty("createdAt", nowIso)
                    addProperty("created", nowIso)
                })
            }
        }
        return list
    }

    fun saveRecentGameId(context: Context, gameId: String) {
        try {
            val prefs = context.getSharedPreferences("bloxenix_offline_store", Context.MODE_PRIVATE)
            val current = getRecentGameIds(context).toMutableList()
            current.remove(gameId)
            current.add(0, gameId)
            val json = gson.toJson(current.take(20))
            prefs.edit().putString("recent_game_ids", json).apply()
        } catch (_: Throwable) {}
    }

    fun getRecentGameIds(context: Context): List<String> {
        return try {
            val prefs = context.getSharedPreferences("bloxenix_offline_store", Context.MODE_PRIVATE)
            val json = prefs.getString("recent_game_ids", "[]") ?: "[]"
            gson.fromJson(json, object : com.google.gson.reflect.TypeToken<List<String>>() {}.type) ?: emptyList()
        } catch (_: Throwable) { emptyList() }
    }
}
