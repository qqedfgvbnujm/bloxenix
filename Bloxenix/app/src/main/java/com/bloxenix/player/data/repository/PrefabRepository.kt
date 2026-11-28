package com.bloxenix.player.data.repository

import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.model.Prefab
import com.bloxenix.player.util.Constants

object PrefabRepository {

    fun getPrefabs(onSuccess: (List<Prefab>) -> Unit, onError: (String) -> Unit) {
        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_PREFABS,
            onSuccess = { items ->
                val list = items.mapNotNull { FirebaseClient.gson.fromJson(it, Prefab::class.java) }
                onSuccess(list)
            },
            onError = { err -> onError(err) }
        )
    }
}
