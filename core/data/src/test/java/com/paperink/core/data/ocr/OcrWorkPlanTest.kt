package com.paperink.core.data.ocr

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The battery rule, decided in one place. WorkManager will not build an expedited request that
 * also carries a battery constraint, so the two cases have to be chosen between, not combined.
 */
class OcrWorkPlanTest {

    @Test
    fun `a full battery reads the book now`() {
        val plan = OcrWorkPlan.forBattery(percent = 90, charging = false)
        assertTrue(plan.expedited)
        assertFalse(plan.requiresBatteryNotLow)
    }

    @Test
    fun `a low battery waits`() {
        val plan = OcrWorkPlan.forBattery(percent = 8, charging = false)
        assertFalse(plan.expedited)
        assertTrue(plan.requiresBatteryNotLow)
    }

    @Test
    fun `charging is never low, whatever the number says`() {
        val plan = OcrWorkPlan.forBattery(percent = 5, charging = true)
        assertTrue(plan.expedited)
    }

    @Test
    fun `an unknown battery level is treated as not low`() {
        val plan = OcrWorkPlan.forBattery(percent = null, charging = false)
        assertTrue(plan.expedited)
    }

    @Test
    fun `the threshold itself is not low`() {
        val plan = OcrWorkPlan.forBattery(OcrWorkPlan.LOW_BATTERY_PERCENT, charging = false)
        assertTrue(plan.expedited)
    }
}
