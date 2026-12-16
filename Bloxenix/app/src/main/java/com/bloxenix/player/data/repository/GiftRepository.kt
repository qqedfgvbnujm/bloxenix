package com.bloxenix.player.data.repository

import android.content.Context
import com.bloxenix.player.data.supabase.SupabaseClient
import com.google.gson.JsonArray
import com.google.gson.JsonParser

/** Account that can receive a gift (only public-safe fields). */
data class GiftRecipient(
    val id: String,
    val username: String,
    val nickname: String,
    val avatarUrl: String
)

/**
 * Gifts of Bloxys / subscriptions to other accounts.
 * All balance changes happen server-side in Supabase RPCs (see migration 202612160001_gifts.sql).
 */
object GiftRepository {

    /** Step 1: checks that an account with this username / @username / UID exists. */
    fun findRecipient(
        context: Context,
        query: String,
        onResult: (GiftRecipient?) -> Unit,
        onError: (String) -> Unit
    ) {
        val clean = query.trim().removePrefix("@").trim()
        if (clean.isEmpty()) {
            onResult(null)
            return
        }
        SupabaseClient.callJsonRpc(
            context,
            "bloxenix_find_gift_recipient",
            mapOf("p_query" to clean),
            onSuccess = { body ->
                try {
                    val arr = JsonParser.parseString(body.ifEmpty { "[]" })
                    val first = (arr as? JsonArray)?.firstOrNull()?.asJsonObject
                    if (first == null) {
                        onResult(null)
                    } else {
                        fun str(key: String) = first.get(key)?.takeIf { !it.isJsonNull }?.asString.orEmpty()
                        onResult(GiftRecipient(str("id"), str("username"), str("nickname"), str("avatarUrl")))
                    }
                } catch (e: Exception) {
                    onError(e.localizedMessage ?: "Parse error")
                }
            },
            onError = onError
        )
    }

    /** Step 3: after confirmed payment, registers the gift and notifies the recipient. */
    fun createGift(
        context: Context,
        recipientId: String,
        productId: String,
        purchaseToken: String,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        SupabaseClient.callJsonRpc(
            context,
            "bloxenix_create_gift",
            mapOf(
                "p_recipient_id" to recipientId,
                "p_product_id" to productId,
                "p_purchase_token" to purchaseToken
            ),
            onSuccess = { onSuccess(it.removeSurrounding("\"")) },
            onError = onError
        )
    }

    /** Recipient accepts (credited to them) or declines (returned to the sender). */
    fun respondToGift(
        context: Context,
        giftId: String,
        accept: Boolean,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        SupabaseClient.callJsonRpc(
            context,
            "bloxenix_respond_gift",
            mapOf("p_gift_id" to giftId, "p_accept" to accept),
            onSuccess = { onSuccess(it.removeSurrounding("\"")) },
            onError = onError
        )
    }
}
