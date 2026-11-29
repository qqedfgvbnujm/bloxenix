package com.bloxenix.player.data.model

data class User(
    var id: String = "",
    var username: String = "",
    var nickname: String = "",
    @Transient var password: String = "",
    var email: String = "",
    var isGuest: Boolean = false,
    var avatarUrl: String = "",
    var birthDate: Long = 0,
    var experience: Long = 0,
    var bloxys: Double = 0.0,
    var isBloxysUnlimited: Boolean = false,
    var isAdmin: Boolean = false,
    var isModerator: Boolean = false,
    var verified: Boolean = false,
    var isSubscribed: Boolean = false,
    var isAppSupporter: Boolean = false,
    var subscriptionEndDate: Long = 0,
    var isPrivateAccount: Boolean = false,
    var isFrozen: Boolean = false,
    var interfaceLanguage: String = "English",
    var gameLanguage: String = "English",
    var region: String = "",
    var avatarColorHex: String = "#1E88E5",
    var skinColorHex: String = "#FFCC80",
    var autoPaySubscription: Boolean = false,

    // 6 body part colors:
    var headColorHex: String = "#FFCC80",
    var torsoColorHex: String = "#1E88E5",
    var leftArmColorHex: String = "#FFCC80",
    var rightArmColorHex: String = "#FFCC80",
    var leftLegColorHex: String = "#1E88E5",
    var rightLegColorHex: String = "#1E88E5",

    // Equipped custom body parts (from avatar_parts collection):
    var equippedHeadPartId: String = "",
    var equippedTorsoPartId: String = "",
    var equippedLeftArmPartId: String = "",
    var equippedRightArmPartId: String = "",
    var equippedLeftLegPartId: String = "",
    var equippedRightLegPartId: String = "",

    // Equipped shop items by category:
    var equippedHatId: String = "",
    var equippedFaceId: String = "",
    var equippedShirtId: String = "",
    var equippedPantsId: String = "",
    var equippedGearId: String = "",

    var invincible: Boolean = false,
    var friendIds: List<String> = emptyList(),
    var recentGameIds: List<String> = listOf(com.bloxenix.player.util.IdGenerator.DEFAULT_SANDBOX_GAME_ID),
    var likedGameIds: List<String> = emptyList(),
    var dislikedGameIds: List<String> = emptyList(),
    var blockedUserIds: List<String> = emptyList(),
    var streakCount: Int = 0,
    var streakLastDate: Long = 0,
    var lastUsernameChange: Long = 0,
    var lastNicknameChange: Long = 0,
    var lastActiveAt: Long = 0,
    var createdAt: Long = 0,
    var lastBloxysResetMonth: String = "",
    var spinPasses: Int = 10,
    var lastDailyLogin: Long = 0L,
    var loginDayCount: Int = 0,
    var unlockedGameIds: List<String> = emptyList(),
    var gameTickets: Map<String, Int> = emptyMap()
) {
    fun level(): Int = (experience / 100).toInt()
    fun expIntoLevel(): Long = experience % 100

    fun ageInYears(): Int {
        if (birthDate == 0L) return 15
        val now = System.currentTimeMillis()
        val diffMillis = now - birthDate
        return (diffMillis / (365.25 * 24 * 60 * 60 * 1000)).toInt()
    }

    fun userAgeCategory(): String {
        val age = ageInYears()
        return when {
            age <= 9 -> "Kids (6-9)"
            age in 10..18 -> "Teens (10-18)"
            else -> "Adults (18+)"
        }
    }

    fun canUseVoiceChat(): Boolean = ageInYears() >= com.bloxenix.player.util.Constants.VOICE_CHAT_MIN_AGE
}
