package com.nobleledger.mobile.data.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull

/**
 * Mirrors Swift's `decodeFlexibleDouble` helper. The backend serialises
 * Go `pgtype.Numeric` fields as either a JSON number or a JSON string,
 * so we accept both and fall back to null on anything else.
 *
 * Use by annotating the property:
 *   @Serializable(with = FlexibleDoubleSerializer::class) val amount: Double?
 */
@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
object FlexibleDoubleSerializer : KSerializer<Double?> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleDouble", PrimitiveKind.DOUBLE)

    override fun deserialize(decoder: Decoder): Double? {
        val jsonDecoder = decoder as? JsonDecoder
            ?: return decoder.decodeDouble()
        val element = jsonDecoder.decodeJsonElement()
        if (element is JsonNull) return null
        if (element !is JsonPrimitive) return null
        // Numbers
        element.doubleOrNull?.let { return it }
        // Strings that parse as doubles
        if (element.isString) return element.content.toDoubleOrNull()
        // Edge case: booleans — treat false as 0.0, true as 1.0 (unlikely but safe)
        element.booleanOrNull?.let { return if (it) 1.0 else 0.0 }
        return null
    }

    override fun serialize(encoder: Encoder, value: Double?) {
        if (value == null) encoder.encodeNull() else encoder.encodeDouble(value)
    }
}

/**
 * The same flexible decoding, but a miss is an error rather than a null.
 *
 * For a column the server declares NOT NULL, a value that will not read as a
 * number means the shape changed. Defaulting it — to null or to zero — turns
 * "we could not read this" into a figure someone might act on, so this throws
 * and lets the whole read fail visibly.
 */
@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
object StrictFlexibleDoubleSerializer : KSerializer<Double> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("StrictFlexibleDouble", PrimitiveKind.DOUBLE)

    override fun deserialize(decoder: Decoder): Double {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeDouble()
        val element = jsonDecoder.decodeJsonElement()
        val value = (element as? JsonPrimitive)?.let { primitive ->
            primitive.doubleOrNull ?: primitive.content.takeIf { primitive.isString }?.toDoubleOrNull()
        }
        return value ?: throw SerializationException(
            "Expected a number for ${descriptor.serialName}, got $element"
        )
    }

    override fun serialize(encoder: Encoder, value: Double) = encoder.encodeDouble(value)
}
