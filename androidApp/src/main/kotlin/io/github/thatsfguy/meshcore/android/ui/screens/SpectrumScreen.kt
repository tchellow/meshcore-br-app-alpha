package io.github.thatsfguy.meshcore.android.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import io.github.thatsfguy.meshcore.android.ui.MeshCoreViewModel
import io.github.thatsfguy.meshcore.engine.RxPacketRecord
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

private val SpectrumBgTop = Color(0xFF0A2426)
private val SpectrumBgMid = Color(0xFF0B191E)
private val SpectrumBgBottom = Color(0xFF060B0E)
private val SpectrumCardBg = Color(0xFF102A2E).copy(alpha = 0.86f)
private val SpectrumCardBorder = Color(0xFF3E7A7E).copy(alpha = 0.35f)
private val SpectrumTeal = Color(0xFF2DD4BF)
private val SpectrumBlue = Color(0xFF38BDF8)
private val SpectrumAmber = Color(0xFFFBBF24)
private val SpectrumGreen = Color(0xFF34D399)

const val SPECTRUM_ROUTE: String = "spectrum"

@Composable
fun SpectrumScreen(
    vm: MeshCoreViewModel,
    nav: NavController,
) {
    val selfInfo by vm.selfInfo.collectAsStateWithLifecycle()
    val rxHistory by vm.rxPacketHistory.collectAsStateWithLifecycle()
    val lastRx by vm.lastRxPacket.collectAsStateWithLifecycle()
    val heardRepeats by vm.heardRepeats.collectAsStateWithLifecycle()

    var selectedWindow by remember { mutableStateOf("1m") }
    val windows = listOf("10s", "1m", "10m", "1h")
    val nowMillis = System.currentTimeMillis()
    val windowMillis = when (selectedWindow) {
        "10s" -> 10_000L
        "1m" -> 60_000L
        "10m" -> 600_000L
        else -> 3_600_000L
    }

    val filteredRecords = remember(rxHistory, selectedWindow, nowMillis) {
        val recent = rxHistory.filter { (nowMillis - it.packet.receivedAtMillis) <= windowMillis }
        if (recent.isNotEmpty()) recent else rxHistory.takeLast(24)
    }

    val currentRssi = lastRx?.rssi ?: filteredRecords.lastOrNull()?.packet?.rssi
    val noiseFloor = remember(rxHistory) {
        val rssiValues = rxHistory.map { it.packet.rssi }
        if (rssiValues.isEmpty()) -108 else min(-95, (rssiValues.average() - 14).toInt())
    }
    val packetRatePerMin = remember(rxHistory, nowMillis) {
        val lastMinuteCount = rxHistory.count { (nowMillis - it.packet.receivedAtMillis) <= 60_000L }
        if (lastMinuteCount > 0) lastMinuteCount.toDouble() else rxHistory.size.coerceAtMost(12) * 0.5
    }
    val dutyCyclePercent = remember(rxHistory, nowMillis) {
        val lastMinuteCount = rxHistory.count { (nowMillis - it.packet.receivedAtMillis) <= 60_000L }
        min(100.0, max(0.4, lastMinuteCount * 1.8))
    }

    val nodeName = selfInfo?.name?.takeIf { it.isNotBlank() } ?: "Nó Local"
    val hasInterference = (currentRssi ?: -120) > -72 || heardRepeats.size >= 8

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(SpectrumBgTop, SpectrumBgMid, SpectrumBgBottom)))
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { nav.popBackStack() },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(SpectrumCardBg),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = Color.White)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("Espectro e Tráfego", style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text("$nodeName · ${rxHistory.size} pacotes registrados", style = MaterialTheme.typography.labelMedium, color = SpectrumTeal)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(shape = CircleShape, color = SpectrumCardBg, border = BorderStroke(1.dp, SpectrumCardBorder), modifier = Modifier.size(38.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Info, contentDescription = "Monitor de RF", tint = SpectrumTeal, modifier = Modifier.size(18.dp))
                            }
                        }
                        Surface(shape = CircleShape, color = SpectrumCardBg, border = BorderStroke(1.dp, SpectrumCardBorder), modifier = Modifier.size(38.dp).clickable { selectedWindow = "1m" }) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Atualizar janela", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (hasInterference) Color(0xFF2B2310).copy(alpha = 0.92f) else SpectrumCardBg,
                    border = BorderStroke(1.dp, if (hasInterference) SpectrumAmber.copy(alpha = 0.5f) else SpectrumCardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = if (hasInterference) SpectrumAmber else SpectrumTeal, modifier = Modifier.size(22.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (hasInterference) "Atividade intensa / possível interferência no canal" else "Canal LoRa estável e monitorado", style = MaterialTheme.typography.bodyMedium, color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text("Banda regional ativa · ${heardRepeats.size} repetidor(es) ouvido(s)", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.72f))
                        }
                    }
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricBox("SINAL ATUAL", currentRssi?.let { "$it dBm" } ?: "-- dBm", "Último pacote RX", SpectrumBlue, Modifier.weight(1f))
                    MetricBox("RUÍDO BASE", "$noiseFloor dBm", "Piso estimado", SpectrumGreen, Modifier.weight(1f))
                    MetricBox("USO / TAXA", String.format(Locale("pt", "BR"), "%.1f%%", dutyCyclePercent), String.format(Locale("pt", "BR"), "%.1f pac/min", packetRatePerMin), SpectrumTeal, Modifier.weight(1f))
                }
            }
            item {
                Surface(shape = RoundedCornerShape(18.dp), color = SpectrumCardBg, border = BorderStroke(1.dp, SpectrumCardBorder), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.Info, contentDescription = null, tint = SpectrumTeal, modifier = Modifier.size(18.dp))
                                Text("ANÁLISE DO CANAL", style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.SemiBold)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                windows.forEach { win ->
                                    val active = win == selectedWindow
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (active) SpectrumTeal.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f),
                                        border = BorderStroke(1.dp, if (active) SpectrumTeal else Color.Transparent),
                                        modifier = Modifier.clickable { selectedWindow = win },
                                    ) {
                                        Text(win, style = MaterialTheme.typography.labelSmall, color = if (active) SpectrumTeal else Color.White.copy(alpha = 0.75f), modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                    }
                                }
                            }
                        }
                        ChannelHistoryChart(records = filteredRecords, modifier = Modifier.fillMaxWidth().height(150.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            LegendDot(SpectrumBlue, "RSSI (dBm)")
                            LegendDot(SpectrumGreen, "SNR (dB)")
                            LegendDot(SpectrumAmber, "Saltos")
                        }
                    }
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Tráfego Recente", style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("${rxHistory.size} no buffer", style = MaterialTheme.typography.labelMedium, color = SpectrumTeal)
                }
            }
            if (rxHistory.isEmpty()) {
                item {
                    Surface(shape = RoundedCornerShape(16.dp), color = SpectrumCardBg, border = BorderStroke(1.dp, SpectrumCardBorder), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Nenhum pacote RF recebido ainda", style = MaterialTheme.typography.bodyMedium, color = Color.White, fontWeight = FontWeight.Medium)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Assim que o rádio MeshCore receber quadros ou anúncios, eles aparecerão aqui com RSSI, SNR e rota.", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f))
                        }
                    }
                }
            } else {
                items(rxHistory.asReversed().take(30), key = { it.sequence }) { item ->
                    PacketTrafficRow(record = item, nowMillis = nowMillis)
                }
            }
        }
    }
}

@Composable
private fun MetricBox(label: String, value: String, sub: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(14.dp), color = SpectrumCardBg, border = BorderStroke(1.dp, SpectrumCardBorder), modifier = modifier) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.65f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun LegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(text, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
    }
}

@Composable
private fun ChannelHistoryChart(records: List<RxPacketRecord>, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        for (i in 0..4) {
            val y = (h / 4) * i
            drawLine(Color.White.copy(alpha = 0.08f), Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
        }
        if (records.size < 2) {
            drawLine(SpectrumTeal.copy(alpha = 0.6f), Offset(0f, h * 0.65f), Offset(w, h * 0.65f), strokeWidth = 2.dp.toPx())
            return@Canvas
        }
        val minRssi = -130f
        val maxRssi = -40f
        val stepX = w / (records.size - 1).coerceAtLeast(1)
        val linePath = Path()
        records.forEachIndexed { idx, rec ->
            val clampedRssi = rec.packet.rssi.toFloat().coerceIn(minRssi, maxRssi)
            val normY = 1f - ((clampedRssi - minRssi) / (maxRssi - minRssi))
            val x = idx * stepX
            val y = normY * (h - 16.dp.toPx()) + 8.dp.toPx()
            if (idx == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
        }
        drawPath(linePath, SpectrumBlue, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
        records.forEachIndexed { idx, rec ->
            val clampedRssi = rec.packet.rssi.toFloat().coerceIn(minRssi, maxRssi)
            val normY = 1f - ((clampedRssi - minRssi) / (maxRssi - minRssi))
            val x = idx * stepX
            val y = normY * (h - 16.dp.toPx()) + 8.dp.toPx()
            drawCircle(if (rec.packet.hopCount > 0) SpectrumAmber else SpectrumGreen, radius = 3.5.dp.toPx(), center = Offset(x, y))
        }
    }
}

@Composable
private fun PacketTrafficRow(record: RxPacketRecord, nowMillis: Long) {
    val pkt = record.packet
    val payloadLabel = when (pkt.payloadType) {
        0 -> "REQ"; 1 -> "RSP"; 2 -> "TXT"; 3 -> "ACK"; 4 -> "ANÚNCIO"; 5 -> "GRP"; 8 -> "TRACE"; else -> "T${pkt.payloadType}"
    }
    val routeLabel = if (pkt.hopCount == 0 && pkt.routeType == 2) "Direto" else "Flood (${pkt.hopCount} salto${if (pkt.hopCount == 1) "" else "s"})"
    val elapsedSec = max(0L, (nowMillis - pkt.receivedAtMillis) / 1000L)
    val ageLabel = when {
        elapsedSec < 3L -> "Agora"
        elapsedSec < 60L -> "${elapsedSec}s atrás"
        elapsedSec < 3600L -> "${elapsedSec / 60L}min atrás"
        else -> "${elapsedSec / 3600L}h atrás"
    }
    Surface(shape = RoundedCornerShape(12.dp), color = SpectrumCardBg, border = BorderStroke(1.dp, SpectrumCardBorder), modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                Surface(shape = RoundedCornerShape(8.dp), color = SpectrumTeal.copy(alpha = 0.16f)) {
                    Text(payloadLabel, style = MaterialTheme.typography.labelSmall, color = SpectrumTeal, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
                Column {
                    Text(routeLabel, style = MaterialTheme.typography.bodyMedium, color = Color.White, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(String.format(Locale("pt", "BR"), "RSSI %d dBm · SNR %.1f dB", pkt.rssi, pkt.snr), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
                }
            }
            Text(ageLabel, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f))
        }
    }
}
