package de.dh.daps.common.domain.model.therapy

import de.dh.daps.common.domain.model.data.BgDelta
import de.dh.daps.common.domain.model.data.BgValue
import org.junit.Assert.assertEquals
import org.junit.Test

class BgTypeTest {
    @Test
    fun testBgValuePrecision() {
        val val1 = BgValue.fromMgDl(100.0)
        val delta = BgDelta.fromMgDl(0.05)
        val result = val1 + delta

        assertEquals(100.05, result.mgdl, 0.001)
        assertEquals(100, result.mgdlInt)
        assertEquals(10005, result.scaled.toInt())
    }

    @Test
    fun testBgValueRounding() {
        val val1 = BgValue.fromMgDl(100.05)
        assertEquals(100, val1.mgdlInt)

        val val2 = BgValue.fromMgDl(100.55)
        assertEquals(101, val2.mgdlInt)
    }

    @Test
    fun testBgDeltaPrecision() {
        val d1 = BgDelta.fromMgDl(0.05)
        val d2 = BgDelta.fromMgDl(0.05)
        val result = d1 + d2

        assertEquals(0.10, result.mgdl, 0.001)
        assertEquals(10, result.scaled.toInt())
    }

    @Test
    fun testBgDeltaNegative() {
        val d1 = BgDelta.fromMgDl(-1.0)
        val d2 = BgDelta.fromMgDl(0.05)
        val result = d1 + d2

        assertEquals(-0.95, result.mgdl, 0.001)
        assertEquals(-95, result.scaled.toInt())
    }

    @Test
    fun testBgValueMinMax() {
        val val1 = BgValue.fromMgDl(80.0)
        val val2 = BgValue.fromMgDl(120.0)

        assertEquals(val1, val1.min(val2))
        assertEquals(val1, val2.min(val1))
        assertEquals(val2, val1.max(val2))
        assertEquals(val2, val2.max(val1))

        assertEquals(val1, de.dh.daps.common.domain.model.data.min(val1, val2))
        assertEquals(val2, de.dh.daps.common.domain.model.data.max(val1, val2))

        assertEquals(val1, BgValue.min(val1, listOf(val2, BgValue.fromMgDl(150.0))))
        assertEquals(val2, BgValue.max(val1, listOf(val2, BgValue.fromMgDl(70.0))))
    }

    @Test
    fun testBgDeltaMinMax() {
        val d1 = BgDelta.fromMgDl(-10.0)
        val d2 = BgDelta.fromMgDl(20.0)

        assertEquals(d1, d1.min(d2))
        assertEquals(d1, d2.min(d1))
        assertEquals(d2, d1.max(d2))
        assertEquals(d2, d2.max(d1))

        assertEquals(d1, de.dh.daps.common.domain.model.data.min(d1, d2))
        assertEquals(d2, de.dh.daps.common.domain.model.data.max(d1, d2))

        assertEquals(d1, BgDelta.min(d1, listOf(d2, BgDelta.fromMgDl(30.0))))
        assertEquals(d2, BgDelta.max(d1, listOf(d2, BgDelta.fromMgDl(-15.0))))
    }
}