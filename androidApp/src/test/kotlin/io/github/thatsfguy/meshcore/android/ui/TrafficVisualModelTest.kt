package io.github.thatsfguy.meshcore.android.ui.screens

import io.github.thatsfguy.meshcore.engine.LastRxPacket
import io.github.thatsfguy.meshcore.engine.RxPacketRecord
import io.github.thatsfguy.meshcore.engine.RxChannelMessageRef
import io.github.thatsfguy.meshcore.android.storage.MessageEntity
import io.github.thatsfguy.meshcore.presentation.AppMode
import io.github.thatsfguy.meshcore.protocol.ChannelKind
import io.github.thatsfguy.meshcore.protocol.Codes
import io.github.thatsfguy.meshcore.protocol.PathGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrafficVisualModelTest {
    @Test
    fun `rssi bars respect each documented boundary`() {
        assertEquals(listOf(1, 1, 2, 2, 3, 3, 4), listOf(-130, -120, -119, -110, -109, -100, -99).map(::trafficRssiBars))
    }

    @Test
    fun `packet descriptions distinguish relevant types and undecodable frames`() {
        assertTrue(trafficPacketTypeLabel(Codes.PAYLOAD_TYPE_GRP_TXT).contains("GRP_TXT"))
        assertTrue(trafficPacketTypeLabel(Codes.PAYLOAD_TYPE_ADVERT).contains("ADVERT"))
        assertTrue(trafficPacketTypeLabel(Codes.PAYLOAD_TYPE_PATH).contains("PATH"))
        assertTrue(trafficPacketTypeLabel(Codes.PAYLOAD_TYPE_GRP_TXT, false).contains("não decodificável"))
        assertTrue(trafficPacketDescription(Codes.PAYLOAD_TYPE_PATH, true).contains("retorno"))
        assertEquals("Roteamento indisponível", trafficRouteType(1, false))
        assertEquals("Flood", trafficRouteType(1, true))
        assertEquals("Rota direta", trafficRouteType(2, true))
    }

    @Test
    fun `only exact accessible stored channel message is shown`() {
        val ref = RxChannelMessageRef("radio", 0, "key")
        val message = MessageEntity(
            selfKey = "radio", kind = "ch", peerKey = "0", senderName = "Ana", text = "Olá",
            timestamp = 1, receivedAt = 1, outgoing = false, status = 0, ackHash = null, contentKey = "key", snr = null,
        )
        fun visible(
            r: RxChannelMessageRef? = ref, m: MessageEntity? = message, key: String = "radio",
            blocked: Set<String> = emptySet(), mode: AppMode = AppMode.Full,
            kind: ChannelKind? = ChannelKind.Public, available: Boolean = true,
        ) = trafficChannelMessage(r, m, key, blocked, mode, kind, available)
        assertEquals(message, visible())
        assertNull(visible(m = null))
        assertNull(visible(r = null))
        assertNull(visible(key = "other"))
        assertNull(visible(m = message.copy(contentKey = "different")))
        assertNull(visible(m = message.copy(peerKey = "1")))
        assertNull(visible(m = message.copy(kind = "dm")))
        assertNull(visible(blocked = setOf("ana")))
        assertNull(visible(available = false))
        assertNull(visible(mode = AppMode.Simple))
        assertNull(visible(mode = AppMode.Simple, kind = null))
        assertEquals(message, visible(mode = AppMode.Simple, kind = ChannelKind.Private))
        assertEquals("Olá", trafficMessageText(message, "Eu", "radio"))
    }

    private fun packet(
        time: Long = 100_000,
        path: String = "aabbcc",
        width: Int = 1,
        hops: Int = 3,
        route: Int = 1,
        type: Int = Codes.PAYLOAD_TYPE_GRP_TXT,
        snr: Double = 4.5,
    ) = LastRxPacket(type, route, hops, null, path, width, snr, -100, time)

    @Test
    fun `signal series includes only the last minute in timestamp order`() {
        val now = 100_000L
        val records = listOf(
            RxPacketRecord(1, packet(time = now + 1)),
            RxPacketRecord(2, packet(time = now, snr = Double.NaN)),
            RxPacketRecord(3, packet(time = now - 60_001)),
            RxPacketRecord(4, packet(time = now - 60_000)),
        )
        val samples = trafficSignalSamples(records, now)
        assertEquals(listOf(40_000L, 100_000L), samples.map { it.timestampMillis })
        assertEquals(4.5, samples.first().snr!!, 0.0)
        assertNull(samples.last().snr)
        assertTrue(trafficSignalSamples(records, now + 60_002).isEmpty())
    }

    @Test
    fun `empty seconds stay empty as the window advances without packets`() {
        val now = 100_000L
        val sample = TrafficSignalSample(now, -100, 0.0)
        val current = trafficSignalSlots(listOf(sample), now)
        assertEquals(60, current.size)
        assertEquals(sample, current.last().single())
        assertTrue(current.dropLast(1).all { it.isEmpty() })
        val later = trafficSignalSlots(listOf(sample), now + 1_000)
        assertTrue(later.last().isEmpty())
        assertEquals(sample, later[58].single())
        assertTrue(trafficSignalSlots(listOf(sample), now + 60_001).all { it.isEmpty() })
    }

    @Test
    fun `slots retain real zero and missing snr separately`() {
        val now = 100_000L
        val zero = TrafficSignalSample(now, -90, 0.0)
        val missing = TrafficSignalSample(now - 2_000, -100, null)
        val slots = trafficSignalSlots(listOf(zero, missing, TrafficSignalSample(now + 1, -50, 9.0)), now)
        assertEquals(0.0, slots[59].single().snr!!, 0.0)
        assertTrue(slots[58].isEmpty())
        assertNull(slots[57].single().snr)
    }

    @Test
    fun `known adjacent hops form directed segments but missing positions remain gaps`() {
        val contacts = listOf(
            PathGeometry.PositionedContact("aa01", "A", 10.0, 20.0),
            PathGeometry.PositionedContact("bb01", "B", null, null),
            PathGeometry.PositionedContact("cc01", "C", 11.0, 21.0),
        )
        val sketch = trafficReceivedSketch(packet(), contacts, "Rádio", 12.0, 22.0)!!
        assertNull(sketch.nodes[0].point)
        assertNull(sketch.nodes[2].point)
        assertEquals(1, sketch.segments.size)
        assertEquals(sketch.nodes[3].point, sketch.segments.single().from)
        assertEquals(sketch.nodes[4].point, sketch.segments.single().to)
        val full = trafficReceivedSketch(packet(path = "aacc", hops = 2), contacts, "Rádio", 12.0, 22.0)!!
        assertEquals(2, full.segments.size)
        assertEquals(full.nodes[1].point, full.segments.first().from)
        assertEquals(full.nodes[2].point, full.segments.first().to)
    }

    @Test
    fun `ambiguous hash and missing coordinates never become a point or bridge`() {
        val contacts = listOf(
            PathGeometry.PositionedContact("aa01", "A", 10.0, 20.0),
            PathGeometry.PositionedContact("bb01", "B", 10.1, 20.1),
            PathGeometry.PositionedContact("bb02", "B2", 10.2, 20.2),
            PathGeometry.PositionedContact("cc01", "C", 11.0, 21.0),
        )
        val sketch = trafficReceivedSketch(packet(), contacts, "Rádio", null, null)!!
        assertNull(sketch.nodes[2].point)
        assertTrue(sketch.segments.isEmpty())
    }

    @Test
    fun `only valid flooded non-trace paths represent travelled hops`() {
        val contacts = listOf(PathGeometry.PositionedContact("aabb01", "A", 10.0, 20.0))
        fun sketch(p: LastRxPacket) = trafficReceivedSketch(p, contacts, "Rádio", 11.0, 21.0)
        assertEquals(1, sketch(packet(path = "aabb", width = 2, hops = 1, route = 0))!!.segments.size)
        assertNull(sketch(packet(route = 2)))
        assertNull(sketch(packet(route = 3)))
        assertNull(sketch(packet(type = Codes.PAYLOAD_TYPE_TRACE)))
        assertNull(sketch(packet(path = "aa", width = 2, hops = 1)))
        assertNull(sketch(packet(path = "zz", hops = 1)))
        assertNull(sketch(packet(hops = 0)))
        assertNull(sketch(packet().copy(parsed = false)))
    }
}
