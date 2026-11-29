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
        com.bloxenix.player.data.supabase.SupabaseClient.sendFriendRequest(
            com.bloxenix.player.BloxenixApp.instance,
            toUserId,
            onSuccess = { onComplete(true) },
            onError = { onComplete(false) }
        )
    }

    fun acceptFriendRequest(requestId: String, fromUserId: String, toUserId: String, onComplete: () -> Unit) {
        com.bloxenix.player.data.supabase.SupabaseClient.acceptFriendRequest(
            com.bloxenix.player.BloxenixApp.instance,
            requestId,
            onSuccess = onComplete,
            onError = { /* The caller's existing callback has no error channel. */ }
        )
    }

    fun declineFriendRequest(requestId: String, onComplete: () -> Unit) {
        FirebaseClient.deleteRecord(Constants.COLLECTION_FRIEND_REQUESTS, requestId, { onComplete() }, { onComplete() })
    }
}
