package com.bloxenix.player.data.repository

import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.util.Constants

object ScriptRepository {

    fun saveScript(gameId: String, objectId: String, source: String, onComplete: (Boolean) -> Unit) {
        val map = mapOf("gameId" to gameId, "objectId" to objectId, "source" to source)
        FirebaseClient.createRecord(Constants.COLLECTION_SCRIPTS, map, { onComplete(true) }, { onComplete(false) })
    }

    fun loadScript(gameId: String, objectId: String, onResult: (String?) -> Unit) {
        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_SCRIPTS,
            filter = "gameId = '$gameId' && objectId = '$objectId'",
            perPage = 1,
            onSuccess = { items ->
                val first = items.firstOrNull()
                val src = first?.get("source")?.asString
                onResult(src)
            },
            onError = { onResult(null) }
        )
    }

    fun deleteScript(gameId: String, objectId: String) {
        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_SCRIPTS,
            filter = "gameId = '$gameId' && objectId = '$objectId'",
            perPage = 1,
            onSuccess = { items ->
                val first = items.firstOrNull() ?: return@getRecordsList
                val id = first.get("id")?.asString ?: return@getRecordsList
                FirebaseClient.deleteRecord(Constants.COLLECTION_SCRIPTS, id, {}, {})
            },
            onError = {}
        )
    }
}
