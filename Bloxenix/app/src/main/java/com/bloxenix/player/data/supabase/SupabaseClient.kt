package com.bloxenix.player.data.supabase

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.google.gson.Gson
import com.google.gson.JsonObject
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

        val url = "$endpoint/rest/v1/$collectionId?id=eq.$documentId"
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

    fun getRecordsList(
        context: Context,
        collectionId: String,
        onSuccess: (List<JsonObject>) -> Unit,
        onError: (String) -> Unit
    ) {
        if (com.bloxenix.player.data.local.LocalOfflineStore.IS_LOCAL_STORE_ENABLED) {
            com.bloxenix.player.data.local.LocalOfflineStore.getRecordsList(collectionId, onSuccess = onSuccess, onError = onError)
            return
        }

        val endpoint = getEndpoint(context)
        val apiKey = getApiKey(context)

        val url = "$endpoint/rest/v1/$collectionId?select=*"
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
            .addHeader("Authorization", "Bearer $apiKey")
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

        val url = "$endpoint/rest/v1/$collectionId?id=eq.$documentId"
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
        handler.post { onSuccess() }
    }
}
