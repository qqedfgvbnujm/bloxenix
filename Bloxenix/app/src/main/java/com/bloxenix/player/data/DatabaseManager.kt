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

    // Supabase is the only supported database provider.
    fun getActiveDatabase(context: Context): String = "Supabase"

    @Deprecated("Supabase is the permanent database provider.")
    fun setActiveDatabase(context: Context, dbName: String) = Unit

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

        pingSupabase(context, callback)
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
        if (!SupabaseClient.isConfigured(context)) {
            mainHandler.post { onLoaded?.invoke("Supabase") }
            return
        }
        SupabaseClient.getRecord(
            context = context,
            collectionId = Constants.COLLECTION_SYSTEM,
            documentId = "current_db_provider",
            onSuccess = { doc -> applySystemConfigJson(context, doc, onLoaded) },
            onError = { mainHandler.post { onLoaded?.invoke("Supabase") } }
        )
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
            val provider = "Supabase"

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
        val currentAi = aiProviderName ?: getActiveAiProvider(context)
        setActiveAiProvider(context, currentAi)

        val adminPrefs = context.getSharedPreferences("bloxenix_admin_prefs", Context.MODE_PRIVATE)
        val currentWatermarkEnabled = watermarkEnabled ?: adminPrefs.getBoolean("wm_enabled", true)
        val currentWatermarkText = watermarkText
            ?: adminPrefs.getString("wm_text", "BLOXENIX BETA") ?: "BLOXENIX BETA"

        if (watermarkEnabled != null || watermarkText != null) {
            adminPrefs.edit()
                .putBoolean("wm_enabled", currentWatermarkEnabled)
                .putString("wm_text", currentWatermarkText)
                .apply()
        }

        val config = mutableMapOf<String, Any?>(
            "id" to "current_db_provider",
            "activeAiProvider" to currentAi,
            "wm_enabled" to currentWatermarkEnabled,
            "wm_text" to currentWatermarkText,
            "updatedAt" to System.currentTimeMillis()
        )

        if (!SupabaseClient.isConfigured(context)) {
            mainHandler.post { onComplete(false) }
            return
        }

        SupabaseClient.getRecord(
            context,
            Constants.COLLECTION_SYSTEM,
            "current_db_provider",
            onSuccess = {
                SupabaseClient.updateRecord(
                    context, Constants.COLLECTION_SYSTEM, "current_db_provider", config,
                    onSuccess = { mainHandler.post { onComplete(true) } },
                    onError = { mainHandler.post { onComplete(false) } }
                )
            },
            onError = {
                SupabaseClient.createRecord(
                    context, Constants.COLLECTION_SYSTEM, "current_db_provider", config,
                    onSuccess = { mainHandler.post { onComplete(true) } },
                    onError = { mainHandler.post { onComplete(false) } }
                )
            }
        )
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
        val queue = getOfflineQueue(context)
        if (queue.isEmpty() || !SupabaseClient.isConfigured(context)) {
            mainHandler.post { onComplete() }
            return
        }

        var pending = queue.size
        var hadFailure = false
        fun itemDone(success: Boolean) {
            if (!success) hadFailure = true
            pending--
            if (pending == 0) {
                if (!hadFailure) {
                    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .edit()
                        .remove(KEY_OFFLINE_QUEUE)
                        .apply()
                }
                mainHandler.post { onComplete() }
            }
        }

        queue.forEach { item ->
            SupabaseClient.createRecord(
                context,
                item.collection,
                item.id,
                item.dataMap,
                { itemDone(true) },
                { itemDone(false) }
            )
        }
    }
}
