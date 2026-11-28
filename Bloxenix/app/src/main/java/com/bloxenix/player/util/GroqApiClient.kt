package com.bloxenix.player.util

import android.content.Context
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.model.Game
import com.bloxenix.player.data.session.SessionManager
import com.google.gson.Gson
import com.google.gson.JsonParser
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

object GroqApiClient {

    data class GroqMessage(val role: String, val content: String)
    data class GroqChatRequest(
        val model: String = "llama-3.3-70b-versatile",
        val messages: List<GroqMessage>,
        val temperature: Double = 0.7,
        val max_tokens: Int = 1024
    )

    fun getUserContextData(context: Context): String {
        val user = SessionManager.getCachedUser()
        val username = user?.username ?: "guest"
        val nickname = user?.nickname ?: "Guest Player"
        val bloxys = user?.bloxys ?: 0L
        val exp = user?.experience ?: 0L
        val sysLang = java.util.Locale.getDefault().language
        return "username: \"$username\", nickname: \"$nickname\", local language: \"$sysLang\", Bloxys: $bloxys, exp: $exp"
    }

    fun buildGeneralPrompt(context: Context, userPrompt: String): String {
        val userData = getUserContextData(context)
        return "{app name: \"Bloxenix\", ai name: \"BxAI\"/\"Bloxenix AI\"} {user data: $userData} [answer the following user's request on their local language]: \"$userPrompt\". If any additional information needed, enter one or more of the following categories below:\n\"top players\", \"top games\", \"recommended games\", \"recent games, \"user's games\" \"user's streak\", \"user subscription end date\", \"billing info\". Enter categories EXACTLY like this to get info: \"top players, top games\" (or another categories), if this pattern isn't followed, your answer may just go straight to the user instead of searching for the info in the app. After the category/es typed, wait for next response providing info. Also link to a game in format \"bloxenix://game/[gameID]\" like \"bloxenix://game/gm123456789012345\" can be sent in chat to directly open the game when user opens the link."
    }

    fun buildGameDetailsPrompt(context: Context, game: Game, userPrompt: String): String {
        val userData = getUserContextData(context)
        val gameData = "name: \"${game.name}\", description: \"${game.description}\", author: \"${game.authorUsername}\", likes: ${game.likes}, rating: ${game.likes}/${game.likes + game.dislikes}, visits: ${game.visits}, gameId: \"${game.id}\""
        return "{app name: \"Bloxenix\", ai name: \"BxAI\"/\"Bloxenix AI\"} {game data: $gameData} {user data: $userData} [answer the following user's request on their local language]: \"$userPrompt\". If any additional information needed, enter one or more of the following categories below:\n\"top players\", \"top games\", \"recommended games\", \"recent games, \"user's games\" \"user's streak\", \"user subscription end date\", \"billing info\". Enter categories EXACTLY like this to get info: \"top players, top games\" (or another categories), if this pattern isn't followed, your answer may just go straight to the user instead of searching for the info in the app. After the category/es typed, wait for next response providing info. Also link to a game in format \"bloxenix://game/[gameID]\" like \"bloxenix://game/gm123456789012345\" can be sent in chat to directly open the game when user opens the link."
    }

    fun buildPluginPrompt(
        context: Context,
        functionsLanguage: String,
        availableScreens: String,
        addedScreens: String,
        userPrompt: String
    ): String {
        val userData = getUserContextData(context)
        val skillBlock = "skill: plugin creating skill;\nScreen language: XML\nFunctions language: $functionsLanguage\nAvailable screens in app to create a plugin: $availableScreens\nAdded screens:\n$addedScreens"
        return "{app name: \"Bloxenix\", ai name: \"BxAI\"/\"Bloxenix AI\"} {$skillBlock}\n{user data: $userData} [create/modify user's plugin based on their request:]: \"$userPrompt\"."
    }

    fun buildStudioPrompt(
        context: Context,
        worldSchema: String,
        userPrompt: String
    ): String {
        val userData = getUserContextData(context)
        val skillBlock = "skill: game editing skill;\nWorld's schema:\n$worldSchema\nProvide valid JSON or code modifications to edit the world objects."
        return "{app name: \"Bloxenix\", ai name: \"BxAI\"/\"Bloxenix AI\"} {$skillBlock}\n{user data: $userData} [edit user's game based on their request:]: \"$userPrompt\"."
    }

    fun askGroq(
        context: Context,
        prompt: String,
        systemInstruction: String = "You are BxAI, the intelligent assistant for Bloxenix player, studio, and game builder.",
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (com.bloxenix.player.data.local.LocalOfflineStore.IS_LOCAL_STORE_ENABLED) {
            onSuccess("Local BxAI offline response for: $prompt")
            return
        }

        val provider = GroqKeyManager.getAiProvider(context)
        val isOpenRouter = provider == "OpenRouter"

        GroqKeyManager.syncGroqKeyFromCloud(context) { _ ->
            val apiKey = if (isOpenRouter) GroqKeyManager.getOpenRouterKey(context) else GroqKeyManager.getLocalGroqKey(context)
            if (apiKey.isBlank()) {
                onError("$provider API Key is not configured. Please set it in Admin Settings.")
                return@syncGroqKeyFromCloud
            }

            val modelName = if (isOpenRouter) {
                GroqKeyManager.getOpenRouterModel(context)
            } else {
                "llama-3.3-70b-versatile"
            }

            val requestObj = GroqChatRequest(
                model = modelName,
                messages = listOf(
                    GroqMessage("system", systemInstruction),
                    GroqMessage("user", prompt)
                )
            )

            val gson = Gson()
            val jsonBody = gson.toJson(requestObj)
            val mediaType = "application/json".toMediaTypeOrNull()
            val body = jsonBody.toRequestBody(mediaType)

            val url = if (isOpenRouter) "https://openrouter.ai/api/v1/chat/completions" else "https://api.groq.com/openai/v1/chat/completions"

            val reqBuilder = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("Content-Type", "application/json")

            if (isOpenRouter) {
                reqBuilder.addHeader("HTTP-Referer", "https://bloxenix.app")
                reqBuilder.addHeader("X-Title", "Bloxenix")
            }

            val request = reqBuilder.post(body).build()

            FirebaseClient.okHttpClient.newCall(request).enqueue(object : Callback {
                override fun onFailure(call: okhttp3.Call, e: IOException) {
                    onError("Failed to connect to $provider AI: ${e.localizedMessage}")
                }

                override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
                    val bodyStr = response.body?.string() ?: ""
                    response.close()
                    if (response.isSuccessful) {
                        try {
                            val json = JsonParser.parseString(bodyStr).asJsonObject
                            val choices = json.getAsJsonArray("choices")
                            if (choices != null && choices.size() > 0) {
                                val msg = choices[0].asJsonObject.getAsJsonObject("message")
                                val text = msg.get("content")?.asString ?: "No response from BxAI"
                                onSuccess(text)
                            } else {
                                onError("Empty response from $provider AI")
                            }
                        } catch (t: Throwable) {
                            onError("Failed to parse $provider response: ${t.localizedMessage}")
                        }
                    } else {
                        onError("$provider AI Error (${response.code}): $bodyStr")
                    }
                }
            })
        }
    }
}
