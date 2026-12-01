package io.github.thatsfguy.meshcore.android.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class TrafficActivityTest {
    @Test
    fun `traffic rate uses a fixed five minute window`() {
        val now = 1_000_000L

        assertEquals(
            2,
            recentTrafficPacketCount(
                listOf(now - 300_001L, now - 300_000L, now - 60_000L, now + 1L),
                now,
            ),
        )
    }

    @Test
    fun `mesh state rests when there are no recent packets`() {
        assertEquals("Repouso", meshLoadLabel(0))
    }

    @Test
    fun `mesh state changes according to received packet rate`() {
        assertEquals("Tranquila", meshLoadLabel(1))
        assertEquals("Ativa", meshLoadLabel(10))
        assertEquals("Ocupada", meshLoadLabel(40))
        assertEquals("Sobrecarregada", meshLoadLabel(100))
    }
}
