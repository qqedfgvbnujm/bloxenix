package com.bloxenix.player.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.supabase.SupabaseClient
import com.bloxenix.player.util.Constants
import com.bloxenix.player.util.NetworkUtils
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.reflect.TypeToken
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit

data class OfflineChangeItem(
    val id: String = com.bloxenix.player.util.IdGenerator.generate("oc"),
    val collection: String,
    val actionType: String, // "create" or "update"
    val dataMap: Map<String, Any?>,
    val timestamp: Long = System.currentTimeMillis()
)

object DatabaseManager {

    private const val PREFS_NAME = "bloxenix_db_prefs"
    private const val KEY_ACTIVE_DB = "active_database"
    private const val KEY_OFFLINE_QUEUE = "offline_changes_queue_json"

    private val gson = Gson()
    private val mainHandler = Handler(Looper.getMainLooper())

    private var inGameSessionProvider: String? = null
    private var isCurrentlyChecking = false

    fun getActiveDatabase(context: Context): String {
        if (inGameSessionProvider != null) {
            return inGameSessionProvider!!
        }
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_DB, "Firebase") ?: "Firebase"
    }

    fun setActiveDatabase(context: Context, dbName: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACTIVE_DB, dbName)
            .apply()
    }

    fun startGameplaySession(context: Context) {
        inGameSessionProvider = getActiveDatabase(context)
    }

    fun endGameplaySession(context: Context) {
        inGameSessionProvider = null
        loadSystemConfig(context) {
            syncLocalDataToDatabase(context) {}
        }
    }

    fun checkDatabaseConnection(context: Context, callback: (isDbConnected: Boolean) -> Unit) {
        if (com.bloxenix.player.data.local.LocalOfflineStore.IS_LOCAL_STORE_ENABLED) {
            mainHandler.post { callback(true) }
            return
        }

        if (!NetworkUtils.isInternetAvailable(context)) {
            mainHandler.post { callback(false) }
            return
        }

        val activeDb = getActiveDatabase(context)
        if (activeDb == "Supabase") {
            pingSupabase(context, callback)
        } else {
            pingFirebase(callback)
        }
    }

    private fun pingFirebase(callback: (Boolean) -> Unit) {
        val pingClient = FirebaseClient.okHttpClient.newBuilder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .build()

        val url = "${FirebaseClient.baseUrl()}/${Constants.COLLECTION_USERS}.json?shallow=true"
        val request = Request.Builder().url(url).get().build()

        pingClient.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                mainHandler.post { callback(false) }
            }

            override fun onResponse(call: Call, response: Response) {
                val isSuccess = response.isSuccessful
                response.close()
                mainHandler.post { callback(isSuccess) }
            }
        })
    }

    private fun pingSupabase(context: Context, callback: (Boolean) -> Unit) {
        if (!SupabaseClient.isConfigured(context)) {
            mainHandler.post { callback(false) }
            return
        }

        SupabaseClient.getRecordsList(
            context = context,
            collectionId = Constants.COLLECTION_USERS,
            onSuccess = {
                mainHandler.post { callback(true) }
            },
            onError = {
                mainHandler.post { callback(false) }
            }
        )
    }

    fun loadSystemConfig(context: Context, onLoaded: ((String) -> Unit)? = null) {
        val activeDb = getActiveDatabase(context)
        if (activeDb == "Supabase" && SupabaseClient.isConfigured(context)) {
            SupabaseClient.getRecord(
                context = context,
                collectionId = Constants.COLLECTION_SYSTEM,
                documentId = "current_db_provider",
                onSuccess = { doc ->
                    applySystemConfigJson(context, doc, onLoaded)
                },
                onError = {
                    onLoaded?.invoke(getActiveDatabase(context))
                }
            )
        } else {
            FirebaseClient.getRecord(
                collection = Constants.COLLECTION_SYSTEM,
                id = "current_db_provider",
                onSuccess = { jsonObj ->
                    applySystemConfigJson(context, jsonObj, onLoaded)
                },
                onError = {
                    onLoaded?.invoke(getActiveDatabase(context))
                }
            )
        }
    }

    fun getActiveAiProvider(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("active_ai_provider", "Groq AI (BxAI)") ?: "Groq AI (BxAI)"
    }

    fun setActiveAiProvider(context: Context, aiProvider: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("active_ai_provider", aiProvider)
            .apply()
    }

    private fun applySystemConfigJson(context: Context, json: JsonObject, onLoaded: ((String) -> Unit)?) {
        try {
            val provider = json.get("activeProvider")?.asString ?: "Firebase"
            setActiveDatabase(context, provider)

            val aiProvider = json.get("activeAiProvider")?.asString ?: "Groq AI (BxAI)"
            setActiveAiProvider(context, aiProvider)

            if (json.has("groqApiKey")) {
                val groqKey = json.get("groqApiKey")?.asString.orEmpty()
                if (groqKey.isNotBlank()) {
                    com.bloxenix.player.util.GroqKeyManager.saveLocalGroqKey(context, groqKey)
                }
            }

            if (json.has("wm_enabled") || json.has("wm_text")) {
                val wmEnabled = json.get("wm_enabled")?.asBoolean ?: true
                val wmText = json.get("wm_text")?.asString ?: "BLOXENIX BETA"
                context.getSharedPreferences("bloxenix_admin_prefs", Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean("wm_enabled", wmEnabled)
                    .putString("wm_text", wmText)
                    .apply()
            }

            if (json.has("supabaseEndpoint")) {
                val endpoint = json.get("supabaseEndpoint")?.asString.orEmpty()
                val key = json.get("supabaseApiKey")?.asString.orEmpty()
                val project = json.get("supabaseProjectId")?.asString.orEmpty()
                if (endpoint.isNotEmpty() && key.isNotEmpty()) {
                    SupabaseClient.saveConfig(context, endpoint, key, project)
                }
            }

            mainHandler.post { onLoaded?.invoke(provider) }
        } catch (_: Throwable) {
            mainHandler.post { onLoaded?.invoke(getActiveDatabase(context)) }
        }
    }

    fun updateSystemConfig(
        context: Context,
        providerName: String? = null,
        aiProviderName: String? = null,
        supabaseConfig: Map<String, String>? = null,
        watermarkEnabled: Boolean? = null,
        watermarkText: String? = null,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val currentDb = providerName ?: getActiveDatabase(context)
        val currentAi = aiProviderName ?: getActiveAiProvider(context)
        setActiveDatabase(context, currentDb)
        setActiveAiProvider(context, currentAi)

        val adminPrefs = context.getSharedPreferences("bloxenix_admin_prefs", Context.MODE_PRIVATE)
        val curWmEnabled = watermarkEnabled ?: adminPrefs.getBoolean("wm_enabled", true)
        val curWmText = watermarkText ?: adminPrefs.getString("wm_text", "BLOXENIX BETA") ?: "BLOXENIX BETA"

        if (watermarkEnabled != null || watermarkText != null) {
            adminPrefs.edit().putBoolean("wm_enabled", curWmEnabled).putString("wm_text", curWmText).apply()
        }

        val configMap = mutableMapOf<String, Any?>(
            "id" to "current_db_provider",
            "activeProvider" to currentDb,
            "activeAiProvider" to currentAi,
            "wm_enabled" to curWmEnabled,
            "wm_text" to curWmText,
            "groqApiKey" to com.bloxenix.player.util.GroqKeyManager.getLocalGroqKey(context),
            "updatedAt" to System.currentTimeMillis()
        )

        supabaseConfig?.let {
            configMap["supabaseEndpoint"] = it["endpoint"]
            configMap["supabaseApiKey"] = it["apiKey"]
            configMap["supabaseProjectId"] = it["projectId"]
        }

        FirebaseClient.createRecord(Constants.COLLECTION_SYSTEM, configMap, {
            mainHandler.post { onComplete(true) }
        }, {
            FirebaseClient.updateRecord(Constants.COLLECTION_SYSTEM, "current_db_provider", configMap, {
                mainHandler.post { onComplete(true) }
            }, {
                mainHandler.post { onComplete(false) }
            })
        })

        if (SupabaseClient.isConfigured(context)) {
            SupabaseClient.createRecord(
                context,
                Constants.COLLECTION_SYSTEM,
                "current_db_provider",
                configMap,
                {},
                {}
            )
        }
    }

    fun enqueueOfflineChange(context: Context, collection: String, actionType: String, dataMap: Map<String, Any?>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val jsonStr = prefs.getString(KEY_OFFLINE_QUEUE, "[]") ?: "[]"
        val listType = object : TypeToken<MutableList<OfflineChangeItem>>() {}.type
        val list: MutableList<OfflineChangeItem> = try {
            gson.fromJson(jsonStr, listType) ?: mutableListOf()
        } catch (_: Throwable) {
            mutableListOf()
        }

        list.add(OfflineChangeItem(collection = collection, actionType = actionType, dataMap = dataMap))
        prefs.edit().putString(KEY_OFFLINE_QUEUE, gson.toJson(list)).apply()
    }

    fun getOfflineQueue(context: Context): List<OfflineChangeItem> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val jsonStr = prefs.getString(KEY_OFFLINE_QUEUE, "[]") ?: "[]"
        val listType = object : TypeToken<List<OfflineChangeItem>>() {}.type
        return try {
            gson.fromJson(jsonStr, listType) ?: emptyList()
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun syncLocalDataToDatabase(context: Context, onComplete: () -> Unit = {}) {
        if (com.bloxenix.player.data.local.LocalOfflineStore.IS_LOCAL_STORE_ENABLED) {
            mainHandler.post { onComplete() }
            return
        }

        val queue = getOfflineQueue(context)
        if (queue.isEmpty()) {
            onComplete()
            return
        }

        val activeDb = getActiveDatabase(context)
        var pending = queue.size

        fun itemDone() {
            pending--
            if (pending <= 0) {
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .remove(KEY_OFFLINE_QUEUE)
                    .apply()
                mainHandler.post { onComplete() }
            }
        }

        for (item in queue) {
            if (activeDb == "Supabase" && SupabaseClient.isConfigured(context)) {
                SupabaseClient.createRecord(
                    context,
                    item.collection,
                    item.id,
                    item.dataMap,
                    { itemDone() },
                    { itemDone() }
                )
            } else {
                FirebaseClient.createRecord(
                    item.collection,
                    item.dataMap,
                    { itemDone() },
                    { itemDone() }
                )
            }
        }
    }
}
