package io.github.thatsfguy.meshcore.android.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.github.thatsfguy.meshcore.android.ui.MeshCoreViewModel
import io.github.thatsfguy.meshcore.android.storage.MessageEntity
import io.github.thatsfguy.meshcore.engine.LastRxPacket
import io.github.thatsfguy.meshcore.engine.RxPacketRecord
import io.github.thatsfguy.meshcore.engine.TxPacketRecord
import io.github.thatsfguy.meshcore.protocol.Codes
import io.github.thatsfguy.meshcore.protocol.NodeDiscovery
import io.github.thatsfguy.meshcore.protocol.PathCodec
import io.github.thatsfguy.meshcore.protocol.PathGeometry
import io.github.thatsfguy.meshcore.util.hexToBytesOrNull
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.io.IOException
import android.widget.Toast

private data class TrafficHistoryItem(
    val key: String,
    val transmitted: Boolean,
    val type: String,
    val timestampMillis: Long,
    val route: String,
    val measurement: String,
    val packet: LastRxPacket? = null,
    val channelName: String? = null,
    val channelMessage: MessageEntity? = null,
    val messageText: String? = null,
)

@Composable
fun TrafficScreen(vm: MeshCoreViewModel, nav: NavController) {
    val capture by vm.trafficCaptureState.collectAsState()
    val rxHistory = capture.records
    val lastRxPacket = rxHistory.lastOrNull()?.packet
    val txHistory by vm.txPacketHistory.collectAsState()
    val liveContacts by vm.liveContacts.collectAsState()
    val liveChannels by vm.liveChannels.collectAsState()
    val dbContacts by vm.dbContacts.collectAsState()
    val self by vm.selfInfo.collectAsState()
    val filteredNames by vm.filteredChannelNames.collectAsState()
    val mode by vm.prefs.appModeFlow.collectAsState()
    val channelKinds by vm.channelKinds.collectAsState()
    val refs = remember(rxHistory) { rxHistory.mapNotNull { it.channelMessage }.distinct() }
    val messageFlow = remember(vm, refs) { vm.trafficChannelMessages(refs) }
    val channelMessages by messageFlow.collectAsState(initial = emptyList())
    val nowMillis by produceState(initialValue = System.currentTimeMillis(), key1 = rxHistory, key2 = capture.paused) {
        value = System.currentTimeMillis()
        while (!capture.paused) {
            delay(15_000L)
            value = System.currentTimeMillis()
        }
    }
    val timeFormat = remember { SimpleDateFormat("HH:mm:ss", Locale("pt", "BR")) }

    val received = rxHistory
    val validMeasurements = received.filter { it.packet.snr.isFinite() }
    val averageSnr = validMeasurements.map { it.packet.snr }.averageOrNull()
    val averageRssi = received.map { it.packet.rssi.toDouble() }.averageOrNull()
    // The packet log has RSSI and SNR, not an independent noise-floor
    // sample. RSSI - SNR is therefore presented explicitly as an estimate.
    val averageNoise = validMeasurements.map { it.packet.rssi - it.packet.snr }.averageOrNull()
    val arrivals = received.map { trafficArrival(it.packet) }
    val multiHop = arrivals.count { it == TrafficArrival.Repeated }
    val directRx = arrivals.count { it == TrafficArrival.Direct }
    val unknownRx = arrivals.count { it == TrafficArrival.Unknown }
    val recentRxCount = recentTrafficPacketCount(received.map { it.packet.receivedAtMillis }, nowMillis)
    val packetsPerMinute = recentRxCount / 5.0
    val meshLoad = meshLoadLabel(recentRxCount)
    val namesByKey = remember(liveContacts) {
        liveContacts.values.associate { it.publicKeyHex.lowercase() to it.name }
    }
    val channelsByIndex = remember(liveChannels) { liveChannels.associateBy { it.index } }
    val positionedContacts = remember(dbContacts) {
        dbContacts.map { PathGeometry.PositionedContact(it.keyHex, it.name, it.latitude, it.longitude, it.type) }
    }
    val rxSketch = remember(lastRxPacket, positionedContacts, self) {
        lastRxPacket?.let {
            trafficReceivedSketch(it, positionedContacts, self?.name.orEmpty(), self?.latitude, self?.longitude)
        }
    }
    val history = remember(rxHistory, txHistory, namesByKey, channelsByIndex, channelMessages, self, filteredNames, mode, channelKinds) {
        buildTrafficHistory(
            rxHistory, txHistory.takeLast(150), namesByKey, channelsByIndex,
            channelMessages, self?.publicKeyHex.orEmpty(), self?.name, filteredNames.toSet(), mode, channelKinds,
        )
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = "Tráfego",
                subtitle = "Pacotes recebidos e transmissões do aplicativo",
                vm = vm,
                nav = nav,
                menuActions = emptyList(),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                TrafficRxControls(
                    paused = capture.paused,
                    records = received,
                    onPause = { vm.pauseTrafficCapture(!capture.paused) },
                    onClear = vm::clearTrafficCapture,
                )
            }
            item {
                lastRxPacket?.let { packet ->
                    val lastHop = describeLastHop(packet, liveContacts.values.toList())
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    ) {
                        Column(
                            Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                androidx.compose.material3.Icon(
                                    Icons.Filled.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    "  ÚLTIMO PACOTE RECEBIDO",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Text(
                                trafficPacketTypeLabel(packet.payloadType, packet.parsed),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "${timeFormat.format(Date(packet.receivedAtMillis))} · $lastHop · " +
                                    when {
                                        packet.payloadType == Codes.PAYLOAD_TYPE_TRACE -> "${packet.hopCount} medições de rastreamento"
                                        packet.routeType in 2..3 -> "${packet.hopCount} saltos restantes na rota"
                                        packet.hopCount >= 0 -> "${packet.hopCount} saltos"
                                        else -> "saltos não informados"
                                    },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (packet.snr.isFinite()) {
                                Text(
                                    "${String.format(Locale.US, "%.1f", packet.snr)} dB · ${packet.rssi} dBm",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                "Sinal medido no último salto que chegou a este rádio.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TrafficSignalChart(received, capture.paused)
                            TrafficRouteMap(rxSketch, vm.prefs.mapTilesEnabled)
                        }
                    }
                } ?: Card(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Nenhum pacote RX no histórico de tráfego.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        TrafficSignalChart(received, capture.paused)
                    }
                }
            }

            item {
                val latest = txHistory.lastOrNull()
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("ÚLTIMO PACOTE ENVIADO", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        if (latest == null) {
                            Text("Nenhuma transmissão registrada nesta sessão.", style = MaterialTheme.typography.bodyMedium)
                        } else {
                            Text(latest.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${timeFormat.format(Date(latest.sentAtMillis))} · " +
                                    txTrafficRoute(latest, namesByKey, channelsByIndex),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            latest.payloadBytes?.let {
                                Text("$it B de conteúdo", style = MaterialTheme.typography.bodySmall)
                            }
                            Text("Sinal RSSI/SNR não medido para transmissão.", style = MaterialTheme.typography.bodySmall)
                            Text(
                                "Trajeto efetivo indisponível: o rádio não informou as repetidoras percorridas.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TrafficMetricCard(
                        title = "Malha observada",
                        value = meshLoad,
                        subtitle = if (capture.paused) {
                            "$recentRxCount capturados/5 min · captura pausada"
                        } else if (recentRxCount == 0) {
                            if (received.isEmpty()) "Aguardando pacotes" else "Sem pacotes nos últimos 5 min"
                        } else {
                            "$recentRxCount capturados/5 min · ${String.format(Locale.US, "%.1f", packetsPerMinute)}/min (máx. 300 RX)"
                        },
                        modifier = Modifier.weight(1f),
                        accent = meshLoad == "Sobrecarregada",
                    )
                    TrafficMetricCard(
                        title = "SNR / RSSI médios",
                        value = averageSnr?.let { "${String.format(Locale.US, "%.1f", it)} dB" } ?: "—",
                        subtitle = averageRssi?.let { "${String.format(Locale.US, "%.0f", it)} dBm · ${received.size} RSSI / ${validMeasurements.size} SNR" }
                            ?: "Sem medições válidas",
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TrafficMetricCard(
                        title = "Multissalto recebido",
                        value = multiHop.toString(),
                        subtitle = "$directRx direto / $multiHop retransmitido · $unknownRx desconhecido",
                        modifier = Modifier.weight(1f),
                    )
                    TrafficMetricCard(
                        title = "Ruído médio estimado",
                        value = averageNoise?.let { "${String.format(Locale.US, "%.0f", it)} dBm" } ?: "—",
                        subtitle = "Estimativa RSSI − SNR · ${validMeasurements.size} amostras",
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item {
                Text(
                    "HISTÓRICO RECENTE (${history.size})",
                    modifier = Modifier.padding(top = 8.dp),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelMedium,
                )
                Text(
                    "Até 300 pacotes RX e 150 transmissões. Exportação RX inclui apenas metadados, sem mensagens, caminhos ou chaves. Barras RSSI: ≤−120, −119 a −110, −109 a −100, >−100 dBm (1 a 4 barras).",
                    modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (history.isEmpty()) {
                item {
                    Text(
                        "Nenhum pacote registrado nesta sessão.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                items(history, key = { it.key }) { item ->
                    TrafficHistoryCard(item, timeFormat)
                }
            }
            item { Spacer(Modifier.height(18.dp)) }
        }
    }
}

@Composable
private fun TrafficRxControls(
    paused: Boolean,
    records: List<RxPacketRecord>,
    onPause: () -> Unit,
    onClear: () -> Unit,
) {
    val context = LocalContext.current
    var sharing by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (paused) "Captura RX pausada" else "Captura RX ativa",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelMedium,
        )
        Box {
            IconButton(onClick = { sharing = true }, enabled = records.isNotEmpty()) {
                Icon(Icons.Filled.Share, contentDescription = "Compartilhar pacotes RX")
            }
            DropdownMenu(expanded = sharing, onDismissRequest = { sharing = false }) {
                for (format in TrafficExportFormat.entries) {
                    DropdownMenuItem(
                        text = { Text("Compartilhar ${format.name}") },
                        onClick = {
                            sharing = false
                            try {
                                shareTraffic(context, records, format)
                            } catch (e: IOException) {
                                Toast.makeText(context, "Falha ao compartilhar: ${e.message}", Toast.LENGTH_LONG).show()
                            } catch (e: SecurityException) {
                                Toast.makeText(context, "Sem permissão para compartilhar o arquivo.", Toast.LENGTH_LONG).show()
                            } catch (e: IllegalArgumentException) {
                                Toast.makeText(context, "Não foi possível preparar o arquivo para compartilhamento.", Toast.LENGTH_LONG).show()
                            }
                        },
                    )
                }
            }
        }
        IconButton(
            onClick = onPause,
            modifier = Modifier.semantics {
                contentDescription = if (paused) "Retomar captura RX" else "Pausar captura RX"
            },
        ) {
            val color = MaterialTheme.colorScheme.onSurface
            Canvas(Modifier.size(24.dp)) {
                if (paused) {
                    val triangle = Path().apply {
                        moveTo(size.width * 0.3f, size.height * 0.18f)
                        lineTo(size.width * 0.8f, size.height * 0.5f)
                        lineTo(size.width * 0.3f, size.height * 0.82f)
                        close()
                    }
                    drawPath(triangle, color)
                } else {
                    drawRect(color, Offset(size.width * 0.25f, size.height * 0.18f), Size(size.width * 0.17f, size.height * 0.64f))
                    drawRect(color, Offset(size.width * 0.58f, size.height * 0.18f), Size(size.width * 0.17f, size.height * 0.64f))
                }
            }
        }
        IconButton(onClick = { confirmClear = true }, enabled = records.isNotEmpty()) {
            Icon(Icons.Filled.Delete, contentDescription = "Limpar pacotes RX")
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Limpar pacotes recebidos?") },
            text = { Text("Remove o histórico RX desta tela. Conversas, transmissões, outras telas e arquivos já compartilhados não serão apagados.") },
            confirmButton = {
                TextButton(onClick = { onClear(); confirmClear = false }) { Text("Limpar") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun TrafficMetricCard(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier,
    accent: Boolean = false,
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = if (accent) MaterialTheme.colorScheme.errorContainer
            else MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TrafficHistoryCard(item: TrafficHistoryItem, timeFormat: SimpleDateFormat) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (item.transmitted) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Column(
            Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${if (item.transmitted) "TX" else "RX"} · ${item.type}",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    timeFormat.format(Date(item.timestampMillis)),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item.packet?.let { packet ->
                Text(trafficPacketDescription(packet.payloadType, packet.parsed), style = MaterialTheme.typography.bodySmall)
                Text(
                    "${trafficRouteType(packet.routeType, packet.parsed)} · " +
                        (if (packet.packetSizeBytes > 0) "${packet.packetSizeBytes} B" else "tamanho indisponível") +
                        " · " + when {
                            !packet.parsed -> "saltos indisponíveis"
                            packet.payloadType == Codes.PAYLOAD_TYPE_TRACE -> "${packet.hopCount} medições de rastreamento"
                            packet.routeType in 2..3 -> "${packet.hopCount} saltos restantes"
                            else -> "${packet.hopCount} saltos"
                        },
                    style = MaterialTheme.typography.labelMedium,
                )
                TrafficSignalBars(packet)
                Text("Região: não identificada", style = MaterialTheme.typography.labelSmall)
                if (packet.parsed && packet.pathHex.isNotEmpty() && packet.payloadType != Codes.PAYLOAD_TYPE_TRACE) {
                    val label = if (packet.routeType in 2..3) "Hashes da rota restante" else "Hashes do caminho"
                    Text("$label: ${packet.pathHex.uppercase()}", style = MaterialTheme.typography.labelSmall)
                }
                if (item.channelMessage != null && item.channelName != null) {
                    Text("Canal: ${item.channelName}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${item.channelMessage.senderName?.ifBlank { null } ?: "Autor não informado"}: ${item.messageText}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else if (packet.parsed && packet.payloadType == Codes.PAYLOAD_TYPE_GRP_TXT) {
                    Text("Canal ou conteúdo não decodificado ou indisponível.", style = MaterialTheme.typography.bodySmall)
                }
            }
            Text(item.route, style = MaterialTheme.typography.bodySmall)
            if (item.measurement.isNotBlank()) {
                Text(item.measurement, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun TrafficSignalBars(packet: LastRxPacket) {
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        SignalStrengthBars(packet.rssi)
        val snr = if (packet.snr.isFinite()) String.format(Locale.US, "%.1f dB", packet.snr) else "não medido"
        Text("  SNR $snr · RSSI ${packet.rssi} dBm", style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
internal fun SignalStrengthBars(rssi: Int?) {
    val bars = rssi?.let(::trafficRssiBars) ?: 0
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(4) { index ->
            Box(
                Modifier.width(4.dp).height((5 + index * 3).dp)
                    .background(if (index < bars) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
            )
        }
    }
}

private fun buildTrafficHistory(
    received: List<RxPacketRecord>,
    transmitted: List<TxPacketRecord>,
    namesByKey: Map<String, String>,
    channelsByIndex: Map<Int, io.github.thatsfguy.meshcore.model.Channel>,
    messages: List<MessageEntity>,
    radioKey: String,
    selfName: String?,
    filteredNames: Set<String>,
    mode: io.github.thatsfguy.meshcore.presentation.AppMode,
    channelKinds: Map<Int, io.github.thatsfguy.meshcore.protocol.ChannelKind>,
): List<TrafficHistoryItem> = buildList {
    val messagesByKey = messages.associateBy { it.contentKey }
    received.forEach { record ->
        val packet = record.packet
        val ref = record.channelMessage.takeIf { packet.parsed && packet.payloadType == Codes.PAYLOAD_TYPE_GRP_TXT }
        val channel = ref?.let { channelsByIndex[it.channelIndex] }?.takeUnless { it.isEmpty }
        val message = trafficChannelMessage(
            ref, ref?.let { messagesByKey[it.contentKey] }, radioKey, filteredNames, mode,
            ref?.let { channelKinds[it.channelIndex] }, channel != null,
        )
        add(
            TrafficHistoryItem(
                key = "rx-${record.sequence}",
                transmitted = false,
                type = trafficPacketTypeLabel(packet.payloadType, packet.parsed),
                timestampMillis = packet.receivedAtMillis,
                route = describePacketPath(packet, namesByKey),
                measurement = "",
                packet = packet,
                channelName = if (message != null) channel?.name?.ifBlank { "Canal ${ref?.channelIndex}" } else null,
                channelMessage = message,
                messageText = message?.let { trafficMessageText(it, selfName, radioKey) },
            ),
        )
    }
    transmitted.forEach { record ->
        add(
            TrafficHistoryItem(
                key = "tx-${record.sequence}",
                transmitted = true,
                type = record.label,
                timestampMillis = record.sentAtMillis,
                route = txTrafficRoute(record, namesByKey, channelsByIndex),
                measurement = record.payloadBytes?.let { "$it B de conteúdo" }.orEmpty(),
            ),
        )
    }
}.sortedByDescending { it.timestampMillis }

private fun txTrafficRoute(
    record: TxPacketRecord,
    namesByKey: Map<String, String>,
    channelsByIndex: Map<Int, io.github.thatsfguy.meshcore.model.Channel>,
): String {
    val destinationKeyHex = record.destinationKeyHex
    val channelIndex = record.channelIndex
    val target = when {
        destinationKeyHex != null -> namesByKey[destinationKeyHex.lowercase()]
            ?: "Nó ${destinationKeyHex.take(8)}"
        channelIndex != null -> channelsByIndex[channelIndex]?.name
            ?.ifBlank { "Canal $channelIndex" } ?: "Canal $channelIndex"
        else -> null
    }
    return listOfNotNull(target, record.routeLabel).joinToString(" · ")
}

private fun describePacketPath(
    packet: io.github.thatsfguy.meshcore.engine.LastRxPacket,
    namesByKey: Map<String, String>,
): String {
    if (!packet.parsed) return "Quadro recebido, mas não decodificável"
    if (packet.payloadType == Codes.PAYLOAD_TYPE_TRACE) return "Rastreamento: trajetória não informada"
    if (packet.routeType in 2..3) return "Rota direta restante; trajetória percorrida não informada"
    if (packet.hopCount == 0) return "Direto (0 saltos) → Este nó"
    if (packet.hopCount < 0) return "Rota não informada pelo pacote"
    val bytes = hexToBytesOrNull(packet.pathHex) ?: return "${packet.hopCount} saltos · hashes indisponíveis"
    if (packet.hashWidth !in 1..3 || bytes.isEmpty()) return "${packet.hopCount} saltos · hashes indisponíveis"
    val hops = PathCodec.resolveHops(bytes, packet.hashWidth, namesByKey)
    val names = hops.joinToString(" → ") { it.label }
    return if (names.isBlank()) "${packet.hopCount} saltos · repetidoras não identificadas"
    else "$names → Este nó"
}

private fun describeLastHop(
    packet: io.github.thatsfguy.meshcore.engine.LastRxPacket,
    contacts: List<io.github.thatsfguy.meshcore.model.Contact>,
): String {
    if (!packet.parsed) return "Quadro não decodificável"
    if (packet.payloadType == Codes.PAYLOAD_TYPE_TRACE || packet.routeType in 2..3) {
        return "Último salto não identificado"
    }
    if (packet.hopCount == 0) return "Direto (0 saltos)"
    val hash = packet.lastHopHashHex ?: return "Último salto não identificado"
    val matches = NodeDiscovery.matching(hash, contacts.filter { it.type == Codes.ADV_TYPE_REPEATER }) {
        it.publicKeyHex
    }
    return when (matches.size) {
        1 -> "Último salto: ${matches.single().name.ifBlank { "Repetidor sem nome" }}"
        0 -> "Último salto: repetidor não identificado"
        else -> "Último salto: hash ambíguo"
    }
}

internal fun recentTrafficPacketCount(receivedAtMillis: List<Long>, nowMillis: Long): Int =
    receivedAtMillis.count { it in (nowMillis - 5 * 60_000L)..nowMillis }

internal fun meshLoadLabel(recentPacketCount: Int): String = when {
    recentPacketCount <= 0 -> "Repouso"
    recentPacketCount / 5.0 < 2.0 -> "Tranquila"
    recentPacketCount / 5.0 < 8.0 -> "Ativa"
    recentPacketCount / 5.0 < 20.0 -> "Ocupada"
    else -> "Sobrecarregada"
}

private fun List<Double>.averageOrNull(): Double? =
    takeIf { values -> values.isNotEmpty() }?.average()?.takeIf { it.isFinite() }

internal fun trafficPacketTypeLabel(type: Int, parsed: Boolean = true): String {
    if (!parsed) return "Quadro não decodificável"
    return when (type) {
        Codes.PAYLOAD_TYPE_REQ -> "Solicitação"
        Codes.PAYLOAD_TYPE_RESPONSE -> "Resposta"
        Codes.PAYLOAD_TYPE_TXT_MSG -> "Mensagem direta"
        Codes.PAYLOAD_TYPE_ACK -> "Confirmação (ACK)"
        Codes.PAYLOAD_TYPE_ADVERT -> "ADVERT · Anúncio de dispositivo"
        Codes.PAYLOAD_TYPE_GRP_TXT -> "GRP_TXT · Mensagem de canal"
        Codes.PAYLOAD_TYPE_GRP_DATA -> "Dados de canal"
        Codes.PAYLOAD_TYPE_ANON_REQ -> "Solicitação anônima"
        Codes.PAYLOAD_TYPE_PATH -> "PATH · Retorno de rota"
        Codes.PAYLOAD_TYPE_TRACE -> "Rastreamento de rota"
        Codes.PAYLOAD_TYPE_MULTIPART -> "Pacote multipartes"
        Codes.PAYLOAD_TYPE_CONTROL -> "Controle"
        Codes.PAYLOAD_TYPE_RAW_CUSTOM -> "Dados personalizados"
        else -> "Pacote desconhecido (tipo $type)"
    }
}
