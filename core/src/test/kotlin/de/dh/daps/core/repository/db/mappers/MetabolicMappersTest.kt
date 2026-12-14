package de.dh.daps.core.repository.db.mappers

import de.dh.daps.common.domain.model.data.Minutes
import de.dh.daps.common.domain.model.therapy.CarbCurveComponentData
import org.junit.Assert.assertEquals
import org.junit.Test

class MetabolicMappersTest {
    @Test
    fun testCarbCurveComponentListToStringAndBack() {
        val components = listOf(
            CarbCurveComponentData(
                weight = 70,
                peakMinutes = Minutes(75),
                delayMinutes = Minutes(10),
                decayMinutes = Minutes(20)
            ),
            CarbCurveComponentData(
                weight = 30,
                peakMinutes = Minutes(150),
                delayMinutes = Minutes(15),
                decayMinutes = Minutes(30)
            )
        )

        val str = carbCurveComponentListToString(components)
        assertEquals("[(weight=70;peak=75;delay=10;decay=20);(weight=30;peak=150;delay=15;decay=30)]", str)

        val parsed = stringToCarbCurveComponentList(str)
        assertEquals(2, parsed.size)
        assertEquals(70, parsed[0].weight)
        assertEquals(75.toShort(), parsed[0].peakMinutes.value)
        assertEquals(10.toShort(), parsed[0].delayMinutes.value)
        assertEquals(20.toShort(), parsed[0].decayMinutes.value)

        assertEquals(30, parsed[1].weight)
        assertEquals(150.toShort(), parsed[1].peakMinutes.value)
        assertEquals(15.toShort(), parsed[1].delayMinutes.value)
        assertEquals(30.toShort(), parsed[1].decayMinutes.value)
    }

    @Test
    fun testLegacyStringFormatBackwardsCompatibility() {
        val legacyStr = "[(weight=70;peak=75);(weight=30;peak=150)]"

        val parsed = stringToCarbCurveComponentList(legacyStr)
        assertEquals(2, parsed.size)
        assertEquals(70, parsed[0].weight)
        assertEquals(75.toShort(), parsed[0].peakMinutes.value)
        assertEquals(0.toShort(), parsed[0].delayMinutes.value)
        assertEquals(0.toShort(), parsed[0].decayMinutes.value)

        assertEquals(30, parsed[1].weight)
        assertEquals(150.toShort(), parsed[1].peakMinutes.value)
        assertEquals(0.toShort(), parsed[1].delayMinutes.value)
        assertEquals(0.toShort(), parsed[1].decayMinutes.value)
    }
}