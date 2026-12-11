package com.example.ridesense.data

import android.util.Log
import com.example.ridesense.network.ApiErrorResponse
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import retrofit2.Response

private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
private val errorAdapter = moshi.adapter(ApiErrorResponse::class.java)

/** Runs a Retrofit call, converting HTTP/network failures into [ApiResult.Error]. */
suspend fun <T> safeApiCall(block: suspend () -> Response<T>): ApiResult<T> {
    return try {
        val response = block()
        if (response.isSuccessful) {
            @Suppress("UNCHECKED_CAST")
            ApiResult.Success(response.body() ?: Unit as T)
        } else {
            val raw = response.errorBody()?.string()
            val message = raw?.let {
                runCatching { errorAdapter.fromJson(it) }.getOrNull()
            }?.let { it.message ?: it.errorDescription ?: it.error }
                ?: "Request failed (${response.code()})"
            Log.w("RideSenseApi", "HTTP ${response.code()} from ${response.raw().request.url}: $message")
            ApiResult.Error(message)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Includes JSON parse errors (e.g. "Expected BEGIN_ARRAY but was BEGIN_OBJECT"),
        // which is exactly what shows up here when a response shape doesn't match a model.
        Log.e("RideSenseApi", "Call failed: ${e.javaClass.simpleName}: ${e.message}", e)
        ApiResult.Error(e.message ?: "Network error, please try again")
    }
}
