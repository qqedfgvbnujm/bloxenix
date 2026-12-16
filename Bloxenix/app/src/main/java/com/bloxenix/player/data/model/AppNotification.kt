package com.bloxenix.player.data.model

data class  AppNotification(
    var id: String = "",
    var userId: String = "",
    var category: String = "general",
    var title: String = "",
    var body: String = "",
    var createdAt: Long = 0,
    var read: Boolean = false,
    var relatedSubscriptionAmount: Double = 0.0,
    // Gift notifications (category = "gift" / "giftResult")
    var giftId: String = "",
    var giftStatus: String = ""
)