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
                riseTau = Minutes(10),
                decayTau = Minutes(20)
            ),
            CarbCurveComponentData(
                weight = 30,
                peakMinutes = Minutes(150),
                riseTau = Minutes(15),
                decayTau = Minutes(30)
            )
        )

        val str = carbCurveComponentListToString(components)
        assertEquals("[(weight=70;peak=75;riseTau=10;decayTau=20);(weight=30;peak=150;riseTau=15;decayTau=30)]", str)

        val parsed = stringToCarbCurveComponentList(str)
        assertEquals(2, parsed.size)
        assertEquals(70, parsed[0].weight)
        assertEquals(75.toShort(), parsed[0].peakMinutes.value)
        assertEquals(10.toShort(), parsed[0].riseTau.value)
        assertEquals(20.toShort(), parsed[0].decayTau.value)

        assertEquals(30, parsed[1].weight)
        assertEquals(150.toShort(), parsed[1].peakMinutes.value)
        assertEquals(15.toShort(), parsed[1].riseTau.value)
        assertEquals(30.toShort(), parsed[1].decayTau.value)
    }
}