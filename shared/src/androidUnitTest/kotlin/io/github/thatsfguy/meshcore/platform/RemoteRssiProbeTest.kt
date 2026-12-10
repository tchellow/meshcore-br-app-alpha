package io.github.thatsfguy.meshcore.platform

import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RemoteRssiProbeTest {
    @Test
    fun readsRealCallbacksAndRejectsFailures() = runTest {
        val pending = PendingGattOps()
        val probe = RemoteRssiProbe(Mutex(), pending) {}
        val result = async { probe.read { true } }
        testScheduler.runCurrent()
        probe.onResult(-72, true)
        assertEquals(-72, result.await())
        val failed = async { probe.read { true } }
        testScheduler.runCurrent()
        probe.onResult(-20, false)
        assertNull(failed.await())
        val unknown = async { probe.read { true } }
        testScheduler.runCurrent()
        probe.onResult(127, true)
        assertNull(unknown.await())
        assertNull(probe.read { false })
    }

    @Test
    fun timeoutOrCancellationPreventsALateCallbackFromBecomingANewReading() = runTest {
        val pending = PendingGattOps()
        val probe = RemoteRssiProbe(Mutex(), pending) {}
        assertNull(probe.read { true })
        probe.onResult(-40, true)
        var startedAgain = false
        assertNull(probe.read { startedAgain = true; true })
        assertFalse(startedAgain)

        val second = RemoteRssiProbe(Mutex(), PendingGattOps()) {}
        val job = launch { second.read { true } }
        testScheduler.runCurrent()
        job.cancelAndJoin()
        assertNull(second.read { startedAgain = true; true })
        assertFalse(startedAgain)
    }

    @Test
    fun aReadWaitsForWritesAndDisconnectUnblocksIt() = runTest {
        val lock = Mutex(locked = true)
        val pending = PendingGattOps()
        val probe = RemoteRssiProbe(lock, pending) {}
        var started = false
        val result = async { probe.read { started = true; true } }
        testScheduler.runCurrent()
        assertFalse(started)
        lock.unlock()
        testScheduler.runCurrent()
        assertTrue(started)
        pending.failAll(IllegalStateException("disconnected"))
        assertNull(result.await())
    }
}
