package io.github.thatsfguy.meshcore.android.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Checkbox
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.thatsfguy.meshcore.android.ui.MeshCoreViewModel

/**
 * The confirmations for anything scanned, hosted once at the app root.
 *
 * These lived inside NodesScreen, which meant they only existed while
 * that screen was composed. A code scanned from the Chats button set the
 * pending state and nothing ever drew it — the scan silently did
 * nothing, for contact cards, channel shares and settings codes alike.
 * Same failure as the old "Show route on map": a flag set for a screen
 * that was not listening.
 *
 * Nothing here applies anything on its own. Each dialog states what will
 * change and waits, because none of these codes is authenticated and one
 * of them retunes the radio.
 */
@Composable
fun ScanConfirmations(vm: MeshCoreViewModel) {
    val pendingChannel by vm.pendingChannelShare.collectAsState()
    pendingChannel?.let { share ->
        AlertDialog(
            onDismissRequest = { vm.dismissChannelShare() },
            title = { Text("Entrar neste canal?") },
            text = {
                Column {
                    Text(
                        share.name.ifBlank { "(canal sem nome)" },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    // A scope is a routing decision, so it is stated
                    // BEFORE the join rather than reported after it —
                    // joining may add a region the user does not have,
                    // and that is not something to discover in a
                    // snackbar.
                    if (share.regionScope.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Limitado à região ${share.regionScope} — as mensagens deste canal serão " +
                                "retransmitidas por Flood somente dentro dela.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    } else if (share.rawRegionScope.isNotBlank()) {
                        // The code asked for a scope this build can't
                        // use. Saying nothing here is what made the
                        // dropped scope invisible: the dialog looked
                        // exactly like an unscoped channel's, and the
                        // join reported plain success.
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Este código solicita a região \"${share.rawRegionScope}\", que este " +
                                "aplicativo não consegue utilizar. Entrar mesmo assim fará com que as mensagens " +
                                "sejam retransmitidas por Flood em toda a rede mesh — um alcance maior do que a pessoa que compartilhou pretendia.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Este código contém a chave secreta do canal. Ao entrar, você poderá " +
                            "ler todas as mensagens do canal, e todas as outras pessoas que possuem a chave poderão ler " +
                            "o que você enviar. O tráfego do canal é ofuscado (AES-ECB com " +
                            "MAC de 2 bytes), mas não é seguro.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.confirmChannelShare(share) }) { Text("Entrar no canal") }
            },
            dismissButton = {
                TextButton(onClick = { vm.dismissChannelShare() }) { Text("Cancelar") }
            },
        )
    }

    // Just added someone from a code or link. Their radio drops our direct
    // messages until they add us too, so offer to answer them on a channel
    // we share (DmRequest). A private channel first: that is the group.
    val tellBack by vm.pendingTellBack.collectAsState()
    tellBack?.let { card ->
        val channels by vm.dbChannels.collectAsState()
        val kinds by vm.channelKinds.collectAsState()
        val mode by vm.prefs.appModeFlow.collectAsState()
        // Modo simples hides Public everywhere, so it is not offered here
        // either (presentation/AppMode).
        val ordered = channels.filter {
            io.github.thatsfguy.meshcore.presentation.AppModes.showsThread(mode, true, kinds[it.idx], null)
        }.sortedBy {
            when (kinds[it.idx]) {
                io.github.thatsfguy.meshcore.protocol.ChannelKind.Private -> 0
                io.github.thatsfguy.meshcore.protocol.ChannelKind.Hashtag -> 1
                else -> 2
            }
        }
        AlertDialog(
            onDismissRequest = { vm.pendingTellBack.value = null },
            title = { Text("Avisar ${card.name.ifBlank { "essa pessoa" }}?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "Essa pessoa não poderá enviar mensagens privadas até adicionar você também. Publique uma mensagem curta " +
                            "com sua chave em um canal que ambos utilizam. O aplicativo dela adicionará " +
                            "você. Todas as pessoas nesse canal poderão ver a mensagem.",
                    )
                    Spacer(Modifier.height(8.dp))
                    if (ordered.isEmpty()) {
                        Text("Entre primeiro no canal do seu grupo; ainda não há nenhum canal disponível para publicar.")
                    }
                    for (ch in ordered) {
                        TextButton(onClick = { vm.tellBack(card, ch.idx) }) {
                            Text("Publicar em ${ch.name.ifBlank { "Canal ${ch.idx}" }}")
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { vm.pendingTellBack.value = null }) { Text("Agora não") }
            },
        )
    }

    val pendingCard by vm.pendingContactCard.collectAsState()
    pendingCard?.let { card ->
        ContactCardConfirmDialog(
            card = card,
            onConfirm = { vm.confirmContactCard(card) },
            onDismiss = { vm.dismissContactCard() },
        )
    }

    // A scanned settings code. This dialog is the whole safety story:
    // nothing about the code is authenticated, and applying it decides
    // whether este rádio is on a mesh at all — and what frequency it
    // transmits on, which is a legal question wherever you are standing.
    // So every value is shown, and the regulatory caveat comes with it.
    val pendingRadio by vm.pendingRadioConfig.collectAsState()
    pendingRadio?.let { config ->
        // Ticked by default: the code's author chose to include it, and
        // one scan putting a newcomer on the right frequency AND in the
        // right region is the point of the code. It stays a separate,
        // visible choice because it fails differently (see below).
        var applyRegion by remember(config) { mutableStateOf(config.region != null) }
        // A tree offers every level; the code's own default is preselected,
        // else the most local one.
        val choices = config.regionChoices()
        var picked by remember(config) { mutableStateOf(config.region ?: choices.lastOrNull()) }
        AlertDialog(
            onDismissRequest = { vm.pendingRadioConfig.value = null },
            title = { Text("Aplicar estas configurações de rádio?") },
            text = {
                // Scrolls: a region tree adds a row per level.
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        config.name.ifBlank { "(rede mesh sem nome)" },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(config.summary(), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Estas configurações alterarão a sintonia do rádio. Se os valores estiverem incorretos, você não verá " +
                            "mensagens de erro: verá apenas uma rede mesh vazia.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Qualquer pessoa pode criar um desses códigos; nenhum dado nele possui assinatura digital. " +
                            io.github.thatsfguy.meshcore.protocol.RadioPresets.REGULATORY_CAVEAT,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    picked?.takeIf { choices.isNotEmpty() }?.let { current ->
                        Spacer(Modifier.height(12.dp))
                        Text("Região", style = MaterialTheme.typography.titleSmall)
                        config.regionHeadline()?.let {
                            Text(it, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .toggleable(
                                    value = applyRegion,
                                    role = Role.Checkbox,
                                    onValueChange = { v -> applyRegion = v },
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = applyRegion, onCheckedChange = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (choices.size > 1) "Definir a região deste celular como:"
                                else "Também definir a região deste celular como #$current",
                            )
                        }
                        if (choices.size > 1) {
                            // The whole tree, widest first, each level
                            // indented under the one above — the same
                            // picture the web generator draws.
                            choices.forEachIndexed { depth, choice ->
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(start = (12 + 14 * depth).dp)
                                        .selectable(
                                            selected = current == choice,
                                            enabled = applyRegion,
                                            role = Role.RadioButton,
                                            onClick = { picked = choice },
                                        ),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(
                                        selected = current == choice,
                                        onClick = null,
                                        enabled = applyRegion,
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        (if (depth > 0) "└ " else "") + "#$choice",
                                        fontFamily = FontFamily.Monospace,
                                    )
                                    if (choice == config.region) {
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            "padrão",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                        // Named separately because it is a different
                        // failure: wrong radio values make you deaf,
                        // a wrong region leaves you audible but unable
                        // to propagate. Each level stands alone on the
                        // air — a repeater holding only #grr does not
                        // relay #mi — which is why the tree is offered
                        // rather than assumed.
                        Text(
                            "Depois disso, suas mensagens passarão somente por repetidores que retransmitam " +
                                "#$current. Você poderá alterar essa opção em Políticas da rede → Regiões.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    config.rejectedRegionTree?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "O código também lista as regiões \"$it\", mas essa lista não pode ser utilizada pelo aplicativo " +
                                "(são permitidos até ${io.github.thatsfguy.meshcore.protocol.ShareUri.MAX_REGION_TREE} " +
                                "nomes válidos, sem repetições e incluindo a região padrão). Por isso, essa lista será ignorada.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    config.rejectedRegion?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "O código também informa a região \"$it\", mas esse nome não é válido " +
                                "(use letras minúsculas, números e hífens). Por isso, ela não será definida.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.confirmRadioConfig(config, picked.takeIf { applyRegion }) }) {
                    Text("Aplicar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { vm.pendingRadioConfig.value = null }) { Text("Cancelar") }
            },
        )
    }
}
