package io.github.thatsfguy.meshcore.android.ui

import io.github.thatsfguy.meshcore.android.ui.screens.PingSummary
import io.github.thatsfguy.meshcore.android.ui.screens.runPingAttempts
import io.github.thatsfguy.meshcore.presentation.Ping
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class RepeaterPingSummaryTest {
    @Test
    fun `only actual replies contribute to readings`() {
        val result = PingSummary.of(listOf(
            Ping.Outcome.Reached(12.0, -5.5, 840),
            Ping.Outcome.NoReply,
            Ping.Outcome.Reached(8.0, 3.0, 160),
            Ping.Outcome.CannotSend("disconnected"),
        ))
        assertEquals(2, result.received)
        assertEquals(listOf(840L, 160L), result.rtt)
        assertEquals(listOf(12.0, 8.0), result.uplink)
        assertEquals(listOf(-5.5, 3.0), result.downlink)
    }

    @Test
    fun `no valid replies yield no invented measurements`() {
        val result = PingSummary.of(listOf(Ping.Outcome.NoReply))
        assertEquals(0, result.received)
        assertEquals(emptyList<Long>(), result.rtt)
        assertEquals(emptyList<Double>(), result.uplink)
        assertEquals(emptyList<Double>(), result.downlink)
    }

    @Test
    fun `five sequential attempts stop immediately on failure or cancellation`() = runBlocking {
        val attempts = mutableListOf<Ping.Outcome>()
        runPingAttempts({ Ping.Outcome.NoReply }, attempts::add)
        assertEquals(5, attempts.size)

        attempts.clear()
        runPingAttempts({ Ping.Outcome.CannotSend("disconnected") }, attempts::add)
        assertEquals(1, attempts.size)

        var calls = 0
        try {
            runPingAttempts({
                calls++
                throw CancellationException("screen closed")
            }, attempts::add)
            throw AssertionError("Cancellation must propagate")
        } catch (_: CancellationException) {
            assertEquals(1, calls)
        }
    }
}
