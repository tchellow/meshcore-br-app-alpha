package io.github.thatsfguy.meshcore.android.ui.screens

import io.github.thatsfguy.meshcore.engine.LastRxPacket
import io.github.thatsfguy.meshcore.protocol.Codes
import org.junit.Assert.assertEquals
import org.junit.Test

class TrafficActivityTest {
    private fun packet(route: Int, hops: Int, path: String, type: Int = Codes.PAYLOAD_TYPE_GRP_TXT, parsed: Boolean = true) =
        LastRxPacket(type, route, hops, null, path, 1, 4.0, -100, 1, parsed = parsed)

    @Test
    fun `only flood arrival paths prove direct or retransmitted traffic`() {
        assertEquals(TrafficArrival.Direct, trafficArrival(packet(1, 0, "")))
        assertEquals(TrafficArrival.Repeated, trafficArrival(packet(0, 2, "aabb")))
        assertEquals(TrafficArrival.Unknown, trafficArrival(packet(2, 0, "")))
        assertEquals(TrafficArrival.Unknown, trafficArrival(packet(3, 2, "aabb")))
        assertEquals(TrafficArrival.Unknown, trafficArrival(packet(1, 1, "aa", Codes.PAYLOAD_TYPE_TRACE)))
        assertEquals(TrafficArrival.Unknown, trafficArrival(packet(1, 1, "")))
        assertEquals(TrafficArrival.Unknown, trafficArrival(packet(1, 1, "zz")))
        assertEquals(TrafficArrival.Unknown, trafficArrival(packet(1, 0, "", parsed = false)))
    }

    @Test
    fun `a newly received packet changes the observed activity immediately`() {
        val now = 1_000_000L
        assertEquals(0, recentTrafficPacketCount(emptyList(), now))
        assertEquals(1, recentTrafficPacketCount(listOf(now), now))
    }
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
