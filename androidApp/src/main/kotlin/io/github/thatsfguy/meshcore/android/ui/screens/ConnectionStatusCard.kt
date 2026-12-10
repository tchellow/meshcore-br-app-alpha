package io.github.thatsfguy.meshcore.android.ui.screens

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.thatsfguy.meshcore.android.ui.MeshCoreViewModel
import io.github.thatsfguy.meshcore.engine.EngineState
import io.github.thatsfguy.meshcore.platform.BleTransport
import io.github.thatsfguy.meshcore.transport.ConnectionMemory
import io.github.thatsfguy.meshcore.transport.Transport
import kotlinx.coroutines.delay

internal fun connectionDuration(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0)
    val days = safe / 86_400
    val hours = safe % 86_400 / 3_600
    val minutes = safe % 3_600 / 60
    return when {
        days > 0 -> "${days}d ${hours}h"
        hours > 0 -> "${hours}h ${minutes}min"
        minutes > 0 -> "${minutes}min"
        else -> "${safe}s"
    }
}

/** Indicative phone-to-radio BLE signal bands, in dBm. */
internal fun bleSignalBars(rssi: Int): Int = when {
    rssi >= -55 -> 4
    rssi >= -67 -> 3
    rssi >= -80 -> 2
    else -> 1
}

@Composable
internal fun ConnectionStatusCard(vm: MeshCoreViewModel) {
    val state by vm.engineState.collectAsState()
    val label by vm.connectionLabel.collectAsState()
    val info by vm.selfInfo.collectAsState()
    val device by vm.deviceInfo.collectAsState()
    val details by vm.connectionDetails.collectAsState()
    val transport by vm.activeTransport.collectAsState()
    val since by vm.connectedSince.collectAsState()
    val updating by vm.firmwareUpdateRunning.collectAsState()
    val ready = state == EngineState.Ready
    var showQr by remember { mutableStateOf(false) }

    val now by produceState(SystemClock.elapsedRealtime(), since, ready) {
        while (ready && since != null) {
            value = SystemClock.elapsedRealtime()
            delay(1_000)
        }
    }
    val rssiReading by produceState<Pair<Transport, Int>?>(null, transport, ready, updating) {
        value = null
        val ble = transport as? BleTransport
        if (ready && !updating && ble != null) {
            while (true) {
                value = ble.readLinkRssi()?.let { ble to it }
                delay(10_000)
            }
        }
    }
    val uptimeReading by produceState<Pair<Transport, Long>?>(null, transport, ready, updating) {
        value = null
        val current = transport
        if (ready && !updating && current != null) {
            value = vm.localUptimeSeconds()?.let { current to it }
        }
    }
    val rssi = rssiReading?.takeIf { ready && !updating && it.first === transport }?.second
    val uptime = uptimeReading?.takeIf { ready && !updating && it.first === transport }?.second
    val scheme = MaterialTheme.colorScheme
    val green = if (scheme.surface.luminance() < 0.5f) Color(0xFF81C784) else Color(0xFF2E7D32)
    val background = if (ready) green.copy(alpha = 0.18f).compositeOver(scheme.surface)
        else scheme.errorContainer.copy(alpha = 0.45f).compositeOver(scheme.surface)
    val status = when (state) {
        EngineState.Ready -> "Conectado"
        EngineState.Handshaking -> "Negociando conexão"
        EngineState.Connecting -> "Conectando"
        EngineState.Detached -> "Desconectado"
    }
    val title = if (ready) info?.name?.takeIf { it.isNotBlank() } ?: label ?: "Nó"
        else label ?: "Nó"
    val subtitle = listOfNotNull(
        device?.boardName?.takeIf { ready && it.isNotBlank() },
        details?.address?.takeIf { it.isNotBlank() },
    ).joinToString(" · ").ifEmpty { "—" }

    Card(colors = CardDefaults.cardColors(containerColor = background), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TransportGlyph(details?.kind)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { showQr = true }, enabled = ready && info != null) {
                    QrGlyph()
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(9.dp).background(if (ready) green else scheme.error, CircleShape))
                Spacer(Modifier.width(7.dp))
                Text(status, style = MaterialTheme.typography.labelLarge)
                if (ready && since != null) {
                    Text(" · há ${connectionDuration(((now - since!!).coerceAtLeast(0)) / 1_000)}", style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Tempo ligado (leitura): ${uptime?.let(::connectionDuration) ?: "—"}", style = MaterialTheme.typography.bodySmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SignalGlyph(rssi)
                    Spacer(Modifier.width(6.dp))
                    Text(if (rssi != null) "$rssi dBm" else "—", style = MaterialTheme.typography.bodySmall)
                }
            }
            Text("Sinal Bluetooth do celular ao rádio", style = MaterialTheme.typography.labelSmall)
        }
    }
    if (showQr) SelfQrDialog(vm, onDismiss = { showQr = false })
}

@Composable
private fun TransportGlyph(kind: String?) {
    val text = when (kind) {
        ConnectionMemory.KIND_BLE -> "BLE"
        ConnectionMemory.KIND_USB -> "USB"
        ConnectionMemory.KIND_TCP -> "TCP"
        else -> "—"
    }
    Box(
        Modifier.size(44.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), CircleShape)
            .semantics { contentDescription = "Transporte $text" },
        contentAlignment = Alignment.Center,
    ) {
        if (kind == ConnectionMemory.KIND_BLE) {
            val color = MaterialTheme.colorScheme.primary
            Canvas(Modifier.size(24.dp)) {
                val path = Path().apply {
                    moveTo(size.width * 0.5f, size.height * 0.08f)
                    lineTo(size.width * 0.5f, size.height * 0.92f)
                    lineTo(size.width * 0.78f, size.height * 0.7f)
                    lineTo(size.width * 0.23f, size.height * 0.3f)
                    moveTo(size.width * 0.23f, size.height * 0.7f)
                    lineTo(size.width * 0.78f, size.height * 0.3f)
                    lineTo(size.width * 0.5f, size.height * 0.08f)
                }
                drawPath(path, color, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
            }
        } else {
            Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun SignalGlyph(rssi: Int?) {
    val color = MaterialTheme.colorScheme.onSurface
    val bars = rssi?.let(::bleSignalBars) ?: 0
    Canvas(Modifier.size(width = 24.dp, height = 18.dp).semantics {
        contentDescription = if (rssi == null) "Sinal Bluetooth indisponível" else "Sinal Bluetooth $rssi dBm"
    }) {
        val gap = size.width / 4
        repeat(4) { i ->
            val h = size.height * (i + 1) / 4
            drawRect(color.copy(alpha = if (i < bars) 1f else 0.2f), Offset(i * gap, size.height - h), Size(gap * 0.65f, h))
        }
    }
}

@Composable
private fun QrGlyph() {
    val color = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.size(22.dp).semantics { contentDescription = "Compartilhar nó por QR code" }) {
        val cell = size.width / 7f
        fun finder(x: Int, y: Int) {
            drawRect(color, Offset((x + 0.5f) * cell, (y + 0.5f) * cell), Size(2 * cell, 2 * cell), style = Stroke(cell))
            drawRect(color, Offset((x + 1) * cell, (y + 1) * cell), Size(cell, cell))
        }
        finder(0, 0)
        finder(4, 0)
        finder(0, 4)
        drawLine(color, Offset(4.5f * cell, 4.5f * cell), Offset(6.5f * cell, 4.5f * cell), cell, StrokeCap.Square)
        drawLine(color, Offset(5.5f * cell, 5.5f * cell), Offset(5.5f * cell, 6.5f * cell), cell, StrokeCap.Square)
    }
}
