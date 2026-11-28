package com.bloxenix.player.data.supabase

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.bloxenix.player.data.firebase.FirebaseClient
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

object SupabaseClient {

    private val client = OkHttpClient()
    private val gson = Gson()
    private val handler = Handler(Looper.getMainLooper())

    private const val PREFS_NAME = "bloxenix_supabase_prefs"

    private const val DEFAULT_ENDPOINT = "https://jnfggwdcicbayjttxuhd.supabase.co"
    private const val DEFAULT_API_KEY = "sb_publishable_ycuk9TScDpH7l6byjHA1iw_8rdSVqS3"
    private const val DEFAULT_PROJECT_ID = "jnfggwdcicbayjttxuhd"

    fun getEndpoint(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString("endpoint", DEFAULT_ENDPOINT) ?: DEFAULT_ENDPOINT

    fun getApiKey(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString("apiKey", DEFAULT_API_KEY) ?: DEFAULT_API_KEY

    fun getProjectId(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString("projectId", DEFAULT_PROJECT_ID) ?: DEFAULT_PROJECT_ID

    fun saveConfig(context: Context, endpoint: String, apiKey: String, projectId: String = "bloxenix") {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("endpoint", endpoint.trimEnd('/'))
            .putString("apiKey", apiKey.trim())
            .putString("projectId", projectId.trim())
            .apply()
    }

    fun isConfigured(context: Context): Boolean {
        return getEndpoint(context).isNotBlank() && getApiKey(context).isNotBlank()
    }

    fun getRecord(
        context: Context,
        collectionId: String,
        documentId: String,
        onSuccess: (JsonObject) -> Unit,
        onError: (String) -> Unit
    ) {
        if (com.bloxenix.player.data.local.LocalOfflineStore.IS_LOCAL_STORE_ENABLED) {
            com.bloxenix.player.data.local.LocalOfflineStore.getRecord(collectionId, documentId, onSuccess, onError)
            return
        }

        val endpoint = getEndpoint(context)
        val apiKey = getApiKey(context)

        val url = "$endpoint/rest/v1/$collectionId?id=eq.${encodeQueryValue(documentId)}"
        val requestBuilder = Request.Builder()
            .url(url)
            .addHeader("apikey", apiKey)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Accept", "application/json")
            .get()

        client.newCall(requestBuilder.build()).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                handler.post { onError(e.localizedMessage ?: "Network error") }
            }

            override fun onResponse(call: Call, response: Response) {
                val body = response.body?.string() ?: ""
                if (response.isSuccessful) {
                    try {
                        val jsonArr = gson.fromJson(body, com.google.gson.JsonArray::class.java)
                        if (jsonArr != null && jsonArr.size() > 0) {
                            handler.post { onSuccess(jsonArr.get(0).asJsonObject) }
                        } else {
                            handler.post { onError("Record not found") }
                        }
                    } catch (e: Exception) {
                        handler.post { onError(e.localizedMessage ?: "Parse error") }
                    }
                } else {
                    handler.post { onError("Supabase Error ${response.code}: $body") }
                }
            }
        })
    }

    private fun encodeQueryValue(value: String): String =
        java.net.URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private fun parseFilterClause(clause: String): Pair<String, String>? {
        val match = Regex("""^\s*([A-Za-z_][A-Za-z0-9_]*)\s*(>=|<=|!=|=|>|<|~)\s*(.*?)\s*$""")
            .matchEntire(clause) ?: return null
        val column = match.groupValues[1]
        val operator = match.groupValues[2]
        var value = match.groupValues[3].trim()
        if (value.length >= 2 && value.first() == '\'' && value.last() == '\'') {
            value = value.substring(1, value.length - 1)
        }
        val postgrestOperator = when (operator) {
            "=" -> "eq"
            "!=" -> "neq"
            ">" -> "gt"
            "<" -> "lt"
            ">=" -> "gte"
            "<=" -> "lte"
            "~" -> "ilike"
            else -> return null
        }
        val safeValue = if (operator == "~") {
            "*${value.replace("*", "\\*")}*"
        } else {
            value
        }
        val quotedValue = if (safeValue.any { it.isWhitespace() || it in ",()" || it == '"' }) {
            "\"${safeValue.replace("\\", "\\\\").replace("\"", "\\\"")}\""
        } else safeValue
        return column to "$postgrestOperator.$quotedValue"
    }

    private fun buildFilterQuery(filter: String?): String {
        if (filter.isNullOrBlank()) return ""
        val clauses = filter.split("||").mapNotNull { parseFilterClause(it) }
        if (clauses.isEmpty()) return ""
        return if (clauses.size == 1) {
            "&${clauses[0].first}=${encodeQueryValue(clauses[0].second)}"
        } else {
            "&or=${encodeQueryValue(clauses.joinToString(",", "(", ")") { "${it.first}.${it.second}" })}"
        }
    }

    private fun buildOrderQuery(sort: String?): String {
        if (sort.isNullOrBlank()) return ""
        val orders = sort.split(",").mapNotNull { raw ->
            val field = raw.trim()
            if (field.isEmpty()) return@mapNotNull null
            when {
                field.startsWith("-") -> "${field.drop(1)}.desc"
                field.endsWith(" desc", ignoreCase = true) -> "${field.substringBeforeLast(" ", field)}.desc"
                field.endsWith(" asc", ignoreCase = true) -> "${field.substringBeforeLast(" ", field)}.asc"
                else -> "$field.asc"
            }
        }
        return if (orders.isEmpty()) "" else "&order=${encodeQueryValue(orders.joinToString(","))}"
    }

    fun getRecordsList(
        context: Context,
        collectionId: String,
        filter: String? = null,
        sort: String? = null,
        page: Int = 1,
        perPage: Int = 50,
        onSuccess: (List<JsonObject>) -> Unit,
        onError: (String) -> Unit
    ) {
        if (com.bloxenix.player.data.local.LocalOfflineStore.IS_LOCAL_STORE_ENABLED) {
            com.bloxenix.player.data.local.LocalOfflineStore.getRecordsList(
                collectionId, filter, sort, page, perPage, onSuccess, onError
            )
            return
        }

        val endpoint = getEndpoint(context)
        val apiKey = getApiKey(context)
        val safeTable = collectionId.takeIf { it.matches(Regex("[A-Za-z_][A-Za-z0-9_]*")) }
        if (safeTable == null) {
            handler.post { onError("Invalid Supabase table name") }
            return
        }

        val safePage = page.coerceAtLeast(1)
        val safePageSize = perPage.coerceIn(1, 500)
        val offset = (safePage - 1) * safePageSize
        val url = "$endpoint/rest/v1/$safeTable?select=*${buildFilterQuery(filter)}${buildOrderQuery(sort)}&limit=$safePageSize&offset=$offset"
        val request = Request.Builder()
            .url(url)
            .addHeader("apikey", apiKey)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Accept", "application/json")
            .get()
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                handler.post { onError(e.localizedMessage ?: "Network error") }
            }

            override fun onResponse(call: Call, response: Response) {
                response.use {
                    val body = it.body?.string().orEmpty()
                    if (it.isSuccessful) {
                        try {
                            val array = gson.fromJson(body, com.google.gson.JsonArray::class.java)
                            val records = array?.mapNotNull { item ->
                                if (item.isJsonObject) item.asJsonObject else null
                            } ?: emptyList()
                            handler.post { onSuccess(records) }
                        } catch (e: Exception) {
                            handler.post { onError(e.localizedMessage ?: "Supabase response parse error") }
                        }
                    } else {
                        handler.post { onError("Supabase Error ${it.code}: $body") }
                    }
                }
            }
        })
    }

    fun createRecord(
        context: Context,
        collectionId: String,
        documentId: String,
        dataMap: Map<String, Any?>,
        onSuccess: (JsonObject) -> Unit,
        onError: (String) -> Unit
    ) {
        if (com.bloxenix.player.data.local.LocalOfflineStore.IS_LOCAL_STORE_ENABLED) {
            val fullMap = dataMap.toMutableMap()
            if (documentId.isNotBlank()) fullMap["id"] = documentId
            com.bloxenix.player.data.local.LocalOfflineStore.createRecord(collectionId, fullMap, onSuccess, onError)
            return
        }

        val endpoint = getEndpoint(context)
        val apiKey = getApiKey(context)

        val fullMap = FirebaseClient.sanitizeDataMap(dataMap).toMutableMap()
        if (documentId.isNotBlank()) fullMap["id"] = documentId

        val jsonBody = gson.toJson(fullMap)
        val bodyReq = jsonBody.toRequestBody("application/json".toMediaType())

        val url = "$endpoint/rest/v1/$collectionId"
        val requestBuilder = Request.Builder()
            .url(url)
            .addHeader("apikey", apiKey)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Prefer", "return=representation,resolution=merge-duplicates")
            .post(bodyReq)

        client.newCall(requestBuilder.build()).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                handler.post { onError(e.localizedMessage ?: "Network error") }
            }

            override fun onResponse(call: Call, response: Response) {
                val body = response.body?.string() ?: ""
                if (response.isSuccessful) {
                    try {
                        val jsonArr = gson.fromJson(body, com.google.gson.JsonArray::class.java)
                        if (jsonArr != null && jsonArr.size() > 0) {
                            handler.post { onSuccess(jsonArr.get(0).asJsonObject) }
                        } else {
                            handler.post { onSuccess(gson.toJsonTree(fullMap).asJsonObject) }
                        }
                    } catch (e: Exception) {
                        handler.post { onSuccess(gson.toJsonTree(fullMap).asJsonObject) }
                    }
                } else {
                    handler.post { onError("Supabase Error ${response.code}: $body") }
                }
            }
        })
    }

    fun updateRecord(
        context: Context,
        collectionId: String,
        documentId: String,
        dataMap: Map<String, Any?>,
        onSuccess: (JsonObject) -> Unit,
        onError: (String) -> Unit
    ) {
        if (com.bloxenix.player.data.local.LocalOfflineStore.IS_LOCAL_STORE_ENABLED) {
            com.bloxenix.player.data.local.LocalOfflineStore.updateRecord(collectionId, documentId, dataMap, onSuccess, onError)
            return
        }

        val endpoint = getEndpoint(context)
        val apiKey = getApiKey(context)

        val jsonBody = gson.toJson(FirebaseClient.sanitizeDataMap(dataMap))
        val bodyReq = jsonBody.toRequestBody("application/json".toMediaType())

        val url = "$endpoint/rest/v1/$collectionId?id=eq.${encodeQueryValue(documentId)}"
        val requestBuilder = Request.Builder()
            .url(url)
            .addHeader("apikey", apiKey)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Prefer", "return=representation")
            .patch(bodyReq)

        client.newCall(requestBuilder.build()).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                handler.post { onError(e.localizedMessage ?: "Network error") }
            }

            override fun onResponse(call: Call, response: Response) {
                val body = response.body?.string() ?: ""
                if (response.isSuccessful) {
                    try {
                        val jsonArr = gson.fromJson(body, com.google.gson.JsonArray::class.java)
                        if (jsonArr != null && jsonArr.size() > 0) {
                            handler.post { onSuccess(jsonArr.get(0).asJsonObject) }
                        } else {
                            handler.post { onSuccess(JsonObject()) }
                        }
                    } catch (e: Exception) {
                        handler.post { onSuccess(JsonObject()) }
                    }
                } else {
                    handler.post { onError("Supabase Error ${response.code}: $body") }
                }
            }
        })
    }

    fun deleteRecord(
        context: Context,
        collectionId: String,
        documentId: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (com.bloxenix.player.data.local.LocalOfflineStore.IS_LOCAL_STORE_ENABLED) {
            com.bloxenix.player.data.local.LocalOfflineStore.deleteRecord(collectionId, documentId, onSuccess, onError)
            return
        }

        val endpoint = getEndpoint(context)
        val apiKey = getApiKey(context)

        val safeTable = collectionId.takeIf { it.matches(Regex("[A-Za-z_][A-Za-z0-9_]*")) }
        if (safeTable == null) {
            handler.post { onError("Invalid Supabase table name") }
            return
        }
        val url = "$endpoint/rest/v1/$safeTable?id=eq.${encodeQueryValue(documentId)}"
        val requestBuilder = Request.Builder()
            .url(url)
            .addHeader("apikey", apiKey)
            .addHeader("Authorization", "Bearer $apiKey")
            .delete()

        client.newCall(requestBuilder.build()).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                handler.post { onError(e.localizedMessage ?: "Network error") }
            }

            override fun onResponse(call: Call, response: Response) {
                val body = response.body?.string() ?: ""
                if (response.isSuccessful || response.code == 204) {
                    handler.post { onSuccess() }
                } else {
                    handler.post { onError("Supabase Delete Error ${response.code}: $body") }
                }
            }
        })
    }

    fun createCollection(
        context: Context,
        collectionId: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        handler.post { onError("Supabase tables must be created with database migrations") }
    }
}
