package com.bloxenix.player.data.repository

import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.firebase.safeGetAsJsonArray
import com.bloxenix.player.data.model.Game
import com.bloxenix.player.util.Constants

object GameRepository {

    private fun normalizeGame(game: Game?, fallbackId: String = ""): Game? {
        if (game == null) return null
        return try {
            game.id = game.id?.takeIf { it.isNotBlank() } ?: fallbackId
            game.name = game.name?.takeIf { it.isNotBlank() } ?: "Untitled Game"
            game.description = game.description.orEmpty()
            game.authorId = game.authorId.orEmpty()
            game.authorUsername = game.authorUsername.orEmpty()
            game.iconUrl = game.iconUrl.orEmpty()
            game.previewUrl = game.previewUrl.orEmpty()
            game.screenshots = game.screenshots?.filterNotNull().orEmpty()
            game.version = game.version?.takeIf { it.isNotBlank() } ?: "1.0"
            game.ageCategory = game.ageCategory?.takeIf { it.isNotBlank() } ?: "Teens (10-18)"
            game.ratings = game.ratings.orEmpty()
            game
        } catch (_: Exception) {
            null
        }
    }

    fun getAllGames(onSuccess: (List<Game>) -> Unit, onError: (String) -> Unit) {
        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_WORLDS,
            filter = "published = true",
            sort = "-createdAt",
            perPage = 60,
            onSuccess = { items ->
                val games = items.mapNotNull { item ->
                    try {
                        normalizeGame(FirebaseClient.gson.fromJson(item, Game::class.java))
                    } catch (_: Exception) {
                        null
                    }
                }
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
                val games = items.mapNotNull { item ->
                    try {
                        FirebaseClient.gson.fromJson(item, Game::class.java)
                    } catch (_: Exception) {
                        null
                    }
                }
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
        val idsToFetch = recentGameIds
            .asSequence()
            .filter { it.isNotBlank() }
            .distinct()
            .take(10)
            .toList()

        if (idsToFetch.isEmpty()) {
            onSuccess(emptyList())
            return
        }

        val fetchedGames = java.util.Collections.synchronizedMap(mutableMapOf<String, Game>())
        val firstError = java.util.concurrent.atomic.AtomicReference<String?>(null)
        val remaining = java.util.concurrent.atomic.AtomicInteger(idsToFetch.size)

        idsToFetch.forEach { gameId ->
            getGameById(
                gameId,
                onSuccess = { game ->
                    if (game != null && game.published) {
                        fetchedGames[gameId] = game
                    }
                    if (remaining.decrementAndGet() == 0) {
                        val ordered = idsToFetch.mapNotNull { id -> fetchedGames[id] }
                        if (ordered.isEmpty() && firstError.get() != null) {
                            onError(firstError.get()!!)
                        } else {
                            onSuccess(ordered)
                        }
                    }
                },
                onError = { error ->
                    firstError.compareAndSet(null, error)
                    if (remaining.decrementAndGet() == 0) {
                        val ordered = idsToFetch.mapNotNull { id -> fetchedGames[id] }
                        if (ordered.isEmpty()) onError(firstError.get() ?: error)
                        else onSuccess(ordered)
                    }
                }
            )
        }
    }

    fun getGameById(gameId: String, onSuccess: (Game?) -> Unit, onError: (String) -> Unit) {
        FirebaseClient.getRecord(
            collection = Constants.COLLECTION_WORLDS,
            id = gameId,
            onSuccess = { json ->
                try {
                    val game = normalizeGame(FirebaseClient.gson.fromJson(json, Game::class.java), gameId)
                    if (game == null) {
                        onError("Game data is empty or invalid")
                    } else {
                        onSuccess(game)
                    }
                } catch (error: Exception) {
                    onError("Unable to read game data: ${error.message ?: "invalid response"}")
                }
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
