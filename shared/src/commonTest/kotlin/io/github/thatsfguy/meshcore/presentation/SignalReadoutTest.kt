package io.github.thatsfguy.meshcore.presentation

import io.github.thatsfguy.meshcore.protocol.RadioStats
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SignalReadoutTest {

    private fun radio(noise: Int = -112, rssi: Int = -87, snr: Double = 6.5) =
        RadioStats.Radio(noise, rssi, snr, 0, 0)

    private fun packets(received: Long, errors: Long = 0) =
        RadioStats.Packets(received, 5, 0, 0, 0, 0, errors)

    @Test
    fun `a measured noise floor reads as itself`() {
        assertEquals("-112 dBm", SignalReadout.noiseFloor(-112))
    }

    @Test
    fun `zero is the firmware not having measured yet rather than 0 dBm`() {
        // RadioLibWrappers.cpp starts _noise_floor at 0 and resets it there.
        assertEquals("Measuring…", SignalReadout.noiseFloor(0))
    }

    @Test
    fun `the firmware's clamp is not reported as a measurement`() {
        assertEquals("-120 dBm ou menos", SignalReadout.noiseFloor(-120))
        assertEquals("-120 dBm ou menos", SignalReadout.noiseFloor(-125))
    }

    @Test
    fun `the last packet reads as rssi and snr once something has arrived`() {
        assertEquals("-87 dBm · 6.5 dB", SignalReadout.lastPacket(radio(), packets(received = 12)))
    }

    @Test
    fun `nothing received is said rather than shown as zeros`() {
        // With counters: zero received is decisive even if the radio's
        // fields hold leftovers.
        assertEquals(
            "Nada recebido desde que o rádio foi iniciado",
            SignalReadout.lastPacket(radio(), packets(received = 0)),
        )
        // Without counters: the untouched all-zero state.
        assertEquals(
            "Nada recebido desde que o rádio foi iniciado",
            SignalReadout.lastPacket(radio(rssi = 0, snr = 0.0), null),
        )
    }

    @Test
    fun `signal bars require an observed packet rather than placeholder values`() {
        assertFalse(SignalReadout.hasLastPacket(radio(), packets(received = 0)))
        assertFalse(SignalReadout.hasLastPacket(radio(rssi = 0, snr = 0.0), null))
        assertTrue(SignalReadout.hasLastPacket(radio(), null))
        assertTrue(SignalReadout.hasLastPacket(radio(rssi = 0, snr = 0.0), packets(received = 1)))
    }

    @Test
    fun `counters say errors in the singular and plural`() {
        assertEquals("12 recebidos · 5 enviados · 1 erro de recepção", SignalReadout.counters(packets(12, 1)))
        assertEquals("12 recebidos · 5 enviados · 3 erros de recepção", SignalReadout.counters(packets(12, 3)))
        assertNull(SignalReadout.counters(null))
    }

    @Test
    fun `the noise watch ignores unmeasured samples and needs two readings`() {
        val w = SignalReadout.NoiseWatch()
        w.add(0)
        w.add(-112)
        assertNull(w.range())
        w.add(0)
        w.add(-104)
        assertEquals("mín. -112 · máx. -104 dBm em 2 leituras", w.range())
    }

    @Test
    fun `the noise watch keeps only the recent window`() {
        val w = SignalReadout.NoiseWatch()
        w.add(-90) // old spike, will fall out
        repeat(SignalReadout.NoiseWatch.MAX_SAMPLES) { w.add(-115) }
        assertEquals("mín. -115 · máx. -115 dBm em 60 leituras", w.range())
    }
}
