package com.bloxenix.player

import android.app.Activity
import android.app.Application
import android.os.Bundle
import androidx.appcompat.app.AppCompatDelegate
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.firebase.asDateMillis
import com.bloxenix.player.util.AnnouncementManager
import com.bloxenix.player.util.Constants

class BloxenixApp : Application() {

    private var currentActivity: Activity? = null
    private var lastAnnouncementTime = System.currentTimeMillis()

    override fun onCreate() {
        super.onCreate()
        try {
            com.bloxenix.player.data.supabase.SupabaseAuthClient.restoreSession(this)
        } catch (_: Throwable) {}
        try {
            AppCompatDelegate.setCompatVectorFromResourcesEnabled(true)
            com.bloxenix.player.util.ThemeManager.getCachedAccentColor(this)
        } catch (_: Throwable) {}

        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(a: Activity, s: Bundle?) {
                currentActivity = a
                com.bloxenix.player.util.WatermarkManager.attachToActivity(a)
            }
            override fun onActivityStarted(a: Activity) {
                currentActivity = a
                com.bloxenix.player.util.WatermarkManager.attachToActivity(a)
            }
            override fun onActivityResumed(a: Activity) {
                currentActivity = a
                com.bloxenix.player.util.WatermarkManager.attachToActivity(a)
            }
            override fun onActivityPaused(a: Activity) { if (currentActivity == a) currentActivity = null }
            override fun onActivityStopped(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, s: Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        })

        try {
            listenForAnnouncements()
        } catch (_: Throwable) {}
    }

    private fun listenForAnnouncements() {
        try {
            FirebaseClient.getRecordsList(
                collection = Constants.COLLECTION_ANNOUNCEMENTS,
                sort = "-createdAt",
                page = 1,
                perPage = 1,
                onSuccess = { items ->
                    try {
                        val first = items.firstOrNull() ?: return@getRecordsList
                        val text = first.get("text")?.asString ?: return@getRecordsList
                        val createdAt = first.get("createdAt")?.asDateMillis() ?: 0L
                        if (createdAt > lastAnnouncementTime) {
                            lastAnnouncementTime = createdAt
                            currentActivity?.let { activity ->
                                AnnouncementManager.showInActivity(activity, text)
                            }
                        }
                    } catch (_: Throwable) {}
                },
                onError = {}
            )
        } catch (_: Throwable) {}
    }

    companion object {
        lateinit var instance: BloxenixApp
            private set
    }

    init {
        instance = this
    }
}
