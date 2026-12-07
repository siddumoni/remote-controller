package com.siddu.remote.ir

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrequencyValidatorTest {

    @Test
    fun `frequency inside a supported range is accepted unchanged`() {
        val result = FrequencyValidator.resolve(38_000, listOf(FrequencyRange(30_000, 60_000)))
        assertEquals(FrequencyResolution.Accepted(38_000), result)
    }

    @Test
    fun `range boundaries are inclusive`() {
        val ranges = listOf(FrequencyRange(38_000, 38_000))
        assertEquals(FrequencyResolution.Accepted(38_000), FrequencyValidator.resolve(38_000, ranges))
    }

    @Test
    fun `any of several ranges may match`() {
        val ranges = listOf(FrequencyRange(20_000, 25_000), FrequencyRange(37_000, 39_000))
        assertTrue(FrequencyValidator.resolve(38_000, ranges) is FrequencyResolution.Accepted)
    }

    @Test
    fun `slightly outside a range is clamped to the nearest edge`() {
        val result = FrequencyValidator.resolve(38_000, listOf(FrequencyRange(33_000, 36_000)))
        assertEquals(FrequencyResolution.Adjusted(hz = 36_000, requestedHz = 38_000), result)
    }

    @Test
    fun `far outside every range is rejected`() {
        val result = FrequencyValidator.resolve(38_000, listOf(FrequencyRange(20_000, 25_000)))
        assertTrue(result is FrequencyResolution.Rejected)
    }

    @Test
    fun `non-positive frequency is rejected`() {
        assertTrue(FrequencyValidator.resolve(0, listOf(FrequencyRange(30_000, 60_000))) is FrequencyResolution.Rejected)
        assertTrue(FrequencyValidator.resolve(-5, emptyList()) is FrequencyResolution.Rejected)
    }

    @Test
    fun `when the phone reports no ranges the frequency cannot be checked and is accepted`() {
        assertEquals(FrequencyResolution.Accepted(38_000), FrequencyValidator.resolve(38_000, emptyList()))
    }
}
