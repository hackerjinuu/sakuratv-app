package tv.sakura.app.core.network

import android.util.Base64
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/**
 * Dashboard endpoints may wrap their JSON as `{ "status": true, "data": "<base64 JSON>" }`
 * (or `status: false` with a base64 error message), mirroring components/home/shared.js.
 * Plain JSON is accepted as is.
 */
object DashboardDecoder {
    /** Overridable for JVM unit tests, where android.util.Base64 is a stub. */
    var base64Decode: (String) -> ByteArray = { Base64.decode(it, Base64.DEFAULT) }

    fun <T> decode(raw: String, strategy: DeserializationStrategy<T>): T {
        val root = AppJson.parseToJsonElement(raw)
        val obj = root as? JsonObject
        val status = (obj?.get("status") as? JsonPrimitive)?.booleanOrNull
        val data = obj?.get("data") as? JsonPrimitive
        if (status != null && data != null && data.isString) {
            val decoded = runCatching { String(base64Decode(data.content), Charsets.UTF_8) }
                .getOrElse { throw ApiException("Received malformed data from the server.") }
            if (status) return AppJson.decodeFromString(strategy, decoded)
            throw ApiException(decoded)
        }
        return AppJson.decodeFromJsonElement(strategy, root)
    }
}
