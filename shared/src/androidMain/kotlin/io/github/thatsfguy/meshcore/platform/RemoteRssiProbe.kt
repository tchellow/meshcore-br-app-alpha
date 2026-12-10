package io.github.thatsfguy.meshcore.platform

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/** Serializes RSSI reads with writes and never reuses a timed-out callback. */
internal class RemoteRssiProbe(
    private val lock: Mutex,
    private val pending: PendingGattOps,
    private val log: (String) -> Unit,
) {
    private var abandoned = false

    suspend fun read(start: () -> Boolean): Int? = lock.withLock {
        if (abandoned) return@withLock null
        var started = false
        var completed = false
        try {
            val result = withTimeoutOrNull(2_000) {
                pending.await<Int?>(PendingGattOps.Slot.RemoteRssi) {
                    started = start()
                    if (!started) pending.succeed(PendingGattOps.Slot.RemoteRssi, null)
                }.also { completed = true }
            }
            if (!started) log("BLE RSSI request was not accepted")
            else if (!completed) log("BLE RSSI request timed out; unavailable until reconnect")
            result
        } catch (e: IllegalStateException) {
            log("BLE RSSI unavailable: ${e.message}")
            null
        } catch (e: SecurityException) {
            log("BLE RSSI permission unavailable: ${e.message}")
            null
        } finally {
            // A late Android callback has no request ID. Do not start another
            // read on this GATT after timeout or cancellation.
            if (started && !completed) abandoned = true
        }
    }

    fun onResult(rssi: Int, success: Boolean) {
        if (!success || rssi == 127) log("BLE RSSI read unavailable")
        pending.succeed(PendingGattOps.Slot.RemoteRssi, rssi.takeIf { success && it != 127 })
    }
}
