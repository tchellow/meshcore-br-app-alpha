package io.github.thatsfguy.meshcore.android.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import io.github.thatsfguy.meshcore.android.platform.PortraitCaptureActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Card
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Button
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import io.github.thatsfguy.meshcore.android.storage.ChannelEntity
import io.github.thatsfguy.meshcore.android.ui.MeshCoreViewModel
import io.github.thatsfguy.meshcore.presentation.BatteryLevel
import io.github.thatsfguy.meshcore.presentation.BatteryChemistry
import io.github.thatsfguy.meshcore.presentation.BatteryProfile
import io.github.thatsfguy.meshcore.presentation.Units
import io.github.thatsfguy.meshcore.presentation.UnitSystem
import io.github.thatsfguy.meshcore.engine.EngineState
import io.github.thatsfguy.meshcore.firmware.deviceIdentityLine
import io.github.thatsfguy.meshcore.protocol.Codes
import io.github.thatsfguy.meshcore.protocol.PathHashMode
import io.github.thatsfguy.meshcore.protocol.RadioUnits
import io.github.thatsfguy.meshcore.protocol.Regions
import io.github.thatsfguy.meshcore.util.isPlausiblePosition
import java.text.DateFormat
import java.util.Date
import java.util.Locale

// ----------------------------------------------------------------------
// Section scaffolding
// ----------------------------------------------------------------------

@Composable
internal fun ConnectionSection(vm: MeshCoreViewModel, onAddNode: () -> Unit) {
    val engineState by vm.engineState.collectAsState()
    val plaintext by vm.plaintextLink.collectAsState()
    val lastError by vm.lastError.collectAsState()
    val battery by vm.battery.collectAsState()
    val selfInfo by vm.selfInfo.collectAsState()
    val batteryProfileRevision by vm.batteryProfileRevision.collectAsState()
    val batteryProfile = remember(selfInfo?.publicKeyHex, batteryProfileRevision) {
        selfInfo?.let { vm.batteryProfile(it.publicKeyHex) }
            ?: BatteryProfile.defaults(BatteryChemistry.LI_ION_1S)
    }
    val deviceInfo by vm.deviceInfo.collectAsState()
    var autoReconnect by remember { mutableStateOf(vm.prefs.autoReconnect) }

    ConnectionStatusCard(vm)
    if (plaintext && engineState == EngineState.Ready) {
        Text(
            "⚠ Esta conexão NÃO É CRIPTOGRAFADA (TCP)",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
        )
    }
    battery?.let {
        HintText("Bateria: " + BatteryLevel.label(it.batteryMillivolts, batteryProfile))
    }
    deviceIdentityLine(deviceInfo)?.let { HintText(it) }
    lastError?.let {
        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
    Spacer(Modifier.height(4.dp))
    ButtonFlowRow {
        OutlinedButton(onClick = onAddNode) { Text("Adicionar / conectar nó") }
        if (engineState != EngineState.Detached) {
            OutlinedButton(onClick = { vm.disconnect() }) { Text("Desconectar") }
        }
    }
    SavedNodesList(vm)
    SettingRow("Reconectar automaticamente ao iniciar", autoReconnect) {
        autoReconnect = it
        vm.prefs.autoReconnect = it
    }
}

@Composable
internal fun TransportsSection(
    vm: MeshCoreViewModel,
    tcpEnabled: Boolean,
    onTcpToggle: (Boolean) -> Unit,
) {
    var bleEnabled by remember { mutableStateOf(vm.prefs.bleEnabled) }
    var usbEnabled by remember { mutableStateOf(vm.prefs.usbEnabled) }

    SettingRow("Bluetooth LE", bleEnabled) {
        bleEnabled = it
        vm.prefs.bleEnabled = it
    }
    SettingRow("USB serial", usbEnabled) {
        usbEnabled = it
        vm.prefs.usbEnabled = it
    }
    SettingRow("TCP (sem criptografia)", tcpEnabled, onChange = onTcpToggle)
    if (tcpEnabled) {
        Text(
            "⚠ As conexões TCP não são criptografadas nem autenticadas: o conteúdo das mensagens e as senhas de acesso aos repetidores trafegam pela rede sem proteção.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
    HintText("Um transporte desativado nunca é iniciado — não realiza buscas, conexões nem processamento de dados.")
}

@Composable
internal fun IdentitySection(vm: MeshCoreViewModel, onShowSelfQr: () -> Unit) {
    val self by vm.selfInfo.collectAsState()
    val info = self
    if (info == null) {
        HintText("Conecte-se a um rádio para editar a identidade do nó.")
        return
    }
    var name by remember(info.name) { mutableStateOf(info.name) }
    // SELF_INFO has no "unset" — a radio with no fix reports 0, 0, which
    // as a coordinate is a point in the Gulf of Guinea. Printing it into
    // the field states a position este rádio has never had, and the
    // reader has no way to tell it apart from one they typed. Blank is
    // what "not set" looks like in a text field.
    val fixed = isPlausiblePosition(info.latitude, info.longitude)
    var lat by remember(info.latitude) {
        mutableStateOf(if (fixed) info.latitude.toString() else "")
    }
    var lon by remember(info.longitude) {
        mutableStateOf(if (fixed) info.longitude.toString() else "")
    }

    Text(
        info.publicKeyHex,
        style = MaterialTheme.typography.bodySmall,
        fontFamily = FontFamily.Monospace,
    )
    Spacer(Modifier.height(4.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nome anunciado") },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = { vm.setAdvertName(name.trim()) },
            enabled = name.trim() != info.name && name.isNotBlank(),
        ) { Text("Definir") }
    }
    var pickPosition by remember { mutableStateOf(false) }
    if (pickPosition) {
        PositionPickerDialog(
            vm = vm,
            initialLat = lat.toDoubleOrNull() ?: 0.0,
            initialLon = lon.toDoubleOrNull() ?: 0.0,
            onPick = { pickedLat, pickedLon ->
                lat = "%.5f".format(pickedLat)
                lon = "%.5f".format(pickedLon)
                pickPosition = false
            },
            onDismiss = { pickPosition = false },
        )
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = lat, onValueChange = { lat = it },
            label = { Text("Latitude") }, singleLine = true, modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        OutlinedTextField(
            value = lon, onValueChange = { lon = it },
            label = { Text("Longitude") }, singleLine = true, modifier = Modifier.weight(1f),
        )
        TextButton(onClick = {
            val la = lat.toDoubleOrNull()
            val lo = lon.toDoubleOrNull()
            if (la != null && lo != null && la in -90.0..90.0 && lo in -180.0..180.0) {
                vm.setAdvertLocation(la, lo)
            }
        }) { Text("Definir") }
    }
    if (!fixed) {
        HintText(
            "Este rádio não tem uma posição configurada. Ele continua conectado à rede Mesh — " +
                "apenas envia anúncios sem localização.",
        )
    }
    ButtonFlowRow {
        OutlinedButton(onClick = { pickPosition = true }) { Text("Selecionar no mapa") }
        OutlinedButton(onClick = { vm.sendSelfAdvert(flood = false) }) { Text("Anúncio (0 saltos)") }
        OutlinedButton(onClick = { vm.sendSelfAdvert(flood = true) }) { Text("Anúncio (Flood)") }
        OutlinedButton(onClick = onShowSelfQr) { Text("Compartilhar QR Code") }
    }
}

@Composable
internal fun RadioSection(vm: MeshCoreViewModel) {
    val self by vm.selfInfo.collectAsState()
    val info = self
    if (info == null) {
        HintText("Conecte-se a um rádio para editar os parâmetros do rádio.")
        return
    }
    // MHz and kHz — what the label says and what the remote form shows.
    // The WIRE stays kHz/Hz (CMD_SET_RADIO_PARAMS); RadioUnits converts
    // at the edge. Showing the wire's own units here meant the same
    // radio read 910525 on this screen and 910.5250244 on a repeater's,
    // one tap apart.
    var freq by remember(info.freqKhz) {
        mutableStateOf(RadioUnits.khzToMhzText(info.freqKhz))
    }
    var bw by remember(info.bwHz) { mutableStateOf(RadioUnits.hzToKhzText(info.bwHz)) }
    var sf by remember(info.sf) { mutableStateOf(info.sf.toString()) }
    var cr by remember(info.cr) { mutableStateOf(info.cr.toString()) }
    var tx by remember(info.txPowerDbm) { mutableStateOf(info.txPowerDbm.toString()) }

    HintText("Os parâmetros devem corresponder aos da sua rede Mesh, caso contrário o nó não conseguirá se comunicar.")

    // Which preset (if any) the radio is currently sitting on. More than
    // one can match — several Russian city presets share parameters — so
    // all matches are named rather than one being picked.
    var presetSheet by remember { mutableStateOf(false) }
    var shareSettings by remember { mutableStateOf(false) }
    val matches = remember(info.freqKhz, info.bwHz, info.sf, info.cr) {
        io.github.thatsfguy.meshcore.protocol.RadioPresets.matching(
            info.freqKhz, info.bwHz, info.sf, info.cr,
        )
    }
    HintText(
        when {
            matches.isEmpty() -> "As configurações atuais não correspondem a nenhuma configuração predefinida conhecida."
            matches.size == 1 -> "Configuração atual: ${matches[0].name}."
            else -> "Corresponde atualmente a ${matches.size} configurações: " +
                matches.joinToString(", ") { it.name }
        },
    )
    // The scanner belongs HERE as well as on Chats/Nodes. A settings QR
    // changes exactly what this screen changes, and nobody looking for
    // "how do I apply the code my mesh handed me" thinks to open the
    // contact-import button on another tab.
    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        result.contents?.let { vm.importScannedCode(it) }
    }
    ButtonFlowRow {
        TextButton(onClick = { presetSheet = true }) { Text("Usar uma configuração regional…") }
        TextButton(onClick = {
            scanLauncher.launch(
                meshScanOptions("Ler QR Code de configurações da rede Mesh"),
            )
        }) { Text("Ler QR Code das configurações…") }
        TextButton(onClick = { shareSettings = true }) { Text("Compartilhar estas configurações…") }
    }
    if (presetSheet) {
        RadioPresetSheet(vm, onDismiss = { presetSheet = false })
    }
    if (shareSettings) {
        val device by vm.deviceInfo.collectAsState()
        val region by vm.floodScopeRegion.collectAsState()
        RadioShareDialog(
            uri = io.github.thatsfguy.meshcore.presentation.RadioShare.uriFor(
                info.freqKhz, info.bwHz, info.sf, info.cr,
                device?.pathHashByteWidth,
                region,
                matches.singleOrNull()?.name,
            ),
            region = region?.takeIf { it.isNotBlank() },
            onDismiss = { shareSettings = false },
        )
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = freq, onValueChange = { freq = it },
            label = { Text("Frequência (MHz)") }, singleLine = true, modifier = Modifier.weight(1.2f),
        )
        Spacer(Modifier.width(4.dp))
        OutlinedTextField(
            value = bw, onValueChange = { bw = it },
            label = { Text("Largura de banda (kHz)") }, singleLine = true, modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(4.dp))
        OutlinedTextField(
            value = sf, onValueChange = { sf = it },
            label = { Text("SF") }, singleLine = true, modifier = Modifier.weight(0.5f),
        )
        Spacer(Modifier.width(4.dp))
        OutlinedTextField(
            value = cr, onValueChange = { cr = it },
            label = { Text("CR") }, singleLine = true, modifier = Modifier.weight(0.5f),
        )
    }
    TextButton(onClick = {
        // Typed in MHz/kHz, sent in kHz/Hz. The bounds stay in wire
        // units so they keep meaning the same thing as the radio's:
        // 300_000..2_500_000 kHz is 300..2500 MHz. An earlier upper
        // bound of 2_500_000_000 was that range read as Hz, so BOTH
        // interpretations passed and the check caught nothing.
        val f = RadioUnits.mhzTextToKhz(freq)
        val b = RadioUnits.khzTextToHz(bw)
        val s = sf.toIntOrNull()
        val c = cr.toIntOrNull()
        if (f != null && f in 300_000..2_500_000 && b != null && b in 7_000..500_000 &&
            s != null && s in 5..12 && c != null && c in 5..8
        ) {
            vm.setRadioParams(f, b, s, c)
        } else {
            vm.transientMessage.value =
                "Freq is MHz (300–2500, e.g. 910.525), BW is kHz (7–500, e.g. 62.5), " +
                    "SF 5–12, CR 5–8"
        }
    }) { Text("Aplicar parâmetros do rádio") }

    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = tx, onValueChange = { tx = it },
            label = { Text("Potência TX (dBm, máximo ${info.maxTxPowerDbm})") },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = {
            tx.toIntOrNull()?.takeIf { it in 1..info.maxTxPowerDbm }?.let { vm.setTxPower(it) }
        }) { Text("Definir") }
    }

    SignalReadings(vm, info.publicKeyHex)
}

@Composable
internal fun BatterySection(vm: MeshCoreViewModel) {
    val self by vm.selfInfo.collectAsState()
    val node = self
    if (node == null) {
        HintText("Conecte-se ao rádio para escolher a química e a faixa de tensão da bateria deste nó.")
        return
    }

    Text("Perfil de bateria do nó conectado", style = MaterialTheme.typography.titleMedium)
    HintText("Escolha o tipo de bateria ou informe manualmente as tensões mínima e máxima.")
    BatteryProfileEditor(vm, node.publicKeyHex)
}

/**
 * The connected radio's own signal readings (issue #6): noise floor, the
 * last packet heard, and receive counters, polled every 2 s while this
 * screen is open. A local query to our own radio — no airtime — so,
 * unlike a repeater's noise-floor watch, it needs no start button.
 */
@Composable
private fun SignalReadings(vm: MeshCoreViewModel, radioKey: String) {
    val SignalReadout = io.github.thatsfguy.meshcore.presentation.SignalReadout
    val engineState by vm.engineState.collectAsState()
    if (engineState != EngineState.Ready) {
        Spacer(Modifier.height(16.dp))
        Text("Sinal", style = MaterialTheme.typography.titleSmall)
        HintText("Conecte-se ao rádio para consultar o sinal.")
        return
    }
    // The poll's rules (stop on unsupported, keep the last reading through
    // silence) live in shared/presentation/SignalPoll, where they are tested.
    val poll = remember(radioKey) { io.github.thatsfguy.meshcore.presentation.SignalPoll() }
    var view by remember(poll) { mutableStateOf(poll.view) }
    var noiseSummary by remember(poll) { mutableStateOf(poll.noiseSummary) }
    LaunchedEffect(poll) {
        while (true) {
            val keepGoing = poll.onResult(vm.radioStats())
            view = poll.view
            noiseSummary = poll.noiseSummary
            if (!keepGoing) break
            kotlinx.coroutines.delay(2_000)
        }
    }

    Spacer(Modifier.height(16.dp))
    Text("Sinal", style = MaterialTheme.typography.titleSmall)
    when (val v = view) {
        io.github.thatsfguy.meshcore.presentation.SignalPoll.View.Waiting -> HintText("Lendo dados…")
        io.github.thatsfguy.meshcore.presentation.SignalPoll.View.NoAnswer ->
            HintText("O rádio não respondeu.")
        io.github.thatsfguy.meshcore.presentation.SignalPoll.View.Unsupported ->
            HintText("O firmware deste rádio não disponibiliza estatísticas de sinal.")
        is io.github.thatsfguy.meshcore.presentation.SignalPoll.View.Showing -> {
            val s = v.reading
            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Nível de ruído", style = MaterialTheme.typography.titleSmall)
                    Text(
                        if (s.radio.noiseFloorDbm == 0) "— (ainda não medido)" else SignalReadout.noiseFloor(s.radio.noiseFloorDbm),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    val summary = noiseSummary
                    Text("Mínimo: ${summary?.let { SignalReadout.noiseFloor(it.minimum) } ?: "—"}", style = MaterialTheme.typography.bodyMedium)
                    Text("Máximo: ${summary?.let { SignalReadout.noiseFloor(it.maximum) } ?: "—"}", style = MaterialTheme.typography.bodyMedium)
                    Text("Leituras: ${summary?.count ?: 0}", style = MaterialTheme.typography.bodyMedium)
                    HintText("Últimas leituras disponíveis enquanto esta tela está aberta (até 60).")
                }
            }
            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Nível de sinal", style = MaterialTheme.typography.titleSmall)
                    Text("Último pacote recebido", style = MaterialTheme.typography.bodyMedium)
                    val hasPacket = SignalReadout.hasLastPacket(s.radio, s.packets)
                    SignalStrengthBars(s.radio.lastRssiDbm.takeIf { hasPacket })
                    Text("SNR: ${if (hasPacket) String.format(Locale("pt", "BR"), "%.1f dB", s.radio.lastSnrDb) else "—"}", style = MaterialTheme.typography.bodyMedium)
                    Text("RSSI: ${if (hasPacket) "${s.radio.lastRssiDbm} dBm" else "—"}", style = MaterialTheme.typography.bodyMedium)
                    if (!hasPacket) HintText("Sinal do último pacote indisponível.")
                    HorizontalDivider()
                    Text("Recebidos: ${s.packets?.received ?: "—"}", style = MaterialTheme.typography.bodyMedium)
                    Text("Enviados: ${s.packets?.sent ?: "—"}", style = MaterialTheme.typography.bodyMedium)
                    Text("Erros de recepção: ${s.packets?.receiveErrors ?: "—"}", style = MaterialTheme.typography.bodyMedium)
                    HintText("Contadores desde a inicialização do rádio.")
                    HintText("O último pacote é do nó ouvido mais recentemente pelo rádio; não representa a qualidade de um link específico.")
                }
            }
        }
    }
}

@Composable
internal fun ClockSection(vm: MeshCoreViewModel) {
    val engineState by vm.engineState.collectAsState()
    var radioTime by remember { mutableStateOf<Long?>(null) }
    var loading by remember { mutableStateOf(true) }
    var refresh by remember { mutableIntStateOf(0) }
    LaunchedEffect(engineState, refresh) {
        if (engineState == EngineState.Ready) {
            loading = true
            radioTime = vm.deviceTime()
        }
        loading = false
    }
    if (engineState != EngineState.Ready) {
        HintText("Conecte-se a um rádio para consultar seu relógio.")
        return
    }
    if (loading) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 12.dp)) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(12.dp))
            HintText("Consultando o rádio…")
        }
        return
    }
    val drift = radioTime?.let { it - System.currentTimeMillis() / 1000 }
    Text(
        "Relógio do rádio: " + (radioTime?.let {
            DateFormat.getDateTimeInstance().format(Date(it * 1000))
        } ?: "sem resposta"),
    )
    drift?.let { d ->
        Text(
            "Diferença de horário: " + formatDrift(d),
            style = MaterialTheme.typography.bodyMedium,
            color = if (kotlin.math.abs(d) > 30) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
    }
    ButtonFlowRow {
        OutlinedButton(onClick = {
            vm.syncDeviceClock()
            refresh++
        }) { Text("Sincronizar com o celular") }
        OutlinedButton(onClick = { refresh++ }) { Text("Consultar novamente") }
    }
    ExpandableHint("O aplicativo corrige automaticamente diferenças de horário superiores a 30 segundos ao se conectar.") {
        Text(
            "Rádios sem GPS perdem o horário quando são desligados e ligados novamente. A diferença de horário afeta mais do que os registros de data e hora: a ordenação das mensagens e a associação das reações dependem do relógio do remetente. Portanto, um rádio com horário incorreto pode fazer com que outros aplicativos associem suas reações à mensagem errada.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun PoliciesSection(vm: MeshCoreViewModel) {
    val self by vm.selfInfo.collectAsState()
    val info = self
    if (info == null) {
        HintText("Conecte-se a um rádio para editar as políticas da rede Mesh.")
        return
    }

    // Decompose the SELF_INFO policy bytes.
    val teleBase = info.telemetryModes and 0x03
    val teleLoc = (info.telemetryModes shr 2) and 0x03
    val teleEnv = (info.telemetryModes shr 4) and 0x03

    fun apply(
        base: Int = teleBase, loc: Int = teleLoc, env: Int = teleEnv,
        locPolicy: Int = info.advertLocPolicy, multiAcks: Int = info.multiAcks,
    ) {
        vm.setOtherParams((env shl 4) or (loc shl 2) or base, locPolicy, multiAcks)
    }

    SettingRow("Incluir localização nos anúncios", info.advertLocPolicy == 1) {
        apply(locPolicy = if (it) 1 else 0)
    }
    SettingRow("Múltiplos ACKs (cópias redundantes de confirmação)", info.multiAcks != 0) {
        apply(multiAcks = if (it) 1 else 0)
    }

    // A local send policy rather than a radio setting, but this is the
    // screen about how traffic moves, and it is the one MeshCore's FAQ
    // means when it says the fallback "can be turned off in settings".
    var floodFallback by remember { mutableStateOf(vm.prefs.floodFallbackOnLastRetry) }
    SettingRow("Usar inundação na última tentativa de envio", floodFallback) {
        floodFallback = it
        vm.prefs.floodFallbackOnLastRetry = it
    }
    ExpandableHint("Uma mensagem que falha duas vezes tem uma última tentativa por inundação.") {
        DetailText(
            "Esse é o comportamento padrão documentado do MeshCore. Se um repetidor usado na rota ficar indisponível, tentar novamente pelo mesmo caminho não funcionará. Por isso, na terceira tentativa, o caminho armazenado é descartado e a mensagem é enviada por inundação. A resposta também pode ensinar uma nova rota ao rádio. Se essa opção for desativada, uma rota desatualizada continuará falhando até que outro evento a atualize. Como os clientes não repetem mensagens de outra forma, é permitida apenas uma tentativa por inundação para cada mensagem.",
        )
    }

    Spacer(Modifier.height(4.dp))
    Text("Acesso à telemetria", style = MaterialTheme.typography.labelLarge)
    HintText("Quem pode consultar a telemetria deste nó: ninguém, permissões por contato ou todos.")
    val teleOptions = listOf("Negar", "Permissões", "Todos")
    Text("Básica (bateria)", style = MaterialTheme.typography.bodySmall)
    ChoiceChips(teleOptions, teleBase) { apply(base = it) }
    Text("Localização", style = MaterialTheme.typography.bodySmall)
    ChoiceChips(teleOptions, teleLoc) { apply(loc = it) }
    Text("Ambiente", style = MaterialTheme.typography.bodySmall)
    ChoiceChips(teleOptions, teleEnv) { apply(env = it) }

    Spacer(Modifier.height(8.dp))
    Text("Largura do hash do caminho no ar", style = MaterialTheme.typography.labelLarge)
    HintText("Bytes por salto nos caminhos dos pacotes. Todos os nós da rede Mesh devem usar o mesmo valor; firmware v10 ou superior.")
    // The active width is radio truth (DEVICE_INFO), not local state.
    val deviceInfo by vm.deviceInfo.collectAsState()
    // Options come from PathHashMode, not a literal list: this offered a
    // "4 B" chip for mode 3, which the radio refuses with
    // ERR_CODE_ILLEGAL_ARG, so tapping it silently did nothing.
    val pathMode = PathHashMode.modeFor(deviceInfo?.pathHashByteWidth ?: 1)
    ChoiceChips(PathHashMode.LABELS, pathMode) {
        vm.setPathHashMode(it)
    }

    Spacer(Modifier.height(8.dp))
    Text("Alcance global do Flood", style = MaterialTheme.typography.labelLarge)
    ExpandableHint("Restringe o roteamento Flood a uma região identificada. Em branco = sem região.") {
        Text(
            "Salvo no rádio como padrão, permanece após reinicializações e se aplica " +
                "a qualquer aplicativo conectado. As regiões por canal (abaixo) substituem essa configuração " +
                "em cada envio. Em firmwares antigos que não permitem salvar um padrão, o aplicativo define essa configuração a cada " +
                "conexão.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    val radioDefault by vm.radioDefaultScope.collectAsState()
    io.github.thatsfguy.meshcore.presentation.radioDefaultScopeLine(radioDefault)?.let { HintText(it) }
    val currentRegion by vm.floodScopeRegion.collectAsState()
    var region by remember(currentRegion) { mutableStateOf(currentRegion ?: "") }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = region,
            onValueChange = { region = it },
            label = { Text("Região (ex.: campinas)") },
            singleLine = true,
            isError = region.isNotBlank() && !Regions.isValid(region),
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = { vm.setFloodScope(region.trim()) },
            enabled = Regions.isValid(region),
        ) { Text("Definir") }
        TextButton(onClick = {
            region = ""
            vm.setFloodScope(null)
        }) { Text("Limpar") }
    }

    Spacer(Modifier.height(12.dp))
    Text("Regiões", style = MaterialTheme.typography.labelLarge)
    RegionsSection(vm)
}

@Composable
internal fun AutoAddSection(vm: MeshCoreViewModel) {
    val flags by vm.autoAddFlags.collectAsState()
    val current = flags
    if (current == null) {
        HintText("Conecte-se a um rádio para consultar a política de adição automática.")
        return
    }
    HintText("Define quais tipos de anúncio são adicionados automaticamente à lista de contatos quando recebidos.")

    fun toggle(bit: Int, on: Boolean) {
        vm.setAutoAddConfig(if (on) current or bit else current and bit.inv())
    }
    SettingRow("Contatos (chat)", current and Codes.AUTO_ADD_CHAT != 0) {
        toggle(Codes.AUTO_ADD_CHAT, it)
    }
    SettingRow("Repetidores", current and Codes.AUTO_ADD_REPEATER != 0) {
        toggle(Codes.AUTO_ADD_REPEATER, it)
    }
    // With the radio adding every repeater, there is nothing to choose
    // between, so these only appear while it is not. They are the app's
    // own rules — the radio has no notion of which repeaters are useful.
    if (current and Codes.AUTO_ADD_REPEATER == 0) {
        var relaying by remember { mutableStateOf(vm.prefs.autoAddRelayingRepeaters) }
        var direct by remember { mutableStateOf(vm.prefs.autoAddDirectRepeaters) }
        Column(Modifier.padding(start = 16.dp)) {
            HintText("O rádio não está adicionando repetidores automaticamente. Este aplicativo pode adicionar os repetidores úteis:")
            SettingRow("…que retransmitiram mensagens recebidas", relaying) {
                relaying = it
                vm.setRepeaterRule(relaysMyTraffic = it)
            }
            SettingRow("…detectados diretamente pelo meu rádio", direct) {
                direct = it
                vm.setRepeaterRule(heardDirect = it)
            }
            ExpandableHint("\"Retransmitido\" significa 3 ou mais mensagens na última semana.") {
                Text(
                    "A rota de uma mensagem lista um hash curto para cada repetidor pelo qual ela passou " +
                        "Um repetidor é considerado retransmissor do seu tráfego quando seu hash " +
                        "aparece nas rotas de pelo menos 3 mensagens que você recebeu na " +
                        "última semana. Um número menor pode indicar uma inundação isolada vinda de longe ou outro " +
                        "nó que por acaso compartilha o mesmo hash. Quando outro nó conhecido compartilha esse mesmo hash curto, " +
                        "as retransmissões podem pertencer ao outro nó, e esse repetidor não é " +
                        "contabilizado.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    SettingRow("Servidores de sala", current and Codes.AUTO_ADD_ROOM != 0) {
        toggle(Codes.AUTO_ADD_ROOM, it)
    }
    SettingRow("Sensores", current and Codes.AUTO_ADD_SENSOR != 0) {
        toggle(Codes.AUTO_ADD_SENSOR, it)
    }
    SettingRow("Substituir o nó mais antigo quando a lista estiver cheia", current and Codes.AUTO_ADD_OVERWRITE_OLDEST != 0) {
        toggle(Codes.AUTO_ADD_OVERWRITE_OLDEST, it)
    }
    // The radio does this, not the app (BaseChatMesh.cpp,
    // allocateContactSlot skips flags & 0x01) — but the toggle alone
    // reads as though a favourite could be the one that goes.
    HintText(
        "Os favoritos nunca são substituídos. \"Mais antigo\" é o nó do qual o rádio não recebe notícias há mais tempo.",
    )
}

@Composable
internal fun CustomVarsSection(vm: MeshCoreViewModel) {
    val vars by vm.customVars.collectAsState()
    val engineState by vm.engineState.collectAsState()
    if (engineState != EngineState.Ready) {
        HintText("Conecte-se a um rádio para consultar as variáveis personalizadas.")
        return
    }

    // GPS is the variable users actually flip — give it a switch.
    if (vars.containsKey("gps")) {
        SettingRow("Módulo GPS", vars["gps"] == "1") {
            vm.setCustomVar("gps", if (it) "1" else "0")
        }
    }
    if (vars.isEmpty()) {
        HintText("Este firmware não informou variáveis personalizadas.")
    } else {
        for ((k, v) in vars) {
            Text("$k: $v", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
        }
    }
    Spacer(Modifier.height(4.dp))
    var key by remember { mutableStateOf("") }
    var value by remember { mutableStateOf("") }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = key, onValueChange = { key = it },
            label = { Text("Variável") }, singleLine = true, modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        OutlinedTextField(
            value = value, onValueChange = { value = it },
            label = { Text("Valor") }, singleLine = true, modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = {
                vm.setCustomVar(key.trim(), value.trim())
                key = ""; value = ""
            },
            enabled = key.isNotBlank(),
        ) { Text("Definir") }
    }
}

@Composable
internal fun ChannelsSection(vm: MeshCoreViewModel, onEdit: (ChannelEntity) -> Unit) {
    val channels by vm.dbChannels.collectAsState()
    var showAdd by remember { mutableStateOf(false) }

    if (channels.isEmpty()) {
        HintText("Nenhum canal configurado.")
    }
    for (ch in channels) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("${ch.idx}: ${ch.name.ifBlank { "(sem nome)" }}", Modifier.weight(1f))
            TextButton(onClick = { onEdit(ch) }) { Text("Editar") }
        }
    }
    ButtonFlowRow {
        OutlinedButton(onClick = { showAdd = true }) { Text("Adicionar canal…") }
    }

    if (showAdd) {
        ChannelAddSheet(vm, onDismiss = { showAdd = false })
    }
}

// `AppSection` used to be all six of the following in one accordion:
// theme, storage-encryption status, map tiles, notifications and their
// two sub-switches, the diagnostics toggle AND its log viewer, backup,
// blocking and retention. A screen inside a section inside a screen.
// They are separate screens now (LESSONS §13).

@Composable
internal fun AppearanceSection(vm: MeshCoreViewModel) {
    var theme by remember { mutableStateOf(vm.prefs.theme) }
    ButtonFlowRow {
        for (option in listOf("system", "light", "dark")) {
            OutlinedButton(
                onClick = {
                    theme = option
                    vm.prefs.theme = option
                },
                enabled = theme != option,
            ) { Text(when (option) { "system" -> "Sistema"; "light" -> "Claro"; else -> "Escuro" }) }
        }
    }
    HintText("\"Sistema\" acompanha a configuração de tema claro ou escuro do celular.")

    Spacer(Modifier.height(16.dp))
    Text("Unidades", style = MaterialTheme.typography.labelLarge)
    var units by remember { mutableStateOf(vm.prefs.units) }
    val resolved by vm.unitSystem.collectAsState()
    ButtonFlowRow {
        for ((value, label) in listOf(
            UnitSystem.FOLLOW_SYSTEM to "Sistema",
            UnitSystem.METRIC to "Métrico",
            UnitSystem.IMPERIAL to "Imperial",
        )) {
            OutlinedButton(
                onClick = {
                    units = value
                    vm.prefs.units = value
                },
                enabled = units != value,
            ) { Text(label) }
        }
    }
    // Says what is in force, not just what was chosen: "System" on its
    // own does not tell you which way it went, and that is the only
    // thing the reader actually wants to know.
    HintText("Exibindo ${Units.label(resolved)}. \"Sistema\" segue a região configurada no celular.")
    ExpandableHint("Somente distâncias, temperaturas e altitudes.") {
        Text(
            "Os dados técnicos do rádio não mudam: a frequência continua em MHz, o sinal em dB e " +
                "a pressão em hPa — essas grandezas não possuem uma forma alternativa de " +
                "medição que seja mais útil para quem opera uma rede Mesh. Os dados enviados " +
                "pelos nós são armazenados exatamente como foram recebidos; esta opção altera " +
                "apenas a forma de exibição, sem perda de informações ao alternar as unidades.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun PrivacySection(vm: MeshCoreViewModel) {
    // Storage encryption status — if the Keystore failed, the user must
    // know the database is NOT encrypted rather than assume it is. This
    // is also surfaced on the hub tile, because it is the one thing here
    // nobody should have to open a page to discover.
    val dbWarning = io.github.thatsfguy.meshcore.android.storage.DatabaseKey
        .encryptionUnavailableReason
    if (dbWarning == null) {
        HintText("O armazenamento de mensagens é criptografado (SQLCipher, com a chave protegida no armazenamento seguro do dispositivo).")
    } else {
        Text(
            "⚠ $dbWarning",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }

    Spacer(Modifier.height(12.dp))
    var tiles by remember { mutableStateOf(vm.prefs.mapTilesEnabled) }
    SettingRow("Carregar mapas pela rede", tiles) {
        tiles = it
        vm.prefs.mapTilesEnabled = it
    }
    ExpandableHint("O mapa é o único recurso do aplicativo que realiza conexões HTTP externas.") {
        Text(
            "Com o carregamento de mapas desativado, os marcadores dos nós continuam aparecendo " +
                "em um fundo vazio. Nenhum dado é baixado e terceiros não recebem informações " +
                "sobre as áreas que você consulta. Nenhum outro recurso deste aplicativo " +
                "faz conexões externas; ele funciona até mesmo no modo avião.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun NotificationsSection(vm: MeshCoreViewModel) {
    var notifications by remember { mutableStateOf(vm.prefs.notificationsEnabled) }
    SettingRow("Notificações de mensagens", notifications) {
        notifications = it
        vm.prefs.notificationsEnabled = it
    }
    // Finer control (PARITY §3). Per-thread mutes live on the channel
    // and contact sheets; these are the per-kind switches above them.
    if (notifications) {
        var notifyDirect by remember { mutableStateOf(vm.prefs.notifyDirect) }
        var notifyChannels by remember { mutableStateOf(vm.prefs.notifyChannels) }
        SettingRow("  · Mensagens diretas", notifyDirect) {
            notifyDirect = it
            vm.prefs.notifyDirect = it
        }
        SettingRow("  · Mensagens dos canais", notifyChannels) {
            notifyChannels = it
            vm.prefs.notifyChannels = it
        }
        ExpandableHint("Silencie uma conversa individual na própria tela dela.") {
            Text(
                "Uma conversa silenciada continua sendo contabilizada como não lida. O silêncio " +
                    "evita interrupções, mas não oculta o recebimento de novas mensagens.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun DiagnosticsSection(vm: MeshCoreViewModel) {
    var diagnostics by remember { mutableStateOf(vm.prefs.diagnosticsEnabled) }
    SettingRow("Registro de diagnóstico", diagnostics) {
        diagnostics = it
        vm.prefs.diagnosticsEnabled = it
    }
    HintText("Informações secretas (senhas, chaves e PSKs) são ocultadas antes da gravação das linhas.")
    if (diagnostics) {
        DiagnosticsViewer(vm)
    }
    Spacer(Modifier.height(16.dp))
    ChannelDatagramTool(vm)
}

/**
 * Send a binary datagram to a channel — a developer tool, and labelled
 * as one.
 *
 * This app is a chat client and has no use for datagrams of its own.
 * What it now has is the ability to carry them, and the only honest way
 * to show that works is to let someone send one and watch another
 * client receive it. Inbound datagrams are written to the diagnostics
 * log rather than rendered: the payload belongs to whichever
 * application owns its data type, and drawing another app's bytes as
 * text is the mistake PARITY §12 exists to prevent.
 */
@Composable
private fun ChannelDatagramTool(vm: MeshCoreViewModel) {
    val channels by vm.dbChannels.collectAsState()
    val connected by vm.engineState.collectAsState()
    var channelIdx by remember { mutableStateOf("0") }
    var dataType by remember { mutableStateOf(io.github.thatsfguy.meshcore.presentation.DatagramTool.DEFAULT_TYPE) }
    var payloadHex by remember { mutableStateOf("") }
    var note by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Text(io.github.thatsfguy.meshcore.presentation.DatagramTool.TITLE, style = MaterialTheme.typography.labelLarge)
    ExpandableHint(io.github.thatsfguy.meshcore.presentation.DatagramTool.SUMMARY) {
        Text(
            io.github.thatsfguy.meshcore.presentation.DatagramTool.HINT,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = channelIdx,
            onValueChange = { channelIdx = it.filter(Char::isDigit).take(1) },
            label = { Text("Canal") },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        OutlinedTextField(
            value = dataType,
            onValueChange = { dataType = it.filter { c -> c.isDigit() || c in "abcdefABCDEF" }.take(4) },
            label = { Text("Tipo (hexadecimal)") },
            singleLine = true,
            modifier = Modifier.weight(1.4f),
        )
    }
    OutlinedTextField(
        value = payloadHex,
        onValueChange = { payloadHex = it.filter { c -> c.isDigit() || c in "abcdefABCDEF" } },
        label = { Text("Conteúdo (hexadecimal)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    val idx = channelIdx.toIntOrNull()
    val type = dataType.toIntOrNull(16)
    val named = channels.firstOrNull { it.idx == idx }?.name?.takeIf { it.isNotBlank() }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Button(
            onClick = {
                busy = true
                note = null
                scope.launch {
                    val bytes = io.github.thatsfguy.meshcore.util.hexToBytesOrNull(payloadHex)
                    note = when {
                        bytes == null -> io.github.thatsfguy.meshcore.presentation.DatagramTool.BAD_PAYLOAD
                        else -> {
                            val ok = vm.sendChannelDatagram(idx ?: -1, type ?: 0, bytes)
                            if (ok) {
                                "${bytes.size} bytes enviados para o canal $idx."
                            } else {
                                io.github.thatsfguy.meshcore.presentation.DatagramTool.REFUSED
                            }
                        }
                    }
                    busy = false
                }
            },
            enabled = !busy && connected == EngineState.Ready &&
                idx != null && type != null && payloadHex.isNotBlank(),
        ) { Text(if (busy) "Enviando…" else "Enviar datagrama") }
        if (named != null) {
            Spacer(Modifier.width(8.dp))
            Text("→ $named", style = MaterialTheme.typography.bodySmall)
        }
    }
    note?.let { HintText(it) }
}

// ----------------------------------------------------------------------
// Shared pieces (also used by AddNodeSheet)
// ----------------------------------------------------------------------

@Composable
internal fun SavedNodesList(vm: MeshCoreViewModel) {
    var refresh by remember { mutableIntStateOf(0) }
    val nodes = remember(refresh) { vm.prefs.savedNodes() }
    if (nodes.isEmpty()) return
    Column {
        Text(
            "Nós salvos",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(top = 8.dp),
        )
        for (node in nodes) {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(node.name ?: node.address, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "${node.kind.uppercase()} · ${node.address}${node.port?.let { ":$it" } ?: ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = { vm.connectSaved(node) }) { Text("Conectar") }
                // "Remover", not "Forget". Android's Bluetooth settings has
                // a "Forget device" that drops the PAIRING; this only drops
                // the app's list entry. Sharing the word sent someone
                // looking for the first one to this button, and their new
                // BLE PIN went untested because the bond was still in place.
                TextButton(onClick = {
                    vm.forgetNode(node)
                    refresh++
                }) { Text("Remover") }
            }
        }
    }
}

@Composable
internal fun DiagnosticsViewer(vm: MeshCoreViewModel) {
    val lines by vm.diagnosticsLines.collectAsState()
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(max = 240.dp)
            .padding(top = 4.dp),
    ) {
        if (lines.isEmpty()) {
            HintText("O registro está vazio. Informações secretas (senhas, chaves e PSKs) são ocultadas antes de serem exibidas aqui.")
        }
        LazyColumn {
            items(lines.size) { i ->
                Text(
                    lines[lines.size - 1 - i],
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
    }
}

/** The stern one-time warning SCOPE.md requires before TCP can be enabled. */
@Composable
fun TcpSternWarningDialog(onAccept: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Ativar transporte TCP?") },
        text = {
            Text(
                "A conexão TCP do MeshCore NÃO É CRIPTOGRAFADA nem AUTENTICADA.\n\n" +
                    "• Todas as mensagens enviadas e recebidas trafegam pela rede em texto simples.\n" +
                    "• As senhas de acesso a repetidores e servidores de sala também trafegam em texto simples.\n" +
                    "• Qualquer pessoa que consiga acessar o IP e a porta do rádio poderá controlá-lo.\n\n" +
                    "Use TCP somente para acessar um nó MeshCore por Wi-Fi ou Ethernet em uma rede confiável " +
                    "sob seu controle. Nunca use em redes Wi-Fi não confiáveis ou na internet pública.\n\n" +
                    "Enquanto essa conexão estiver ativa, o status continuará indicando que o link " +
                    "não é criptografado.",
            )
        },
        confirmButton = {
            TextButton(onClick = onAccept) { Text("Entendo o risco — ativar") }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancelar") } },
    )
}

/** BLE scan + USB attach + TCP host:port entry, per-transport gated. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddNodeSheet(vm: MeshCoreViewModel, tcpEnabled: Boolean, onDismiss: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var discovered by remember {
        mutableStateOf(listOf<io.github.thatsfguy.meshcore.android.platform.DiscoveredDevice>())
    }

    if (vm.prefs.bleEnabled) {
        LaunchedEffect(Unit) {
            runCatching {
                io.github.thatsfguy.meshcore.android.platform.BleScanner.scan(context)
                    .collect { discovered = it }
            }
        }
    }

    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
            Text("Adicionar nó", style = MaterialTheme.typography.headlineSmall)

            if (vm.prefs.bleEnabled) {
                Text(
                    "Rádios Bluetooth próximos",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 12.dp),
                )
                if (discovered.isEmpty()) {
                    HintText("Procurando… verifique se o rádio está ligado e anunciando.")
                }
                LazyColumn(Modifier.heightIn(max = 220.dp)) {
                    items(discovered, key = { it.address }) { dev ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(dev.name ?: dev.address)
                                Text(
                                    "${dev.address} · ${dev.rssi} dBm",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = {
                                vm.connectBle(dev.address, dev.name)
                                onDismiss()
                            }) { Text("Conectar") }
                        }
                    }
                }
            } else {
                HintText("O transporte Bluetooth está desativado em Configurações → Transportes.")
            }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            if (vm.prefs.usbEnabled) {
                Text("Rádios USB conectados", style = MaterialTheme.typography.titleSmall)
                val usbDevices = remember {
                    io.github.thatsfguy.meshcore.android.platform.UsbDevices.attached(context)
                }
                if (usbDevices.isEmpty()) {
                    HintText("Nenhum dispositivo USB serial compatível conectado (CDC-ACM / CP210x).")
                }
                for (attached in usbDevices) {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(attached.device.productName ?: attached.device.deviceName)
                            Text(
                                attached.driver,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = {
                            io.github.thatsfguy.meshcore.android.platform.UsbDevices
                                .requestPermission(context, attached.device) { granted ->
                                    if (granted) vm.connectUsb(attached.device)
                                }
                            onDismiss()
                        }) { Text("Conectar") }
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
            }

            if (tcpEnabled) {
                Text("Rádio de rede (TCP — sem criptografia)", style = MaterialTheme.typography.titleSmall)
                var host by remember { mutableStateOf(vm.prefs.lastTcpHost ?: "192.168.40.10") }
                var port by remember {
                    mutableStateOf(vm.prefs.lastTcpPort.takeIf { it != 0 }?.toString() ?: "5000")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = host,
                        onValueChange = { host = it },
                        label = { Text("Servidor") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(
                        value = port,
                        onValueChange = { port = it },
                        label = { Text("Porta") },
                        singleLine = true,
                        modifier = Modifier.width(100.dp),
                    )
                }
                TextButton(onClick = {
                    val p = port.toIntOrNull()
                    if (host.isNotBlank() && p != null && p in 1..65535) {
                        vm.connectTcp(host.trim(), p)
                        onDismiss()
                    }
                }) { Text("Conectar (sem criptografia)") }
            } else {
                HintText(
                    "O transporte TCP está desativado. Ative-o em Configurações → Meios de conexão " +
                        "(é necessário confirmar o aviso sobre o envio de dados em texto simples).",
                )
            }
        }
    }
}

/**
 * Human-readable clock drift. Sign is stated in words rather than as a
 * bare "+"/"-", which nobody reads correctly under a status line.
 */
internal fun formatDrift(seconds: Long): String {
    val magnitude = kotlin.math.abs(seconds)
    val amount = when {
        magnitude == 0L -> return "sem diferença — relógios sincronizados"
        magnitude < 60 -> "$magnitude s"
        magnitude < 3600 -> "${magnitude / 60} min ${magnitude % 60} s"
        magnitude < 86_400 -> "${magnitude / 3600} h ${(magnitude % 3600) / 60} min"
        else -> "${magnitude / 86_400} dias"
    }
    return if (seconds > 0) "$amount (rádio adiantado)" else "$amount (rádio atrasado)"
}

/**
 * Este rádio's settings as a `meshcore://radio/set` code, for someone
 * joining the mesh. Values come from the radio, not the edit fields, so
 * an unsaved edit is never handed out. Potência de transmissão is not in it, on purpose
 * (MESHCORE_PROTOCOL §QR): that is the scanner's legal limit, not the
 * mesh's.
 */
@Composable
private fun RadioShareDialog(uri: String?, region: String?, onDismiss: () -> Unit) {
    val qr = remember(uri) { uri?.let { runCatching { io.github.thatsfguy.meshcore.android.platform.Qr.encode(it) }.getOrNull() } }
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Compartilhar configurações do rádio") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (qr == null) {
                    Text(
                        "O rádio ainda não informou a largura do hash de saltos, por isso o código não pode " +
                            "incluir esse dado. Reconecte e tente novamente.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    androidx.compose.foundation.Image(
                        qr.asImageBitmap(),
                        contentDescription = "QR Code das configurações do rádio",
                        modifier = Modifier.size(280.dp),
                    )
                    Text(
                        if (region != null) {
                            "Frequência, largura de banda, SF, CR, largura do hash de saltos e região nº $region. " +
                                "A potência de transmissão não é incluída, pois depende do limite legal do dispositivo que fará a leitura."
                        } else {
                            "Frequência, largura de banda, SF, CR e largura do hash de saltos; sem região. " +
                                "A potência de transmissão não é incluída, pois depende do limite legal do dispositivo que fará a leitura."
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Concluído") } },
        dismissButton = {
            if (uri != null) {
                TextButton(onClick = {
                    clipboard.setText(androidx.compose.ui.text.AnnotatedString(uri))
                }) { Text("Copiar link") }
            }
        },
    )
}
