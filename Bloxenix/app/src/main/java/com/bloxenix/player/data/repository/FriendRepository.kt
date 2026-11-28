package com.bloxenix.player.data.repository

import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.firebase.safeGetAsJsonArray
import com.bloxenix.player.data.model.User
import com.bloxenix.player.util.Constants

object FriendRepository {

    fun getFriends(userId: String, onSuccess: (List<User>) -> Unit, onError: (String) -> Unit) {
        FirebaseClient.getRecord(
            collection = Constants.COLLECTION_USERS,
            id = userId,
            onSuccess = { userJson ->
                val friendIds = userJson.safeGetAsJsonArray("friendIds")
                if (friendIds.isEmpty()) {
                    onSuccess(emptyList())
                    return@getRecord
                }

                FirebaseClient.getRecordsList(
                    collection = Constants.COLLECTION_USERS,
                    onSuccess = { allUsers ->
                        val friends = allUsers.mapNotNull { item ->
                            val u = FirebaseClient.gson.fromJson(item, User::class.java)?.apply { id = item.get("id")?.asString ?: "" }
                            if (u != null && friendIds.contains(u.id)) u else null
                        }
                        onSuccess(friends)
                    },
                    onError = { err -> onError(err) }
                )
            },
            onError = { err -> onError(err) }
        )
    }

    fun getIncomingRequests(userId: String, onSuccess: (List<User>) -> Unit, onError: (String) -> Unit) {
        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_FRIEND_REQUESTS,
            filter = "toUserId = '$userId'",
            onSuccess = { reqs ->
                val fromIds = reqs.mapNotNull { it.get("fromUserId")?.asString }
                if (fromIds.isEmpty()) {
                    onSuccess(emptyList())
                    return@getRecordsList
                }
                FirebaseClient.getRecordsList(
                    collection = Constants.COLLECTION_USERS,
                    onSuccess = { allUsers ->
                        val users = allUsers.mapNotNull { item ->
                            val u = FirebaseClient.gson.fromJson(item, User::class.java)?.apply { id = item.get("id")?.asString ?: "" }
                            if (u != null && fromIds.contains(u.id)) u else null
                        }
                        onSuccess(users)
                    },
                    onError = { err -> onError(err) }
                )
            },
            onError = { err -> onError(err) }
        )
    }

    fun sendFriendRequest(fromUserId: String, toUserId: String, onComplete: (Boolean) -> Unit) {
        FirebaseClient.getRecord(
            collection = Constants.COLLECTION_USERS,
            id = toUserId,
            onSuccess = { doc ->
                val blockedList = doc.safeGetAsJsonArray("blockedUserIds")
                val request = mapOf(
                    "fromUserId" to fromUserId,
                    "toUserId" to toUserId,
                    "createdAt" to System.currentTimeMillis(),
                    "hiddenFromTarget" to blockedList.contains(fromUserId)
                )
                FirebaseClient.createRecord(Constants.COLLECTION_FRIEND_REQUESTS, request, { onComplete(true) }, { onComplete(false) })
            },
            onError = { onComplete(false) }
        )
    }

    fun acceptFriendRequest(requestId: String, fromUserId: String, toUserId: String, onComplete: () -> Unit) {
        FirebaseClient.getRecord(Constants.COLLECTION_USERS, fromUserId, { fromJson ->
            val friends1 = fromJson.safeGetAsJsonArray("friendIds").toMutableList()
            if (!friends1.contains(toUserId)) friends1.add(toUserId)
            FirebaseClient.updateRecord(Constants.COLLECTION_USERS, fromUserId, mapOf("friendIds" to friends1), {}, {})
        }, {})

        FirebaseClient.getRecord(Constants.COLLECTION_USERS, toUserId, { toJson ->
            val friends2 = toJson.safeGetAsJsonArray("friendIds").toMutableList()
            if (!friends2.contains(fromUserId)) friends2.add(fromUserId)
            FirebaseClient.updateRecord(Constants.COLLECTION_USERS, toUserId, mapOf("friendIds" to friends2), {}, {})
        }, {})

        FirebaseClient.deleteRecord(Constants.COLLECTION_FRIEND_REQUESTS, requestId, { onComplete() }, { onComplete() })
    }

    fun declineFriendRequest(requestId: String, onComplete: () -> Unit) {
        FirebaseClient.deleteRecord(Constants.COLLECTION_FRIEND_REQUESTS, requestId, { onComplete() }, { onComplete() })
    }
}
