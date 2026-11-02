package ru.glockapps.whereismymoney.common.ext

import org.junit.Assert.assertEquals
import org.junit.Test

class NumberExtTest {

    @Test
    fun `round keeps the requested number of decimals`() {
        assertEquals(1.24, 1.236.round(2), 0.0)
        assertEquals(3.33, (10.0 / 3).round(2), 0.0)
        assertEquals(-2.57, (-2.567).round(2), 0.0)
        assertEquals(12.0, 12.4.round(0), 0.0)
    }

    @Test
    fun `round uses half-even rounding for exact halves`() {
        // kotlin.math.round rounds halves to the even neighbour (banker's rounding)
        assertEquals(0.12, 0.125.round(2), 0.0)
        assertEquals(2.0, 2.5.round(0), 0.0)
    }

    @Test
    fun `toMyDouble accepts dot and comma and rounds to two decimals`() {
        assertEquals(12.35, "12.346".toMyDouble(), 0.0)
        assertEquals(1.5, "1,5".toMyDouble(), 0.0)
        assertEquals(-3.2, "-3.2".toMyDouble(), 0.0)
    }

    @Test
    fun `toMyDouble returns zero for invalid input`() {
        assertEquals(0.0, "".toMyDouble(), 0.0)
        assertEquals(0.0, "abc".toMyDouble(), 0.0)
        assertEquals(0.0, "1.2.3".toMyDouble(), 0.0)
    }
}
