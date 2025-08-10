package ru.glockapps.whereismymoney.model.serializers

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.util.Currency

object CurrencyAsStringSerializer : KSerializer<Currency> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("ru.glockapps.whereismymoney.Currency", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Currency) = encoder.encodeString(value.currencyCode)

    override fun deserialize(decoder: Decoder): Currency = Currency.getInstance(decoder.decodeString())
}
