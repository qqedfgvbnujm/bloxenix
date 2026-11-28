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

            FirebaseClient.getRecordsList(
                collection = Constants.COLLECTION_WORLDS,
                onSuccess = { items ->
                    val allGames = items.mapNotNull { FirebaseClient.gson.fromJson(it, StudioGame::class.java) }
                    val myGames = allGames.filter {
                        it.authorId == authorId || it.groupId in eligibleGroupIds
                    }

                    onSuccess(
                        myGames.filter { !it.published },
                        myGames.filter { it.published }
                    )
                },
                onError = { error ->
                    onError(error)
                }
            )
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
