package de.dh.daps.common.domain.calculation

import de.dh.daps.common.domain.model.data.Minutes
import de.dh.daps.common.domain.model.therapy.CarbCurveComponentData
import de.dh.daps.common.domain.model.therapy.MealType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CarbsCalculationTest {
    @Test
    fun testCobRemainsPositive() {
        val intervalSize = Minutes(5)
        val cache = SampledCarbsCalculationCache(intervalSize)

        val mealType = MealType(
            name = "Test Fast",
            components = listOf(
                CarbCurveComponentData(weight = 100, peakMinutes = Minutes(25))
            ),
            cat = Minutes(90)
        )

        val carbGrams = 26.0

        // After 2 intervals (10 minutes)
        val cob = cache.remainingCarbs(carbGrams, mealType, 2)

        println("COB after 10 mins: $cob g")

        assertTrue("COB should be positive, but was $cob", cob > 0)
        assertTrue("COB should be less than or equal to initial carbs, but was $cob", cob <= carbGrams)
    }

    @Test
    fun testRiseTauAffectsRisePhaseAndMaintainsUnitArea() {
        val componentNarrowRise = CarbCurveComponent.create(peakMinutes = 30.0, riseTau = 5.0, decayTau = 60.0)
        val componentWideRise = CarbCurveComponent.create(peakMinutes = 30.0, riseTau = 14.0, decayTau = 60.0)

        // At t = 0, activity and absorbed fraction are zero
        assertEquals(0.0, componentNarrowRise.normalizedActivity(0.0), 1e-6)
        assertEquals(0.0, componentNarrowRise.absorbedFraction(0.0), 1e-6)
        assertEquals(0.0, componentWideRise.normalizedActivity(0.0), 1e-6)
        assertEquals(0.0, componentWideRise.absorbedFraction(0.0), 1e-6)

        // During rise phase (e.g. t = 10 mins), narrower rise (riseTau = 5) has lower activity than wider rise (riseTau = 14)
        assertTrue(componentNarrowRise.normalizedActivity(10.0) < componentWideRise.normalizedActivity(10.0))

        // Absorbed fraction at infinity reaches 1.0 (100%) for both
        assertEquals(1.0, componentNarrowRise.absorbedFraction(1000.0), 1e-4)
        assertEquals(1.0, componentWideRise.absorbedFraction(1000.0), 1e-4)
    }

    @Test
    fun testCarbCurveComponentDataWithRiseTauAndDecayTau() {
        val data = CarbCurveComponentData(
            weight = 100,
            peakMinutes = Minutes(30),
            riseTau = Minutes(15),
            decayTau = Minutes(45)
        )
        assertEquals(100, data.weight)
        assertEquals(30.toShort(), data.peakMinutes.value)
        assertEquals(15.toShort(), data.riseTau.value)
        assertEquals(45.toShort(), data.decayTau.value)
    }

    @Test
    fun testDecayTauCompressesDecayPhaseAndMaintainsUnitArea() {
        val standardComponent = CarbCurveComponent.create(peakMinutes = 30.0, riseTau = 10.0, decayTau = 60.0)
        val compressedComponent = CarbCurveComponent.create(peakMinutes = 30.0, riseTau = 10.0, decayTau = 30.0)

        // At peak (t = 30), both components reach peak
        assertTrue(standardComponent.normalizedActivity(30.0) > 0.0)
        assertTrue(compressedComponent.normalizedActivity(30.0) > 0.0)

        // In decay phase (t = 60), compressed component (decayTau = 30) decays faster than standard (decayTau = 60)
        assertTrue(compressedComponent.normalizedActivity(60.0) < standardComponent.normalizedActivity(60.0))

        // Absorbed fraction at infinity reaches 1.0 (100%) for both
        assertEquals(1.0, standardComponent.absorbedFraction(1000.0), 1e-4)
        assertEquals(1.0, compressedComponent.absorbedFraction(1000.0), 1e-4)
    }

    @Test
    fun testCarbCurveComponentValidationAndDefaults() {
        // Default parameters for large peakMinutes (e.g. 30)
        val component30 = CarbCurveComponent.create(peakMinutes = 30.0)
        assertEquals(15.0, component30.riseTau, 1e-6)
        assertEquals(60.0, component30.decayTau, 1e-6)

        // Default/fallback parameters when peakMinutes <= 15 (e.g. 10)
        val component10 = CarbCurveComponent.create(peakMinutes = 10.0)
        assertEquals(5.0, component10.riseTau, 1e-6)
        assertEquals(60.0, component10.decayTau, 1e-6)

        // Fallback when riseTau and decayTau are zero (e.g. from riseTau=0, decayTau=0)
        val componentZero = CarbCurveComponent.create(peakMinutes = 30.0, riseTau = 0.0, decayTau = 0.0)
        assertEquals(15.0, componentZero.riseTau, 1e-6)
        assertEquals(60.0, componentZero.decayTau, 1e-6)

        // Fallback when riseTau >= peakMinutes
        val componentInvalidRise = CarbCurveComponent.create(peakMinutes = 10.0, riseTau = 15.0, decayTau = 0.0)
        assertEquals(5.0, componentInvalidRise.riseTau, 1e-6)
        assertEquals(60.0, componentInvalidRise.decayTau, 1e-6)
    }

    @Test(expected = IllegalArgumentException::class)
    fun testCarbCurveComponentInvalidPeakThrows() {
        CarbCurveComponent.create(peakMinutes = 0.0)
    }
}