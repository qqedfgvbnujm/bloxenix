package com.bloxenix.player.data.session

import android.content.Context
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.model.User
import com.bloxenix.player.data.supabase.SupabaseAuthClient
import com.bloxenix.player.util.Constants
import com.bloxenix.player.util.UsernameUtils
import com.google.gson.JsonObject

object SessionManager {

    private const val PREFS_NAME = "bloxenix_session_prefs"
    private const val KEY_ACTIVE_USER_ID = "active_user_id"
    private const val KEY_LOCAL_TEST_MODE = "local_test_mode"

    private var cachedUser: User? = null
    private var desktopUserId: String? = null

    fun currentUserId(context: Context? = null): String? {
        if (context != null) {
            return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_ACTIVE_USER_ID, null)
        }
        if (cachedUser?.id != null) return cachedUser?.id
        return try {
            java.util.prefs.Preferences.userRoot().node("bloxenix_session").get(KEY_ACTIVE_USER_ID, null)
        } catch (_: Throwable) {
            desktopUserId
        }
    }

    fun getCachedUser(): User? = cachedUser
    fun currentUserId(): String? = cachedUser?.id ?: currentUserId(com.bloxenix.player.BloxenixApp.instance)

    fun isLoggedIn(context: Context): Boolean {
        val activeId = currentUserId(context) ?: return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_LOCAL_TEST_MODE, false) ||
            isImpersonating(context) ||
            SupabaseAuthClient.getSession()?.userId == activeId
    }

    @Volatile
    var requiresEmailConfirmation: Boolean = false
        private set

    fun startImpersonating(context: Context, adminUid: String, targetUid: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString("admin_impersonator_id", adminUid).apply()
        saveActiveUserId(context, targetUid)
        clearCache()
    }

    fun stopImpersonating(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val adminUid = prefs.getString("admin_impersonator_id", null)
        if (adminUid != null) {
            prefs.edit().remove("admin_impersonator_id").apply()
            saveActiveUserId(context, adminUid)
            clearCache()
            return true
        }
        return false
    }

    fun isImpersonating(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString("admin_impersonator_id", null) != null
    }

    fun isUsernameTaken(username: String, onResult: (Boolean) -> Unit) {
        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_USERS,
            filter = "username = '${username.trim().lowercase()}'",
            onSuccess = { items -> onResult(items.isNotEmpty()) },
            onError = { onResult(false) }
        )
    }

    fun signUp(
        context: Context,
        username: String,
        password: String,
        email: String,
        birthDateMillis: Long,
        captchaToken: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val cleanUsername = username.trim().lowercase()
        val cleanEmail = email.trim()
        requiresEmailConfirmation = false

        if (!UsernameUtils.isValidUsername(cleanUsername)) {
            onError("Username must be 3-20 characters long (letters, numbers, or underscores)")
            return
        }
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            onError("Invalid email format")
            return
        }
        if (password.length < 8) {
            onError("Password must contain at least 8 characters")
            return
        }

        SupabaseAuthClient.signUp(
            context = context,
            email = cleanEmail,
            password = password,
            username = cleanUsername,
            birthDateMillis = birthDateMillis,
            captchaToken = captchaToken,
            onSuccess = { session ->
                if (session == null) {
                    requiresEmailConfirmation = true
                    onSuccess()
                } else {
                    saveActiveUserId(context, session.userId)
                    cachedUser = User(
                        id = session.userId,
                        username = cleanUsername,
                        nickname = username.trim(),
                        email = cleanEmail,
                        birthDate = birthDateMillis,
                        createdAt = System.currentTimeMillis(),
                        lastActiveAt = System.currentTimeMillis()
                    )
                    onSuccess()
                }
            },
            onError = onError
        )
    }

    fun logIn(
        context: Context,
        identifier: String,
        password: String,
        captchaToken: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val email = identifier.trim()
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            onError("Enter the email address associated with your account")
            return
        }

        SupabaseAuthClient.signIn(
            context = context,
            email = email,
            password = password,
            captchaToken = captchaToken,
            onSuccess = { authSession ->
                saveActiveUserId(context, authSession.userId)
                cachedUser = null
                FirebaseClient.getRecord(
                    collection = Constants.COLLECTION_USERS,
                    id = authSession.userId,
                    onSuccess = { json ->
                        cachedUser = parseUserJsonObject(json)
                        FirebaseClient.updateRecord(
                            Constants.COLLECTION_USERS,
                            authSession.userId,
                            mapOf("lastActiveAt" to System.currentTimeMillis()),
                            {},
                            {}
                        )
                        onSuccess()
                    },
                    onError = { message ->
                        SupabaseAuthClient.clearSession(context)
                        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                            .edit().remove(KEY_ACTIVE_USER_ID).apply()
                        onError("Account profile could not be loaded. Apply the Supabase auth migration and try again. $message")
                    }
                )
            },
            onError = onError
        )
    }

    /**
     * Temporary local-only test session. Not a real authenticated account.
     */
    fun startLocalTestSession(context: Context) {
        val testId = "local_test_guest"
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LOCAL_TEST_MODE, true)
            .apply()
        saveActiveUserId(context, testId)
        cachedUser = User(
            id = testId,
            username = "test_guest",
            nickname = "Test Guest",
            isGuest = true,
            createdAt = System.currentTimeMillis(),
            lastActiveAt = System.currentTimeMillis()
        )
    }

    fun loginAsGuest(
        context: Context,
        captchaToken: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        SupabaseAuthClient.signInAnonymously(
            context = context,
            captchaToken = captchaToken,
            onSuccess = { authSession ->
                saveActiveUserId(context, authSession.userId)
                cachedUser = User(
                    id = authSession.userId,
                    username = "guest_${authSession.userId.take(8)}",
                    nickname = "Guest",
                    isGuest = true,
                    createdAt = System.currentTimeMillis(),
                    lastActiveAt = System.currentTimeMillis(),
                    spinPasses = 10
                )
                onSuccess()
            },
            onError = onError
        )
    }

    private fun parseUserJsonObject(json: JsonObject): User? {
        val user = FirebaseClient.gson.fromJson(json, User::class.java) ?: return null
        user.id = json.get("id")?.asString ?: user.id
        if (json.get("isAdmin")?.asBoolean == true || json.get("admin")?.asBoolean == true) {
            user.isAdmin = true
            user.isModerator = false
        }
        if (json.get("isModerator")?.asBoolean == true || json.get("moderator")?.asBoolean == true) {
            if (!user.isAdmin) user.isModerator = true
        }
        if (json.get("isSubscribed")?.asBoolean == true || json.get("subscribed")?.asBoolean == true) {
            user.isSubscribed = true
        }
        if (json.get("isAppSupporter")?.asBoolean == true || json.get("appSupporter")?.asBoolean == true) {
            user.isAppSupporter = true
        }
        if (user.isAdmin) {
            user.isBloxysUnlimited = true
            user.isModerator = false
        }
        return user
    }

    fun getCurrentUserProfile(context: Context, forceRefresh: Boolean = false, onResult: (User?) -> Unit) {
        val uid = currentUserId(context)
        if (uid == null) {
            onResult(null)
            return
        }

        if (!forceRefresh && cachedUser != null && cachedUser?.id == uid) {
            onResult(cachedUser)
            return
        }

        FirebaseClient.getRecord(
            collection = Constants.COLLECTION_USERS,
            id = uid,
            onSuccess = { json ->
                val user = parseUserJsonObject(json)
                cachedUser = user
                onResult(user)
            },
            onError = { onResult(cachedUser) }
        )
    }

    fun getCurrentUserProfile(forceRefresh: Boolean = false, onResult: (User?) -> Unit) {
        val uid = cachedUser?.id ?: currentUserId(com.bloxenix.player.BloxenixApp.instance)
        if (uid != null) {
            if (!forceRefresh && cachedUser != null && cachedUser?.id == uid) {
                onResult(cachedUser)
                return
            }
            FirebaseClient.getRecord(
                collection = Constants.COLLECTION_USERS,
                id = uid,
                onSuccess = { json ->
                    val user = parseUserJsonObject(json)
                    if (user != null) {
                        cachedUser = user
                    }
                    onResult(cachedUser)
                },
                onError = { onResult(cachedUser) }
            )
        } else {
            onResult(cachedUser)
        }
    }

    fun checkGuestRestriction(context: Context, onAllowed: () -> Unit) {
        onAllowed()
    }

    fun logOut(context: Context? = null) {
        val appContext = context?.applicationContext ?: com.bloxenix.player.BloxenixApp.instance
        val authSession = SupabaseAuthClient.getSession()
        if (authSession != null) {
            SupabaseAuthClient.signOut(appContext, authSession.accessToken, {}, {})
        }
        SupabaseAuthClient.clearSession(appContext)

        context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.remove(KEY_ACTIVE_USER_ID)
            ?.remove(KEY_LOCAL_TEST_MODE)
            ?.remove("admin_impersonator_id")
            ?.apply()
        desktopUserId = null
        try {
            java.util.prefs.Preferences.userRoot().node("bloxenix_session").remove(KEY_ACTIVE_USER_ID)
        } catch (_: Throwable) {}
        cachedUser = null
    }

    fun addExperience(context: Context, amount: Long, onDone: (() -> Unit)? = null) {
        getCurrentUserProfile(context) { user ->
            val u = user ?: cachedUser
            if (u != null) {
                val newExp = u.experience + amount
                u.experience = newExp
                val uid = currentUserId(context) ?: u.id
                if (uid.isNotBlank()) {
                    FirebaseClient.updateRecord(
                        Constants.COLLECTION_USERS, uid, mapOf("experience" to newExp),
                        { clearCache(); onDone?.invoke() },
                        { onDone?.invoke() }
                    )
                } else {
                    onDone?.invoke()
                }
            } else {
                onDone?.invoke()
            }
        }
    }

    fun clearCache(context: Context? = null) {
        cachedUser = null
    }

    fun saveActiveUserId(context: Context? = null, uid: String) {
        context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(KEY_ACTIVE_USER_ID, uid)
            ?.apply()
        desktopUserId = uid
        try {
            java.util.prefs.Preferences.userRoot().node("bloxenix_session").put(KEY_ACTIVE_USER_ID, uid)
        } catch (_: Throwable) {}
    }
}
