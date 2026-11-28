package com.bloxenix.player.data.session

import android.content.Context
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.model.User
import com.bloxenix.player.util.Constants
import com.bloxenix.player.util.UsernameUtils
import com.google.gson.JsonObject
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object SessionManager {

    private const val PREFS_NAME = "bloxenix_session_prefs"
    private const val KEY_ACTIVE_USER_ID = "active_user_id"

    private var cachedUser: User? = null
    private var desktopUserId: String? = null

    private const val PASSWORD_ITERATIONS = 120_000
    private const val PASSWORD_KEY_LENGTH = 256

    private fun hashPassword(password: String): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val spec = PBEKeySpec(password.toCharArray(), salt, PASSWORD_ITERATIONS, PASSWORD_KEY_LENGTH)
        val hash = try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
        val encoder = Base64.getUrlEncoder().withoutPadding()
        return "pbkdf2_sha256\\${PASSWORD_ITERATIONS}\\$" + encoder.encodeToString(salt) + "\\$" + encoder.encodeToString(hash)
    }

    private fun verifyPassword(password: String, stored: String): Boolean {
        if (!stored.startsWith("pbkdf2_sha256\$")) return false
        val parts = stored.split("\$")
        if (parts.size != 4) return false
        val iterations = parts[1].toIntOrNull() ?: return false
        if (iterations !in 10_000..1_000_000) return false
        return try {
            val decoder = Base64.getUrlDecoder()
            val salt = decoder.decode(parts[2])
            val expected = decoder.decode(parts[3])
            val spec = PBEKeySpec(password.toCharArray(), salt, iterations, expected.size * 8)
            val actual = try {
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            } finally {
                spec.clearPassword()
            }
            java.security.MessageDigest.isEqual(expected, actual)
        } catch (_: Exception) {
            false
        }
    }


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
        return currentUserId(context) != null
    }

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
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val rawUser = username.trim()
        val dbUsername = rawUser.lowercase()
        if (!UsernameUtils.isValidUsername(rawUser)) {
            onError("Username must be 3-20 characters long (letters, numbers, or underscores)")
            return
        }

        isUsernameTaken(dbUsername) { taken ->
            if (taken) {
                onError("This username is already taken")
                return@isUsernameTaken
            }

            val userMap = mutableMapOf<String, Any?>(
                "username" to dbUsername,
                "nickname" to rawUser,
                "password" to hashPassword(password),
                "email" to email,
                "birthDate" to birthDateMillis,
                "createdAt" to System.currentTimeMillis(),
                "lastActiveAt" to System.currentTimeMillis(),
                "bloxys" to 0L,
                "experience" to 0L,
                "isGuest" to false,
                "spinPasses" to 10,
                "recentGameIds" to listOf(com.bloxenix.player.util.IdGenerator.DEFAULT_SANDBOX_GAME_ID)
            )

            FirebaseClient.createRecord(
                collection = Constants.COLLECTION_USERS,
                dataMap = userMap,
                onSuccess = { json ->
                    val recId = json.get("id")?.asString ?: ""
                    if (recId.isNotBlank()) {
                        saveActiveUserId(context, recId)
                        cachedUser = FirebaseClient.gson.fromJson(json, User::class.java).apply { id = recId }
                        onSuccess()
                    } else {
                        onError("Failed to obtain created user record ID")
                    }
                },
                onError = { err -> onError(err) }
            )
        }
    }

    fun logIn(
        context: Context,
        identifier: String,
        password: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val cleanInput = identifier.trim()

        val filter = when {
            cleanInput.contains("@") -> {
                if (!android.util.Patterns.EMAIL_ADDRESS.matcher(cleanInput).matches()) {
                    onError("Invalid email format")
                    return
                }
                "email = '$cleanInput'"
            }
            else -> {
                "username = '${cleanInput.lowercase()}' || id = '$cleanInput'"
            }
        }

        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_USERS,
            filter = filter,
            perPage = 1,
            onSuccess = { items ->
                val first = items.firstOrNull()
                if (first != null) {
                    val storedPassword = first.get("password")?.asString ?: ""
                    val passwordMatches = if (storedPassword.startsWith("pbkdf2_sha256\\$")) {
                        verifyPassword(password, storedPassword)
                    } else {
                        // One-time migration for existing local test accounts with legacy plaintext passwords.
                        storedPassword.isNotEmpty() && storedPassword == password
                    }

                    if (passwordMatches) {
                        val uid = first.get("id")?.asString ?: ""
                        if (uid.isBlank()) {
                            onError("Invalid account record")
                            return@getRecordsList
                        }
                        saveActiveUserId(context, uid)
                        val updates = mutableMapOf<String, Any?>(
                            "lastActiveAt" to System.currentTimeMillis()
                        )
                        if (!storedPassword.startsWith("pbkdf2_sha256\\$")) {
                            updates["password"] = hashPassword(password)
                            updates["passwordConfirm"] = null
                        }
                        FirebaseClient.updateRecord(Constants.COLLECTION_USERS, uid, updates, {}, {})
                        onSuccess()
                    } else {
                        onError("Incorrect password")
                    }
                } else {
                    onError("No account found with this username, email, or UID")
                }
            },
            onError = { err -> onError(err) }
        )
    }

    private fun findMinimumGuestNumber(onFound: (Int) -> Unit) {
        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_USERS,
            filter = "username ~ 'guest_'",
            perPage = 200,
            onSuccess = { items ->
                val taken = mutableSetOf<Int>()
                for (item in items) {
                    val uname = item.get("username")?.asString ?: ""
                    if (uname.startsWith("guest_")) {
                        val num = uname.removePrefix("guest_").toIntOrNull()
                        if (num != null && num >= 0) {
                            taken.add(num)
                        }
                    }
                }
                var minNum = 0
                while (taken.contains(minNum)) {
                    minNum++
                }
                onFound(minNum)
            },
            onError = {
                onFound(0)
            }
        )
    }

    fun loginAsGuest(
        context: Context,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        findMinimumGuestNumber { guestNum ->
            val guestUser = User(
                username = "guest_$guestNum",
                nickname = "Guest $guestNum",
                password = "",
                createdAt = System.currentTimeMillis(),
                lastActiveAt = System.currentTimeMillis(),
                isGuest = true,
                spinPasses = 10
            )

            val userMap = mutableMapOf<String, Any?>(
                "username" to guestUser.username,
                "nickname" to guestUser.nickname,
                "password" to "",
                "createdAt" to guestUser.createdAt,
                "lastActiveAt" to guestUser.lastActiveAt,
                "isGuest" to true,
                "spinPasses" to 10,
                "recentGameIds" to listOf(com.bloxenix.player.util.IdGenerator.DEFAULT_SANDBOX_GAME_ID)
            )

            FirebaseClient.createRecord(Constants.COLLECTION_USERS, userMap, { json ->
                val recId = json.get("id")?.asString ?: ""
                if (recId.isNotBlank()) {
                    guestUser.id = recId
                    saveActiveUserId(context, recId)
                    cachedUser = guestUser
                    onSuccess()
                } else {
                    onSuccess()
                }
            }, {
                val fallbackId = com.bloxenix.player.util.IdGenerator.generate(com.bloxenix.player.util.IdGenerator.PREFIX_GUEST)
                guestUser.id = fallbackId
                saveActiveUserId(context, fallbackId)
                cachedUser = guestUser
                onSuccess()
            })
        }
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
        val uid = currentUserId(context)
        if (uid != null) {
            FirebaseClient.getRecord(Constants.COLLECTION_USERS, uid, { json ->
                val isGuest = json.get("isGuest")?.asBoolean == true
                if (isGuest) {
                    FirebaseClient.deleteRecord(Constants.COLLECTION_USERS, uid, {}, {})
                }
            }, {})
        }

        context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()?.remove("active_user_id")?.remove("admin_impersonator_id")?.apply()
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
