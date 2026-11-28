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

/**
 * Minimal Supabase GoTrue client.
 *
 * Tokens intentionally remain in memory in this first step. Persistent token storage
 * must use Android Keystore-backed encryption before SessionManager is switched over.
 */
object SupabaseAuthClient {
    data class AuthSession(
        val userId: String,
        val accessToken: String,
        val refreshToken: String,
        val expiresIn: Long
    )

    private val http = OkHttpClient()
    private val main = Handler(Looper.getMainLooper())
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    @Volatile
    private var currentSession: AuthSession? = null

    fun getSession(): AuthSession? = currentSession

    fun signUp(
        context: Context,
        email: String,
        password: String,
        username: String,
        birthDateMillis: Long,
        onSuccess: (AuthSession?) -> Unit,
        onError: (String) -> Unit
    ) {
        val body = JsonObject().apply {
            addProperty("email", email.trim())
            addProperty("password", password)
            add("data", JsonObject().apply {
                addProperty("username", username.trim().lowercase())
                addProperty("birth_date", birthDateMillis)
            })
        }
        executeAuth(context, "/auth/v1/signup", body, null, onSuccess, onError)
    }

    fun signIn(
        context: Context,
        email: String,
        password: String,
        onSuccess: (AuthSession) -> Unit,
        onError: (String) -> Unit
    ) {
        val body = JsonObject().apply {
            addProperty("email", email.trim())
            addProperty("password", password)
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
                            ).also { currentSession = it }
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

    fun clearInMemorySession() {
        currentSession = null
    }
}
