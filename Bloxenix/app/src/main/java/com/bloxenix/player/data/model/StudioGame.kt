package com.bloxenix.player.data.model

data class StudioGame(
    var id: String = "",
    var name: String = "",
    var iconUrl: String = "",
    var previewUrl: String = "",
    var authorId: String = "",
    var groupId: String? = null,
    var published: Boolean = false,
    var isPrivate: Boolean = true,
    var visits: Long = 0,
    var ratingSum: Double = 0.0,
    var ratingCount: Long = 0,
    var likes: Long = 0,
    var dislikes: Long = 0,
    var version: String = "1.0",
    var allowDownload: Boolean = false,
    var maxPlayersPerServer: Int = 100,
    var hasServerLimit: Boolean = false,
    var maxServers: Int = 1000,
    var privateServerPrice: Long = 0,
    var ableToJoin: Boolean = true,
    var ageCategory: String = "Teens (10-18)", // "Kids (6-9)", "Teens (10-18)", "Adults (18+)"
    var isExclusiveCategory: Boolean = false,
    var createdAt: Long = 0,
    var updatedAt: Long = 0,

    // Studio Creation Types: "GAME", "ACCESSORY", "EMOTE"
    var creationType: String = "GAME",

    // Accessory & UGC Metadata
    var targetBodyPart: String = "Head",
    var priceBloxys: Double = 0.0,
    var isUgc: Boolean = false,
    var isLimited: Boolean = false,
    var maxCopies: Int = 100,
    var soldCopies: Int = 0,
    var hasTimeLimit: Boolean = false,
    var timeLimitEndMs: Long = 0L,

    // Emote Metadata
    var emoteDurationTicks: Int = 200,

    // Pay to Join & Tickets Metadata
    var payToJoin: Boolean = false,
    var payToJoinPrice: Double = 0.0,
    var allowJoiningWithTickets: Boolean = false,
    var payForTickets: Boolean = false,
    var ticketPriceBloxys: Double = 0.0,
    var autoGiveTicketsPaid: Boolean = false,
    var autoGiveTicketsPaidFrequency: String = "Give hourly",
    var autoGiveTicketsPaidAmount: Int = 1,
    var autoGiveTicketsUsers: Boolean = false,
    var autoGiveTicketsUsersFrequency: String = "Give hourly",
    var autoGiveTicketsUsersAmount: Int = 1
) {
    fun averageRating(): Double {
        if (ratingCount <= 0L) {
            val totalOld = likes + dislikes
            if (totalOld > 0) {
                val oldAvg = (likes.toDouble() / totalOld) * 10.0
                return (Math.round(oldAvg * 2.0) / 2.0).coerceIn(0.0, 10.0)
            }
            return 0.0
        }
        val avg = ratingSum / ratingCount.toDouble()
        return (Math.round(avg * 2.0) / 2.0).coerceIn(0.0, 10.0)
    }
}
