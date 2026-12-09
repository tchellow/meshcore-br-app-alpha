package io.github.thatsfguy.meshcore.android.ui.screens

import io.github.thatsfguy.meshcore.engine.LastRxPacket
import io.github.thatsfguy.meshcore.engine.RxPacketRecord
import io.github.thatsfguy.meshcore.protocol.Codes
import io.github.thatsfguy.meshcore.protocol.PathGeometry
import io.github.thatsfguy.meshcore.protocol.PathSketch
import io.github.thatsfguy.meshcore.util.hexToBytesOrNull
import io.github.thatsfguy.meshcore.util.isPlausiblePosition

internal const val TRAFFIC_SIGNAL_WINDOW_MS = 60_000L

internal data class TrafficSignalSample(
    val timestampMillis: Long,
    val rssi: Int,
    val snr: Double?,
)

internal fun trafficSignalSamples(records: List<RxPacketRecord>, nowMillis: Long): List<TrafficSignalSample> =
    records.asSequence()
        .map { it.packet }
        .filter { it.receivedAtMillis in (nowMillis - TRAFFIC_SIGNAL_WINDOW_MS)..nowMillis }
        .map { TrafficSignalSample(it.receivedAtMillis, it.rssi, it.snr.takeIf(Double::isFinite)) }
        .sortedBy { it.timestampMillis }
        .toList()

internal fun trafficSignalSlots(samples: List<TrafficSignalSample>, nowMillis: Long): List<List<TrafficSignalSample>> {
    val slots = List(60) { mutableListOf<TrafficSignalSample>() }
    for (sample in samples) {
        val age = nowMillis - sample.timestampMillis
        if (age in 0..TRAFFIC_SIGNAL_WINDOW_MS) {
            val index = 59 - (age / 1_000L).coerceAtMost(59L).toInt()
            slots[index].add(sample)
        }
    }
    return slots
}

/**
 * Only flooded packets accumulate the path they have travelled; direct packets
 * carry the remaining route, and TRACE uses its path bytes for SNR readings.
 */
internal fun trafficReceivedSketch(
    packet: LastRxPacket,
    contacts: List<PathGeometry.PositionedContact>,
    selfName: String,
    selfLatitude: Double?,
    selfLongitude: Double?,
): PathSketch.Sketch? {
    if (!packet.parsed || packet.routeType !in 0..1 || packet.payloadType == Codes.PAYLOAD_TYPE_TRACE) return null
    if (packet.hashWidth !in 1..4 || packet.hopCount <= 0) return null
    val bytes = hexToBytesOrNull(packet.pathHex) ?: return null
    if (bytes.size != packet.hopCount * packet.hashWidth) return null
    val hops = PathGeometry.plot(bytes, packet.hashWidth, contacts).hops
    val nodes = buildList {
        add(PathSketch.Node("Origem não identificada", null, null, "origem não identificada", isEndpoint = true))
        for (hop in hops) {
            val point = if (hop.isPlotted) PathSketch.Point(hop.latitude!!, hop.longitude!!) else null
            add(
                PathSketch.Node(
                    label = hop.name?.takeIf { it.isNotBlank() } ?: hop.hashHex,
                    point = point,
                    certainty = if (point != null) PathSketch.Certainty.Known else null,
                    reason = hop.gap?.let(PathGeometry::gapReason),
                    nodeType = hop.type,
                ),
            )
        }
        val selfPoint = if (isPlausiblePosition(selfLatitude, selfLongitude)) {
            PathSketch.Point(selfLatitude!!, selfLongitude!!)
        } else null
        add(
            PathSketch.Node(
                selfName.ifBlank { "Este rádio" }, selfPoint,
                if (selfPoint != null) PathSketch.Certainty.Known else null,
                if (selfPoint == null) "posição não informada" else null,
                isEndpoint = true,
            ),
        )
    }
    val segments = nodes.zipWithNext().mapNotNull { (from, to) ->
        val start = from.point
        val end = to.point
        if (start != null && end != null) {
            PathSketch.Segment(start, end, PathSketch.Style.Solid)
        } else null
    }
    return PathSketch.Sketch(nodes, segments)
}
