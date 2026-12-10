package io.github.thatsfguy.meshcore.android.ui.screens

import io.github.thatsfguy.meshcore.engine.LastRxPacket
import io.github.thatsfguy.meshcore.engine.RxPacketRecord
import io.github.thatsfguy.meshcore.engine.RxChannelMessageRef
import io.github.thatsfguy.meshcore.android.storage.MessageEntity
import io.github.thatsfguy.meshcore.presentation.AppMode
import io.github.thatsfguy.meshcore.presentation.AppModes
import io.github.thatsfguy.meshcore.presentation.DmRequest
import io.github.thatsfguy.meshcore.protocol.AnyReaction
import io.github.thatsfguy.meshcore.protocol.BlockList
import io.github.thatsfguy.meshcore.protocol.ChannelKind
import io.github.thatsfguy.meshcore.protocol.Quoting
import io.github.thatsfguy.meshcore.protocol.Codes
import io.github.thatsfguy.meshcore.protocol.PathGeometry
import io.github.thatsfguy.meshcore.protocol.PathSketch
import io.github.thatsfguy.meshcore.util.hexToBytesOrNull
import io.github.thatsfguy.meshcore.util.isPlausiblePosition

internal const val TRAFFIC_SIGNAL_WINDOW_MS = 60_000L

internal enum class TrafficArrival { Direct, Repeated, Unknown }

internal fun trafficArrival(packet: LastRxPacket): TrafficArrival {
    if (!packet.parsed || packet.routeType !in 0..1 ||
        packet.payloadType == Codes.PAYLOAD_TYPE_TRACE || packet.hopCount !in 0..63 ||
        packet.hashWidth !in 1..4
    ) return TrafficArrival.Unknown
    val path = if (packet.pathHex.isEmpty()) byteArrayOf()
        else hexToBytesOrNull(packet.pathHex) ?: return TrafficArrival.Unknown
    if (path.size != packet.hopCount * packet.hashWidth) return TrafficArrival.Unknown
    return if (packet.hopCount == 0) TrafficArrival.Direct else TrafficArrival.Repeated
}

/** Indicative RSSI ranges, not a radio measurement or a signal quality guarantee. */
internal fun trafficRssiBars(rssi: Int): Int = when {
    rssi <= -120 -> 1
    rssi <= -110 -> 2
    rssi <= -100 -> 3
    else -> 4
}

internal fun trafficChannelMessage(
    ref: RxChannelMessageRef?,
    message: MessageEntity?,
    radioKey: String,
    filteredNames: Set<String>,
    mode: AppMode,
    channelKind: ChannelKind?,
    channelAvailable: Boolean,
): MessageEntity? {
    if (ref == null || message == null || !channelAvailable || radioKey.isEmpty()) return null
    if (ref.radioKeyHex != radioKey || message.selfKey != radioKey ||
        message.kind != "ch" || message.peerKey != ref.channelIndex.toString() ||
        message.contentKey != ref.contentKey
    ) return null
    if (BlockList.isFilteredChannelName(message.senderName, filteredNames)) return null
    if (mode == AppMode.Simple && channelKind == null) return null
    if (!AppModes.showsThread(mode, true, channelKind, null)) return null
    return message
}

internal fun trafficPacketDescription(type: Int, parsed: Boolean): String = when {
    !parsed -> "O cabeçalho ou caminho não pôde ser decodificado."
    type == Codes.PAYLOAD_TYPE_GRP_TXT -> "Mensagem de canal; o nome do autor não é autenticado."
    type == Codes.PAYLOAD_TYPE_ADVERT -> "Anúncio de presença de um nó; identidade somente após verificação da assinatura."
    type == Codes.PAYLOAD_TYPE_PATH -> "Pacote de retorno de rota; o conteúdo pode estar criptografado."
    else -> "Pacote recebido pela malha."
}

internal fun trafficMessageText(message: MessageEntity, selfName: String?, selfKey: String): String {
    DmRequest.parse(message.text)?.let {
        return DmRequest.describe(it, message.senderName, message.outgoing, selfName, selfKey)
    }
    AnyReaction.emojiOf(message.text)?.let { return "$it reagiu" }
    return Quoting.previewBody(message.text)
}

internal fun trafficRouteType(routeType: Int, parsed: Boolean): String = when {
    !parsed -> "Roteamento indisponível"
    routeType == 0 -> "Flood com transporte"
    routeType == 1 -> "Flood"
    routeType == 2 -> "Rota direta"
    routeType == 3 -> "Rota direta com transporte"
    else -> "Roteamento desconhecido"
}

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
