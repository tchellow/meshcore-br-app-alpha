package io.github.thatsfguy.meshcore.android.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.thatsfguy.meshcore.android.ui.MeshCoreViewModel
import io.github.thatsfguy.meshcore.protocol.Retention
import kotlinx.coroutines.launch

/**
 * Retention and purge — Settings → App. PARITY.md §1 (PurgeDataScreen)
 * and §3 (ChannelMessageRetentionSettingsScreen).
 *
 * Both are privacy features wearing storage clothes. The database is
 * encrypted at rest, but the strongest form of "encrypted" is "not
 * there", and these are the two ways to get there.
 */
@Composable
fun DataSection(vm: MeshCoreViewModel) {
    val scope = rememberCoroutineScope()
    var policy by remember { mutableStateOf(vm.prefs.retentionPolicy) }
    var purgeConfirm by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }

    Text("Retenção de mensagens", style = MaterialTheme.typography.labelLarge)
    ExpandableHint("Apaga mensagens antigas somente deste celular, em todas as conversas.") {
        DetailText(
            "Nada é apagado dos dispositivos de outras pessoas. A retenção considera quando a " +
                "mensagem CHEGOU aqui, e não o horário informado por ela — o relógio de quem enviou " +
                "não deve determinar quais mensagens suas serão mantidas.",
        )
    }
    ChoiceChips(
        options = Retention.PRESETS.map { it.shortLabel() },
        selected = Retention.PRESETS.indexOfFirst { it == policy }.coerceAtLeast(0),
    ) { index ->
        val chosen = Retention.PRESETS[index]
        policy = chosen
        vm.prefs.retentionPolicy = chosen
        scope.launch {
            val removed = vm.applyRetentionNow()
            note = if (removed > 0) {
                "${policy.label()}. $removed mensagem(ns) removida(s) agora."
            } else {
                "${policy.label()}. Nenhuma mensagem precisava ser removida."
            }
        }
    }
    note?.let { HintText(it) }

    Spacer(Modifier.height(16.dp))
    Text("Apagar dados locais", style = MaterialTheme.typography.labelLarge)
    HintText(io.github.thatsfguy.meshcore.presentation.Purge.HINT)
    ButtonFlowRow {
        TextButton(onClick = { purgeConfirm = true }) {
            Text("Apagar dados locais…", color = MaterialTheme.colorScheme.error)
        }
    }

    if (purgeConfirm) {
        PurgeDialog(
            onDismiss = { purgeConfirm = false },
            onConfirm = { alsoSecrets ->
                purgeConfirm = false
                scope.launch { note = vm.purgeLocalData(alsoSecrets) }
            },
        )
    }
}

/**
 * Purge needs the list spelled out. "Are you sure?" is not consent when
 * the user can't see what is about to go — especially here, where the
 * message history is the one thing that cannot be re-synced from the
 * radio afterwards.
 */
@Composable
private fun PurgeDialog(onDismiss: () -> Unit, onConfirm: (Boolean) -> Unit) {
    var typed by remember { mutableStateOf("") }
    var alsoSecrets by remember { mutableStateOf(false) }
    val armed = io.github.thatsfguy.meshcore.presentation.Purge.armed(typed)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Apagar dados locais") },
        text = {
            Column {
                Text("Isto será apagado somente deste celular:", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(6.dp))
                for (line in io.github.thatsfguy.meshcore.presentation.Purge.DELETES) {
                    Text("• $line", style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(8.dp))
                Text("Isto NÃO será apagado:", style = MaterialTheme.typography.bodyMedium)
                for (line in io.github.thatsfguy.meshcore.presentation.Purge.KEEPS) {
                    Text("• $line", style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    io.github.thatsfguy.meshcore.presentation.Purge.NO_RECOVERY,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                Spacer(Modifier.height(8.dp))
                SettingRow(io.github.thatsfguy.meshcore.presentation.Purge.SECRETS_TOGGLE, alsoSecrets) {
                    alsoSecrets = it
                }
                if (alsoSecrets) {
                    Text(
                        io.github.thatsfguy.meshcore.presentation.Purge.secretsWarning("chaves PSK dos canais, senhas dos repetidores e a chave de identidade salva"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it },
                    label = { Text("Digite $CONFIRM_WORD para confirmar") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(alsoSecrets) }, enabled = armed) {
                Text("Apagar", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

private const val CONFIRM_WORD = io.github.thatsfguy.meshcore.presentation.Purge.CONFIRM_WORD

/** Compact chip label — the full sentence lives in the hint. */
private fun Retention.Policy.shortLabel(): String = when {
    !isBounded -> "Para sempre"
    mode == Retention.Mode.Days && effectiveValue >= 365 -> "1 ano"
    mode == Retention.Mode.Days -> "${effectiveValue} dias"
    else -> "$effectiveValue mensagens"
}
