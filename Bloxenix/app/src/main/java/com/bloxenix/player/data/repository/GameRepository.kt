package com.bloxenix.player.data.repository

import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.firebase.safeGetAsJsonArray
import com.bloxenix.player.data.model.Game
import com.bloxenix.player.util.Constants

object GameRepository {

    fun getAllGames(onSuccess: (List<Game>) -> Unit, onError: (String) -> Unit) {
        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_WORLDS,
            filter = "published = true",
            sort = "-createdAt",
            perPage = 60,
            onSuccess = { items ->
                val games = items.mapNotNull { FirebaseClient.gson.fromJson(it, Game::class.java) }
                onSuccess(games)
            },
            onError = { err -> onError(err) }
        )
    }

    fun getRecommended(onSuccess: (List<Game>) -> Unit, onError: (String) -> Unit) {
        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_WORLDS,
            filter = "published = true",
            sort = "-ratingSum",
            perPage = 20,
            onSuccess = { items ->
                val games = items.mapNotNull { FirebaseClient.gson.fromJson(it, Game::class.java) }
                onSuccess(games)
            },
            onError = { err -> onError(err) }
        )
    }

    fun getContinuePlaying(
        recentGameIds: List<String>,
        onSuccess: (List<Game>) -> Unit,
        onError: (String) -> Unit
    ) {
        if (recentGameIds.isEmpty()) {
            onSuccess(emptyList())
            return
        }
        val idsToFetch = recentGameIds.take(10)
        getAllGames({ all ->
            val fetched = all.filter { idsToFetch.contains(it.id) }
            val ordered = idsToFetch.mapNotNull { id -> fetched.firstOrNull { it.id == id } }
            onSuccess(ordered)
        }, { err -> onError(err) })
    }

    fun getGameById(gameId: String, onSuccess: (Game?) -> Unit, onError: (String) -> Unit) {
        FirebaseClient.getRecord(
            collection = Constants.COLLECTION_WORLDS,
            id = gameId,
            onSuccess = { json ->
                val game = FirebaseClient.gson.fromJson(json, Game::class.java)
                onSuccess(game)
            },
            onError = { err -> onError(err) }
        )
    }

    fun submitRating(
        gameId: String,
        userId: String,
        rating: Double,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val cleanRating = (Math.round(rating * 2.0) / 2.0).coerceIn(0.0, 10.0)
        FirebaseClient.getRecord(Constants.COLLECTION_WORLDS, gameId, { gameJson ->
            val currentSum = gameJson.get("ratingSum")?.asDouble ?: 0.0
            val currentCount = gameJson.get("ratingCount")?.asLong ?: 0L
            val ratingsObj = if (gameJson.has("ratings") && !gameJson.get("ratings").isJsonNull) {
                gameJson.getAsJsonObject("ratings")
            } else {
                com.google.gson.JsonObject()
            }

            val previousRating = if (ratingsObj.has(userId)) ratingsObj.get(userId).asDouble else null

            val (newSum, newCount) = if (previousRating != null) {
                (currentSum - previousRating + cleanRating) to currentCount
            } else {
                (currentSum + cleanRating) to (currentCount + 1)
            }

            ratingsObj.addProperty(userId, cleanRating)

            val updates = mapOf(
                "ratingSum" to newSum,
                "ratingCount" to newCount,
                "ratings" to FirebaseClient.gson.fromJson(ratingsObj, Map::class.java)
            )

            FirebaseClient.updateRecord(Constants.COLLECTION_WORLDS, gameId, updates, {
                onSuccess()
            }, { err -> onError(err) })
        }, { err -> onError(err) })
    }

    fun addToRecentlyPlayed(userId: String, gameId: String) {
        FirebaseClient.getRecord(Constants.COLLECTION_USERS, userId, { userJson ->
            val recent = userJson.safeGetAsJsonArray("recentGameIds").toMutableList()
            recent.remove(gameId)
            recent.add(0, gameId)
            val trimmed = recent.take(20)
            FirebaseClient.updateRecord(Constants.COLLECTION_USERS, userId, mapOf("recentGameIds" to trimmed), {}, {})
        }, {})
    }

    fun reportGame(gameId: String, reporterId: String, reason: String, description: String) {
        val report = mapOf(
            "type" to "game",
            "gameId" to gameId,
            "reporterId" to reporterId,
            "reason" to reason,
            "description" to description,
            "createdAt" to System.currentTimeMillis(),
            "resolved" to false
        )
        FirebaseClient.createRecord(Constants.COLLECTION_REPORTS, report, {}, {})
    }
}
