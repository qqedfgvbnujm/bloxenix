package com.bloxenix.player.data.supabase

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.google.gson.JsonObject
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Minimal Supabase GoTrue client.
 *
 * Session tokens are persisted only as AES-GCM ciphertext protected by Android Keystore.
 * The app must never store access or refresh tokens as plaintext preferences.
 */
object SupabaseAuthClient {
    data class AuthSession(
        val userId: String,
        val accessToken: String,
        val refreshToken: String,
        val expiresIn: Long,
        val expiresAtMillis: Long = System.currentTimeMillis() + expiresIn.coerceAtLeast(0L) * 1000L
    )

    private val http = OkHttpClient()
    private val main = Handler(Looper.getMainLooper())
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val sessionPrefsName = "bloxenix_secure_auth"
    private val sessionPrefsKey = "encrypted_session"
    private val keyAlias = "bloxenix_supabase_auth_v1"
    private val gson = com.google.gson.Gson()

    @Volatile
    private var currentSession: AuthSession? = null

    fun getSession(): AuthSession? = currentSession

    /**
     * Restores the encrypted session after process restart. Expired access tokens are
     * retained because their refresh token may still be valid.
     */
    fun restoreSession(context: Context): AuthSession? {
        currentSession?.let { return it }
        val encoded = context.getSharedPreferences(sessionPrefsName, Context.MODE_PRIVATE)
            .getString(sessionPrefsKey, null) ?: return null
        return try {
            val encrypted = Base64.decode(encoded, Base64.NO_WRAP)
            require(encrypted.size > 12) { "Invalid encrypted session" }
            val iv = encrypted.copyOfRange(0, 12)
            val ciphertext = encrypted.copyOfRange(12, encrypted.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
            val json = cipher.doFinal(ciphertext).toString(Charsets.UTF_8)
            gson.fromJson(json, AuthSession::class.java).also { currentSession = it }
        } catch (_: Exception) {
            context.getSharedPreferences(sessionPrefsName, Context.MODE_PRIVATE)
                .edit().remove(sessionPrefsKey).apply()
            null
        }
    }

    private fun persistSession(context: Context, session: AuthSession) {
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            val ciphertext = cipher.doFinal(gson.toJson(session).toByteArray(Charsets.UTF_8))
            val packed = cipher.iv + ciphertext
            val encoded = Base64.encodeToString(packed, Base64.NO_WRAP)
            context.getSharedPreferences(sessionPrefsName, Context.MODE_PRIVATE)
                .edit().putString(sessionPrefsKey, encoded).apply()
        } catch (_: Exception) {
            // Do not write plaintext tokens if secure persistence is unavailable.
            context.getSharedPreferences(sessionPrefsName, Context.MODE_PRIVATE)
                .edit().remove(sessionPrefsKey).apply()
        }
    }

    private fun clearPersistedSession(context: Context) {
        context.getSharedPreferences(sessionPrefsName, Context.MODE_PRIVATE)
            .edit().remove(sessionPrefsKey).apply()
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(keyAlias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    fun signUp(
        context: Context,
        email: String,
        password: String,
        username: String,
        birthDateMillis: Long,
        captchaToken: String? = null,
        onSuccess: (AuthSession?) -> Unit,
        onError: (String) -> Unit
    ) {
        val body = JsonObject().apply {
            addProperty("email", email.trim())
            addProperty("password", password)
            captchaToken?.takeIf { it.isNotBlank() }?.let { addProperty("captcha_token", it) }
            add("data", JsonObject().apply {
                addProperty("username", username.trim().lowercase())
                addProperty("birth_date", birthDateMillis)
            })
        }
        executeAuth(context, "/auth/v1/signup?redirect_to=https%3A%2F%2Fbloxenix.netlify.app%2Fverify.html", body, null, onSuccess, onError)
    }

    fun signInAnonymously(
        context: Context,
        captchaToken: String? = null,
        onSuccess: (AuthSession) -> Unit,
        onError: (String) -> Unit
    ) {
        val body = JsonObject().apply {
            add("data", JsonObject().apply { addProperty("is_guest", true) })
            captchaToken?.takeIf { it.isNotBlank() }?.let { addProperty("captcha_token", it) }
        }
        executeAuth(
            context,
            "/auth/v1/signup",
            body,
            null,
            { session ->
                if (session == null) onError("Supabase anonymous sign-in did not create a session. Enable Anonymous Sign-Ins in Supabase Auth settings.")
                else onSuccess(session)
            },
            onError
        )
    }

    fun signIn(
        context: Context,
        email: String,
        password: String,
        captchaToken: String? = null,
        onSuccess: (AuthSession) -> Unit,
        onError: (String) -> Unit
    ) {
        val body = JsonObject().apply {
            addProperty("email", email.trim())
            addProperty("password", password)
            captchaToken?.takeIf { it.isNotBlank() }?.let { addProperty("captcha_token", it) }
        }
        executeAuth(
            context,
            "/auth/v1/token?grant_type=password",
            body,
            null,
            { session ->
                if (session == null) onError("Email confirmation is required before signing in")
                else onSuccess(session)
            },
            onError
        )
    }

    fun changePassword(
        context: Context,
        email: String,
        currentPassword: String,
        newPassword: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        signIn(
            context,
            email,
            currentPassword,
            onSuccess = { session ->
                val body = JsonObject().apply { addProperty("password", newPassword) }
                val request = Request.Builder()
                    .url(SupabaseClient.getEndpoint(context) + "/auth/v1/user")
                    .addHeader("apikey", SupabaseClient.getApiKey(context))
                    .addHeader("Authorization", "Bearer ${session.accessToken}")
                    .addHeader("Content-Type", "application/json")
                    .put(body.toString().toRequestBody(jsonMediaType))
                    .build()
                http.newCall(request).enqueue(object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        main.post { onError(e.localizedMessage ?: "Network error") }
                    }
                    override fun onResponse(call: Call, response: Response) {
                        response.use {
                            if (it.isSuccessful) main.post(onSuccess)
                            else main.post { onError(readError(it)) }
                        }
                    }
                })
            },
            onError = onError
        )
    }

    fun adminDeleteUser(
        context: Context,
        targetUserId: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        refreshSessionIfNeeded(
            context,
            onReady = { session ->
                val body = JsonObject().apply { addProperty("target_user_id", targetUserId) }
                val request = Request.Builder()
                    .url(SupabaseClient.getEndpoint(context) + "/functions/v1/admin-delete-user")
                    .addHeader("apikey", SupabaseClient.getApiKey(context))
                    .addHeader("Authorization", "Bearer ${session.accessToken}")
                    .addHeader("Content-Type", "application/json")
                    .post(body.toString().toRequestBody(jsonMediaType))
                    .build()
                http.newCall(request).enqueue(object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        main.post { onError(e.localizedMessage ?: "Network error") }
                    }
                    override fun onResponse(call: Call, response: Response) {
                        response.use {
                            if (it.isSuccessful) main.post(onSuccess)
                            else main.post { onError(readError(it)) }
                        }
                    }
                })
            },
            onError = onError
        )
    }

    fun deleteAccount(
        context: Context,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        refreshSessionIfNeeded(
            context,
            onReady = { session ->
                val request = Request.Builder()
                    .url(SupabaseClient.getEndpoint(context) + "/functions/v1/delete-account")
                    .addHeader("apikey", SupabaseClient.getApiKey(context))
                    .addHeader("Authorization", "Bearer ${session.accessToken}")
                    .post("{}".toRequestBody(jsonMediaType))
                    .build()
                http.newCall(request).enqueue(object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        main.post { onError(e.localizedMessage ?: "Network error") }
                    }
                    override fun onResponse(call: Call, response: Response) {
                        response.use {
                            if (it.isSuccessful) {
                                clearSession(context)
                                main.post(onSuccess)
                            } else {
                                main.post { onError(readError(it)) }
                            }
                        }
                    }
                })
            },
            onError = onError
        )
    }

    fun refreshSession(
        context: Context,
        refreshToken: String,
        onSuccess: (AuthSession) -> Unit,
        onError: (String) -> Unit
    ) {
        val body = JsonObject().apply { addProperty("refresh_token", refreshToken) }
        executeAuth(
            context,
            "/auth/v1/token?grant_type=refresh_token",
            body,
            null,
            { session ->
                if (session == null) onError("Supabase did not return a refreshed session")
                else onSuccess(session)
            },
            onError
        )
    }

    /**
     * Supplies a valid session, refreshing it shortly before expiration when necessary.
     * Call this before authenticated operations; the returned session is also persisted.
     */
    fun refreshSessionIfNeeded(
        context: Context,
        onReady: (AuthSession) -> Unit,
        onError: (String) -> Unit
    ) {
        val session = currentSession ?: restoreSession(context)
        if (session == null) {
            main.post { onError("No active Supabase session") }
            return
        }

        if (session.expiresAtMillis > System.currentTimeMillis() + 60_000L) {
            main.post { onReady(session) }
            return
        }

        refreshSession(context, session.refreshToken, onReady, onError)
    }

    fun signOut(
        context: Context,
        accessToken: String,
        onComplete: () -> Unit,
        onError: (String) -> Unit
    ) {
        val request = Request.Builder()
            .url(SupabaseClient.getEndpoint(context) + "/auth/v1/logout")
            .addHeader("apikey", SupabaseClient.getApiKey(context))
            .addHeader("Authorization", "Bearer $accessToken")
            .post("{}".toRequestBody(jsonMediaType))
            .build()

        http.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                main.post { onError(e.localizedMessage ?: "Network error") }
            }

            override fun onResponse(call: Call, response: Response) {
                response.use {
                    if (it.isSuccessful) {
                        currentSession = null
                        clearPersistedSession(context)
                        main.post(onComplete)
                    } else {
                        main.post { onError(readError(it)) }
                    }
                }
            }
        })
    }

    private fun executeAuth(
        context: Context,
        path: String,
        body: JsonObject,
        bearerToken: String?,
        onSuccess: (AuthSession?) -> Unit,
        onError: (String) -> Unit
    ) {
        val requestBuilder = Request.Builder()
            .url(SupabaseClient.getEndpoint(context) + path)
            .addHeader("apikey", SupabaseClient.getApiKey(context))
            .addHeader("Content-Type", "application/json")
            .post(body.toString().toRequestBody(jsonMediaType))

        if (!bearerToken.isNullOrBlank()) {
            requestBuilder.addHeader("Authorization", "Bearer $bearerToken")
        }

        http.newCall(requestBuilder.build()).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                main.post { onError(e.localizedMessage ?: "Network error") }
            }

            override fun onResponse(call: Call, response: Response) {
                response.use {
                    val responseBody = it.body?.string().orEmpty()
                    if (!it.isSuccessful) {
                        // A rejected refresh token cannot recover this session. Clear only for
                        // definitive Auth rejection; transient network/server failures keep it.
                        if (path.contains("grant_type=refresh_token") && it.code in 400..403) {
                            clearSession(context)
                        }
                        main.post { onError(parseError(responseBody, it.code)) }
                        return
                    }

                    try {
                        val root = com.google.gson.JsonParser.parseString(responseBody).asJsonObject
                        val access = root.get("access_token")?.asString.orEmpty()
                        val refresh = root.get("refresh_token")?.asString.orEmpty()
                        val user = root.getAsJsonObject("user")
                        val uid = user?.get("id")?.asString.orEmpty()
                        val session = if (access.isNotBlank() && refresh.isNotBlank() && uid.isNotBlank()) {
                            AuthSession(
                                userId = uid,
                                accessToken = access,
                                refreshToken = refresh,
                                expiresIn = root.get("expires_in")?.asLong ?: 0L
                            ).also {
                                currentSession = it
                                persistSession(context, it)
                            }
                        } else null
                        main.post { onSuccess(session) }
                    } catch (e: Exception) {
                        main.post { onError("Invalid Supabase Auth response: ${e.localizedMessage ?: "parse error"}") }
                    }
                }
            }
        })
    }

    private fun readError(response: Response): String {
        val body = response.body?.string().orEmpty()
        return parseError(body, response.code)
    }

    private fun parseError(body: String, status: Int): String {
        return try {
            val json = com.google.gson.JsonParser.parseString(body).asJsonObject
            listOf("msg", "message", "error_description", "error")
                .firstNotNullOfOrNull { key -> json.get(key)?.takeIf { it.isJsonPrimitive }?.asString }
                ?: "Supabase Auth error ($status)"
        } catch (_: Exception) {
            "Supabase Auth error ($status)"
        }
    }

    fun clearSession(context: Context) {
        currentSession = null
        clearPersistedSession(context)
    }

    fun clearInMemorySession() {
        currentSession = null
    }
}
