package com.bloxenix.player.data.repository

import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.model.StudioGame
import com.bloxenix.player.util.Constants
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.bloxenix.player.data.model.WorldData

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
            try {
                val studioGame = FirebaseClient.gson.fromJson(json, StudioGame::class.java)
                if (studioGame == null) {
                    onError("Game not found")
                    return@getRecord
                }

                val storedWorldJson = json.get("worldJson")
                    ?.takeIf { !it.isJsonNull }
                    ?.asString
                    ?.takeIf { it.isNotBlank() }
                    ?: gson.toJson(WorldData(worldId = gameId))

                // Validate the scene before placing it into the portable bundle.
                val worldData = gson.fromJson(storedWorldJson, WorldData::class.java)
                    ?: throw IllegalArgumentException("World data is empty or invalid")
                worldData.worldId = gameId

                val bundle = com.bloxenix.player.data.model.ExportedGameBundle(
                    studioGame,
                    gson.toJson(worldData)
                )
                onSuccess(gson.toJson(bundle))
            } catch (e: Exception) {
                onError("Failed to export world: ${e.localizedMessage ?: "invalid world data"}")
            }
        }, { err -> onError(err) })
    }

    fun importGameBundle(
        authorId: String,
        jsonBundleString: String,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        try {
            val root = JsonParser.parseString(jsonBundleString)
            if (!root.isJsonObject) {
                throw IllegalArgumentException("The .bxw file must contain a JSON object")
            }
            val rootObject = root.asJsonObject

            // Accept the current bundle format and older files containing WorldData directly.
            val gameElement = rootObject.get("studioGame")
            val game = if (gameElement != null && !gameElement.isJsonNull) {
                gson.fromJson(gameElement, StudioGame::class.java)
                    ?: StudioGame(name = "Imported Game")
            } else {
                StudioGame(name = "Imported Game")
            }

            val worldElement = rootObject.get("worldDataJson")
            val worldJson = when {
                worldElement == null || worldElement.isJsonNull ->
                    if (rootObject.has("objects") || rootObject.has("spawnPoint")) rootObject.toString()
                    else throw IllegalArgumentException("The file does not contain worldDataJson")
                worldElement.isJsonPrimitive && worldElement.asJsonPrimitive.isString ->
                    worldElement.asString
                worldElement.isJsonObject -> worldElement.toString()
                else -> throw IllegalArgumentException("worldDataJson has an unsupported format")
            }

            val worldData = if (worldJson.isBlank()) {
                WorldData()
            } else {
                gson.fromJson(worldJson, WorldData::class.java)
                    ?: throw IllegalArgumentException("World data is empty or invalid")
            }

            // Reject malformed scene data instead of creating an empty project silently.
            val objects = worldData.objects.orEmpty()
            // Gson can put nulls into non-null Kotlin lists, so check through Any?.
            if (objects.any { (it as Any?) == null }) {
                throw IllegalArgumentException("World contains an invalid object")
            }

            worldData.worldId = ""
            val normalizedWorldJson = gson.toJson(worldData)

            game.id = ""
            game.authorId = authorId
            game.name = "${game.name.ifBlank { "Imported Game" }} (Imported)"
            game.createdAt = System.currentTimeMillis()
            game.updatedAt = System.currentTimeMillis()
            game.published = false

            val gameMap = FirebaseClient.gson.fromJson(
                FirebaseClient.gson.toJson(game),
                Map::class.java
            ) as Map<String, Any?>
            val record = gameMap + mapOf("worldJson" to normalizedWorldJson)

            FirebaseClient.createRecord(Constants.COLLECTION_WORLDS, record, { response ->
                val newGameId = response.get("id")?.asString.orEmpty()
                if (newGameId.isBlank()) {
                    onError("The game record was created without an ID")
                } else {
                    worldData.worldId = newGameId
                    val finalWorldJson = gson.toJson(worldData)
                    FirebaseClient.updateRecord(
                        collection = Constants.COLLECTION_WORLDS,
                        id = newGameId,
                        dataMap = mapOf(
                            "worldJson" to finalWorldJson,
                            "updatedAt" to System.currentTimeMillis()
                        ),
                        onSuccess = { onSuccess(newGameId) },
                        onError = { err -> onError("Game created, but world data could not be saved: $err") }
                    )
                }
            }, { err -> onError(err) })
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Invalid game file format")
        }
    }
}
