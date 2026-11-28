package com.bloxenix.player.data.model

data class Game(
    var id: String = "",
    var name: String = "",
    var description: String = "",
    var authorId: String = "",
    var authorUsername: String = "",
    var groupId: String? = null,
    var iconUrl: String = "",
    var previewUrl: String = "",
    var screenshots: List<String> = emptyList(),
    var version: String = "1.0",
    var allowDownload: Boolean = false,
    var ratingSum: Double = 0.0,
    var ratingCount: Long = 0,
    var ratings: Map<String, Double> = emptyMap(),
    var likes: Int = 0,
    var dislikes: Int = 0,
    var visits: Long = 0,
    var isPrivate: Boolean = true,
    var published: Boolean = false,
    var ableToJoin: Boolean = true,
    var maxPlayersPerServer: Int = 100,
    var hasServerLimit: Boolean = false,
    var maxServers: Int = 1000,
    var privateServerPrice: Double = 0.0,
    var ageCategory: String = "Teens (10-18)", // "Kids (6-9)", "Teens (10-18)", "Adults (18+)"
    var isExclusiveCategory: Boolean = false,
    var createdAt: Long = 0,
    var updatedAt: Long = 0,
    var localIconPath: String? = null,
    var localWorldPath: String? = null,
    var downloadedAt: Long = 0,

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

    fun formattedRating(): String {
        val avg = averageRating()
        val count = if (ratingCount > 0L) ratingCount else (likes + dislikes).toLong()
        return if (count > 0L) "★ ${String.format("%.1f", avg)} / 10 ($count)" else "★ No ratings"
    }

    fun isAccessibleToUser(user: User?): Boolean {
        val category = ageCategory.ifEmpty { "Teens (10-18)" }
        val isExclusive = isExclusiveCategory || category == "Adults (18+)"
        if (!isExclusive) return true

        val userCategory = user?.userAgeCategory() ?: "Teens (10-18)"
        return category == userCategory
    }
}
