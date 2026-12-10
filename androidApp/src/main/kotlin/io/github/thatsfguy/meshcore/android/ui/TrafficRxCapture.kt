package io.github.thatsfguy.meshcore.android.ui

import io.github.thatsfguy.meshcore.engine.RxPacketRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class TrafficRxState(
    val paused: Boolean = false,
    val records: List<RxPacketRecord> = emptyList(),
)

internal class TrafficRxCapture {
    private val mutable = MutableStateFlow(TrafficRxState())
    val state: StateFlow<TrafficRxState> = mutable.asStateFlow()
    private var lastSequence = 0L
    private var session: Long? = null

    fun resetSource() {
        lastSequence = 0L
        session = null
        mutable.value = mutable.value.copy(records = emptyList())
    }

    fun accept(history: List<RxPacketRecord>) {
        if (history.isEmpty()) {
            resetSource()
            return
        }
        val currentSession = history.last().session
        if (session != currentSession) {
            resetSource()
            session = currentSession
        }
        val latest = history.maxOf { it.sequence }
        val current = mutable.value
        if (!current.paused) {
            val updates = history.associateBy { it.sequence }
            val existing = current.records.map { updates[it.sequence] ?: it }
            val added = history.filter { it.sequence > lastSequence }
            mutable.value = current.copy(records = (existing + added).takeLast(300))
        }
        lastSequence = maxOf(lastSequence, latest)
    }

    fun setPaused(paused: Boolean) {
        mutable.value = mutable.value.copy(paused = paused)
    }

    fun clear() {
        mutable.value = mutable.value.copy(records = emptyList())
    }
}
