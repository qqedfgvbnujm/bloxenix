package com.bloxenix.player.util

import com.bloxenix.player.data.firebase.FirebaseClient

data class DailyQuest(
    val id: String,
    val title: String,
    val bloxysReward: Int,
    val xpReward: Int,
    var isCompleted: Boolean = false
)

object QuestManager {

    fun getDailyQuests(): List<DailyQuest> {
        return listOf(
            DailyQuest("q1", "Play 1 game in Bloxenix", 50, 100),
            DailyQuest("q2", "Create or edit a Studio draft", 75, 150),
            DailyQuest("q3", "Send a message or emote to a friend", 30, 50)
        )
    }

    fun completeQuest(userId: String, questId: String, onCompleted: (Int, Int) -> Unit) {
        val quests = getDailyQuests()
        val quest = quests.find { it.id == questId } ?: return

        FirebaseClient.getRecord(Constants.COLLECTION_USERS, userId, { userJson ->
            val bloxys = userJson.get("bloxys")?.asDouble ?: 0.0
            val exp = userJson.get("experience")?.asLong ?: 0L

            FirebaseClient.updateRecord(
                collection = Constants.COLLECTION_USERS,
                id = userId,
                dataMap = mapOf(
                    "bloxys" to (bloxys + quest.bloxysReward),
                    "experience" to exp + quest.xpReward
                ),
                onSuccess = { onCompleted(quest.bloxysReward, quest.xpReward) },
                onError = {}
            )
        }, {})
    }
}
