package io.github.thatsfguy.meshcore.android.ui

import io.github.thatsfguy.meshcore.engine.LastRxPacket
import io.github.thatsfguy.meshcore.engine.RxChannelMessageRef
import io.github.thatsfguy.meshcore.engine.RxPacketRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrafficRxCaptureTest {
    private fun record(sequence: Long) = RxPacketRecord(
        sequence,
        LastRxPacket(5, 1, 0, null, "", 1, 4.0, -90, sequence),
    )

    @Test
    fun `pause discards new RX and resumes without replaying them`() {
        val capture = TrafficRxCapture()
        capture.accept(listOf(record(1)))
        capture.setPaused(true)
        capture.accept(listOf(record(1), record(2), record(3)))
        assertEquals(listOf(1L), capture.state.value.records.map { it.sequence })
        capture.setPaused(false)
        capture.accept((1L..4L).map(::record))
        assertEquals(listOf(1L, 4L), capture.state.value.records.map { it.sequence })
    }

    @Test
    fun `clear does not resurrect captured or paused packets`() {
        val capture = TrafficRxCapture()
        capture.accept((1L..3L).map(::record))
        capture.clear()
        capture.accept((1L..3L).map(::record))
        assertTrue(capture.state.value.records.isEmpty())
        capture.setPaused(true)
        capture.accept((1L..4L).map(::record))
        capture.clear()
        capture.setPaused(false)
        capture.accept((1L..5L).map(::record))
        assertEquals(listOf(5L), capture.state.value.records.map { it.sequence })
    }

    @Test
    fun `capture retains 300 and updates a known packet without duplicating it`() {
        val capture = TrafficRxCapture()
        capture.accept((1L..301L).map(::record))
        assertEquals(300, capture.state.value.records.size)
        assertEquals(2L, capture.state.value.records.first().sequence)
        val enriched = record(301).copy(channelMessage = RxChannelMessageRef("radio", 0, "key"))
        capture.accept((2L..300L).map(::record) + enriched)
        assertEquals(300, capture.state.value.records.size)
        assertEquals(enriched, capture.state.value.records.last())
        capture.resetSource()
        capture.accept(listOf(record(1)))
        assertEquals(listOf(1L), capture.state.value.records.map { it.sequence })
    }

    @Test
    fun `new transport clears prior readings even when the empty history was skipped`() {
        val capture = TrafficRxCapture()
        capture.accept(listOf(record(1).copy(session = 1)))
        capture.accept(listOf(record(2).copy(session = 2)))
        assertEquals(listOf(2L), capture.state.value.records.map { it.sequence })
        capture.setPaused(true)
        capture.accept(listOf(record(3).copy(session = 3)))
        assertTrue(capture.state.value.records.isEmpty())
        capture.setPaused(false)
        capture.accept(listOf(record(3).copy(session = 3), record(4).copy(session = 3)))
        assertEquals(listOf(4L), capture.state.value.records.map { it.sequence })
        capture.accept(emptyList())
        assertTrue(capture.state.value.records.isEmpty())
    }
}
