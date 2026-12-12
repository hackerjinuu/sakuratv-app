package tv.sakura.app.core.network

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.HttpException
import java.io.IOException

/** An API error with the server's message, HTTP status and error code (e.g. TOKEN_EXPIRED). */
class ApiException(
    override val message: String,
    val status: Int = 0,
    val code: String? = null,
) : Exception(message)

val AppJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = false
    isLenient = true
}

/**
 * Runs an API call and turns every failure into an [ApiException] with a message
 * fit to show (like `apiJson` in the website's lib/api.js).
 */
suspend fun <T> apiCall(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: HttpException) {
    Result.failure(e.toApiException())
} catch (e: IOException) {
    Result.failure(ApiException("Can't reach SakuraTV. Check your internet connection."))
} catch (e: SerializationException) {
    Result.failure(ApiException("Received unexpected data from the server."))
} catch (e: ApiException) {
    Result.failure(e)
}

fun HttpException.toApiException(): ApiException {
    val status = code()
    val body = runCatching { response()?.errorBody()?.string() }.getOrNull()
    val obj = runCatching { body?.let { AppJson.parseToJsonElement(it) as? JsonObject } }.getOrNull()
    fun field(name: String) = runCatching { obj?.get(name)?.jsonPrimitive?.contentOrNull }.getOrNull()
    val message = field("message") ?: field("error") ?: when (status) {
        401 -> "Please log in to continue."
        403 -> "You don't have permission to do that."
        404 -> "Not found."
        429 -> "Too many requests. Please slow down."
        in 500..599 -> "SakuraTV is having trouble right now. Please try again."
        else -> "Request failed ($status)"
    }
    return ApiException(message, status, field("code"))
}

val Throwable.userMessage: String
    get() = (this as? ApiException)?.message ?: message ?: "Something went wrong."
