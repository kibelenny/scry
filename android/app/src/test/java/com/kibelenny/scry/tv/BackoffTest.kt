package com.kibelenny.scry.tv

import kotlin.test.Test
import kotlin.test.assertEquals

class BackoffTest {
    @Test
    fun doublesFromOneSecondUpToFifteen() {
        assertEquals(listOf(1_000L, 2_000L, 4_000L, 8_000L, 15_000L, 15_000L), (0..5).map(::reconnectDelayMs))
    }

    @Test
    fun neverOverflowsOrGoesNegative() {
        assertEquals(15_000L, reconnectDelayMs(1_000))
        assertEquals(1_000L, reconnectDelayMs(-3))
    }
}
