package io.github.thatsfguy.meshcore.android.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import io.github.thatsfguy.meshcore.protocol.Regions
import kotlinx.coroutines.launch

/**
 * Regions (flood scope) — Settings → Mesh policies. PARITY.md §8.
 *
 * A region is a routing label: the radio hashes the name and only floods
 * packets carrying the matching scope tag. It is NOT a privacy boundary,
 * and the copy here has to keep saying so — a channel scoped to a region
 * is exactly as readable as it was before, just carried by fewer nodes.
 *
 * Region names are shared out of band or discovered from repeaters.
 * Discovered names come off the mesh from nodes we can't authenticate,
 * so nothing is stored automatically: they are shown, and the user adds
 * the ones they mean to use.
 */
@Composable
fun RegionsSection(vm: MeshCoreViewModel) {
    val regions by vm.regions.collectAsState()
    val channelRegions by vm.channelRegions.collectAsState()
    val stuck by vm.floodScopeStuck.collectAsState()
    var newRegion by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf<String?>(null) }
    var discovering by remember { mutableStateOf(false) }
    var discovered by remember { mutableStateOf<MeshCoreViewModel.RegionDiscovery?>(null) }
    val scope = rememberCoroutineScope()

    // "Not privacy" stays in the summary: a user who reads only the
    // first line must not come away thinking a region hides anything.
    ExpandableHint("Restringe quais repetidores retransmitem uma mensagem por Flood — trata-se de roteamento, não de privacidade.") {
        DetailText(
            "Qualquer pessoa que consiga ouvir o tráfego ainda poderá lê-lo exatamente como antes. " +
                "Os nomes devem conter letras minúsculas, números e hífens.",
        )
    }

    stuck?.let {
        Spacer(Modifier.height(4.dp))
        Text(
            "O rádio pode continuar limitado à região $it — houve uma falha ao restaurar o escopo " +
                "após um envio. Reconecte-se ou defina o escopo de Flood abaixo antes de enviar novamente.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }

    Spacer(Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = newRegion,
            onValueChange = { newRegion = it },
            label = { Text("Nome da região (ex.: campinas)") },
            singleLine = true,
            isError = newRegion.isNotBlank() && !Regions.isValid(newRegion),
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = { vm.addRegion(newRegion); newRegion = "" },
            enabled = Regions.isValid(newRegion),
        ) { Text("Adicionar") }
    }

    ButtonFlowRow {
        TextButton(
            onClick = {
                discovering = true
                scope.launch {
                    discovered = vm.discoverRegions()
                    discovering = false
                }
            },
            enabled = !discovering,
        ) { Text("Descobrir regiões em repetidores…") }
    }
    if (discovering) SectionSpinner("Consultando repetidores próximos…")

    Spacer(Modifier.height(4.dp))
    if (regions.isEmpty()) {
        HintText("Nenhuma região cadastrada. Adicione uma acima ou descubra quais regiões os repetidores próximos conhecem.")
    } else {
        for (region in regions) {
            val usedBy = channelRegions.filterValues { it == region }.keys.sorted()
            Row(
                Modifier.fillMaxWidth().padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    // A bullet, not '#': the '#' read as part of the name, and a
                    // repeater lists this same region as a bare "mi".
                    Text("• $region", style = MaterialTheme.typography.bodyLarge)
                    if (usedBy.isNotEmpty()) {
                        HintText(
                            "Utilizada pelos canais " + usedBy.joinToString(", ") { it.toString() },
                        )
                    }
                }
                TextButton(onClick = { confirmDelete = region }) {
                    Text("Remover", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    confirmDelete?.let { region ->
        val usedBy = channelRegions.filterValues { it == region }.keys.sorted()
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Remover a região $region?") },
            text = {
                Text(
                    if (usedBy.isEmpty()) {
                        "O nome será removido deste celular. Nada será alterado no rádio " +
                            "ou em qualquer repetidor."
                    } else {
                        // Silently leaving a channel pointed at a deleted
                        // region would keep scoping its traffic to a name
                        // the user believes is gone.
                        "O canal " + usedBy.joinToString(", ") { it.toString() } +
                            " voltará a usar o escopo de Flood geral do aplicativo. Nada " +
                            "será alterado no rádio ou em qualquer repetidor."
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = { vm.removeRegion(region); confirmDelete = null }) {
                    Text("Remover", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) { Text("Cancelar") }
            },
        )
    }

    discovered?.let { found ->
        DiscoveredRegionsDialog(
            result = found,
            known = regions,
            onAdd = { vm.addRegion(it) },
            onDismiss = { discovered = null },
        )
    }
}

/**
 * What nearby repeaters answered. Nothing here is authenticated — any
 * node in range can claim any region name — so this is a list to choose
 * from, never a list that gets imported.
 */
@Composable
private fun DiscoveredRegionsDialog(
    result: MeshCoreViewModel.RegionDiscovery,
    known: List<String>,
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Regiões identificadas") },
        text = {
            Column {
                val found = result.names
                if (found.isEmpty()) {
                    Text(
                        when {
                            result.asked == 0 ->
                                "Nenhum repetidor respondeu ao anúncio de descoberta, portanto não havia " +
                                    "nenhum para consultar. Talvez não haja repetidores ao alcance."
                            result.answered > 0 ->
                                "${result.answered} de ${result.asked} repetidor(es) responderam, " +
                                    "mas nenhum utiliza regiões nomeadas — eles retransmitem " +
                                    "apenas no escopo global. Não há nada para adicionar."
                            else ->
                                "Foram consultados ${result.asked} repetidor(es), mas nenhum respondeu. " +
                                    "Eles podem estar fora de alcance ou usando um firmware sem suporte a regiões."
                        },
                    )
                } else {
                    Text(
                        "Names informados por repetidores próximos. Nenhum deles foi autenticado — " +
                            "adicione somente os nomes que você reconhece.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    for (region in found) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("• $region", Modifier.weight(1f))
                            if (region in known) {
                                HintText("adicionada")
                            } else {
                                TextButton(onClick = { onAdd(region) }) { Text("Adicionar") }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Concluído") } },
    )
}

/**
 * Region picker for one channel slot. Tapping the selected region clears
 * it, matching the reference client — and "none" is a real choice, not a
 * missing one, so it is spelled out.
 */
@Composable
fun ChannelRegionPicker(vm: MeshCoreViewModel, channelIndex: Int) {
    val regions by vm.regions.collectAsState()
    val channelRegions by vm.channelRegions.collectAsState()
    val current = channelRegions[channelIndex]

    Text("Região (escopo de Flood)", style = MaterialTheme.typography.labelLarge)
    if (regions.isEmpty()) {
        HintText("Nenhuma região definida. Adicione uma em Configurações → Políticas da rede mesh → Regiões.")
        return
    }
    HintText(
        if (current == null) {
            "Nenhuma região definida para este canal: as mensagens usam o escopo de Flood geral " +
                "do aplicativo (Configurações → Políticas da rede mesh)."
        } else {
            "As mensagens deste canal são enviadas com o escopo da região $current. Isso " +
                "altera quais repetidores as retransmitem, não quem pode lê-las."
        },
    )
    ChoiceChips(
        options = listOf("Nenhuma") + regions,
        selected = if (current == null) 0 else regions.indexOf(current) + 1,
    ) { index ->
        vm.setChannelRegion(channelIndex, if (index == 0) null else regions[index - 1])
    }
}
