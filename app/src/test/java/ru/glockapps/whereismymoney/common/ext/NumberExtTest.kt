package ru.glockapps.whereismymoney.common.ext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.glockapps.whereismymoney.testing.assertDecimalsEqual
import java.math.BigDecimal

class NumberExtTest {

    @Test
    fun `round keeps the requested number of decimals`() {
        assertDecimalsEqual(BigDecimal("1.24"), BigDecimal("1.236").round(2))
        assertDecimalsEqual(BigDecimal("3.33"), (BigDecimal("10").divideAmount(3.toBigDecimal())).round(2))
        assertDecimalsEqual(-BigDecimal("2.57"), (-BigDecimal("2.567")).round(2))
        assertDecimalsEqual(BigDecimal("12"), BigDecimal("12.4").round(0))
    }

    @Test
    fun `round uses half-even rounding for exact halves`() {
        assertDecimalsEqual(BigDecimal("0.12"), BigDecimal("0.125").round(2))
        assertDecimalsEqual(BigDecimal("2"), BigDecimal("2.5").round(0))
    }

    @Test
    fun `toAmount accepts dot and comma and rounds to two decimals`() {
        assertDecimalsEqual(BigDecimal("12.35"), "12.346".toAmount())
        assertDecimalsEqual(BigDecimal("1.5"), "1,5".toAmount())
        assertDecimalsEqual(-BigDecimal("3.2"), "-3.2".toAmount())
    }

    @Test
    fun `Arabic decimal separator is counted and parsed consistently with dot and comma`() {
        val limit = "9".repeat(20)
        for (separator in listOf(".", ",", "\u066B")) {
            val value = "-$limit${separator}99"
            assertTrue(value.isBoundedDecimalInput())
            assertEquals(2, value.fractionLength())
            assertDecimalsEqual(BigDecimal("-$limit.99"), value.toAmount())
            assertDecimalsEqual(BigDecimal.ZERO, "1${separator}2${separator}3".toAmount())
            assertFalse("1${separator}2e99".isBoundedDecimalInput())
        }
    }

    @Test
    fun `toAmount returns zero for invalid input`() {
        assertDecimalsEqual(BigDecimal.ZERO, "".toAmount())
        assertDecimalsEqual(BigDecimal.ZERO, "abc".toAmount())
        assertDecimalsEqual(BigDecimal.ZERO, "1.2.3".toAmount())
    }

    @Test
    fun `amount parser rejects exponents and overflows without expanding the number`() {
        for (invalid in listOf("1e2", "1E+9", "-1e-2147483647", "1E2147483647", "9".repeat(21), "0".repeat(1000))) {
            assertDecimalsEqual(BigDecimal.ZERO, invalid.toAmount())
        }
        val limit = "9".repeat(20)
        assertDecimalsEqual(BigDecimal("-$limit.99"), "-$limit,99".toAmount())
        assertDecimalsEqual(BigDecimal.ZERO, "$limit.995".toAmount())
    }

    @Test
    fun `comparison ignores scale and keeps tiny differences`() {
        assertTrue(BigDecimal("1.0").isEqualTo(BigDecimal("1.000")))
        assertFalse(BigDecimal("1.00").isEqualTo(BigDecimal("1.00000000000000001")))
        val zero = BigDecimal("-0.0000")
        assertTrue(zero.isZero())
        assertFalse(zero.isNegative())
        assertFalse(zero.isPositive())
        assertTrue(BigDecimal("-0.00000001").isNegative())
        assertTrue(BigDecimal("0.00000001").isPositive())
    }

    @Test
    fun `ties round to even for both signs and division uses the requested scale`() {
        assertEquals("2.68", "2.675".toAmount().toPlainString())
        assertEquals("2.68", "2.685".toAmount().toPlainString())
        assertEquals("-2.68", "-2,685".toAmount().toPlainString())
        assertEquals("0.12", BigDecimal.ONE.divideAmount(BigDecimal("8")).toPlainString())
        assertEquals("0.38", BigDecimal("3").divideAmount(BigDecimal("8")).toPlainString())
        assertEquals("0.33333333", BigDecimal("3").inverseRate().toPlainString())
        assertEquals("0.00195312", BigDecimal("512").inverseRate().toPlainString())
        assertEquals("0.00000001", BigDecimal("100000000").inverseRate().toPlainString())
    }
}
