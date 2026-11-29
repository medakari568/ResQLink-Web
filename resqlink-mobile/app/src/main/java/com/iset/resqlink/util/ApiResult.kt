package com.iset.resqlink.util

import com.google.gson.Gson
import com.iset.resqlink.data.model.ApiErrorBody
import retrofit2.HttpException
import java.io.IOException

/** Result of a call to the backend: either the data, or an error message for the user. */
sealed class ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>()
    data class Error(val message: String, val code: Int? = null) : ApiResult<Nothing>()
}

/** State of a screen: loading, no data, data, or error. */
sealed class UiState<out T> {
    data object Loading : UiState<Nothing>()
    data object Empty : UiState<Nothing>()
    data class Success<T>(val data: T) : UiState<T>()
    data class Error(val message: String) : UiState<Nothing>()
}

fun <T> ApiResult<List<T>>.toListState(): UiState<List<T>> = when (this) {
    is ApiResult.Success -> if (data.isEmpty()) UiState.Empty else UiState.Success(data)
    is ApiResult.Error -> UiState.Error(message)
}

fun <T> ApiResult<T>.toState(): UiState<T> = when (this) {
    is ApiResult.Success -> UiState.Success(data)
    is ApiResult.Error -> UiState.Error(message)
}

private val gson = Gson()

/** Runs a Retrofit call and turns every kind of failure into a clear message. */
suspend fun <T> apiCall(block: suspend () -> T): ApiResult<T> = try {
    ApiResult.Success(block())
} catch (e: HttpException) {
    val body = runCatching { e.response()?.errorBody()?.string() }.getOrNull()
    val serverMessage = body?.let { runCatching { gson.fromJson(it, ApiErrorBody::class.java)?.message }.getOrNull() }
    ApiResult.Error(serverMessage?.takeIf { it.isNotBlank() } ?: defaultMessage(e.code()), e.code())
} catch (e: IOException) {
    ApiResult.Error("Cannot reach the server. Check your connection and the server address in Settings.")
} catch (e: Exception) {
    ApiResult.Error(e.message ?: "Unexpected error")
}

private fun defaultMessage(code: Int) = when (code) {
    400 -> "Some information is not valid."
    401 -> "Your session has expired. Please sign in again."
    403 -> "You are not allowed to do this."
    404 -> "Not found. It may have been removed."
    409 -> "This action was already done."
    in 500..599 -> "Server error. Please try again later."
    else -> "Error $code"
}
