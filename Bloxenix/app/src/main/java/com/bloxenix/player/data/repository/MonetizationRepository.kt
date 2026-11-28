package com.bloxenix.player.data.repository

import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.model.DeveloperProduct
import com.bloxenix.player.data.model.GamePass
import com.bloxenix.player.util.Constants

object MonetizationRepository {

    fun getGamePasses(gameId: String, onSuccess: (List<GamePass>) -> Unit, onError: (String) -> Unit) {
        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_GAME_PASSES,
            filter = "gameId = '$gameId'",
            onSuccess = { items ->
                val passes = items.mapNotNull { FirebaseClient.gson.fromJson(it, GamePass::class.java) }
                onSuccess(passes)
            },
            onError = { err -> onError(err) }
        )
    }

    fun getOwnedGamePassIds(userId: String, gameId: String, onSuccess: (Set<String>) -> Unit) {
        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_OWNED_GAME_PASSES,
            filter = "userId = '$userId' && gameId = '$gameId'",
            onSuccess = { items ->
                val ids = items.mapNotNull { it.get("gamePassId")?.asString }.toSet()
                onSuccess(ids)
            },
            onError = { onSuccess(emptySet()) }
        )
    }

    fun purchaseGamePass(
        userId: String,
        gamePass: GamePass,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        FirebaseClient.getRecord(Constants.COLLECTION_USERS, userId, { userJson ->
            val bloxys = userJson.get("bloxys")?.asDouble ?: 0.0
            val isUnlimited = userJson.get("isBloxysUnlimited")?.asBoolean == true

            if (!isUnlimited && bloxys < gamePass.priceBloxys) {
                onError("Not enough Bloxys")
                return@getRecord
            }

            if (!isUnlimited) {
                FirebaseClient.updateRecord(Constants.COLLECTION_USERS, userId, mapOf("bloxys" to (bloxys - gamePass.priceBloxys)), {}, {})
            }

            val map = mapOf("userId" to userId, "gamePassId" to gamePass.id, "gameId" to gamePass.gameId, "purchasedAt" to System.currentTimeMillis())
            FirebaseClient.createRecord(Constants.COLLECTION_OWNED_GAME_PASSES, map, { onSuccess() }, { err -> onError(err) })
        }, { err -> onError(err) })
    }

    fun createGamePass(gameId: String, name: String, description: String, priceBloxys: Double, onSuccess: (String) -> Unit) {
        val pass = GamePass(gameId = gameId, name = name, description = description, priceBloxys = priceBloxys, createdAt = System.currentTimeMillis())
        val map = FirebaseClient.gson.fromJson(FirebaseClient.gson.toJson(pass), Map::class.java) as Map<String, Any?>
        FirebaseClient.createRecord(Constants.COLLECTION_GAME_PASSES, map, { json ->
            onSuccess(json.get("id")?.asString ?: "")
        }, {})
    }

    fun getDeveloperProducts(gameId: String, onSuccess: (List<DeveloperProduct>) -> Unit, onError: (String) -> Unit) {
        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_DEV_PRODUCTS,
            filter = "gameId = '$gameId'",
            onSuccess = { items ->
                val products = items.mapNotNull { FirebaseClient.gson.fromJson(it, DeveloperProduct::class.java) }
                onSuccess(products)
            },
            onError = { err -> onError(err) }
        )
    }

    fun purchaseDeveloperProduct(
        userId: String,
        product: DeveloperProduct,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        FirebaseClient.getRecord(Constants.COLLECTION_USERS, userId, { userJson ->
            val bloxys = userJson.get("bloxys")?.asDouble ?: 0.0
            val isUnlimited = userJson.get("isBloxysUnlimited")?.asBoolean == true

            if (!isUnlimited && bloxys < product.priceBloxys) {
                onError("Not enough Bloxys")
                return@getRecord
            }

            if (!isUnlimited) {
                FirebaseClient.updateRecord(Constants.COLLECTION_USERS, userId, mapOf("bloxys" to (bloxys - product.priceBloxys)), {}, {})
            }

            val map = mapOf("userId" to userId, "productId" to product.id, "gameId" to product.gameId, "purchasedAt" to System.currentTimeMillis())
            FirebaseClient.createRecord(Constants.COLLECTION_PURCHASE_HISTORY, map, { onSuccess() }, { err -> onError(err) })
        }, { err -> onError(err) })
    }

    fun createDeveloperProduct(gameId: String, name: String, description: String, priceBloxys: Double, onSuccess: (String) -> Unit) {
        val product = DeveloperProduct(gameId = gameId, name = name, description = description, priceBloxys = priceBloxys, createdAt = System.currentTimeMillis())
        val map = FirebaseClient.gson.fromJson(FirebaseClient.gson.toJson(product), Map::class.java) as Map<String, Any?>
        FirebaseClient.createRecord(Constants.COLLECTION_DEV_PRODUCTS, map, { json ->
            onSuccess(json.get("id")?.asString ?: "")
        }, {})
    }
}
