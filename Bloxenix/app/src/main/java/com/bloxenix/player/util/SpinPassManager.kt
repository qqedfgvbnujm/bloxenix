package com.bloxenix.player.util

import android.content.Context
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.session.SessionManager
import java.util.Calendar
import kotlin.random.Random

object SpinPassManager {

    fun checkAndClaimDailyPasses(context: Context, onPassesGranted: ((Int, Int) -> Unit)? = null) {
        val uid = SessionManager.currentUserId(context) ?: return

        SessionManager.getCurrentUserProfile(context) { user ->
            if (user == null) return@getCurrentUserProfile

            val calNow = Calendar.getInstance()
            val calLast = Calendar.getInstance().apply {
                timeInMillis = user.lastDailyLogin
            }

            val isSameDay = user.lastDailyLogin > 0 &&
                    calNow.get(Calendar.YEAR) == calLast.get(Calendar.YEAR) &&
                    calNow.get(Calendar.DAY_OF_YEAR) == calLast.get(Calendar.DAY_OF_YEAR)

            if (!isSameDay) {
                val newDayCount = user.loginDayCount + 1
                val passesToGrant = when {
                    newDayCount % 30 == 0 -> 25
                    newDayCount % 5 == 0 -> Random.nextInt(5, 16)
                    else -> 5
                }

                val newTotalPasses = user.spinPasses + passesToGrant

                FirebaseClient.updateRecord(
                    collection = Constants.COLLECTION_USERS,
                    id = uid,
                    dataMap = mapOf(
                        "spinPasses" to newTotalPasses,
                        "lastDailyLogin" to System.currentTimeMillis(),
                        "loginDayCount" to newDayCount
                    ),
                    onSuccess = {
                        user.spinPasses = newTotalPasses
                        user.lastDailyLogin = System.currentTimeMillis()
                        user.loginDayCount = newDayCount
                        SessionManager.clearCache(context)
                        onPassesGranted?.invoke(passesToGrant, newTotalPasses)
                    },
                    onError = {}
                )
            }
        }
    }
}
