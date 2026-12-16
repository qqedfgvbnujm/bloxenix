package com.bloxenix.player.data.supabase

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.bloxenix.player.BuildConfig
import com.google.gson.Gson
import com.google.gson.JsonObject
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

object SupabaseClient {

    private const val PREFS_NAME = "bloxenix_supabase_prefs"

    // Refresh expired sessions before every PostgREST request. The interceptor runs on
    // OkHttp worker threads, so waiting here never blocks the Android main thread.
    private val sessionRefreshLock = Any()
    private val client = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val context = com.bloxenix.player.BloxenixApp.instance.applicationContext
            val storedSession = SupabaseAuthClient.getSession() ?: SupabaseAuthClient.restoreSession(context)
            val bearerToken = if (storedSession == null) {
                getApiKey(context)
            } else {
                synchronized(sessionRefreshLock) {
                    val latch = CountDownLatch(1)
                    var readySession: SupabaseAuthClient.AuthSession? = null
                    var refreshError: String? = null
                    SupabaseAuthClient.refreshSessionIfNeeded(
                        context,
                        onReady = {
                            readySession = it
                            latch.countDown()
                        },
                        onError = {
                            refreshError = it
                            latch.countDown()
                        }
                    )
                    if (!latch.await(20, TimeUnit.SECONDS)) {
                        throw IOException("Timed out while refreshing the Supabase session")
                    }
                    readySession?.accessToken
                        ?: throw IOException(refreshError ?: "Could not refresh the Supabase session")
                }
            }

            val originalRequest = chain.request().newBuilder()
                .header("Authorization", "Bearer $bearerToken")
                .build()
            val response = chain.proceed(originalRequest)

            // A token can be revoked before its local expiry time. Retry once with a
            // freshly rotated token; never loop on repeated 401 responses.
            if (response.code != 401 || storedSession == null) {
                response
            } else {
                response.close()
                val refreshedSession = refreshAfterUnauthorized(context, bearerToken)
                val retryRequest = chain.request().newBuilder()
                    .header("Authorization", "Bearer ${refreshedSession.accessToken}")
                    .build()
                chain.proceed(retryRequest)
            }
        }
        .build()

    private fun refreshAfterUnauthorized(
        context: Context,
        rejectedAccessToken: String
    ): SupabaseAuthClient.AuthSession {
        synchronized(sessionRefreshLock) {
            val latestSession = SupabaseAuthClient.getSession()
                ?: SupabaseAuthClient.restoreSession(context)
                ?: throw IOException("No active Supabase session")

            // Another request may already have refreshed and rotated the token.
            if (latestSession.accessToken != rejectedAccessToken) {
                return latestSession
            }

            val latch = CountDownLatch(1)
            var refreshedSession: SupabaseAuthClient.AuthSession? = null
            var refreshError: String? = null
            SupabaseAuthClient.refreshSession(
                context,
                latestSession.refreshToken,
                onSuccess = {
                    refreshedSession = it
                    latch.countDown()
                },
                onError = {
                    refreshError = it
                    latch.countDown()
                }
            )
            if (!latch.await(20, TimeUnit.SECONDS)) {
                throw IOException("Timed out while recovering an unauthorized Supabase session")
            }
            return refreshedSession
                ?: throw IOException(refreshError ?: "Supabase session refresh failed")
        }
    }
    private val gson = Gson()
    private val handler = Handler(Looper.getMainLooper())

    private const val DEFAULT_ENDPOINT = "https://jnfggwdcicbayjttxuhd.supabase.co"
    private const val DEFAULT_PROJECT_ID = "jnfggwdcicbayjttxuhd"

    // Supabase endpoint is fixed to the project selected by the owner.
    fun getEndpoint(context: Context): String = DEFAULT_ENDPOINT

    /** Client apps may use only the publishable/anon key, never a secret/service-role key. */
    fun getApiKey(context: Context): String = BuildConfig.SUPABASE_PUBLISHABLE_KEY

    fun getProjectId(context: Context): String = DEFAULT_PROJECT_ID

    @Deprecated("Configure SUPABASE_PUBLISHABLE_KEY through Gradle properties or the build environment.")
    fun saveConfig(context: Context, endpoint: String, apiKey: String, projectId: String = "bloxenix") {
        // Runtime credential configuration is disabled; credentials must not be stored in app preferences.
    }

    fun isConfigured(context: Context): Boolean {
        return getEndpoint(context).isNotBlank() && getApiKey(context).isNotBlank() && !getApiKey(context).startsWith("sb_secret_")
    }

    fun getPublicProfilesByIds(
        context: Context,
        userIds: List<String>,
        onSuccess: (Map<String, JsonObject>) -> Unit,
        onError: (String) -> Unit
    ) {
        val safeIds = userIds.distinct().filter { it.matches(Regex("[0-9a-fA-F-]{36}")) }
        if (safeIds.isEmpty()) {
            handler.post { onSuccess(emptyMap()) }
            return
        }

        val encodedIds = safeIds.joinToString(",")
        val url = "${getEndpoint(context)}/rest/v1/public_profiles?select=id,nickname,username,avatarUrl,avatarColorHex&id=in.($encodedIds)"
        val request = Request.Builder()
            .url(url)
            .addHeader("apikey", getApiKey(context))
            .addHeader("Accept", "application/json")
            .get()
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                handler.post { onError(e.localizedMessage ?: "Network error") }
            }

            override fun onResponse(call: Call, response: Response) {
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    handler.post { onError("Supabase Error ${response.code}: $body") }
                    return
                }
                try {
                    val profiles = gson.fromJson(body, com.google.gson.JsonArray::class.java)
                        .mapNotNull { if (it.isJsonObject) it.asJsonObject else null }
                        .mapNotNull { profile ->
                            profile.get("id")?.asString?.let { it to profile }
                        }.toMap()
                    handler.post { onSuccess(profiles) }
                } catch (e: Exception) {
                    handler.post { onError(e.localizedMessage ?: "Profile parse error") }
                }
            }
        })
    }

    fun getRecord(
        context: Context,
        collectionId: String,
        documentId: String,
        onSuccess: (JsonObject) -> Unit,
        onError: (String) -> Unit
    ) {
        if (com.bloxenix.player.data.local.LocalOfflineStore.IS_LOCAL_STORE_ENABLED) {
            com.bloxenix.player.data.local.LocalOfflineStore.getRecord(collectionId, documentId, onSuccess, onError)
            return
        }

        val endpoint = getEndpoint(context)
        val apiKey = getApiKey(context)

        val resourceName = if (
            collectionId == "users" && documentId != SupabaseAuthClient.getSession()?.userId
        ) "public_profiles" else collectionId
        val url = "$endpoint/rest/v1/$resourceName?id=eq.$documentId"
        val requestBuilder = Request.Builder()
            .url(url)
            .addHeader("apikey", apiKey)
            .addHeader("Authorization", "Bearer ${SupabaseAuthClient.getSession()?.accessToken ?: apiKey}")
            .addHeader("Accept", "application/json")
            .get()

        client.newCall(requestBuilder.build()).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                handler.post { onError(e.localizedMessage ?: "Network error") }
            }

            override fun onResponse(call: Call, response: Response) {
                val body = response.body?.string() ?: ""
                if (response.isSuccessful) {
                    try {
                        val jsonArr = gson.fromJson(body, com.google.gson.JsonArray::class.java)
                        if (jsonArr != null && jsonArr.size() > 0) {
                            handler.post { onSuccess(jsonArr.get(0).asJsonObject) }
                        } else {
                            handler.post { onError("Record not found") }
                        }
                    } catch (e: Exception) {
                        handler.post { onError(e.localizedMessage ?: "Parse error") }
                    }
                } else {
                    handler.post { onError("Supabase Error ${response.code}: $body") }
                }
            }
        })
    }

    fun getRecordsList(
        context: Context,
        collectionId: String,
        onSuccess: (List<JsonObject>) -> Unit,
        onError: (String) -> Unit,
        filter: String? = null,
        sort: String? = null,
        page: Int = 1,
        perPage: Int = 50
    ) {
        if (com.bloxenix.player.data.local.LocalOfflineStore.IS_LOCAL_STORE_ENABLED) {
            com.bloxenix.player.data.local.LocalOfflineStore.getRecordsList(collectionId, onSuccess = onSuccess, onError = onError)
            return
        }

        val endpoint = getEndpoint(context)
        val apiKey = getApiKey(context)

        if (!collectionId.matches(Regex("[A-Za-z_][A-Za-z0-9_]*"))) {
            handler.post { onError("Invalid Supabase table name") }
            return
        }

        fun encodeQuery(value: String): String =
            java.net.URLEncoder.encode(value, "UTF-8").replace("+", "%20")

        val query = mutableListOf("select=*", "limit=${perPage.coerceIn(1, 1000)}", "offset=${(page.coerceIn(1, 1000000) - 1) * perPage.coerceIn(1, 1000)}")
        val conditionPattern = Regex("""^\s*([A-Za-z_][A-Za-z0-9_]*)\s*(>=|<=|=|~|>|<)\s*['"]?(.*?)['"]?\s*$""")
        val filterParts = filter?.split("||")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
        val conditions = mutableListOf<String>()

        for (raw in filterParts) {
            val match = conditionPattern.matchEntire(raw)
            if (match == null || match.groupValues[3].trim().isEmpty()) {
                handler.post { onError("Invalid Supabase filter") }
                return
            }

            val column = match.groupValues[1]
            val operator = when (match.groupValues[2]) {
                "=" -> "eq"
                "~" -> "ilike"
                ">" -> "gt"
                "<" -> "lt"
                ">=" -> "gte"
                "<=" -> "lte"
                else -> {
                    handler.post { onError("Unsupported Supabase filter operator") }
                    return
                }
            }
            val rawValue = match.groupValues[3].trim().removeSurrounding("'").removeSurrounding("\"")
            val value = if (operator == "ilike") "*$rawValue*" else rawValue
            conditions.add("$column.$operator.$value")
        }

        if (conditions.size == 1) {
            val parts = conditions[0].split(".", limit = 3)
            query.add("${parts[0]}=${encodeQuery(parts[1] + "." + parts[2])}")
        } else if (conditions.size > 1) {
            query.add("or=${encodeQuery("(" + conditions.joinToString(",") + ")")}")
        }

        sort?.trim()?.takeIf { it.isNotEmpty() }?.let { sortValue ->
            val parts = sortValue.split(Regex("\\s+"))
            val rawColumn = parts.first()
            val descendingPrefix = rawColumn.startsWith("-")
            val column = rawColumn.removePrefix("-").removePrefix("+")
            if (!column.matches(Regex("[A-Za-z_][A-Za-z0-9_]*"))) {
                handler.post { onError("Invalid Supabase sort column") }
                return
            }
            val explicitDirection = parts.getOrNull(1)?.lowercase()
            val direction = when (explicitDirection) {
                "asc" -> "asc"
                "desc" -> "desc"
                null -> if (descendingPrefix) "desc" else "asc"
                else -> {
                    handler.post { onError("Invalid Supabase sort direction") }
                    return
                }
            }
            query.add("order=${encodeQuery("$column.$direction")}")
        }

        val canManageUsers = com.bloxenix.player.data.session.SessionManager.getCachedUser()?.let { it.isAdmin || it.isModerator } == true
        val resourceName = when {
            collectionId == "users" && canManageUsers -> "moderation_profiles"
            collectionId == "users" -> "public_profiles"
            else -> collectionId
        }
        val url = "$endpoint/rest/v1/$resourceName?${query.joinToString("&")}"
        val requestBuilder = Request.Builder()
            .url(url)
            .addHeader("apikey", apiKey)
            .addHeader("Authorization", "Bearer ${SupabaseAuthClient.getSession()?.accessToken ?: apiKey}")
            .addHeader("Accept", "application/json")
            .get()

        client.newCall(requestBuilder.build()).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                handler.post { onError(e.localizedMessage ?: "Network error") }
            }

            override fun onResponse(call: Call, response: Response) {
                val body = response.body?.string() ?: ""
                if (response.isSuccessful) {
                    try {
                        val jsonArr = gson.fromJson(body, com.google.gson.JsonArray::class.java)
                        val list = jsonArr.mapNotNull { if (it.isJsonObject) it.asJsonObject else null }
                        handler.post { onSuccess(list) }
                    } catch (e: Exception) {
                        handler.post { onError(e.localizedMessage ?: "Parse error") }
                    }
                } else {
                    handler.post { onError("Supabase Error ${response.code}: $body") }
                }
            }
        })
    }

    fun createRecord(
        context: Context,
        collectionId: String,
        documentId: String,
        dataMap: Map<String, Any?>,
        onSuccess: (JsonObject) -> Unit,
        onError: (String) -> Unit
    ) {
        if (com.bloxenix.player.data.local.LocalOfflineStore.IS_LOCAL_STORE_ENABLED) {
            val fullMap = dataMap.toMutableMap()
            if (documentId.isNotBlank()) fullMap["id"] = documentId
            com.bloxenix.player.data.local.LocalOfflineStore.createRecord(collectionId, fullMap, onSuccess, onError)
            return
        }

        val endpoint = getEndpoint(context)
        val apiKey = getApiKey(context)

        val fullMap = dataMap.toMutableMap()
        if (documentId.isNotBlank()) fullMap["id"] = documentId

        val jsonBody = gson.toJson(fullMap)
        val bodyReq = jsonBody.toRequestBody("application/json".toMediaType())

        val url = "$endpoint/rest/v1/$collectionId"
        val requestBuilder = Request.Builder()
            .url(url)
            .addHeader("apikey", apiKey)
            .addHeader("Authorization", "Bearer ${SupabaseAuthClient.getSession()?.accessToken ?: apiKey}")
            .addHeader("Prefer", "return=representation")
            .post(bodyReq)

        client.newCall(requestBuilder.build()).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                handler.post { onError(e.localizedMessage ?: "Network error") }
            }

            override fun onResponse(call: Call, response: Response) {
                val body = response.body?.string() ?: ""
                if (response.isSuccessful) {
                    try {
                        val jsonArr = gson.fromJson(body, com.google.gson.JsonArray::class.java)
                        if (jsonArr != null && jsonArr.size() > 0) {
                            handler.post { onSuccess(jsonArr.get(0).asJsonObject) }
                        } else {
                            handler.post { onSuccess(gson.toJsonTree(fullMap).asJsonObject) }
                        }
                    } catch (e: Exception) {
                        handler.post { onSuccess(gson.toJsonTree(fullMap).asJsonObject) }
                    }
                } else {
                    handler.post { onError("Supabase Error ${response.code}: $body") }
                }
            }
        })
    }

    fun updateRecord(
        context: Context,
        collectionId: String,
        documentId: String,
        dataMap: Map<String, Any?>,
        onSuccess: (JsonObject) -> Unit,
        onError: (String) -> Unit
    ) {
        if (com.bloxenix.player.data.local.LocalOfflineStore.IS_LOCAL_STORE_ENABLED) {
            com.bloxenix.player.data.local.LocalOfflineStore.updateRecord(collectionId, documentId, dataMap, onSuccess, onError)
            return
        }

        val endpoint = getEndpoint(context)
        val apiKey = getApiKey(context)

        val jsonBody = gson.toJson(dataMap)
        val bodyReq = jsonBody.toRequestBody("application/json".toMediaType())

        val url = "$endpoint/rest/v1/$collectionId?id=eq.$documentId"
        val requestBuilder = Request.Builder()
            .url(url)
            .addHeader("apikey", apiKey)
            .addHeader("Authorization", "Bearer ${SupabaseAuthClient.getSession()?.accessToken ?: apiKey}")
            .addHeader("Prefer", "return=representation")
            .patch(bodyReq)

        client.newCall(requestBuilder.build()).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                handler.post { onError(e.localizedMessage ?: "Network error") }
            }

            override fun onResponse(call: Call, response: Response) {
                val body = response.body?.string() ?: ""
                if (response.isSuccessful) {
                    try {
                        val jsonArr = gson.fromJson(body, com.google.gson.JsonArray::class.java)
                        if (jsonArr != null && jsonArr.size() > 0) {
                            handler.post { onSuccess(jsonArr.get(0).asJsonObject) }
                        } else {
                            handler.post { onSuccess(JsonObject()) }
                        }
                    } catch (e: Exception) {
                        handler.post { onSuccess(JsonObject()) }
                    }
                } else {
                    handler.post { onError("Supabase Error ${response.code}: $body") }
                }
            }
        })
    }

    fun updateGameServerPosition(
        context: Context,
        serverId: String,
        x: Float,
        y: Float,
        z: Float,
        yaw: Float,
        onError: (String) -> Unit = {}
    ) {
        callServerRpc(
            context,
            "bloxenix_update_server_position",
            mapOf(
                "target_server_id" to serverId,
                "position_x" to x.toDouble(),
                "position_y" to y.toDouble(),
                "position_z" to z.toDouble(),
                "position_yaw" to yaw.toDouble()
            ),
            {},
            onError
        )
    }

    fun cleanupStaleGameServerPlayers(
        context: Context,
        serverId: String,
        onSuccess: (String) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        callServerRpc(
            context,
            "bloxenix_cleanup_stale_server_players",
            mapOf("target_server_id" to serverId),
            onSuccess,
            onError
        )
    }

    fun createGameServer(
        context: Context,
        gameId: String,
        isPrivate: Boolean,
        privacyMode: String,
        maxPlayers: Int,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        callServerRpc(
            context,
            "bloxenix_create_server",
            mapOf(
                "target_game_id" to gameId,
                "make_private" to isPrivate,
                "selected_privacy_mode" to privacyMode,
                "player_limit" to maxPlayers
            ),
            onSuccess,
            onError
        )
    }

    fun joinGameServer(
        context: Context,
        serverId: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        callServerRpc(
            context,
            "bloxenix_join_server",
            mapOf("target_server_id" to serverId),
            { onSuccess() },
            onError
        )
    }

    fun leaveGameServer(
        context: Context,
        serverId: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        callServerRpc(
            context,
            "bloxenix_leave_server",
            mapOf("target_server_id" to serverId),
            { onSuccess() },
            onError
        )
    }

    fun shutdownGameServer(
        context: Context,
        serverId: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        callServerRpc(
            context,
            "bloxenix_shutdown_server",
            mapOf("target_server_id" to serverId),
            { onSuccess() },
            onError
        )
    }

    private fun callServerRpc(
        context: Context,
        functionName: String,
        arguments: Map<String, Any>,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val body = gson.toJson(arguments).toRequestBody("application/json".toMediaType())
        val request = Request.Builder()
            .url("${getEndpoint(context)}/rest/v1/rpc/$functionName")
            .addHeader("apikey", getApiKey(context))
            .addHeader("Content-Type", "application/json")
            .post(body)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                handler.post { onError(e.localizedMessage ?: "Network error") }
            }

            override fun onResponse(call: Call, response: Response) {
                val responseBody = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    handler.post { onSuccess(responseBody.trim().removeSurrounding("\"")) }
                } else {
                    handler.post { onError("Supabase Error ${response.code}: $responseBody") }
                }
            }
        })
    }

    /** Calls a Supabase RPC with arbitrary JSON arguments and returns the raw response body. */
    fun callJsonRpc(
        context: Context,
        functionName: String,
        arguments: Map<String, Any?>,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!functionName.matches(Regex("[A-Za-z_][A-Za-z0-9_]*"))) {
            handler.post { onError("Invalid RPC name") }
            return
        }
        val body = gson.toJson(arguments).toRequestBody("application/json".toMediaType())
        val request = Request.Builder()
            .url("${getEndpoint(context)}/rest/v1/rpc/$functionName")
            .addHeader("apikey", getApiKey(context))
            .addHeader("Content-Type", "application/json")
            .addHeader("Accept", "application/json")
            .post(body)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                handler.post { onError(e.localizedMessage ?: "Network error") }
            }

            override fun onResponse(call: Call, response: Response) {
                val responseBody = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    handler.post { onSuccess(responseBody.trim()) }
                } else {
                    val message = try {
                        gson.fromJson(responseBody, JsonObject::class.java)?.get("message")?.asString
                    } catch (_: Exception) { null }
                    handler.post { onError(message ?: "Supabase Error ${response.code}: $responseBody") }
                }
            }
        })
    }

    fun reverseAdminAction(
        context: Context,
        actionId: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val endpoint = getEndpoint(context)
        val apiKey = getApiKey(context)
        val body = gson.toJson(mapOf("action_id" to actionId))
            .toRequestBody("application/json".toMediaType())
        val request = Request.Builder()
            .url("$endpoint/rest/v1/rpc/bloxenix_reverse_admin_action")
            .addHeader("apikey", apiKey)
            .addHeader("Authorization", "Bearer ${SupabaseAuthClient.getSession()?.accessToken ?: apiKey}")
            .addHeader("Content-Type", "application/json")
            .post(body)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                handler.post { onError(e.localizedMessage ?: "Network error") }
            }

            override fun onResponse(call: Call, response: Response) {
                val responseBody = response.body?.string().orEmpty()
                if (response.isSuccessful) handler.post(onSuccess)
                else handler.post { onError("Supabase Error ${response.code}: $responseBody") }
            }
        })
    }

    fun sendDirectMessage(
        context: Context,
        targetUserId: String,
        messageText: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val body = gson.toJson(
            mapOf("target_user_id" to targetUserId, "message_text" to messageText)
        ).toRequestBody("application/json".toMediaType())
        val request = Request.Builder()
            .url("${getEndpoint(context)}/rest/v1/rpc/bloxenix_send_direct_message")
            .addHeader("apikey", getApiKey(context))
            .addHeader("Content-Type", "application/json")
            .post(body)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                handler.post { onError(e.localizedMessage ?: "Network error") }
            }

            override fun onResponse(call: Call, response: Response) {
                val responseBody = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    handler.post(onSuccess)
                } else {
                    handler.post { onError("Supabase Error ${response.code}: $responseBody") }
                }
            }
        })
    }

    fun sendFriendRequest(
        context: Context,
        targetUserId: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        callUuidRpc(
            context,
            "bloxenix_send_friend_request",
            mapOf("target_user_id" to targetUserId),
            onSuccess,
            onError
        )
    }

    fun acceptFriendRequest(
        context: Context,
        requestId: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        callUuidRpc(
            context,
            "bloxenix_accept_friend_request",
            mapOf("request_id" to requestId),
            onSuccess,
            onError
        )
    }

    private fun callUuidRpc(
        context: Context,
        functionName: String,
        arguments: Map<String, String>,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val body = gson.toJson(arguments).toRequestBody("application/json".toMediaType())
        val request = Request.Builder()
            .url("${getEndpoint(context)}/rest/v1/rpc/$functionName")
            .addHeader("apikey", getApiKey(context))
            .addHeader("Content-Type", "application/json")
            .post(body)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                handler.post { onError(e.localizedMessage ?: "Network error") }
            }

            override fun onResponse(call: Call, response: Response) {
                val responseBody = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    handler.post(onSuccess)
                } else {
                    handler.post { onError("Supabase Error ${response.code}: $responseBody") }
                }
            }
        })
    }

    fun deleteRecord(
        context: Context,
        collectionId: String,
        documentId: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (com.bloxenix.player.data.local.LocalOfflineStore.IS_LOCAL_STORE_ENABLED) {
            com.bloxenix.player.data.local.LocalOfflineStore.deleteRecord(collectionId, documentId, onSuccess, onError)
            return
        }

        val endpoint = getEndpoint(context)
        val apiKey = getApiKey(context)

        val url = "$endpoint/rest/v1/$collectionId?id=eq.$documentId"
        val requestBuilder = Request.Builder()
            .url(url)
            .addHeader("apikey", apiKey)
            .addHeader("Authorization", "Bearer ${SupabaseAuthClient.getSession()?.accessToken ?: apiKey}")
            .delete()

        client.newCall(requestBuilder.build()).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                handler.post { onError(e.localizedMessage ?: "Network error") }
            }

            override fun onResponse(call: Call, response: Response) {
                val body = response.body?.string() ?: ""
                if (response.isSuccessful || response.code == 204) {
                    handler.post { onSuccess() }
                } else {
                    handler.post { onError("Supabase Delete Error ${response.code}: $body") }
                }
            }
        })
    }

    fun createCollection(
        context: Context,
        collectionId: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        handler.post { onSuccess() }
    }
}
