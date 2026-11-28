package com.bloxenix.player.util

import android.content.Context
import android.util.Log
import com.bloxenix.player.data.firebase.FirebaseClient

object GroqKeyManager {

    private const val PREFS_NAME = "bloxenix_groq_prefs"
    private const val KEY_GROQ_API_KEY = "groq_api_key"
    private const val KEY_OPENROUTER_API_KEY = "openrouter_api_key"
    private const val KEY_AI_PROVIDER = "ai_provider" // "Groq" or "OpenRouter"
    private const val KEY_OPENROUTER_MODEL = "openrouter_model"

    fun getAiProvider(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_AI_PROVIDER, "Groq") ?: "Groq"
    }

    fun setAiProvider(context: Context, provider: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_AI_PROVIDER, provider).apply()
    }

    fun getLocalGroqKey(context: Context): String {
        return try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_GROQ_API_KEY, "") ?: ""
        } catch (_: Throwable) {
            ""
        }
    }

    fun saveLocalGroqKey(context: Context, key: String) {
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putString(KEY_GROQ_API_KEY, key.trim()).apply()
        } catch (_: Throwable) {}
    }

    fun getOpenRouterKey(context: Context): String {
        return try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_OPENROUTER_API_KEY, "") ?: ""
        } catch (_: Throwable) {
            ""
        }
    }

    fun saveOpenRouterKey(context: Context, key: String) {
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putString(KEY_OPENROUTER_API_KEY, key.trim()).apply()
        } catch (_: Throwable) {}
    }

    fun getOpenRouterModel(context: Context): String {
        return try {
            val model = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_OPENROUTER_MODEL, "meta-llama/llama-3.3-70b-instruct") ?: "meta-llama/llama-3.3-70b-instruct"
            if (model.isBlank()) "meta-llama/llama-3.3-70b-instruct" else model
        } catch (_: Throwable) {
            "meta-llama/llama-3.3-70b-instruct"
        }
    }

    fun saveOpenRouterModel(context: Context, model: String) {
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putString(KEY_OPENROUTER_MODEL, model.trim()).apply()
        } catch (_: Throwable) {}
    }

    fun syncGroqKeyFromCloud(context: Context, onComplete: ((String) -> Unit)? = null) {
        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_SYSTEM,
            perPage = 1,
            onSuccess = { items ->
                var foundKey = ""
                var foundOrKey = ""
                var foundProvider = ""
                if (items.isNotEmpty()) {
                    val doc = items[0]
                    foundKey = doc.get("groqApiKey")?.asString ?: ""
                    foundOrKey = doc.get("openRouterApiKey")?.asString ?: ""
                    foundProvider = doc.get("aiProvider")?.asString ?: ""
                }
                if (foundKey.isNotBlank()) saveLocalGroqKey(context, foundKey)
                if (foundOrKey.isNotBlank()) saveOpenRouterKey(context, foundOrKey)
                if (foundProvider.isNotBlank()) setAiProvider(context, foundProvider)

                val provider = getAiProvider(context)
                val activeKey = if (provider == "OpenRouter") getOpenRouterKey(context) else getLocalGroqKey(context)
                onComplete?.invoke(activeKey)
            },
            onError = { err ->
                Log.e("GroqKeyManager", "Failed to fetch cloud AI keys: $err")
                val provider = getAiProvider(context)
                val activeKey = if (provider == "OpenRouter") getOpenRouterKey(context) else getLocalGroqKey(context)
                onComplete?.invoke(activeKey)
            }
        )
    }

    fun saveGroqKeyToCloud(context: Context, newKey: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        val cleanKey = newKey.trim()
        saveLocalGroqKey(context, cleanKey)

        val updates = mapOf(
            "groqApiKey" to cleanKey,
            "openRouterApiKey" to getOpenRouterKey(context),
            "aiProvider" to getAiProvider(context)
        )

        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_SYSTEM,
            perPage = 1,
            onSuccess = { items ->
                if (items.isNotEmpty()) {
                    val recordId = items[0].get("id")?.asString ?: ""
                    FirebaseClient.updateRecord(Constants.COLLECTION_SYSTEM, recordId, updates, { onSuccess() }, { err -> onError(err) })
                } else {
                    FirebaseClient.createRecord(Constants.COLLECTION_SYSTEM, updates, { onSuccess() }, { err -> onError(err) })
                }
            },
            onError = {
                FirebaseClient.createRecord(Constants.COLLECTION_SYSTEM, updates, { onSuccess() }, { err -> onError(err) })
            }
        )
    }
}
