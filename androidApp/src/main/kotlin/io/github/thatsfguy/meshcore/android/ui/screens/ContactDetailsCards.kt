package io.github.thatsfguy.meshcore.android.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.thatsfguy.meshcore.android.storage.ContactEntity
import io.github.thatsfguy.meshcore.android.ui.MeshCoreViewModel
import io.github.thatsfguy.meshcore.engine.EngineState
import io.github.thatsfguy.meshcore.presentation.BatteryLevel
import io.github.thatsfguy.meshcore.presentation.LastHeard
import io.github.thatsfguy.meshcore.presentation.TelemetryFetch
import io.github.thatsfguy.meshcore.presentation.Units
import io.github.thatsfguy.meshcore.protocol.Codes
import io.github.thatsfguy.meshcore.protocol.PathCodec
import io.github.thatsfguy.meshcore.protocol.RoutingMode
import io.github.thatsfguy.meshcore.protocol.TelemetryReading
import io.github.thatsfguy.meshcore.util.hexToBytesOrNull
import io.github.thatsfguy.meshcore.util.haversineMetres
import io.github.thatsfguy.meshcore.util.isPlausiblePosition
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

@Composable
private fun DetailCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
    ) { Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { content() } }
}

@Composable
internal fun ContactOverview(
    vm: MeshCoreViewModel,
    contact: ContactEntity,
    onChat: () -> Unit,
    onRouting: () -> Unit,
    onTrackMap: () -> Unit,
) {
    val live by vm.liveContacts.collectAsState()
    val routes by vm.advertRoutes.collectAsState()
    val self by vm.selfInfo.collectAsState()
    val units by vm.unitSystem.collectAsState()
    val state by vm.engineState.collectAsState()
    val signalRevision by vm.nodeSignalRevision.collectAsState()
    val pinnedRevision by vm.pinnedRoutesRevision.collectAsState()
    val signal = remember(contact.keyHex, signalRevision) { vm.nodeSignal(contact.keyHex) }
    val pinned = remember(contact.keyHex, pinnedRevision) { vm.prefs.isRoutePinned(contact.keyHex) }
    val current = live[contact.keyHex]
    val pathInfo = PathCodec.decodePathLen(current?.pathLen ?: contact.pathLen)
    val known = live.mapValues { it.value.name }
    val clipboard = LocalClipboardManager.current
    val path = routes[contact.keyHex]?.takeIf { it.radioKeyHex == self?.publicKeyHex }

    DetailCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NodeAvatar(seed = contact.keyHex, label = contact.name.ifBlank { contact.keyHex }, type = contact.type, size = 48.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(contact.name.ifBlank { "Nó sem nome" }, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(contact.keyHex.take(12) + "…", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
            }
            TextButton(onClick = { clipboard.setText(AnnotatedString(contact.keyHex)) }) { Text("Copiar") }
        }
        val hopText = if (pathInfo.isFlood) "rota —" else "${pathInfo.hops} salto(s) na rota"
        val rf = signal?.let { "${it.rssi} dBm · ${String.format(Locale("pt", "BR"), "%.1f", it.snr)} dB" } ?: "— dBm · — dB"
        val age = LastHeard.seconds(contact).takeIf { it > 0 }?.let(::relativeAge) ?: "—"
        Text("$rf · $hopText · $age", style = MaterialTheme.typography.bodySmall)
        LastHeard.seconds(contact).takeIf { it > 0 }?.let {
            HintText("Última detecção: ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it * 1000))}")
        }
        if (signal != null) HintText("Sinal do último salto do advert recebido, não necessariamente do contato.")
        if (isPlausiblePosition(contact.latitude, contact.longitude)) {
            Row(Modifier.clickable(onClick = onTrackMap), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.LocationOn, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("${contact.latitude}, ${contact.longitude}", style = MaterialTheme.typography.bodySmall)
            }
            if (isPlausiblePosition(self?.latitude, self?.longitude)) {
                val distance = haversineMetres(self!!.latitude, self!!.longitude, contact.latitude!!, contact.longitude!!)
                HintText("Distância da posição anunciada: ${Units.distance(distance, units)}")
            }
        } else Text("Coordenadas: —", style = MaterialTheme.typography.bodySmall)
    }

    DetailCard {
        Text("Caminho do advert", style = MaterialTheme.typography.titleSmall)
        when {
            path == null -> HintText("— (nenhum caminho observado nesta sessão)")
            path.pathHex.isEmpty() -> HintText("Recebido diretamente, sem saltos.")
            else -> {
                val bytes = hexToBytesOrNull(path.pathHex)
                if (bytes == null) HintText("—")
                else PathCodec.resolveHops(bytes, path.hashWidth, known).forEachIndexed { index, hop ->
                    Text("${index + 1}. ${hop.label}", style = MaterialTheme.typography.bodySmall)
                    if (hop.isAmbiguous) HintText("Hash compartilhado: ${hop.candidates.joinToString(" ou ")}")
                }
                HintText("Rota observada no advert; os hashes não autenticam os repetidores.")
            }
        }
    }
    if (contact.type == Codes.ADV_TYPE_CHAT || contact.type == Codes.ADV_TYPE_ROOM) {
        Button(onClick = onChat, modifier = Modifier.fillMaxWidth()) { Text("Enviar mensagem") }
    }
    DetailCard {
        Text("Região", style = MaterialTheme.typography.titleSmall)
        Text("—")
        HintText("Este aplicativo ainda não associa uma região individual a cada contato.")
    }
    DetailCard {
        Text("Caminho de saída", style = MaterialTheme.typography.titleSmall)
        SettingRow("Manual", pinned, enabled = state == EngineState.Ready) {
            if (it) onRouting() else vm.setRouting(contact.keyHex, RoutingMode.Auto)
        }
        val bytes = current?.storedPath
        if (!pathInfo.isFlood) HintText("Hash da rota: ${pathInfo.hashWidth} byte(s) por salto.")
        when {
            current == null -> HintText("—")
            pathInfo.isFlood -> HintText("Flood: sem caminho armazenado.")
            bytes == null || bytes.isEmpty() -> HintText("Sem saltos armazenados.")
            else -> PathCodec.resolveHops(bytes, pathInfo.hashWidth, known).forEachIndexed { index, hop ->
                Text("${index + 1}. ${hop.label}", style = MaterialTheme.typography.bodySmall)
                if (hop.isAmbiguous) HintText("Hash compartilhado: ${hop.candidates.joinToString(" ou ")}")
            }
        }
        Row {
            TextButton(onClick = onRouting) { Text("Editar rota") }
            TextButton(enabled = state == EngineState.Ready, onClick = { vm.setRouting(contact.keyHex, RoutingMode.Auto) }) {
                Text("Redefinir")
            }
        }
    }
}

internal data class ContactLocation(val latitude: Double, val longitude: Double)

internal fun telemetryLocation(readings: List<TelemetryReading>): ContactLocation? {
    for (lat in readings.filter { it.type == 0x88 && it.label == "Latitude" }) {
        val lon = readings.firstOrNull { it.type == 0x88 && it.label == "Longitude" && it.channel == lat.channel }
        if (lon != null && isPlausiblePosition(lat.value, lon.value)) return ContactLocation(lat.value, lon.value)
    }
    return null
}

internal fun cardinalDirection(lat1: Double, lon1: Double, lat2: Double, lon2: Double): String {
    val a = Math.toRadians(lat1)
    val b = Math.toRadians(lat2)
    val d = Math.toRadians(lon2 - lon1)
    val degrees = (Math.toDegrees(atan2(sin(d) * cos(b), cos(a) * sin(b) - sin(a) * cos(b) * cos(d))) + 360) % 360
    return listOf("N", "NE", "L", "SE", "S", "SO", "O", "NO")[((degrees + 22.5) / 45).toInt() % 8]
}

@Composable
internal fun ContactLocationCard(vm: MeshCoreViewModel, contact: ContactEntity, onTrackMap: () -> Unit) {
    val scope = rememberCoroutineScope()
    val self by vm.selfInfo.collectAsState()
    val state by vm.engineState.collectAsState()
    var loading by remember(contact.keyHex) { mutableStateOf(false) }
    var failure by remember(contact.keyHex) { mutableStateOf<String?>(null) }
    var readings by remember(contact.keyHex) { mutableStateOf<List<TelemetryReading>?>(null) }
    var receivedAt by remember(contact.keyHex) { mutableStateOf<Long?>(null) }
    val location = readings?.let(::telemetryLocation)
    val voltage = readings?.firstOrNull(BatteryLevel::isSelfBattery)?.value
    val distance = if (location != null && isPlausiblePosition(self?.latitude, self?.longitude)) {
        val metres = haversineMetres(self!!.latitude, self!!.longitude, location.latitude, location.longitude)
        String.format(Locale("pt", "BR"), "%.1f km %s", metres / 1000, cardinalDirection(self!!.latitude, self!!.longitude, location.latitude, location.longitude))
    } else "—"

    DetailCard {
        Text("Localizar", style = MaterialTheme.typography.titleMedium)
        Button(enabled = !loading && state == EngineState.Ready, onClick = {
            loading = true
            readings = null
            receivedAt = null
            failure = null
            scope.launch {
                try {
                    when (val result = vm.fetchTelemetry(contact.keyHex, contact.type)) {
                        is TelemetryFetch.Readings -> {
                            readings = result.readings
                            receivedAt = System.currentTimeMillis()
                        }
                        else -> failure = result.message
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failure = "Não foi possível solicitar a telemetria."
                } finally { loading = false }
            }
        }) {
            if (loading) {
                CircularProgressIndicator(modifier = Modifier.height(18.dp).width(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
            }
            Text(if (loading) "Solicitando…" else "Solicitar localização")
        }
        failure?.let { HintText(it) }
        Text("Posição: ${location?.let { "${it.latitude}, ${it.longitude}" } ?: "—"}", style = MaterialTheme.typography.bodySmall)
        Text("Recebido: ${receivedAt?.let { DateFormat.getDateTimeInstance().format(Date(it)) } ?: "—"}", style = MaterialTheme.typography.bodySmall)
        Text("Tensão da bateria: ${voltage?.let { String.format(Locale("pt", "BR"), "%.2f V", it) } ?: "—"}", style = MaterialTheme.typography.bodySmall)
        Text("Distância: $distance", style = MaterialTheme.typography.bodySmall)
        OutlinedButton(enabled = isPlausiblePosition(contact.latitude, contact.longitude), onClick = onTrackMap) {
            Text("Rastrear no mapa")
        }
        HintText("O mapa acompanha a posição anunciada pelo contato; a resposta de telemetria não altera essa posição.")
    }
}

@Composable
internal fun ContactRemoteCliCard(vm: MeshCoreViewModel, contact: ContactEntity) {
    val state by vm.engineState.collectAsState()
    val device by vm.deviceInfo.collectAsState()
    val contacts by vm.liveContacts.collectAsState()
    val self by vm.selfInfo.collectAsState()
    val current = contacts[contact.keyHex]
    val flags = current?.flags ?: contact.flags
    val allowed = flags and Codes.CONTACT_FLAG_REMOTE_CLI != 0
    val supported = state == EngineState.Ready && (device?.firmwareVerCode ?: 0) >= 14
    var askGrant by remember(contact.keyHex) { mutableStateOf(false) }
    var grantRadioKey by remember(contact.keyHex) { mutableStateOf<String?>(null) }
    var command by remember(contact.keyHex) { mutableStateOf("") }

    DetailCard {
        Text("CLI remota", style = MaterialTheme.typography.titleMedium)
        SettingRow("Permitir CLI remota neste rádio", allowed, enabled = supported && current != null) {
            if (it) {
                grantRadioKey = self?.publicKeyHex
                askGrant = true
            } else vm.setContactTelemetryFlag(contact.keyHex, Codes.CONTACT_FLAG_REMOTE_CLI, false)
        }
        HintText("Esta permissão permite que o contato execute comandos no seu rádio. Para enviar comandos ao outro nó, ele também precisa autorizar você.")
        HintText("Requer firmware Companion 1.18+ nos dois rádios; sem resposta pode indicar falta de permissão, firmware antigo ou rota indisponível.")
        if (!supported) HintText("CLI remota indisponível: rádio desconectado ou protocolo inferior a 14.")
        if (supported && current == null) HintText("Permissão indisponível: o contato não está na lista atual do rádio.")
        HintText("Envio de comandos indisponível: respostas tardias não podem ser identificadas com segurança pelo protocolo.")
        OutlinedTextField(
            value = command, onValueChange = { command = it }, singleLine = true,
            enabled = false,
            label = { Text("$") }, keyboardOptions = VERBATIM_KEYBOARD,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(enabled = false, onClick = {}) { Text("Executar") }
    }
    if (askGrant) AlertDialog(
        onDismissRequest = { askGrant = false },
        title = { Text("Permitir controle remoto?") },
        text = { Text("Este contato poderá executar comandos e alterar a configuração do seu rádio. Conceda somente a quem você confia.") },
        confirmButton = {
            TextButton(
                enabled = supported && current != null && grantRadioKey != null && grantRadioKey == self?.publicKeyHex,
                onClick = { askGrant = false; vm.setContactTelemetryFlag(contact.keyHex, Codes.CONTACT_FLAG_REMOTE_CLI, true) },
            ) { Text("Permitir") }
        },
        dismissButton = { TextButton(onClick = { askGrant = false }) { Text("Cancelar") } },
    )
}
