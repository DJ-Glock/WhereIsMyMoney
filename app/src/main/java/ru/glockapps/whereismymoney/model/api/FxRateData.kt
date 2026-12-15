package ru.glockapps.whereismymoney.model.api

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import ru.glockapps.whereismymoney.common.ext.fitsIntegerLimit
import java.math.BigDecimal

@Serializable
data class FxRateData(
    val date: String,
    val base: String,
    val quote: String,
    @Serializable(with = DecimalRateSerializer::class) val rate: BigDecimal,
)

// Allow scientific notation and high-precision quotes, but bound both input and expanded size.
private const val MAX_RATE_TOKEN_LENGTH = 64
private const val MAX_RATE_SCALE = 32

internal fun BigDecimal.isBoundedApiRate(): Boolean = scale() <= MAX_RATE_SCALE && fitsIntegerLimit()

/** Read the original JSON token before any binary floating-point conversion. */
private object DecimalRateSerializer : KSerializer<BigDecimal> {
    override val descriptor = PrimitiveSerialDescriptor("FxRate", PrimitiveKind.DOUBLE)

    override fun deserialize(decoder: Decoder): BigDecimal {
        val token = (decoder as JsonDecoder).decodeJsonElement().jsonPrimitive.content
        if (token.length > MAX_RATE_TOKEN_LENGTH) throw SerializationException("FX rate token too long")
        return token.toBigDecimalOrNull()?.takeIf { it.isBoundedApiRate() }
            ?: throw SerializationException("FX rate outside supported range")
    }

    override fun serialize(encoder: Encoder, value: BigDecimal) {
        (encoder as JsonEncoder).encodeJsonElement(JsonPrimitive(value))
    }
}
