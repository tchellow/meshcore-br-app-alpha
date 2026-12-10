package io.github.thatsfguy.meshcore.android.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import io.github.thatsfguy.meshcore.android.ui.MeshCoreViewModel
import io.github.thatsfguy.meshcore.engine.EngineState
import io.github.thatsfguy.meshcore.presentation.Ping
import kotlinx.coroutines.launch
import java.util.Locale

internal data class PingSummary(
    val received: Int,
    val rtt: List<Long>,
    val uplink: List<Double>,
    val downlink: List<Double>,
) {
    companion object {
        fun of(attempts: List<Ping.Outcome>): PingSummary {
            val replies = attempts.filterIsInstance<Ping.Outcome.Reached>()
            return PingSummary(
                replies.size,
                replies.map { it.roundTripMs },
                replies.map { it.heardUsDb },
                replies.map { it.weHeardDb },
            )
        }
    }
}

internal suspend fun runPingAttempts(probe: suspend () -> Ping.Outcome, onResult: (Ping.Outcome) -> Unit) {
    repeat(5) {
        val result = probe()
        onResult(result)
        if (result is Ping.Outcome.CannotSend) return
    }
}

@Composable
internal fun RepeaterPingCard(vm: MeshCoreViewModel, keyHex: String) {
    val engineState by vm.engineState.collectAsState()
    val info by vm.deviceInfo.collectAsState()
    val contacts by vm.liveContacts.collectAsState()
    val scope = rememberCoroutineScope()
    var running by remember(keyHex) { mutableStateOf(false) }
    var attempts by remember(keyHex) { mutableStateOf<List<Ping.Outcome>>(emptyList()) }
    var started by remember(keyHex) { mutableStateOf(false) }
    val width = info?.pathHashByteWidth
    val path = width?.let { Ping.path(keyHex, it) }
    val unavailable = when {
        engineState != EngineState.Ready -> "Conecte-se ao rádio para executar o ping."
        width == null -> "A largura dos hashes da malha ainda não está disponível."
        width !in Ping.TRACE_WIDTHS -> "Ping indisponível: o TRACE não suporta hashes de $width bytes."
        path == null -> "A chave deste nó não é válida para o ping."
        else -> null
    }
    val collisions = path?.let {
        Ping.sharedPrefixCount(Ping.hashHex(it), keyHex, contacts.keys)
    } ?: 0

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Ping", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                TextButton(enabled = unavailable == null && !running, onClick = {
                    running = true
                    started = true
                    attempts = emptyList()
                    scope.launch {
                        try {
                            runPingAttempts({ vm.ping(keyHex) }) { attempts = attempts + it }
                        } finally {
                            running = false
                        }
                    }
                }) { Text(if (running) "Medindo…" else if (started) "Atualizar" else "Executar") }
            }
            Text("Meça o tempo de ida e volta e o sinal de uplink/downlink para este repetidor.")
            HintText("Teste de alcance direto; não mede uma rota por repetidores. Uma resposta sem autenticação pode vir de outro nó com o mesmo hash.")
            if (collisions > 0) HintText("$collisions outro(s) nó(s) conhecido(s) compartilham este hash.")
            unavailable?.let { HintText(it) }
            if (started) {
                val summary = PingSummary.of(attempts)
                Text("Tentativas: ${attempts.size}/5 · Enviado: — · Recebido: ${summary.received} · Tempo de espera: —")
                HintText("O rádio não informa separadamente envio, timeout e erro nesta consulta.")
                Text("RTT: ${range(summary.rtt.map { it.toDouble() }, "ms")}")
                Text("SNR uplink: ${range(summary.uplink, "dB")}")
                Text("SNR downlink: ${range(summary.downlink, "dB")}")
                attempts.forEachIndexed { index, result ->
                    val text = when (result) {
                        is Ping.Outcome.Reached -> "${result.roundTripMs} ms · ↑ ${format(result.heardUsDb)} dB · ↓ ${format(result.weHeardDb)} dB"
                        Ping.Outcome.NoReply -> "Sem resposta válida ou falha"
                        is Ping.Outcome.CannotSend -> result.reason
                    }
                    Text("#${index + 1}: $text", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

private fun format(value: Double): String = String.format(Locale("pt", "BR"), "%.1f", value)

private fun range(values: List<Double>, unit: String): String =
    if (values.isEmpty()) "—" else
        "${format(values.average())} $unit (${format(values.min())}–${format(values.max())} $unit)"
