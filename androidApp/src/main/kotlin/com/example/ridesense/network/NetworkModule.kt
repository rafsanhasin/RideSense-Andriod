package com.example.ridesense.network

import android.content.Context
import com.example.ridesense.Constants
import com.example.ridesense.data.TokenManager
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.logging.HttpLoggingInterceptor
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

/**
 * Simple manual DI container (no Hilt/Dagger, kept deliberately plain).
 * Call NetworkModule.init(context) once, e.g. from the Application class.
 */
object NetworkModule {

    lateinit var tokenManager: TokenManager
        private set

    lateinit var apiService: ApiService
        private set

    private lateinit var appContext: Context

    fun init(context: Context) {
        appContext = context.applicationContext
        tokenManager = TokenManager(appContext)

        val moshi = Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build()

        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }

        // Order matters: responses travel back through interceptors in reverse,
        // so logging sees the raw server body and the unwrapper runs after it.
        val client = OkHttpClient.Builder()
            // Render's free tier can take ~30-60s to wake from idle.
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(AuthHeaderInterceptor(tokenManager))
            .addInterceptor(EnvelopeUnwrapInterceptor())
            .addInterceptor(logging)
            .build()

        val retrofit = Retrofit.Builder()
            .baseUrl(Constants.BASE_URL)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()

        apiService = retrofit.create(ApiService::class.java)
    }
}

/**
 * Attaches "Authorization: Bearer <token>" to every request except the
 * oauth/token endpoint itself, which doesn't need it.
 */
private class AuthHeaderInterceptor(private val tokenManager: TokenManager) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val token = if (!original.url.encodedPath.endsWith("oauth/token")) {
            runBlocking { tokenManager.getAccessToken() }
        } else {
            null
        }

        val builder = original.newBuilder()
            .addHeader("Accept", "application/json")
        if (!token.isNullOrBlank()) {
            builder.addHeader("Authorization", "Bearer $token")
        }
        return chain.proceed(builder.build())
    }
}

/**
 * The backend wraps most successful responses:
 *   { "success": true, "message": "...", "data": { ... } }   (objects / lists)
 *   { "results": [ ... ] }                                    (POI search)
 * Retrofit/Moshi models here describe the *inner* payload, so this strips the
 * wrapper before parsing. Raw responses (e.g. Passport's oauth/token) and
 * error bodies are passed through untouched.
 */
private class EnvelopeUnwrapInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        if (!response.isSuccessful) return response

        val body = response.body ?: return response
        val contentType = body.contentType()
        if (contentType?.subtype?.contains("json") != true) return response

        val raw = body.string()
        val unwrapped = unwrap(raw) ?: raw
        return response.newBuilder()
            .body(unwrapped.toResponseBody(contentType))
            .build()
    }

    private fun unwrap(raw: String): String? {
        if (!raw.trimStart().startsWith("{")) return null
        return try {
            val json = JSONObject(raw)
            when {
                json.has("success") && json.has("data") && !json.isNull("data") ->
                    json.get("data").toString()
                json.has("results") && json.opt("results") is JSONArray ->
                    json.getJSONArray("results").toString()
                else -> null
            }
        } catch (e: Exception) {
            null
        }
    }
}
