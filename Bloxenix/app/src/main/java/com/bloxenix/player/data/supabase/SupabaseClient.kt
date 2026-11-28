package com.bloxenix.player.data.supabase

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.bloxenix.player.BuildConfig
import com.google.gson.Gson
import com.google.gson.JsonObject
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

object SupabaseClient {

    private const val PREFS_NAME = "bloxenix_supabase_prefs"

    private val client = OkHttpClient()
    private val gson = Gson()
    private val handler = Handler(Looper.getMainLooper())

    private const val DEFAULT_ENDPOINT = "https://jnfggwdcicbayjttxuhd.supabase.co"
    private const val DEFAULT_PROJECT_ID = "jnfggwdcicbayjttxuhd"

    // Supabase endpoint is fixed to the project selected by the owner.
    fun getEndpoint(context: Context): String = DEFAULT_ENDPOINT

    /** Client apps may use only the publishable/anon key, never a secret/service-role key. */
    fun getApiKey(context: Context): String = BuildConfig.SUPABASE_PUBLISHABLE_KEY

    fun getProjectId(context: Context): String = DEFAULT_PROJECT_ID

    @Deprecated("Configure SUPABASE_PUBLISHABLE_KEY through Gradle properties or the build environment.")
    fun saveConfig(context: Context, endpoint: String, apiKey: String, projectId: String = "bloxenix") {
        // Runtime credential configuration is disabled; credentials must not be stored in app preferences.
    }

    fun isConfigured(context: Context): Boolean {
        return getEndpoint(context).isNotBlank() && getApiKey(context).isNotBlank() && !getApiKey(context).startsWith("sb_secret_")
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

        val url = "$endpoint/rest/v1/$collectionId?id=eq.$documentId"
        val requestBuilder = Request.Builder()
            .url(url)
            .addHeader("apikey", apiKey)
            .addHeader("Authorization", "Bearer ${SupabaseAuthClient.getSession()?.accessToken ?: apiKey}")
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

    fun getRecordsList(
        context: Context,
        collectionId: String,
        onSuccess: (List<JsonObject>) -> Unit,
        onError: (String) -> Unit,
        filter: String? = null,
        sort: String? = null,
        page: Int = 1,
        perPage: Int = 50
    ) {
        if (com.bloxenix.player.data.local.LocalOfflineStore.IS_LOCAL_STORE_ENABLED) {
            com.bloxenix.player.data.local.LocalOfflineStore.getRecordsList(collectionId, onSuccess = onSuccess, onError = onError)
            return
        }

        val endpoint = getEndpoint(context)
        val apiKey = getApiKey(context)

        if (!collectionId.matches(Regex("[A-Za-z_][A-Za-z0-9_]*"))) {
            handler.post { onError("Invalid Supabase table name") }
            return
        }

        fun encodeQuery(value: String): String =
            java.net.URLEncoder.encode(value, "UTF-8").replace("+", "%20")

        val query = mutableListOf("select=*", "limit=${perPage.coerceIn(1, 1000)}", "offset=${(page.coerceIn(1, 1000000) - 1) * perPage.coerceIn(1, 1000)}")
        val conditionPattern = Regex("^\\s*([A-Za-z_][A-Za-z0-9_]*)\\s*(>=|<=|=|~|>|<)\\s*['\\\"]?(.*?)['\\\"]?\\s*$")
        val conditions = filter?.split("||")?.mapNotNull { raw ->
            val match = conditionPattern.matchEntire(raw.trim()) ?: return@mapNotNull null
            val column = match.groupValues[1]
            val operator = when (match.groupValues[2]) {
                "=" -> "eq"
                "~" -> "ilike"
                ">" -> "gt"
                "<" -> "lt"
                ">=" -> "gte"
                "<=" -> "lte"
                else -> return@mapNotNull null
            }
            val rawValue = match.groupValues[3].trim().removeSurrounding("'").removeSurrounding("\"")
            val value = if (operator == "ilike") "*$rawValue*" else rawValue
            "$column.$operator.$value"
        } ?: emptyList()

        if (conditions.isNotEmpty()) {
            if (conditions.size == 1) {
                val parts = conditions[0].split(".", limit = 3)
                if (parts.size == 3) query.add("${parts[0]}=${encodeQuery(parts[1] + "." + parts[2])}")
            } else {
                query.add("or=${encodeQuery("(" + conditions.joinToString(",") + ")")}")
            }
        }

        sort?.trim()?.takeIf { it.isNotEmpty() }?.let { sortValue ->
            val parts = sortValue.split(Regex("\\s+"))
            val column = parts.first()
            if (column.matches(Regex("[A-Za-z_][A-Za-z0-9_]*"))) {
                val direction = if (parts.getOrNull(1)?.equals("desc", true) == true) "desc" else "asc"
                query.add("order=${encodeQuery("$column.$direction")}")
            }
        }

        val url = "$endpoint/rest/v1/$collectionId?${query.joinToString("&")}"
        val requestBuilder = Request.Builder()
            .url(url)
            .addHeader("apikey", apiKey)
            .addHeader("Authorization", "Bearer ${SupabaseAuthClient.getSession()?.accessToken ?: apiKey}")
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
                        val list = jsonArr.mapNotNull { if (it.isJsonObject) it.asJsonObject else null }
                        handler.post { onSuccess(list) }
                    } catch (e: Exception) {
                        handler.post { onError(e.localizedMessage ?: "Parse error") }
                    }
                } else {
                    handler.post { onError("Supabase Error ${response.code}: $body") }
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

        val fullMap = dataMap.toMutableMap()
        if (documentId.isNotBlank()) fullMap["id"] = documentId

        val jsonBody = gson.toJson(fullMap)
        val bodyReq = jsonBody.toRequestBody("application/json".toMediaType())

        val url = "$endpoint/rest/v1/$collectionId"
        val requestBuilder = Request.Builder()
            .url(url)
            .addHeader("apikey", apiKey)
            .addHeader("Authorization", "Bearer ${SupabaseAuthClient.getSession()?.accessToken ?: apiKey}")
            .addHeader("Prefer", "return=representation")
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

        val jsonBody = gson.toJson(dataMap)
        val bodyReq = jsonBody.toRequestBody("application/json".toMediaType())

        val url = "$endpoint/rest/v1/$collectionId?id=eq.$documentId"
        val requestBuilder = Request.Builder()
            .url(url)
            .addHeader("apikey", apiKey)
            .addHeader("Authorization", "Bearer ${SupabaseAuthClient.getSession()?.accessToken ?: apiKey}")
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

        val url = "$endpoint/rest/v1/$collectionId?id=eq.$documentId"
        val requestBuilder = Request.Builder()
            .url(url)
            .addHeader("apikey", apiKey)
            .addHeader("Authorization", "Bearer ${SupabaseAuthClient.getSession()?.accessToken ?: apiKey}")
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
        handler.post { onSuccess() }
    }
}
