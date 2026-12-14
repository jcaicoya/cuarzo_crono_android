package com.cuarzopolar.cuarzocrono.ui

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProportionsTest {

    @Test
    fun referenceIsTheShorterSide() {
        assertEquals(360.dp, ScreenMetrics.forWindow(360.dp, 800.dp).reference)
    }

    @Test
    fun rotationKeepsTheReference() {
        assertEquals(ScreenMetrics.forWindow(360.dp, 800.dp), ScreenMetrics.forWindow(800.dp, 360.dp))
    }

    @Test
    fun iosReferenceKeepsTheIosSizes() {
        val metrics = ScreenMetrics(ScreenMetrics.DESIGN_REFERENCE)
        assertEquals(1f, metrics.scale, 0f)
        assertEquals(17f, metrics(Proportion.Body).value, 0.1f)
        assertEquals(34f, metrics(Proportion.LargeTitle).value, 0.1f)
        assertEquals(44f, metrics(Proportion.ListRowHeight).value, 0.1f)
        assertEquals(36f, metrics(Proportion.StepButton).value, 0.1f)
    }

    @Test
    fun smallAndroidPhoneIsCloseToMaterialDefaults() {
        val metrics = ScreenMetrics(360.dp)
        assertEquals(16f, metrics(Proportion.Body).value, 0.5f)
    }

    @Test
    fun sizesGrowInProportionToTheScreen() {
        val small = ScreenMetrics(400.dp)
        val large = ScreenMetrics(1000.dp)
        for (proportion in Proportion.entries) {
            assertEquals(2.5f, large(proportion) / small(proportion), 0.0001f)
        }
        assertEquals(2.5f, large.scale / small.scale, 0.0001f)
    }

    @Test
    fun everyProportionIsAFraction() {
        assertTrue(Proportion.entries.all { it.fraction > 0f && it.fraction < 1f })
    }
}
