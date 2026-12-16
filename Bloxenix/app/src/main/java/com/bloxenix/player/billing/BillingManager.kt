package com.bloxenix.player.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.*
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.repository.GiftRecipient
import com.bloxenix.player.data.repository.GiftRepository
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.util.Constants

data class CurrencyOffer(val productId: String, val bloxysAmount: Long, val priceUsd: Double)
data class SubscriptionOffer(val productId: String, val durationLabel: String, val priceUsd: Double, val durationMonths: Int)

object BillingManager {

    val currencyOffers = listOf(
        CurrencyOffer("150_bl", 150, 1.00),
        CurrencyOffer("500_bl", 500, 3.00),
        CurrencyOffer("1000_bl", 1000, 5.00),
        CurrencyOffer("2500_bl", 2500, 10.00),
        CurrencyOffer("5000_bl", 5000, 17.50),
        CurrencyOffer("10000_bl", 10000, 20.00)
    )

    val subscriptionOffers = listOf(
        SubscriptionOffer("1_month", "1 month", 10.00, 1),
        SubscriptionOffer("6_months", "6 months", 45.00, 6),
        SubscriptionOffer("1_year", "1 year", 60.00, 12)
    )

    private var billingClient: BillingClient? = null

    /** Gift purchase in progress: the paid item goes to [recipient], not to the buyer. */
    private data class PendingGift(
        val productId: String,
        val recipient: GiftRecipient,
        val onSent: (GiftRecipient) -> Unit,
        val onError: (String) -> Unit
    )

    private var pendingGift: PendingGift? = null

    fun offerLabel(productId: String): String =
        currencyOffers.find { it.productId == productId }?.let { "${it.bloxysAmount} Bloxys" }
            ?: subscriptionOffers.find { it.productId == productId }?.let { "Subscription (${it.durationLabel})" }
            ?: productId

    fun initialize(context: Context, onReady: () -> Unit) {
        billingClient = BillingClient.newBuilder(context)
            .setListener { billingResult, purchases ->
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
                    for (purchase in purchases) {
                        handlePurchase(purchase)
                    }
                } else if (billingResult.responseCode == BillingClient.BillingResponseCode.USER_CANCELED) {
                    pendingGift = null
                } else {
                    pendingGift?.let { gift ->
                        pendingGift = null
                        gift.onError("Payment failed (${billingResult.debugMessage.ifBlank { billingResult.responseCode.toString() }})")
                    }
                }
            }
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .build()

        billingClient?.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    onReady()
                }
            }
            override fun onBillingServiceDisconnected() {}
        })
    }

    fun launchCurrencyPurchase(activity: Activity, offer: CurrencyOffer) {
        launchPurchaseFlow(activity, offer.productId, BillingClient.ProductType.INAPP)
    }

    fun launchSubscriptionPurchase(activity: Activity, offer: SubscriptionOffer) {
        launchPurchaseFlow(activity, offer.productId, BillingClient.ProductType.SUBS)
    }

    /**
     * Gift flow, step 2: opens the payment window for [productId]. After a confirmed payment the
     * gift is registered server-side and the recipient gets a notification to accept or decline it.
     */
    fun launchGiftPurchase(
        activity: Activity,
        productId: String,
        recipient: GiftRecipient,
        onSent: (GiftRecipient) -> Unit,
        onError: (String) -> Unit
    ) {
        val productType = if (currencyOffers.any { it.productId == productId }) {
            BillingClient.ProductType.INAPP
        } else {
            BillingClient.ProductType.SUBS
        }
        pendingGift = PendingGift(productId, recipient, onSent, onError)
        launchPurchaseFlow(activity, productId, productType) { simulateDevGiftPaymentPrompt(activity) }
    }

    private fun launchPurchaseFlow(
        activity: Activity,
        productId: String,
        productType: String,
        fallback: () -> Unit = { simulateDevPurchasePrompt(activity, productId) }
    ) {
        val client = billingClient
        if (client == null || !client.isReady) {
            fallback()
            return
        }

        val productList = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(productId)
                .setProductType(productType)
                .build()
        )
        val params = QueryProductDetailsParams.newBuilder().setProductList(productList).build()

        client.queryProductDetailsAsync(params) { billingResult, result ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK && result.isNotEmpty()) {
                val productDetails = result[0]
                val offerToken = productDetails.subscriptionOfferDetails?.firstOrNull()?.offerToken

                val productParamsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
                    .setProductDetails(productDetails)
                if (offerToken != null) {
                    productParamsBuilder.setOfferToken(offerToken.toString())
                }

                val flowParams = BillingFlowParams.newBuilder()
                    .setProductDetailsParamsList(listOf(productParamsBuilder.build()))
                    .build()

                client.launchBillingFlow(activity, flowParams)
            } else {
                activity.runOnUiThread { fallback() }
            }
        }
    }

    private fun simulateDevPurchasePrompt(activity: Activity, productId: String) {
        val currencyOffer = currencyOffers.find { it.productId == productId }
        val subscriptionOffer = subscriptionOffers.find { it.productId == productId }
        val title = currencyOffer?.let { "${it.bloxysAmount} Bloxys" }
            ?: subscriptionOffer?.let { "Subscription (${it.durationLabel})" }
            ?: "Purchase"

        com.bloxenix.player.ui.custom.AppCustomDialog(
            context = activity,
            title = "Claim $title",
            message = "Google Play Billing is not configured in Play Console for this test build. Would you like to process this item for testing?",
            positiveText = "Claim Item",
            negativeText = "Cancel",
            onPositive = {
                val uid = SessionManager.currentUserId() ?: return@AppCustomDialog
                SessionManager.getCurrentUserProfile { user ->
                    if (user == null) return@getCurrentUserProfile
                    if (currencyOffer != null) {
                        FirebaseClient.updateRecord(Constants.COLLECTION_USERS, uid, mapOf("bloxys" to user.bloxys + currencyOffer.bloxysAmount), {
                            SessionManager.clearCache()
                        }, {})
                    } else if (subscriptionOffer != null) {
                        val endDate = System.currentTimeMillis() + subscriptionOffer.durationMonths * 30L * 24 * 60 * 60 * 1000
                        FirebaseClient.updateRecord(Constants.COLLECTION_USERS, uid, mapOf("isSubscribed" to true, "subscriptionEndDate" to endDate), {
                            SessionManager.clearCache()
                        }, {})
                    }
                }
            }
        ).show()
    }

    private fun simulateDevGiftPaymentPrompt(activity: Activity) {
        val gift = pendingGift ?: return
        com.bloxenix.player.ui.custom.AppCustomDialog(
            context = activity,
            title = "Pay for gift",
            message = "Send ${offerLabel(gift.productId)} to @${gift.recipient.username}?\n\n" +
                "Google Play Billing is not configured for this test build, so this is a test payment.",
            positiveText = "Pay",
            negativeText = "Cancel",
            onPositive = { finishGift("dev-${java.util.UUID.randomUUID()}") },
            onNegative = { pendingGift = null }
        ).show()
    }

    private fun finishGift(purchaseToken: String) {
        val gift = pendingGift ?: return
        pendingGift = null
        GiftRepository.createGift(
            com.bloxenix.player.BloxenixApp.instance,
            gift.recipient.id,
            gift.productId,
            purchaseToken,
            onSuccess = { gift.onSent(gift.recipient) },
            onError = { gift.onError("Payment received, but the gift could not be delivered: $it") }
        )
    }

    private fun handlePurchase(purchase: Purchase) {
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return

        val client = billingClient ?: return

        val gift = pendingGift
        if (gift != null && purchase.products.contains(gift.productId)) {
            if (currencyOffers.any { it.productId == gift.productId }) {
                // Consumable: consuming also acknowledges and allows buying the pack again.
                val consumeParams = ConsumeParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()
                client.consumeAsync(consumeParams) { _, _ -> finishGift(purchase.purchaseToken) }
            } else if (!purchase.isAcknowledged) {
                val ackParams = AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()
                client.acknowledgePurchase(ackParams) { finishGift(purchase.purchaseToken) }
            } else {
                finishGift(purchase.purchaseToken)
            }
            return
        }
        if (!purchase.isAcknowledged) {
            val ackParams = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            client.acknowledgePurchase(ackParams) {
                grantEntitlement(purchase)
            }
        } else {
            grantEntitlement(purchase)
        }
    }

    private fun grantEntitlement(purchase: Purchase) {
        val uid = SessionManager.currentUserId() ?: return
        val productId = purchase.products.firstOrNull() ?: return

        val currencyOffer = currencyOffers.find { it.productId == productId }
        val subscriptionOffer = subscriptionOffers.find { it.productId == productId }

        SessionManager.getCurrentUserProfile { user ->
            if (user == null) return@getCurrentUserProfile
            if (currencyOffer != null) {
                FirebaseClient.updateRecord(Constants.COLLECTION_USERS, uid, mapOf("bloxys" to user.bloxys + currencyOffer.bloxysAmount), {
                    SessionManager.clearCache()
                }, {})
            } else if (subscriptionOffer != null) {
                val endDate = System.currentTimeMillis() + subscriptionOffer.durationMonths * 30L * 24 * 60 * 60 * 1000
                FirebaseClient.updateRecord(Constants.COLLECTION_USERS, uid, mapOf("isSubscribed" to true, "subscriptionEndDate" to endDate), {
                    SessionManager.clearCache()
                }, {})
            }
        }
    }
}
