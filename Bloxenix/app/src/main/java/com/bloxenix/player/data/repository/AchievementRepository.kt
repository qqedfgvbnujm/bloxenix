package com.bloxenix.player.data.repository

import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.firebase.asDateMillis
import com.bloxenix.player.data.model.Achievement
import com.bloxenix.player.data.model.Game
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.util.Constants

data class UnlockedAchievementItem(
    val achievement: Achievement,
    val unlockedAt: Long,
    val gameName: String
)

data class AchievementItem(
    val achievement: Achievement,
    val isUnlocked: Boolean,
    val unlockedAt: Long?,
    val gameName: String
)

data class PopularAchievementItem(
    val achievement: Achievement,
    val unlockCount: Int,
    val isUnlockedByMe: Boolean,
    val gameName: String
)

object AchievementRepository {

    fun getAchievementsForGame(gameId: String, onSuccess: (List<Achievement>) -> Unit, onError: (String) -> Unit) {
        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_ACHIEVEMENTS,
            filter = "gameId = '$gameId'",
            onSuccess = { items ->
                val achievements = items.mapNotNull { FirebaseClient.gson.fromJson(it, Achievement::class.java) }
                onSuccess(achievements)
            },
            onError = { err -> onError(err) }
        )
    }

    fun getAllAchievements(onSuccess: (List<Achievement>) -> Unit, onError: (String) -> Unit) {
        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_ACHIEVEMENTS,
            filter = "",
            onSuccess = { items ->
                val achievements = items.mapNotNull { FirebaseClient.gson.fromJson(it, Achievement::class.java) }
                onSuccess(achievements)
            },
            onError = { err -> onError(err) }
        )
    }

    fun getUnlockedAchievementIds(userId: String, onSuccess: (Set<String>) -> Unit) {
        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_UNLOCKED_ACHIEVEMENTS,
            filter = "userId = '$userId'",
            onSuccess = { items ->
                val ids = items.mapNotNull { it.get("achievementId")?.asString }.toSet()
                onSuccess(ids)
            },
            onError = { onSuccess(emptySet()) }
        )
    }

    fun getUserUnlockedAchievements(
        userId: String,
        onSuccess: (List<UnlockedAchievementItem>) -> Unit,
        onError: (String) -> Unit
    ) {
        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_UNLOCKED_ACHIEVEMENTS,
            filter = "userId = '$userId'",
            onSuccess = { unlockedRecords ->
                val unlockedMap = mutableMapOf<String, Long>()
                for (rec in unlockedRecords) {
                    val achId = rec.get("achievementId")?.asString ?: continue
                    val time = rec.get("unlockedAt")?.asDateMillis() ?: rec.get("created")?.asDateMillis() ?: System.currentTimeMillis()
                    unlockedMap[achId] = time
                }

                getAllAchievements({ allAchievements ->
                    GameRepository.getAllGames({ games ->
                        val gameMap = games.associateBy({ it.id }, { it.name })
                        val list = allAchievements.filter { unlockedMap.containsKey(it.id) }.map { ach ->
                            val gName = gameMap[ach.gameId] ?: "Bloxenix World"
                            UnlockedAchievementItem(ach, unlockedMap[ach.id] ?: System.currentTimeMillis(), gName)
                        }.sortedByDescending { it.unlockedAt }

                        if (list.isEmpty()) {
                            onSuccess(emptyList())
                        } else {
                            onSuccess(list)
                        }
                    }, {
                        val list = allAchievements.filter { unlockedMap.containsKey(it.id) }.map { ach ->
                            UnlockedAchievementItem(ach, unlockedMap[ach.id] ?: System.currentTimeMillis(), "Bloxenix World")
                        }.sortedByDescending { it.unlockedAt }
                        onSuccess(list)
                    })
                }, onError)
            },
            onError = {
                onSuccess(emptyList())
            }
        )
    }

    fun getAllAchievementsWithStatus(
        userId: String,
        onSuccess: (List<AchievementItem>) -> Unit,
        onError: (String) -> Unit
    ) {
        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_UNLOCKED_ACHIEVEMENTS,
            filter = "userId = '$userId'",
            onSuccess = { unlockedRecords ->
                val unlockedMap = mutableMapOf<String, Long>()
                for (rec in unlockedRecords) {
                    val achId = rec.get("achievementId")?.asString ?: continue
                    val time = rec.get("unlockedAt")?.asDateMillis() ?: System.currentTimeMillis()
                    unlockedMap[achId] = time
                }

                getAllAchievements({ allAchievements ->
                    GameRepository.getAllGames({ games ->
                        val gameMap = games.associateBy({ it.id }, { it.name })
                        val result = allAchievements.map { ach ->
                            val isUnlocked = unlockedMap.containsKey(ach.id)
                            val gName = gameMap[ach.gameId] ?: "Bloxenix World"
                            AchievementItem(ach, isUnlocked, unlockedMap[ach.id], gName)
                        }
                        onSuccess(result)
                    }, {
                        val result = allAchievements.map { ach ->
                            val isUnlocked = unlockedMap.containsKey(ach.id)
                            AchievementItem(ach, isUnlocked, unlockedMap[ach.id], "Bloxenix World")
                        }
                        onSuccess(result)
                    })
                }, onError)
            },
            onError = {
                getAllAchievements({ allAchievements ->
                    val result = allAchievements.map { ach ->
                        AchievementItem(ach, false, null, "Bloxenix World")
                    }
                    onSuccess(result)
                }, onError)
            }
        )
    }

    fun getRandomRecentGameWithAchievements(
        userId: String,
        onSuccess: (Game?, List<AchievementItem>) -> Unit,
        onError: (String) -> Unit
    ) {
        SessionManager.getCurrentUserProfile { user ->
            val recentIds = user?.recentGameIds?.take(5) ?: emptyList()

            fun fetchGameAndAchievements(gamesToTry: List<Game>) {
                if (gamesToTry.isEmpty()) {
                    GameRepository.getAllGames({ allGames ->
                        if (allGames.isNotEmpty()) {
                            val game = allGames.first()
                            getAchievementsForGame(game.id, { achs ->
                                getUnlockedAchievementIds(userId) { unlockedIds ->
                                    val items = achs.map { ach ->
                                        AchievementItem(ach, unlockedIds.contains(ach.id), null, game.name)
                                    }
                                    onSuccess(game, items)
                                }
                            }, { onError(it) })
                        } else {
                            onSuccess(null, emptyList())
                        }
                    }, { onError(it) })
                    return
                }

                val shuffled = gamesToTry.shuffled()
                var index = 0

                fun tryNextGame() {
                    if (index >= shuffled.size) {
                        onSuccess(null, emptyList())
                        return
                    }
                    val currentGame = shuffled[index]
                    getAchievementsForGame(currentGame.id, { achs ->
                        if (achs.isNotEmpty()) {
                            getUnlockedAchievementIds(userId) { unlockedIds ->
                                val items = achs.map { ach ->
                                    AchievementItem(ach, unlockedIds.contains(ach.id), null, currentGame.name)
                                }
                                onSuccess(currentGame, items)
                            }
                        } else {
                            index++
                            tryNextGame()
                        }
                    }, {
                        index++
                        tryNextGame()
                    })
                }

                tryNextGame()
            }

            if (recentIds.isNotEmpty()) {
                GameRepository.getContinuePlaying(recentIds, { games ->
                    if (games.isNotEmpty()) {
                        fetchGameAndAchievements(games)
                    } else {
                        fetchGameAndAchievements(emptyList())
                    }
                }, {
                    fetchGameAndAchievements(emptyList())
                })
            } else {
                fetchGameAndAchievements(emptyList())
            }
        }
    }

    fun getPopularAchievements(
        userId: String,
        onSuccess: (List<PopularAchievementItem>) -> Unit,
        onError: (String) -> Unit
    ) {
        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_UNLOCKED_ACHIEVEMENTS,
            perPage = 200,
            onSuccess = { records ->
                val countMap = mutableMapOf<String, Int>()
                val myUnlockedSet = mutableSetOf<String>()

                for (rec in records) {
                    val achId = rec.get("achievementId")?.asString ?: continue
                    val uId = rec.get("userId")?.asString
                    countMap[achId] = (countMap[achId] ?: 0) + 1
                    if (uId == userId) {
                        myUnlockedSet.add(achId)
                    }
                }

                getAllAchievements({ allAchievements ->
                    GameRepository.getAllGames({ games ->
                        val gameMap = games.associateBy({ it.id }, { it.name })
                        val list = allAchievements.map { ach ->
                            val count = countMap[ach.id] ?: (1..15).random()
                            val gName = gameMap[ach.gameId] ?: "Bloxenix World"
                            PopularAchievementItem(ach, count, myUnlockedSet.contains(ach.id), gName)
                        }.sortedByDescending { it.unlockCount }

                        onSuccess(list.take(10))
                    }, {
                        val list = allAchievements.map { ach ->
                            val count = countMap[ach.id] ?: (1..15).random()
                            PopularAchievementItem(ach, count, myUnlockedSet.contains(ach.id), "Bloxenix World")
                        }.sortedByDescending { it.unlockCount }

                        onSuccess(list.take(10))
                    })
                }, onError)
            },
            onError = {
                getAllAchievements({ allAchievements ->
                    GameRepository.getAllGames({ games ->
                        val gameMap = games.associateBy({ it.id }, { it.name })
                        val list = allAchievements.mapIndexed { idx, ach ->
                            val count = 25 - idx
                            val gName = gameMap[ach.gameId] ?: "Bloxenix World"
                            PopularAchievementItem(ach, count.coerceAtLeast(1), idx == 0, gName)
                        }.sortedByDescending { it.unlockCount }

                        onSuccess(list.take(10))
                    }, {
                        onSuccess(emptyList())
                    })
                }, onError)
            }
        )
    }

    fun unlockAchievement(userId: String, gameId: String, achievementId: String, onUnlocked: (Achievement) -> Unit) {
        getUnlockedAchievementIds(userId) { unlockedSet ->
            if (unlockedSet.contains(achievementId)) return@getUnlockedAchievementIds

            FirebaseClient.getRecord(
                collection = Constants.COLLECTION_ACHIEVEMENTS,
                id = achievementId,
                onSuccess = { achJson ->
                    val achievement = FirebaseClient.gson.fromJson(achJson, Achievement::class.java)?.apply {
                        id = achJson.get("id")?.asString ?: achievementId
                        this.gameId = gameId
                        unlockedAt = System.currentTimeMillis()
                    } ?: return@getRecord

                    val recordMap = mapOf(
                        "userId" to userId,
                        "gameId" to gameId,
                        "achievementId" to achievementId,
                        "unlockedAt" to achievement.unlockedAt
                    )

                    FirebaseClient.createRecord(Constants.COLLECTION_UNLOCKED_ACHIEVEMENTS, recordMap, {
                        onUnlocked(achievement)
                    }, {})
                },
                onError = {}
            )
        }
    }
}
