package com.bloxenix.player.data.firebase

import android.os.Handler
import android.os.Looper
import com.bloxenix.player.data.supabase.SupabaseClient
import com.bloxenix.player.util.Constants
import com.google.gson.*
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.lang.reflect.Type
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

fun JsonElement?.asDateMillis(): Long = FirebaseClient.parseDateToMillis(this)

fun JsonObject?.safeGetAsJsonArray(key: String): List<String> {
    if (this == null || !has(key) || get(key) == null || get(key).isJsonNull) {
        return emptyList()
    }
    return try {
        val element = get(key)
        if (element.isJsonArray) {
            element.asJsonArray.mapNotNull { if (it.isJsonPrimitive) it.asString else null }
        } else {
            emptyList()
        }
    } catch (_: Throwable) {
        emptyList()
    }
}

object FirebaseClient {

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    val gson: Gson = GsonBuilder()
        .registerTypeAdapter(Long::class.javaObjectType, object : JsonDeserializer<Long>, JsonSerializer<Long> {
            override fun deserialize(json: JsonElement?, typeOfT: Type?, context: JsonDeserializationContext?): Long {
                return parseDateToMillis(json)
            }
            override fun serialize(src: Long?, typeOfT: Type?, context: JsonSerializationContext?): JsonElement {
                return JsonPrimitive(src ?: 0L)
            }
        })
        .registerTypeAdapter(Long::class.javaPrimitiveType, object : JsonDeserializer<Long>, JsonSerializer<Long> {
            override fun deserialize(json: JsonElement?, typeOfT: Type?, context: JsonDeserializationContext?): Long {
                return parseDateToMillis(json)
            }
            override fun serialize(src: Long?, typeOfT: Type?, context: JsonSerializationContext?): JsonElement {
                return JsonPrimitive(src ?: 0L)
            }
        })
        .create()

    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    private val mainHandler = Handler(Looper.getMainLooper())

    var authToken: String? = null

    fun baseUrl(): String = Constants.FIREBASE_BASE_URL

    fun parseDateToMillis(jsonElement: JsonElement?): Long {
        if (jsonElement == null || jsonElement.isJsonNull) return 0L
        try {
            if (jsonElement.isJsonPrimitive) {
                val prim = jsonElement.asJsonPrimitive
                if (prim.isNumber) {
                    return prim.asLong
                }
                if (prim.isString) {
                    val str = prim.asString.trim()
                    if (str.isEmpty()) return 0L
                    str.toLongOrNull()?.let { return it }

                    val formats = arrayOf(
                        "yyyy-MM-dd HH:mm:ss.SSS'Z'",
                        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                        "yyyy-MM-dd HH:mm:ss.SSS",
                        "yyyy-MM-dd'T'HH:mm:ss.SSS",
                        "yyyy-MM-dd HH:mm:ss",
                        "yyyy-MM-dd'T'HH:mm:ss",
                        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                        "yyyy-MM-dd'T'HH:mm:ssXXX",
                        "yyyy-MM-dd'T'HH:mm:ss'Z'",
                        "yyyy-MM-dd HH:mm:ss'Z'",
                        "yyyy-MM-dd"
                    )
                    for (fmt in formats) {
                        try {
                            val sdf = SimpleDateFormat(fmt, Locale.US)
                            sdf.timeZone = TimeZone.getTimeZone("UTC")
                            val date = sdf.parse(str)
                            if (date != null) return date.time
                        } catch (_: Throwable) {}
                    }
                }
            }
        } catch (_: Throwable) {}
        return 0L
    }

    fun formatIsoDate(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(millis))
    }

    fun isDateKey(key: String): Boolean {
        val k = key.lowercase()
        return k == "createdat" || k == "created" || k == "updatedat" || k == "updated" ||
                k == "lastactiveat" || k == "birthdate" || k == "subscriptionenddate" ||
                k == "streaklastdate" || k == "lastusernamechange" || k == "lastnicknamechange" ||
                k == "lastdailylogin" || k == "lastdailyloginmillis" || k == "lastspintime" || k == "downloadedat" ||
                k == "timestamp" || k == "expiry" || k == "expiresat" || k == "banneduntil" ||
                k == "unbannedat" || k == "joinedat" || k == "purchasedat" || k == "unlockedat" ||
                k.endsWith("date") || k.endsWith("at") || k.endsWith("login")
    }

    fun sanitizeDataMap(dataMap: Map<String, Any?>): Map<String, Any?> {
        return dataMap.mapValues { (key, value) ->
            if (isDateKey(key) && value is Number) {
                val millis = value.toLong()
                if (millis > 0L) formatIsoDate(millis) else ""
            } else {
                value
            }
        }
    }

    private fun buildRequest(url: String, method: String, jsonBody: String? = null): Request {
        val builder = Request.Builder().url(url)
        authToken?.let { token ->
            if (token.isNotEmpty()) {
                builder.addHeader("Authorization", "Bearer $token")
            }
        }
        val body = jsonBody?.toRequestBody(JSON_MEDIA_TYPE)
        when (method.uppercase()) {
            "GET" -> builder.get()
            "POST" -> builder.post(body ?: "".toRequestBody(JSON_MEDIA_TYPE))
            "PATCH" -> builder.patch(body ?: "".toRequestBody(JSON_MEDIA_TYPE))
            "DELETE" -> builder.delete(body ?: "".toRequestBody(JSON_MEDIA_TYPE))
        }
        return builder.build()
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
        if (com.bloxenix.player.data.local.LocalOfflineStore.IS_LOCAL_STORE_ENABLED) {
            com.bloxenix.player.data.local.LocalOfflineStore.getRecordsList(collection, filter, sort, page, perPage, onSuccess, onError)
            return
        }

        val activeDb = com.bloxenix.player.BloxenixApp.instance.let {
            com.bloxenix.player.data.DatabaseManager.getActiveDatabase(it)
        }
        if (activeDb == "Supabase") {
            SupabaseClient.getRecordsList(
                context = com.bloxenix.player.BloxenixApp.instance,
                collectionId = collection,
                filter = filter,
                sort = sort,
                page = page,
                perPage = perPage,
                onSuccess = onSuccess,
                onError = onError
            )
            return
        }

        val urlBuilder = StringBuilder("${baseUrl()}/$collection.json?page=$page&perPage=$perPage")
        filter?.let { if (it.isNotEmpty()) urlBuilder.append("&filter=").append(java.net.URLEncoder.encode(it, "UTF-8").replace("+", "%20")) }
        sort?.let { if (it.isNotEmpty()) urlBuilder.append("&sort=").append(java.net.URLEncoder.encode(it, "UTF-8").replace("+", "%20")) }

        val request = buildRequest(urlBuilder.toString(), "GET")
        okHttpClient.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                mainHandler.post { onError(e.localizedMessage ?: "Connection error") }
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { resp ->
                    val bodyStr = resp.body?.string()?.trim() ?: ""
                    if (resp.isSuccessful) {
                        try {
                            if (bodyStr.isEmpty() || bodyStr == "null") {
                                mainHandler.post { onSuccess(emptyList()) }
                                return
                            }
                            val jsonElement = JsonParser.parseString(bodyStr)
                            val list = when {
                                jsonElement.isJsonObject -> {
                                    val obj = jsonElement.asJsonObject
                                    val items = obj.get("items")
                                    if (items != null && items.isJsonArray) {
                                        items.asJsonArray.mapNotNull { if (it.isJsonObject) it.asJsonObject else null }
                                    } else {
                                        obj.entrySet().mapNotNull { entry ->
                                            if (entry.value.isJsonObject) {
                                                val child = entry.value.asJsonObject
                                                if (!child.has("id")) child.addProperty("id", entry.key)
                                                child
                                            } else null
                                        }
                                    }
                                }
                                jsonElement.isJsonArray -> {
                                    jsonElement.asJsonArray.mapNotNull { if (it.isJsonObject) it.asJsonObject else null }
                                }
                                else -> emptyList()
                            }
                            mainHandler.post { onSuccess(list) }
                        } catch (e: Exception) {
                            mainHandler.post { onError("JSON parse error: ${e.localizedMessage}") }
                        }
                    } else {
                        mainHandler.post { onError("HTTP ${resp.code}: $bodyStr") }
                    }
                }
            }
        })
    }

    fun getRecord(
        collection: String,
        id: String,
        onSuccess: (JsonObject) -> Unit,
        onError: (String) -> Unit
    ) {
        if (com.bloxenix.player.data.local.LocalOfflineStore.IS_LOCAL_STORE_ENABLED) {
            com.bloxenix.player.data.local.LocalOfflineStore.getRecord(collection, id, onSuccess, onError)
            return
        }

        val activeDb = com.bloxenix.player.BloxenixApp.instance.let {
            com.bloxenix.player.data.DatabaseManager.getActiveDatabase(it)
        }
        if (activeDb == "Supabase") {
            SupabaseClient.getRecord(com.bloxenix.player.BloxenixApp.instance, collection, id, onSuccess, onError)
            return
        }

        val url = "${baseUrl()}/$collection/$id.json"
        val request = buildRequest(url, "GET")
        okHttpClient.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                mainHandler.post { onError(e.localizedMessage ?: "Connection error") }
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { resp ->
                    val bodyStr = resp.body?.string()?.trim() ?: ""
                    if (resp.isSuccessful) {
                        try {
                            if (bodyStr.isEmpty() || bodyStr == "null") {
                                mainHandler.post { onError("Empty response from server") }
                                return
                            }
                            val jsonElement = JsonParser.parseString(bodyStr)
                            if (jsonElement.isJsonObject) {
                                val obj = jsonElement.asJsonObject
                                if (!obj.has("id")) obj.addProperty("id", id)
                                mainHandler.post { onSuccess(obj) }
                            } else {
                                mainHandler.post { onError("Response is not a JSON object") }
                            }
                        } catch (e: Exception) {
                            mainHandler.post { onError("JSON parse error: ${e.localizedMessage}") }
                        }
                    } else {
                        mainHandler.post { onError("HTTP ${resp.code}: $bodyStr") }
                    }
                }
            }
        })
    }

    fun createRecord(
        collection: String,
        dataMap: Map<String, Any?>,
        onSuccess: (JsonObject) -> Unit,
        onError: (String) -> Unit
    ) {
        if (com.bloxenix.player.data.local.LocalOfflineStore.IS_LOCAL_STORE_ENABLED) {
            com.bloxenix.player.data.local.LocalOfflineStore.createRecord(collection, dataMap, onSuccess, onError)
            return
        }

        val activeDb = com.bloxenix.player.BloxenixApp.instance.let {
            com.bloxenix.player.data.DatabaseManager.getActiveDatabase(it)
        }
        if (activeDb == "Supabase") {
            val docId = dataMap["id"]?.toString() ?: com.bloxenix.player.util.IdGenerator.generate(com.bloxenix.player.util.IdGenerator.getPrefixForCollection(collection))
            SupabaseClient.createRecord(com.bloxenix.player.BloxenixApp.instance, collection, docId, dataMap, onSuccess, onError)
            return
        }

        val sanitizedMap = sanitizeDataMap(dataMap).toMutableMap()
        val id = sanitizedMap["id"]?.toString() ?: com.bloxenix.player.util.IdGenerator.generate(com.bloxenix.player.util.IdGenerator.getPrefixForCollection(collection))
        sanitizedMap["id"] = id
        val url = "${baseUrl()}/$collection/$id.json"
        val jsonStr = gson.toJson(sanitizedMap)
        val request = buildRequest(url, "PATCH", jsonStr)
        okHttpClient.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                mainHandler.post { onError(e.localizedMessage ?: "Connection error") }
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { resp ->
                    val bodyStr = resp.body?.string()?.trim() ?: ""
                    if (resp.isSuccessful) {
                        try {
                            if (bodyStr.isEmpty() || bodyStr == "null") {
                                mainHandler.post { onSuccess(gson.toJsonTree(sanitizedMap).asJsonObject) }
                                return
                            }
                            val jsonElement = JsonParser.parseString(bodyStr)
                            if (jsonElement.isJsonObject) {
                                mainHandler.post { onSuccess(jsonElement.asJsonObject) }
                            } else {
                                mainHandler.post { onSuccess(gson.toJsonTree(sanitizedMap).asJsonObject) }
                            }
                        } catch (e: Exception) {
                            mainHandler.post { onSuccess(gson.toJsonTree(sanitizedMap).asJsonObject) }
                        }
                    } else {
                        mainHandler.post { onError("HTTP ${resp.code}: $bodyStr") }
                    }
                }
            }
        })
    }

    fun updateRecord(
        collection: String,
        id: String,
        dataMap: Map<String, Any?>,
        onSuccess: (JsonObject) -> Unit,
        onError: (String) -> Unit
    ) {
        if (com.bloxenix.player.data.local.LocalOfflineStore.IS_LOCAL_STORE_ENABLED) {
            com.bloxenix.player.data.local.LocalOfflineStore.updateRecord(collection, id, dataMap, onSuccess, onError)
            return
        }

        val activeDb = com.bloxenix.player.BloxenixApp.instance.let {
            com.bloxenix.player.data.DatabaseManager.getActiveDatabase(it)
        }
        if (activeDb == "Supabase") {
            SupabaseClient.updateRecord(com.bloxenix.player.BloxenixApp.instance, collection, id, dataMap, onSuccess, onError)
            return
        }

        val url = "${baseUrl()}/$collection/$id.json"
        val sanitizedMap = sanitizeDataMap(dataMap)
        val jsonStr = gson.toJson(sanitizedMap)
        val request = buildRequest(url, "PATCH", jsonStr)
        okHttpClient.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                mainHandler.post { onError(e.localizedMessage ?: "Connection error") }
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { resp ->
                    val bodyStr = resp.body?.string()?.trim() ?: ""
                    if (resp.isSuccessful) {
                        try {
                            if (bodyStr.isEmpty() || bodyStr == "null") {
                                mainHandler.post { onSuccess(JsonObject()) }
                                return
                            }
                            val jsonElement = JsonParser.parseString(bodyStr)
                            if (jsonElement.isJsonObject) {
                                mainHandler.post { onSuccess(jsonElement.asJsonObject) }
                            } else {
                                mainHandler.post { onSuccess(JsonObject()) }
                            }
                        } catch (e: Exception) {
                            mainHandler.post { onSuccess(JsonObject()) }
                        }
                    } else {
                        mainHandler.post { onError("HTTP ${resp.code}: $bodyStr") }
                    }
                }
            }
        })
    }

    fun deleteRecord(
        collection: String,
        id: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (com.bloxenix.player.data.local.LocalOfflineStore.IS_LOCAL_STORE_ENABLED) {
            com.bloxenix.player.data.local.LocalOfflineStore.deleteRecord(collection, id, onSuccess, onError)
            return
        }

        val activeDb = com.bloxenix.player.BloxenixApp.instance.let {
            com.bloxenix.player.data.DatabaseManager.getActiveDatabase(it)
        }
        if (activeDb == "Supabase") {
            SupabaseClient.deleteRecord(com.bloxenix.player.BloxenixApp.instance, collection, id, onSuccess, onError)
            return
        }

        val url = "${baseUrl()}/$collection/$id.json"
        val request = buildRequest(url, "DELETE")
        okHttpClient.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                mainHandler.post { onError(e.localizedMessage ?: "Connection error") }
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { resp ->
                    if (resp.isSuccessful || resp.code == 204) {
                        mainHandler.post { onSuccess() }
                    } else {
                        mainHandler.post { onError("HTTP ${resp.code}") }
                    }
                }
            }
        })
    }
}
