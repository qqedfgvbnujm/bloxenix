package com.bloxenix.player.data.repository

import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.model.StudioGame
import com.bloxenix.player.util.Constants
import com.google.gson.Gson

object StudioRepository {

    private val gson = Gson()

    fun getMyGames(
        authorId: String,
        onSuccess: (
            drafts: List<StudioGame>,
            published: List<StudioGame>
        ) -> Unit,
        onError: (String) -> Unit
    ) {
        GroupRepository.getGroupsForUser(authorId) { userGroups ->
            val eligibleGroupIds = userGroups
                .filter { it.second.canUseAsCreator }
                .map { it.first.id }
                .distinct()

            // Fetch only games the user owns or can create for a group. Loading the
            // first 50 global worlds and filtering locally could hide a creator's games.
            val filters = buildList {
                add("authorId = '$authorId'")
                eligibleGroupIds.forEach { groupId -> add("groupId = '$groupId'") }
            }
            val gamesById = java.util.Collections.synchronizedMap(LinkedHashMap<String, StudioGame>())
            val remaining = java.util.concurrent.atomic.AtomicInteger(filters.size)
            val failed = java.util.concurrent.atomic.AtomicBoolean(false)

            filters.forEach { filter ->
                FirebaseClient.getRecordsList(
                    collection = Constants.COLLECTION_WORLDS,
                    filter = filter,
                    sort = "-createdAt",
                    perPage = 1000,
                    onSuccess = { items ->
                        if (!failed.get()) {
                            items.forEach { item ->
                                runCatching {
                                    FirebaseClient.gson.fromJson(item, StudioGame::class.java)
                                }.getOrNull()?.let { game ->
                                    if (game.id.isNotBlank()) gamesById[game.id] = game
                                }
                            }
                            if (remaining.decrementAndGet() == 0 && !failed.get()) {
                                val myGames = synchronized(gamesById) {
                                    gamesById.values.toList().sortedByDescending { it.createdAt }
                                }
                                onSuccess(
                                    myGames.filter { !it.published },
                                    myGames.filter { it.published }
                                )
                            }
                        }
                    },
                    onError = { error ->
                        if (failed.compareAndSet(false, true)) onError(error)
                        remaining.decrementAndGet()
                    }
                )
            }
        }
    }

    fun createNewGame(
        authorId: String,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        createCreationItem(authorId, "GAME", "Untitled Game", onSuccess, onError)
    }

    fun createCreationItem(
        authorId: String,
        creationType: String,
        name: String,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val newItem = StudioGame(
            name = name,
            creationType = creationType,
            authorId = authorId,
            published = false,
            isPrivate = true,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )

        val map = FirebaseClient.gson.fromJson(FirebaseClient.gson.toJson(newItem), Map::class.java) as Map<String, Any?>
        FirebaseClient.createRecord(Constants.COLLECTION_WORLDS, map, { json ->
            val id = json.get("id")?.asString ?: ""
            onSuccess(id)
        }, { err -> onError(err) })
    }

    fun duplicateGame(
        game: StudioGame,
        authorId: String,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val copy = game.copy(
            id = "",
            name = "${game.name} (Copy)",
            authorId = authorId,
            published = false,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )

        val map = FirebaseClient.gson.fromJson(FirebaseClient.gson.toJson(copy), Map::class.java) as Map<String, Any?>
        FirebaseClient.createRecord(Constants.COLLECTION_WORLDS, map, { json ->
            val id = json.get("id")?.asString ?: ""
            onSuccess(id)
        }, { err -> onError(err) })
    }

    fun deleteGame(
        gameId: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        FirebaseClient.deleteRecord(Constants.COLLECTION_WORLDS, gameId, { onSuccess() }, { err -> onError(err) })
    }

    fun unpublishGame(
        gameId: String,
        onSuccess: () -> Unit
    ) {
        FirebaseClient.updateRecord(Constants.COLLECTION_WORLDS, gameId, mapOf("published" to false), { onSuccess() }, {})
    }

    fun exportGameBundle(
        gameId: String,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        FirebaseClient.getRecord(Constants.COLLECTION_WORLDS, gameId, { json ->
            val studioGame = FirebaseClient.gson.fromJson(json, StudioGame::class.java)
            if (studioGame == null) {
                onError("Game not found")
                return@getRecord
            }
            val bundle = com.bloxenix.player.data.model.ExportedGameBundle(studioGame, "{}")
            onSuccess(gson.toJson(bundle))
        }, { err -> onError(err) })
    }

    fun importGameBundle(
        authorId: String,
        jsonBundleString: String,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        try {
            val bundle = gson.fromJson(jsonBundleString, com.bloxenix.player.data.model.ExportedGameBundle::class.java)
            val game = bundle.studioGame ?: StudioGame(name = "Imported Game")
            game.id = ""
            game.authorId = authorId
            game.name = "${game.name} (Imported)"
            game.createdAt = System.currentTimeMillis()
            game.updatedAt = System.currentTimeMillis()
            game.published = false

            val map = FirebaseClient.gson.fromJson(FirebaseClient.gson.toJson(game), Map::class.java) as Map<String, Any?>
            FirebaseClient.createRecord(Constants.COLLECTION_WORLDS, map, { json ->
                onSuccess(json.get("id")?.asString ?: "")
            }, { err -> onError(err) })
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Invalid game file format")
        }
    }
}
