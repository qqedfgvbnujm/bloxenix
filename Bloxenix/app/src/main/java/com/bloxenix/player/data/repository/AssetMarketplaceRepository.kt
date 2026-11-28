package com.bloxenix.player.data.repository

import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.util.Constants
import java.util.UUID

data class MarketplaceAsset(
    var id: String = "",
    var name: String = "",
    var assetType: String = "Prefab", // Prefab, Script, Model
    var authorId: String = "",
    var authorName: String = "",
    var downloadUrl: String = "",
    var priceBloxys: Long = 0,
    var downloadsCount: Long = 0,
    var createdAt: Long = System.currentTimeMillis()
)

object AssetMarketplaceRepository {

    fun publishAsset(asset: MarketplaceAsset, onSuccess: () -> Unit, onError: (String) -> Unit) {
        asset.id = com.bloxenix.player.util.IdGenerator.generate(com.bloxenix.player.util.IdGenerator.PREFIX_MARKETPLACE)
        val map = FirebaseClient.gson.fromJson(FirebaseClient.gson.toJson(asset), Map::class.java) as Map<String, Any?>
        FirebaseClient.createRecord(Constants.COLLECTION_MARKETPLACE_ASSETS, map, { onSuccess() }, { err -> onError(err) })
    }

    fun fetchAssets(onSuccess: (List<MarketplaceAsset>) -> Unit, onError: (String) -> Unit) {
        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_MARKETPLACE_ASSETS,
            sort = "-downloadsCount",
            onSuccess = { items ->
                val list = items.mapNotNull { FirebaseClient.gson.fromJson(it, MarketplaceAsset::class.java) }
                onSuccess(list)
            },
            onError = { err -> onError(err) }
        )
    }
}
