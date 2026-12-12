package tv.sakura.app.core.data

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonTransformingSerializer
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

/*
 * The catalogue was imported from CSV files, so a few fields are a number in one
 * document and a string ("25", "Unknown", "") in another. These serializers accept
 * either and never fail the whole response because of one odd value.
 */

private fun JsonDecoder.primitiveOrNull(): JsonPrimitive? =
    (decodeJsonElement() as? JsonPrimitive)?.takeUnless { it is JsonNull }

object LenientIntSerializer : KSerializer<Int?> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("LenientInt", PrimitiveKind.INT)
    override fun deserialize(decoder: Decoder): Int? {
        val p = (decoder as? JsonDecoder)?.primitiveOrNull() ?: return null
        return p.intOrNull ?: p.doubleOrNull?.toInt() ?: p.content.trim().toIntOrNull()
    }
    override fun serialize(encoder: Encoder, value: Int?) {
        if (value == null) encoder.encodeNull() else encoder.encodeInt(value)
    }
}

object LenientDoubleSerializer : KSerializer<Double?> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("LenientDouble", PrimitiveKind.DOUBLE)
    override fun deserialize(decoder: Decoder): Double? {
        val p = (decoder as? JsonDecoder)?.primitiveOrNull() ?: return null
        return p.doubleOrNull ?: p.content.trim().toDoubleOrNull()
    }
    override fun serialize(encoder: Encoder, value: Double?) {
        if (value == null) encoder.encodeNull() else encoder.encodeDouble(value)
    }
}

object LenientStringSerializer : KSerializer<String?> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("LenientString", PrimitiveKind.STRING)
    override fun deserialize(decoder: Decoder): String? =
        (decoder as? JsonDecoder)?.primitiveOrNull()?.content
    override fun serialize(encoder: Encoder, value: String?) {
        if (value == null) encoder.encodeNull() else encoder.encodeString(value)
    }
}

/**
 * A reference that the API sends either populated (an object) or as a bare id
 * string. A bare id becomes an object with only `_id` set.
 */
open class IdOrObjectSerializer<T : Any>(serializer: KSerializer<T>) : JsonTransformingSerializer<T>(serializer) {
    override fun transformDeserialize(element: JsonElement): JsonElement =
        if (element is JsonPrimitive && element.isString) buildJsonObject { put("_id", element.content) } else element
}
