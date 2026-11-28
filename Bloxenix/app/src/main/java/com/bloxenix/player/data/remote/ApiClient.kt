package com.bloxenix.player.data.remote

import com.bloxenix.player.util.Constants
import com.google.gson.annotations.SerializedName
import okhttp3.OkHttpClient
import retrofit2.Call
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

data class AskBxAiRequest(
    val question: String,
    val userData: Map<String, Any?>,
    val gameData: Map<String, Any?>? = null
)

data class AskBxAiResponse(
    @SerializedName("answer") val answer: String
)

data class VerifyActivationCodeRequest(
    val code: String,
    val userId: String
)

data class VerifyActivationCodeResponse(
    @SerializedName("granted") val granted: Boolean,
    @SerializedName("role") val role: String?
)

interface BloxenixCloudFunctionsService {

    @POST("askBxAi")
    fun askBxAi(@Body request: AskBxAiRequest): Call<AskBxAiResponse>

    @POST("createEditWithBxAi")
    fun createEditWithBxAi(@Body request: AskBxAiRequest): Call<AskBxAiResponse>

    @POST("verifyActivationCode")
    fun verifyActivationCode(@Body request: VerifyActivationCodeRequest): Call<VerifyActivationCodeResponse>
}

private fun <T> createMockCall(response: T): Call<T> {
    return object : Call<T> {
        override fun execute(): retrofit2.Response<T> = retrofit2.Response.success(response)
        override fun enqueue(callback: retrofit2.Callback<T>) {
            callback.onResponse(this, retrofit2.Response.success(response))
        }
        override fun isExecuted(): Boolean = true
        override fun cancel() {}
        override fun isCanceled(): Boolean = false
        override fun clone(): Call<T> = createMockCall(response)
        override fun request(): okhttp3.Request = okhttp3.Request.Builder().url("http://localhost/").build()
        override fun timeout(): okio.Timeout = okio.Timeout.NONE
    }
}

private val mockCloudFunctions = object : BloxenixCloudFunctionsService {
    override fun askBxAi(request: AskBxAiRequest): Call<AskBxAiResponse> {
        return createMockCall(AskBxAiResponse("Local BxAI response for: ${request.question}"))
    }

    override fun createEditWithBxAi(request: AskBxAiRequest): Call<AskBxAiResponse> {
        return createMockCall(AskBxAiResponse("Local AI edit created successfully."))
    }

    override fun verifyActivationCode(request: VerifyActivationCodeRequest): Call<VerifyActivationCodeResponse> {
        // Local/mock mode must never grant administrative privileges.
        return createMockCall(VerifyActivationCodeResponse(granted = false, role = null))
    }
}

object ApiClient {

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val remoteCloudFunctions: BloxenixCloudFunctionsService by lazy {
        Retrofit.Builder()
            .baseUrl("${Constants.FIREBASE_BASE_URL}/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(BloxenixCloudFunctionsService::class.java)
    }

    val cloudFunctions: BloxenixCloudFunctionsService
        get() {
            // [TEMPORARY LOCAL STORE HOOK] - Remove or set LocalOfflineStore.IS_LOCAL_STORE_ENABLED = false to restore online requests
            if (com.bloxenix.player.data.local.LocalOfflineStore.IS_LOCAL_STORE_ENABLED) {
                return mockCloudFunctions
            }
            return remoteCloudFunctions
        }
}
