package io.github.thatsfguy.meshcore.presentation

import io.github.thatsfguy.meshcore.engine.MeshCoreEngine
import io.github.thatsfguy.meshcore.presentation.SignalPoll.View
import io.github.thatsfguy.meshcore.protocol.RadioStats
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SignalPollTest {

    private fun reading(noise: Int) =
        MeshCoreEngine.Stats.Reading(RadioStats.Radio(noise, -87, 6.5, 0, 0), null)

    @Test
    fun `a supporting radio is shown and polled`() {
        // The positive control: the stop rules below would all pass if the
        // poll never showed anything.
        val poll = SignalPoll()
        assertEquals(View.Waiting, poll.view)
        assertTrue(poll.onResult(reading(-112)))
        val shown = assertIs<View.Showing>(poll.view)
        assertEquals(-112, shown.reading.radio.noiseFloorDbm)
        assertNull(shown.range) // one reading is not a range
    }

    @Test
    fun `firmware without the command stops the polling`() {
        val poll = SignalPoll()
        assertFalse(poll.onResult(MeshCoreEngine.Stats.Unsupported))
        assertEquals(View.Unsupported, poll.view)
    }

    @Test
    fun `an error after a reading is not taken as unsupported`() {
        val poll = SignalPoll()
        poll.onResult(reading(-112))
        assertTrue(poll.onResult(MeshCoreEngine.Stats.Unsupported))
        assertIs<View.Showing>(poll.view)
    }

    @Test
    fun `silence before any reading says so and keeps asking`() {
        val poll = SignalPoll()
        assertTrue(poll.onResult(null))
        assertEquals(View.NoAnswer, poll.view)
        // And a later answer replaces it.
        poll.onResult(reading(-110))
        assertIs<View.Showing>(poll.view)
    }

    @Test
    fun `silence after a reading keeps the reading on screen`() {
        val poll = SignalPoll()
        poll.onResult(reading(-112))
        assertTrue(poll.onResult(null))
        assertEquals(-112, assertIs<View.Showing>(poll.view).reading.radio.noiseFloorDbm)
    }

    @Test
    fun `the noise range builds from successive readings`() {
        val poll = SignalPoll()
        poll.onResult(reading(-118))
        poll.onResult(null)
        poll.onResult(reading(0)) // not measured yet: left out of the range
        poll.onResult(reading(-104))
        assertEquals(
            "mín. -118 · máx. -104 dBm em 2 leituras",
            assertIs<View.Showing>(poll.view).range,
        )
    }

    @Test
    fun `noise summary counts real measurements including a single clamped sample`() {
        val poll = SignalPoll()
        assertNull(poll.noiseSummary)
        poll.onResult(reading(0))
        assertNull(poll.noiseSummary)
        poll.onResult(reading(-120))
        assertEquals(SignalReadout.NoiseWatch.Summary(-120, -120, 1), poll.noiseSummary)
        poll.onResult(null)
        poll.onResult(reading(-104))
        assertEquals(SignalReadout.NoiseWatch.Summary(-120, -104, 2), poll.noiseSummary)
        repeat(60) { poll.onResult(reading(-112)) }
        assertEquals(SignalReadout.NoiseWatch.Summary(-112, -112, 60), poll.noiseSummary)
    }

    @Test
    fun `the flat rows and status line follow the view`() {
        val poll = SignalPoll()
        assertEquals("Lendo dados…", poll.statusLine)
        assertEquals(emptyList(), poll.rows)
        poll.onResult(reading(-110))
        assertEquals(null, poll.statusLine)
        assertEquals(listOf("Nível de ruído", "Último pacote recebido"), poll.rows.map { it.label })
        assertEquals(SignalReadout.noiseFloor(-110), poll.rows[0].value)
        val silent = SignalPoll().also { it.onResult(null) }
        assertEquals("O rádio não respondeu.", silent.statusLine)
        val old = SignalPoll().also { it.onResult(MeshCoreEngine.Stats.Unsupported) }
        assertEquals("O firmware deste rádio não disponibiliza estatísticas de sinal.", old.statusLine)
    }
}
