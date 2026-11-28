package com.bloxenix.player.data.repository

import android.content.Context
import com.bloxenix.player.util.GroqApiClient

object BxAiRepository {

    fun askAboutGame(
        context: Context,
        question: String,
        user: com.bloxenix.player.data.model.User?,
        game: com.bloxenix.player.data.model.Game,
        onResult: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val systemPrompt = "You are BxAI, the AI assistant for Bloxenix. The user is asking about the game '${game.name}' by ${game.authorUsername}. Description: '${game.description}'. Visits: ${game.visits}, Likes: ${game.likes}. Answer concisely and accurately."
        GroqApiClient.askGroq(context, question, systemPrompt, onResult, onError)
    }
}
