package io.github.thatsfguy.meshcore.android.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.thatsfguy.meshcore.android.ui.MeshCoreViewModel
import io.github.thatsfguy.meshcore.protocol.RepeaterStatus
import io.github.thatsfguy.meshcore.protocol.StatusCodec
import io.github.thatsfguy.meshcore.presentation.Units
import io.github.thatsfguy.meshcore.presentation.BatteryLevel
import io.github.thatsfguy.meshcore.presentation.TelemetryFetch
import io.github.thatsfguy.meshcore.protocol.Codes
import io.github.thatsfguy.meshcore.protocol.TelemetryReading
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Decoded repeater status + telemetry — the binary status response and
 * Cayenne-LPP sensor payload rendered as fields instead of raw CLI
 * text. Both are fetched on demand (the node has to answer over the
 * air, which can take seconds).
 */
@Composable
fun RepeaterStatusPanel(vm: MeshCoreViewModel, keyHex: String) {
    val scope = rememberCoroutineScope()
    var status by remember(keyHex) { mutableStateOf<RepeaterStatus?>(null) }
    var telemetry by remember(keyHex) { mutableStateOf<List<TelemetryReading>>(emptyList()) }
    val units by vm.unitSystem.collectAsState()
    val batteryProfileRevision by vm.batteryProfileRevision.collectAsState()
    val batteryProfile = remember(keyHex, batteryProfileRevision) {
        vm.batteryProfile(keyHex)
    }
    var loading by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }

    suspend fun fetchStatus() {
        loading = true
        note = null
        status = vm.repeaterStatus(keyHex)
        if (status == null) note = "Sem resposta de status — você entrou como administrador e está ao alcance?"
        loading = false
    }

    // Opening the Status screen IS the request for status. Asking the
    // user to then press "Fetch status" is §6.1 — a control for
    // something the system already knows you want — and it is the one
    // place the rule was applied everywhere else and missed here. The
    // reference client does the same on entry
    // (`repeater_status_screen.initState` → `_loadStatus()`).
    // Refresh stays available for a second look.
    LaunchedEffect(keyHex) { fetchStatus() }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        ButtonFlowRow {
            TextButton(
                enabled = !loading,
                onClick = { scope.launch { fetchStatus() } },
            ) { Text("Atualizar status") }
            TextButton(
                enabled = !loading,
                onClick = {
                    scope.launch {
                        loading = true; note = null
                        // Only infrastructure reaches this panel, so a
                        // contact missing from the table is a repeater.
                        val type = vm.dbContacts.value.firstOrNull { it.keyHex == keyHex }?.type
                            ?: Codes.ADV_TYPE_REPEATER
                        when (val r = vm.fetchTelemetry(keyHex, type)) {
                            is TelemetryFetch.Readings -> telemetry = r.readings
                            else -> note = r.message
                        }
                        loading = false
                    }
                },
            ) { Text("Consultar telemetria") }
        }
        if (loading) {
            SectionSpinner("Aguardando resposta do nó…")
            RequestProgressHint(vm, keyHex)
        }
        note?.let { HintText(it) }

        // --- Access list -------------------------------------------------
        AccessListSection(vm, keyHex)

        // --- Live noise floor ---------------------------------------------
        NoiseFloorSection(vm, keyHex)

        // --- One-hop neighbours -------------------------------------------
        NeighboursSection(vm, keyHex)

        status?.let { s ->
            Spacer(Modifier.height(8.dp))
            Text("Status", style = MaterialTheme.typography.titleSmall)
            StatField("Battery", BatteryLevel.label(s.batteryMillivolts, batteryProfile))
            StatField("Tempo ligado", StatusCodec.formatUptime(s.uptimeSeconds))
            StatField("Tamanho da fila", s.queueLength.toString())
            StatField("Último RSSI / SNR", "${s.lastRssi} dBm / %.1f dB".format(s.lastSnr))
            // dBm, not dB: an absolute power, like RSSI beside it. SNR
            // is the ratio and keeps dB. (The firmware's own comment
            // says "dBi", which is antenna gain — wrong a third way.)
            StatField("Nível de ruído", "${s.noiseFloor} dBm")
            StatField("Utilização do canal", "%.1f %%".format(s.channelUtilizationPercent))
            HorizontalDivider(Modifier.padding(vertical = 6.dp))
            Text("Pacotes", style = MaterialTheme.typography.titleSmall)
            StatField("Recebidos / enviados", "${s.packetsReceived} / ${s.packetsSent}")
            StatField("Flood TX / RX", "${s.floodTx} / ${s.floodRx}")
            StatField("Direto TX / RX", "${s.directTx} / ${s.directRx}")
            StatField("Duplicados (direto/Flood)", "${s.directDuplicates} / ${s.floodDuplicates}")
            StatField("Tempo de transmissão TX / RX", "${s.txAirSeconds}s / ${s.rxAirSeconds}s")
            StatField("Eventos de erro", s.errorEvents.toString())
        }

        if (telemetry.isNotEmpty()) {
            HorizontalDivider(Modifier.padding(vertical = 6.dp))
            Text("Telemetria", style = MaterialTheme.typography.titleSmall)
            for (t in telemetry) {
                // Converted for display only; the reading keeps the
                // unit the sensor encoded.
                val (value, unit) = Units.reading(t.value, t.unit, units)
                StatField(
                    "${t.label} (ch ${t.channel})",
                    when {
                        BatteryLevel.isSelfBattery(t) ->
                            BatteryLevel.label(BatteryLevel.millivolts(t), batteryProfile)
                        unit.isEmpty() -> "%.2f".format(value)
                        else -> "%.2f %s".format(value, unit)
                    },
                )
            }
        }

        if (status == null && telemetry.isEmpty() && !loading) {
            HintText("O nó ainda não respondeu.")
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun StatField(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(
            label,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}


/**
 * Who the node grants admin or guest access to.
 *
 * Read-only on purpose: writing an ACL entry grants someone control of
 * a repeater, and the set-command syntax varies by firmware. Reading is
 * unambiguous; guessing at a write is not.
 */
@Composable
private fun AccessListSection(vm: MeshCoreViewModel, keyHex: String) {
    val scope = rememberCoroutineScope()
    var entries by remember(keyHex) {
        mutableStateOf<List<io.github.thatsfguy.meshcore.protocol.AccessList.BinEntry>?>(null)
    }
    var loading by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }

    Spacer(Modifier.height(12.dp))
    Text("Lista de acesso", style = MaterialTheme.typography.titleSmall)
    ButtonFlowRow {
        TextButton(
            enabled = !loading,
            onClick = {
                scope.launch {
                    loading = true; note = null
                    // Binary request, NOT `get acl`. That command is
                    // guarded by `sender_timestamp == 0` in the
                    // firmware, so it only ever answers the serial
                    // console — over the air the node replied "??o: acl",
                    // which read like old firmware rather than a
                    // question it could never have answered.
                    entries = vm.repeaterAccessList(keyHex)
                    if (entries == null) {
                        note = "Sem resposta. O nó só responde a esta consulta em uma sessão de administrador — " +
                            "um acesso somente para leitura não é suficiente."
                    }
                    loading = false
                }
            },
        ) { Text("Consultar lista de acesso") }
    }
    if (loading) {
        SectionSpinner("Consultando o nó…")
        RequestProgressHint(vm, keyHex)
    }
    note?.let { HintText(it) }
    entries?.let { list ->
        if (list.isEmpty()) {
            HintText("O nó respondeu e informou que não há entradas na lista de acesso.")
        }
        for (entry in list) {
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                Text(
                    entry.keyPrefixHex,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    entry.roleLabel + if (entry.hasUnknownFlags) {
                        // Never hide a bit we do not understand on an
                        // access-list row: an unexplained flag is the
                        // last thing to render as though it were known.
                        " (0x%02x)".format(entry.permissions)
                    } else {
                        ""
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (list.isNotEmpty()) {
            HintText(
                "Prefixes, not full keys — a prefix identifies a node only as far as it " +
                    "goes. Editing the list is done from the node's own console.",
            )
        }
    }
}

/**
 * Noise floor, polled while the screen is open.
 *
 * Each sample is a round-trip over the air, so the interval is seconds,
 * not milliseconds, and it stops when you leave — a background poller
 * against someone else's repeater is airtime you're spending on their
 * behalf.
 */
@Composable
private fun NoiseFloorSection(vm: MeshCoreViewModel, keyHex: String) {
    var watching by remember(keyHex) { mutableStateOf(false) }
    var samples by remember(keyHex) { mutableStateOf<List<Int>>(emptyList()) }

    LaunchedEffect(watching, keyHex) {
        while (watching) {
            vm.repeaterStatus(keyHex)?.let { status ->
                samples = (samples + status.noiseFloor).takeLast(WATCH_SAMPLES)
            }
            kotlinx.coroutines.delay(WATCH_INTERVAL_MS)
        }
    }

    Spacer(Modifier.height(12.dp))
    Text("Nível de ruído", style = MaterialTheme.typography.titleSmall)
    ButtonFlowRow {
        TextButton(onClick = { watching = !watching }) {
            Text(if (watching) "Parar monitoramento" else "Monitorar nível de ruído")
        }
        if (samples.isNotEmpty()) {
            TextButton(onClick = { samples = emptyList() }) { Text("Limpar") }
        }
    }
    if (samples.isEmpty()) {
        HintText("Consulta o nó a cada ${WATCH_INTERVAL_MS / 1000}s enquanto estiver ativado.")
    } else {
        // The unit once, on the leading value — the run below is a
        // shape, and repeating "dBm" on every figure buries it.
        Text(
            "Now ${samples.last()} dBm · min ${samples.min()} · max ${samples.max()} " +
                "(${samples.size} samples)",
            style = MaterialTheme.typography.bodySmall,
        )
        Text(
            samples.joinToString(" ") { it.toString() },
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * How long to let discover replies land before re-reading the table.
 *
 * Not a guess: driven against a live repeater, a neighbour that had been
 * missing for hours appeared roughly 30s after the broadcast. Re-reading
 * immediately returns the same stale list, which reads as "the probe did
 * nothing".
 */
private const val PROBE_SETTLE_MS = 40_000L

/** Seconds between noise-floor samples — each one costs airtime. */
private const val WATCH_INTERVAL_MS = 5_000L
private const val WATCH_SAMPLES = 24

/**
 * A repeater's one-hop neighbour table (PARITY §6).
 *
 * Two honesty requirements, both from §12. Entries identify nodes by a
 * 4-byte key prefix, so a name is offered only when exactly one contact
 * matches and "(N matches)" otherwise. And the whole table is hearsay:
 * it is what this repeater says it hears, relayed by that repeater —
 * useful for understanding coverage, useless as evidence about anyone.
 */
@Composable
private fun NeighboursSection(vm: MeshCoreViewModel, keyHex: String) {
    // Only repeater firmware keeps a neighbour table — room servers and
    // sensors have no `0x06` handler at all, so the button could only
    // ever time out into "no reply, are you in range?", which blames the
    // link for a question the node cannot be asked.
    val contacts by vm.dbContacts.collectAsState()
    val isRepeater = contacts.firstOrNull { it.keyHex == keyHex }?.type ==
        io.github.thatsfguy.meshcore.protocol.Codes.ADV_TYPE_REPEATER
    if (!isRepeater) return

    val scope = rememberCoroutineScope()
    var table by remember(keyHex) {
        mutableStateOf<io.github.thatsfguy.meshcore.protocol.Neighbours.Table?>(null)
    }
    var loading by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }

    // Rows accumulated across pages; the node returns at most a
    // bufferful per reply and we ask for the rest by offset.
    var rows by remember(keyHex) {
        mutableStateOf<List<io.github.thatsfguy.meshcore.protocol.Neighbours.Neighbour>>(emptyList())
    }

    // The probe goes through the admin CLI, and Status is reachable on a
    // read-only session, so the button has to be gated separately from
    // the section.
    val sessions by vm.adminSessions.collectAsState()
    val isAdmin = sessions[keyHex]?.isAdmin == true
    var probing by remember(keyHex) { mutableStateOf(false) }

    suspend fun fetch(offset: Int) {
        loading = true; note = null
        val t = vm.repeaterNeighbours(keyHex, offset = offset)
        table = t
        when {
            t == null -> note = "Sem resposta — você está ao alcance e conectado?"
            // A correct request cannot produce this: the node is
            // claiming rows and returning an empty first page. Say it is
            // wrong rather than inviting a retry that cannot help.
            t.isEmptyButNotEmpty ->
                note = "O nó informa conhecer ${t.total} vizinho(s), mas retornou uma " +
                    "página vazia. A solicitação foi rejeitada; não é uma tabela paginada — tentar novamente " +
                    "não vai alterar esse resultado."
            else -> rows = if (offset == 0) t.entries else rows + t.entries
        }
        loading = false
    }

    Spacer(Modifier.height(12.dp))
    Text("Vizinhos", style = MaterialTheme.typography.titleSmall)
    ButtonFlowRow {
        TextButton(
            enabled = !loading && !probing,
            onClick = { scope.launch { rows = emptyList(); fetch(0) } },
        ) { Text("Consultar vizinhos") }
        if (isAdmin) {
            TextButton(
                enabled = !loading && !probing,
                onClick = {
                    scope.launch {
                        probing = true
                        note = null
                        if (!vm.probeNeighbours(keyHex)) {
                            note = "O nó não aceitou a sondagem."
                        } else {
                            // Replies arrive over the air, one per
                            // repeater that hears it. Measured against a
                            // live node: a new neighbour landed in the
                            // table about 30s after the broadcast, so
                            // re-reading immediately would show the same
                            // stale list and look like the probe failed.
                            delay(PROBE_SETTLE_MS)
                            rows = emptyList()
                            fetch(0)
                        }
                        probing = false
                    }
                },
            ) { Text("Sondar") }
        }
        table?.let { t ->
            if (t.isPartial && rows.isNotEmpty()) {
                TextButton(
                    enabled = !loading && !probing,
                    onClick = { scope.launch { fetch(rows.size) } },
                ) { Text("Consultar mais") }
            }
        }
    }
    if (probing) {
        SectionSpinner("Solicitando resposta dos repetidores próximos…")
        // Without this the spinner sits for the better part of a minute
        // with nothing to say why.
        HintText("As respostas chegam pelo rádio; isso leva cerca de um minuto.")
    }
    if (loading && !probing) {
        SectionSpinner("Consultando o nó…")
        RequestProgressHint(vm, keyHex)
    }
    note?.let { HintText(it) }

    table?.let { t ->
        if (rows.isEmpty() && t.total == 0) {
            // "Nobody is out there" and "nobody has advertised lately"
            // look identical here, and only one of them is true — so
            // point at the probe rather than letting an empty list read
            // as a finding.
            HintText(
                if (isAdmin) {
                    "O nó informou que não possui vizinhos. Esta lista não é atualizada continuamente; " +
                        "por isso, execute uma consulta Probe antes de considerar esse resultado definitivo."
                } else {
                    "O nó informou que não possui vizinhos — mas esta lista não é atualizada continuamente."
                },
            )
        }
        for (n in rows) {
            val names = vm.neighbourNames(n)
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                Text(
                    io.github.thatsfguy.meshcore.protocol.Neighbours.label(n, names),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    io.github.thatsfguy.meshcore.protocol.Neighbours
                        .heardAgoLabel(n.heardSecondsAgo),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(end = 8.dp),
                )
                Text("%.1f dB".format(n.snr), style = MaterialTheme.typography.bodySmall)
            }
        }
        if (rows.isNotEmpty()) {
            if (t.isPartial) {
                HintText("Exibindo ${rows.size} de ${t.total} vizinhos conhecidos pelo nó.")
            }
            // Lead with what the table actually contains. "Vizinhos"
            // reads as "everyone this node hears", and the firmware
            // records something much narrower — so a short list looks
            // like a bug until you know that.
            ExpandableHint("Outros repetidores ouvidos diretamente — informação válida até o último anúncio recebido.") {
                HintText(
                    "O nó registra um vizinho somente quando recebe o anúncio próprio de um repetidor " +
                        "com zero saltos. Devices companheiros, salas e sensores não aparecem nesta lista.",
                )
                HintText(
                    "Não há consultas automáticas nem expiração dos registros. A lista mostra quem anunciou desde " +
                        "a inicialização do nó, e não necessariamente quem está ao alcance agora. O Probe solicita uma resposta imediata.",
                )
                HintText(
                    "Um prefixo identifica um nó apenas até determinado ponto. Por isso, uma linha pode corresponder a mais de um contato.",
                )
                HintText(
                    "A lista representa o que este repetidor informa ter ouvido. Os dados são fornecidos pelo próprio repetidor, e o tempo desde a última recepção usa o relógio dele.",
                )
            }
        }
    }
}
