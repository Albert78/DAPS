package de.dh.daps.common.domain.calculation

import de.dh.daps.common.domain.model.data.Minutes
import de.dh.daps.common.domain.model.therapy.CarbCurveComponentData
import de.dh.daps.common.domain.model.therapy.MealType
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
    fun testDelayMinutesShiftsAbsorptionStart() {
        val componentWithoutDelay = CarbCurveComponent(peakMinutes = 30.0, delayMinutes = 0.0)
        val componentWithDelay = CarbCurveComponent(peakMinutes = 30.0, delayMinutes = 15.0)

        // Before delay (t = 10 mins)
        org.junit.Assert.assertEquals(0.0, componentWithDelay.normalizedActivity(10.0), 1e-6)
        org.junit.Assert.assertEquals(0.0, componentWithDelay.absorbedFraction(10.0), 1e-6)
        assertTrue(componentWithoutDelay.normalizedActivity(10.0) > 0.0)

        // After delay (t = 25 mins -> effective t = 10 mins)
        org.junit.Assert.assertEquals(
            componentWithoutDelay.normalizedActivity(10.0),
            componentWithDelay.normalizedActivity(25.0),
            1e-6
        )
    }

    @Test
    fun testCarbCurveComponentDataWithDelayAndDecay() {
        val data = CarbCurveComponentData(
            weight = 100,
            peakMinutes = Minutes(30),
            delayMinutes = Minutes(15),
            decayMinutes = Minutes(45)
        )
        org.junit.Assert.assertEquals(100, data.weight)
        org.junit.Assert.assertEquals(30.toShort(), data.peakMinutes.value)
        org.junit.Assert.assertEquals(15.toShort(), data.delayMinutes.value)
        org.junit.Assert.assertEquals(45.toShort(), data.decayMinutes.value)
    }
}