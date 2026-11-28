package com.bloxenix.player.util

import kotlin.random.Random

object IdGenerator {

    const val PREFIX_USER = "us"
    const val PREFIX_GUEST = "gu"
    const val PREFIX_GAME = "gm"
    const val PREFIX_SERVER = "sv"
    const val PREFIX_GROUP = "gr"
    const val PREFIX_ROLE = "ro"
    const val PREFIX_PROMO = "pr"
    const val PREFIX_SHOP = "sh"
    const val PREFIX_GAMEPASS = "gp"
    const val PREFIX_DEV_PRODUCT = "dp"
    const val PREFIX_ACHIEVEMENT = "ac"
    const val PREFIX_UNLOCKED_ACHIEVEMENT = "ua"
    const val PREFIX_GIVEAWAY = "gv"
    const val PREFIX_REPORT = "rp"
    const val PREFIX_MARKETPLACE = "ma"
    const val PREFIX_PLUGIN = "pl"
    const val PREFIX_MESSAGE = "ms"
    const val PREFIX_PARTY = "pt"
    const val PREFIX_OBJECT = "ob"
    const val PREFIX_ANNOUNCEMENT = "an"

    const val DEFAULT_GUEST_USER_ID = "gu000000000000001"
    const val DEFAULT_SANDBOX_GAME_ID = "gm827673577916376"
    const val DEFAULT_ACHIEVEMENT_ID = "ac000000000000001"
    const val DEFAULT_ANNOUNCEMENT_ID = "an000000000000001"

    fun generate(prefix: String = "gm"): String {
        val cleanPrefix = if (prefix.length >= 2) prefix.substring(0, 2).lowercase() else (prefix + "x").substring(0, 2).lowercase()
        val sb = StringBuilder(cleanPrefix)
        for (i in 0 until 15) {
            sb.append(Random.nextInt(0, 10))
        }
        return sb.toString()
    }

    fun getPrefixForCollection(collection: String): String {
        return when (collection.lowercase()) {
            Constants.COLLECTION_USERS -> PREFIX_USER
            Constants.COLLECTION_WORLDS, Constants.COLLECTION_GAMES -> PREFIX_GAME
            Constants.COLLECTION_SERVERS -> PREFIX_SERVER
            Constants.COLLECTION_GROUPS -> PREFIX_GROUP
            Constants.COLLECTION_GROUP_ROLES, "group_roles" -> PREFIX_ROLE
            Constants.COLLECTION_PROMOS -> PREFIX_PROMO
            Constants.COLLECTION_SHOP_ITEMS -> PREFIX_SHOP
            Constants.COLLECTION_GAME_PASSES -> PREFIX_GAMEPASS
            Constants.COLLECTION_DEV_PRODUCTS -> PREFIX_DEV_PRODUCT
            Constants.COLLECTION_ACHIEVEMENTS -> PREFIX_ACHIEVEMENT
            Constants.COLLECTION_UNLOCKED_ACHIEVEMENTS -> PREFIX_UNLOCKED_ACHIEVEMENT
            Constants.COLLECTION_GIVEAWAYS -> PREFIX_GIVEAWAY
            Constants.COLLECTION_REPORTS -> PREFIX_REPORT
            Constants.COLLECTION_MARKETPLACE_ASSETS -> PREFIX_MARKETPLACE
            Constants.COLLECTION_PLUGINS -> PREFIX_PLUGIN
            Constants.COLLECTION_MESSAGES -> PREFIX_MESSAGE
            Constants.COLLECTION_PARTIES -> PREFIX_PARTY
            Constants.COLLECTION_ANNOUNCEMENTS -> PREFIX_ANNOUNCEMENT
            else -> "id"
        }
    }
}
