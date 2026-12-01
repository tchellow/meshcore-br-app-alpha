package io.github.thatsfguy.meshcore.android.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.thatsfguy.meshcore.android.ui.MeshCoreViewModel
import io.github.thatsfguy.meshcore.engine.EngineState

/**
 * First-run setup (PARITY.md §1, `SetupScreen`).
 *
 * The gap this closes is that the app used to drop a new user into an
 * empty Chats list with no indication that a radio was required, let
 * alone which four numbers had to match everyone else's.
 *
 * It is a checklist, not a wizard: each step reports whether it is done
 * and offers the one action that does it. A wizard that must be
 * completed in order is the wrong shape here — plenty of users arrive
 * with a radio already configured by someone else, and should be able
 * to skip straight past.
 */
@Composable
fun SetupScreen(vm: MeshCoreViewModel, onDone: () -> Unit) {
    val engineState by vm.engineState.collectAsState()
    val self by vm.selfInfo.collectAsState()
    val connected = engineState == EngineState.Ready
    var presetSheet by remember { mutableStateOf(false) }
    var name by remember(self?.name) { mutableStateOf(self?.name.orEmpty()) }
    val mode by vm.prefs.appModeFlow.collectAsState()
    val simple = mode == io.github.thatsfguy.meshcore.presentation.AppMode.Simple
    val channelKinds by vm.channelKinds.collectAsState()
    val inAGroup = channelKinds.values.any { it == io.github.thatsfguy.meshcore.protocol.ChannelKind.Private }
    val scanLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        com.journeyapps.barcodescanner.ScanContract(),
    ) { result -> result.contents?.let { vm.importScannedCode(it) } }

    val matches = remember(self?.freqKhz, self?.bwHz, self?.sf, self?.cr) {
        val info = self
        if (info == null) {
            emptyList()
        } else {
            io.github.thatsfguy.meshcore.protocol.RadioPresets.matching(
                info.freqKhz, info.bwHz, info.sf, info.cr,
            )
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
    ) {
        Text(io.github.thatsfguy.meshcore.presentation.SetupChecklist.TITLE, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        HintText(
            "Este aplicativo se comunica com um rádio MeshCore LoRa por Bluetooth ou USB. Sem um rádio, " +
                "não há como enviar mensagens — não existe alternativa pela internet, " +
                "por decisão de projeto.",
        )

        // Asked first: it decides how much of the app the rest of setup,
        // and everything after it, shows. Changeable any time in Settings.
        Spacer(Modifier.height(16.dp))
        Text("Como você pretende usar o aplicativo?", style = MaterialTheme.typography.titleSmall)
        // The whole row is the target, label included: driving this on a
        // phone, a tap on the words "Full: …" did nothing and setup
        // finished in the mode the user had just tried to leave.
        for ((choice, label) in listOf(
            io.github.thatsfguy.meshcore.presentation.AppMode.Simple to
                "Simples: conversas e canais do meu grupo",
            io.github.thatsfguy.meshcore.presentation.AppMode.Full to
                "Completo: nós, mapa, repetidores e configurações do rádio",
        )) {
            androidx.compose.foundation.layout.Row(
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(
                        selected = mode == choice,
                        role = androidx.compose.ui.semantics.Role.RadioButton,
                        onClick = { vm.prefs.appMode = choice },
                    ),
            ) {
                androidx.compose.material3.RadioButton(selected = mode == choice, onClick = null)
                Text(label)
            }
        }
        HintText("Você pode alterar essa opção a qualquer momento nas Configurações. Nada será perdido.")

        Spacer(Modifier.height(20.dp))
        // Steps and wording are shared (SetupChecklist) so iOS says the same.
        val connectionLabel by vm.connectionLabel.collectAsState()
        val steps = io.github.thatsfguy.meshcore.presentation.SetupChecklist.steps(
            connected = connected,
            connectionLabel = connectionLabel,
            nodeName = self?.name,
            matchingPresets = matches.map { it.name },
            simple = simple,
            inAGroup = inAGroup,
        )
        for (step in steps) {
            SetupStep(step.number, step.title, step.done, step.detail) {
                when (step.key) {
                    io.github.thatsfguy.meshcore.presentation.SetupChecklist.CONNECT ->
                        HintText("Acesse Configurações → Conexão para parear ou conectar um rádio.")
                    io.github.thatsfguy.meshcore.presentation.SetupChecklist.NAME ->
                        if (!connected) {
                            HintText(io.github.thatsfguy.meshcore.presentation.SetupChecklist.NEEDS_RADIO)
                        } else {
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = { Text("Nome do nó") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            ButtonFlowRow {
                                TextButton(
                                    onClick = { vm.setAdvertName(name.trim()) },
                                    enabled = name.isNotBlank() && name.trim() != self?.name,
                                ) { Text("Definir nome") }
                            }
                        }
                    io.github.thatsfguy.meshcore.presentation.SetupChecklist.RADIO ->
                        if (!connected) {
                            HintText(io.github.thatsfguy.meshcore.presentation.SetupChecklist.NEEDS_RADIO)
                        } else {
                            ButtonFlowRow {
                                TextButton(onClick = { presetSheet = true }) { Text("Escolher uma configuração regional…") }
                            }
                            HintText(io.github.thatsfguy.meshcore.protocol.RadioPresets.REGULATORY_CAVEAT)
                        }
                    io.github.thatsfguy.meshcore.presentation.SetupChecklist.GROUP ->
                        if (connected) {
                            OutlinedButton(onClick = {
                                scanLauncher.launch(meshScanOptions("Ler o código do canal do seu grupo's channel code"))
                            }) { Text("Ler o código do canal") }
                        } else {
                            HintText(io.github.thatsfguy.meshcore.presentation.SetupChecklist.NEEDS_RADIO)
                        }
                    else -> HintText("A lista completa está em Configurações → Sobre.")
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        ButtonFlowRow {
            OutlinedButton(onClick = {
                vm.prefs.setupComplete = true
                onDone()
            }) { Text(io.github.thatsfguy.meshcore.presentation.SetupChecklist.finishLabel(connected)) }
        }
        Spacer(Modifier.height(32.dp))
    }

    if (presetSheet) {
        RadioPresetSheet(vm, onDismiss = { presetSheet = false })
    }
}

@Composable
private fun SetupStep(
    number: Int,
    title: String,
    done: Boolean,
    detail: String,
    content: @Composable () -> Unit,
) {
    Spacer(Modifier.height(16.dp))
    Text(
        (if (done) "✓ " else "$number. ") + title,
        style = MaterialTheme.typography.titleSmall,
        color = if (done) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
    )
    HintText(detail)
    if (!done) content()
}
