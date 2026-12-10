package io.github.thatsfguy.meshcore.android.ui.screens

import kotlin.test.Test
import kotlin.test.assertEquals

class ConnectionStatusCardTest {
    @Test
    fun durationUsesMonotonicElapsedSecondsAndNeverGoesNegative() {
        assertEquals("0s", connectionDuration(-1))
        assertEquals("59s", connectionDuration(59))
        assertEquals("1min", connectionDuration(60))
        assertEquals("1h 1min", connectionDuration(3660))
        assertEquals("1d 2h", connectionDuration(93600))
    }

    @Test
    fun bluetoothBarsUseExplicitDbmBands() {
        assertEquals(4, bleSignalBars(-55))
        assertEquals(3, bleSignalBars(-56))
        assertEquals(3, bleSignalBars(-67))
        assertEquals(2, bleSignalBars(-68))
        assertEquals(2, bleSignalBars(-80))
        assertEquals(1, bleSignalBars(-81))
    }
}
