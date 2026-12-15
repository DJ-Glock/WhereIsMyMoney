package ru.glockapps.whereismymoney.testing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import ru.glockapps.whereismymoney.common.ext.isEqualTo
import java.math.BigDecimal

fun assertDecimalsEqual(expected: BigDecimal, actual: BigDecimal) {
    assertTrue("Expected $expected but was $actual", expected.isEqualTo(actual))
}

fun <K> assertDecimalMapsEqual(expected: Map<K, BigDecimal>, actual: Map<K, BigDecimal>) {
    assertEquals(expected.keys, actual.keys)
    expected.forEach { (key, value) -> assertDecimalsEqual(value, actual.getValue(key)) }
}
