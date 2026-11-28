package com.bloxenix.player.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.bloxenix.player.data.supabase.SupabaseClient
import com.bloxenix.player.util.Constants
import com.bloxenix.player.util.NetworkUtils
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.reflect.TypeToken

data class OfflineChangeItem(
    val id: String = com.bloxenix.player.util.IdGenerator.generate("oc"),
    val collection: String,
    val actionType: String,
    val dataMap: Map<String, Any?>,
    val timestamp: Long = System.currentTimeMillis()
)

object DatabaseManager {

    private const val PREFS_NAME = "bloxenix_db_prefs"
    private const val KEY_OFFLINE_QUEUE = "offline_changes_queue_json"

    private val gson = Gson()
    private val mainHandler = Handler(Looper.getMainLooper())

    // Supabase is the only supported database provider.
    fun getActiveDatabase(context: Context): String = "Supabase"

    @Deprecated("Supabase is the permanent database provider.")
    fun setActiveDatabase(context: Context, dbName: String) = Unit

    fun startGameplaySession(context: Context) = Unit

    fun endGameplaySession(context: Context) {
        syncLocalDataToDatabase(context)
    }

    fun checkDatabaseConnection(context: Context, callback: (isDbConnected: Boolean) -> Unit) {
        if (!NetworkUtils.isInternetAvailable(context) || !SupabaseClient.isConfigured(context)) {
            mainHandler.post { callback(false) }
            return
        }
        SupabaseClient.getRecordsList(
            context = context,
            collectionId = Constants.COLLECTION_USERS,
            onSuccess = { mainHandler.post { callback(true) } },
            onError = { mainHandler.post { callback(false) } }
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

    fun getActiveAiProvider(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("active_ai_provider", "Groq AI (BxAI)") ?: "Groq AI (BxAI)"

    fun setActiveAiProvider(context: Context, aiProvider: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString("active_ai_provider", aiProvider).apply()
    }

    private fun applySystemConfigJson(context: Context, json: JsonObject, onLoaded: ((String) -> Unit)?) {
        try {
            setActiveAiProvider(
                context,
                json.get("activeAiProvider")?.asString ?: "Groq AI (BxAI)"
            )
            if (json.has("wm_enabled") || json.has("wm_text")) {
                val enabled = json.get("wm_enabled")?.asBoolean ?: true
                val text = json.get("wm_text")?.asString ?: "BLOXENIX BETA"
                context.getSharedPreferences("bloxenix_admin_prefs", Context.MODE_PRIVATE)
                    .edit().putBoolean("wm_enabled", enabled).putString("wm_text", text).apply()
            }
            mainHandler.post { onLoaded?.invoke("Supabase") }
        } catch (_: Throwable) {
            mainHandler.post { onLoaded?.invoke("Supabase") }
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

        val prefs = context.getSharedPreferences("bloxenix_admin_prefs", Context.MODE_PRIVATE)
        val enabled = watermarkEnabled ?: prefs.getBoolean("wm_enabled", true)
        val text = watermarkText ?: prefs.getString("wm_text", "BLOXENIX BETA") ?: "BLOXENIX BETA"
        if (watermarkEnabled != null || watermarkText != null) {
            prefs.edit().putBoolean("wm_enabled", enabled).putString("wm_text", text).apply()
        }

        if (!SupabaseClient.isConfigured(context)) {
            mainHandler.post { onComplete(false) }
            return
        }

        val config = mutableMapOf<String, Any?>(
            "id" to "current_db_provider",
            "activeProvider" to "Supabase",
            "activeAiProvider" to currentAi,
            "wm_enabled" to enabled,
            "wm_text" to text,
            "updatedAt" to System.currentTimeMillis()
        )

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
        val json = prefs.getString(KEY_OFFLINE_QUEUE, "[]") ?: "[]"
        val type = object : TypeToken<MutableList<OfflineChangeItem>>() {}.type
        val items: MutableList<OfflineChangeItem> = try {
            gson.fromJson(json, type) ?: mutableListOf()
        } catch (_: Throwable) {
            mutableListOf()
        }
        items.add(OfflineChangeItem(collection = collection, actionType = actionType, dataMap = dataMap))
        prefs.edit().putString(KEY_OFFLINE_QUEUE, gson.toJson(items)).apply()
    }

    fun getOfflineQueue(context: Context): List<OfflineChangeItem> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val json = prefs.getString(KEY_OFFLINE_QUEUE, "[]") ?: "[]"
        val type = object : TypeToken<List<OfflineChangeItem>>() {}.type
        return try {
            gson.fromJson(json, type) ?: emptyList()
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
                        .edit().remove(KEY_OFFLINE_QUEUE).apply()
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
