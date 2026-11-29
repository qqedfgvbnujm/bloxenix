package com.bloxenix.player.data.repository

import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.model.User
import com.bloxenix.player.util.Constants

object UserManagementRepository {

    fun searchUsers(
        query: String,
        searchByUsername: Boolean,
        onSuccess: (List<User>) -> Unit,
        onError: (String) -> Unit
    ) {
        val field = if (searchByUsername) "username" else "nickname"
        val filter = if (query.isNotEmpty()) {
            val q = if (searchByUsername) query.lowercase() else query
            "$field ~ '$q'"
        } else null

        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_USERS,
            filter = filter,
            sort = field,
            perPage = 50,
            onSuccess = { items ->
                val users = items.mapNotNull { FirebaseClient.gson.fromJson(it, User::class.java) }
                onSuccess(users)
            },
            onError = { err -> onError(err) }
        )
    }

    fun toggleFreeze(userId: String, freeze: Boolean, onComplete: () -> Unit) {
        FirebaseClient.updateRecord(
            collection = Constants.COLLECTION_USERS,
            id = userId,
            dataMap = mapOf("isFrozen" to freeze),
            onSuccess = { onComplete() },
            onError = { onComplete() }
        )
    }

    fun toggleVerified(userId: String, verified: Boolean, onComplete: () -> Unit) {
        FirebaseClient.updateRecord(
            collection = Constants.COLLECTION_USERS,
            id = userId,
            dataMap = mapOf("verified" to verified),
            onSuccess = { onComplete() },
            onError = { onComplete() }
        )
    }

    fun toggleAppSupporter(userId: String, isSupporter: Boolean, onComplete: () -> Unit) {
        FirebaseClient.updateRecord(
            collection = Constants.COLLECTION_USERS,
            id = userId,
            dataMap = mapOf("isAppSupporter" to isSupporter),
            onSuccess = {
                com.bloxenix.player.data.session.SessionManager.clearCache()
                onComplete()
            },
            onError = { onComplete() }
        )
    }

    fun deleteUser(userId: String, onComplete: () -> Unit, onError: (String) -> Unit = {}) {
        com.bloxenix.player.data.supabase.SupabaseAuthClient.adminDeleteUser(
            context = com.bloxenix.player.BloxenixApp.instance,
            targetUserId = userId,
            onSuccess = { onComplete() },
            onError = onError
        )
    }

    fun toggleModerator(userId: String, makeModerator: Boolean, onComplete: () -> Unit) {
        val currentMonthYear = java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.US).format(java.util.Date())
        val updates = mutableMapOf<String, Any>("isModerator" to makeModerator)
        if (makeModerator) {
            updates["bloxys"] = 1_000_000L
            updates["lastBloxysResetMonth"] = currentMonthYear
        }
        FirebaseClient.updateRecord(
            collection = Constants.COLLECTION_USERS,
            id = userId,
            dataMap = updates,
            onSuccess = {
                com.bloxenix.player.data.session.SessionManager.clearCache()
                onComplete()
            },
            onError = { onComplete() }
        )
    }

    fun banUser(userId: String, durationLabel: String, reason: String, comment: String, onComplete: () -> Unit, onError: (String) -> Unit = {}) {
        val banEndAt = calculateBanEnd(durationLabel)
        val ban = mapOf(
            "userId" to userId,
            "actorId" to (com.bloxenix.player.data.session.SessionManager.currentUserId() ?: ""),
            "durationLabel" to durationLabel,
            "reason" to reason,
            "comment" to comment,
            "createdAt" to System.currentTimeMillis(),
            "bannedUntil" to banEndAt
        )
        com.bloxenix.player.data.supabase.SupabaseClient.createRecord(
            context = com.bloxenix.player.BloxenixApp.instance,
            collectionId = "bans",
            documentId = "",
            dataMap = ban,
            onSuccess = {
                if (durationLabel == "Account deletion") deleteUser(userId, onComplete, onError)
                else onComplete()
            },
            onError = onError
        )
    }

    private fun calculateBanEnd(durationLabel: String): Long {
        val now = System.currentTimeMillis()
        val hour = 60 * 60 * 1000L
        val day = 24 * hour
        return when (durationLabel) {
            "Warning" -> now
            "6 hours" -> now + 6 * hour
            "12 hours" -> now + 12 * hour
            "1 day" -> now + 1 * day
            "2 days" -> now + 2 * day
            "3 days" -> now + 3 * day
            "1 week" -> now + 7 * day
            "2 weeks" -> now + 14 * day
            "1 month" -> now + 30 * day
            "2 months" -> now + 60 * day
            "3 months" -> now + 90 * day
            "6 months" -> now + 180 * day
            else -> now
        }
    }
}
