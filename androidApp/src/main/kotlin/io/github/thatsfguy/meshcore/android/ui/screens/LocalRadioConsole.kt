package io.github.thatsfguy.meshcore.android.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import io.github.thatsfguy.meshcore.android.ui.MeshCoreViewModel
import io.github.thatsfguy.meshcore.engine.EngineState
import io.github.thatsfguy.meshcore.engine.LocalCliResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private val safeLocalQueries = setOf("ver", "board", "get radio", "get af")

internal fun localCliSensitive(command: String): Boolean {
    val text = command.lowercase()
    return listOf("password", "passwd", "pwd", "passphrase", "secret", "private", "prv", "key", "pin", "token", "mnemonic", "psk")
        .any { it in text }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LocalRadioConsole(vm: MeshCoreViewModel, state: EngineState, protocolVersion: Int?) {
    val scope = rememberCoroutineScope()
    var command by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val ready = state == EngineState.Ready
    val supported = ready && protocolVersion != null && protocolVersion >= 14

    LaunchedEffect(ready) {
        if (!ready) {
            command = ""
            answer = null
            confirm = false
        }
    }

    fun execute() {
        val text = command.trim()
        val sensitive = localCliSensitive(text)
        command = ""
        confirm = false
        busy = true
        answer = null
        scope.launch {
            try {
                val result = vm.service.value?.engine?.runLocalCli(text) ?: LocalCliResult.Disconnected
                answer = when (result) {
                    is LocalCliResult.Reply -> if (sensitive) {
                        "Resposta de comando sensível ocultada."
                    } else {
                        result.text.ifEmpty { "O rádio respondeu sem texto." }
                    }
                    is LocalCliResult.RadioError -> "O rádio recusou o comando (erro ${result.code ?: "desconhecido"})."
                    LocalCliResult.Disconnected -> "Rádio desconectado."
                    LocalCliResult.Unsupported -> "Console indisponível: é necessário protocolo Companion 14 ou superior (firmware oficial 1.18.0+)."
                    LocalCliResult.TimedOut -> "Sem resposta. Reconecte o rádio antes de tentar novamente."
                    LocalCliResult.ReconnectRequired -> "Reconecte o rádio para evitar confundir respostas atrasadas."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                answer = "Comando inválido: use 2 a 128 bytes, sem quebras de linha ou caracteres de controle."
            } catch (e: Exception) {
                answer = "Falha de comunicação com o rádio. Reconecte antes de tentar novamente."
            } finally {
                busy = false
            }
        }
    }

    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Console do rádio local", style = MaterialTheme.typography.titleMedium)
        Text(
            when {
                !ready -> "Conecte um rádio para usar o console."
                protocolVersion == null -> "Versão do protocolo não informada; console indisponível."
                !supported -> "Requer protocolo Companion 14 ou superior (firmware oficial 1.18.0+)."
                else -> "Comandos são executados no rádio conectado. Alterações podem afetar sua operação."
            },
            style = MaterialTheme.typography.bodySmall,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            safeLocalQueries.forEach { suggestion ->
                OutlinedButton(
                    onClick = { command = suggestion },
                    enabled = supported && !busy,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = Color.White,
                        disabledContentColor = Color.White.copy(alpha = 0.45f),
                    ),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)),
                ) {
                    Text(suggestion)
                }
            }
        }
        OutlinedTextField(
            value = command,
            onValueChange = { command = it },
            modifier = Modifier.fillMaxWidth(),
            enabled = supported && !busy,
            label = { Text("Comando") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            visualTransformation = if (localCliSensitive(command)) PasswordVisualTransformation() else VisualTransformation.None,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                disabledTextColor = Color.White.copy(alpha = 0.45f),
                focusedLabelColor = Color.White,
                unfocusedLabelColor = Color.White.copy(alpha = 0.75f),
                disabledLabelColor = Color.White.copy(alpha = 0.45f),
                focusedBorderColor = Color.White,
                unfocusedBorderColor = Color.White.copy(alpha = 0.6f),
                disabledBorderColor = Color.White.copy(alpha = 0.3f),
                cursorColor = Color.White,
            ),
        )
        Button(
            enabled = supported && !busy && command.isNotBlank(),
            colors = ButtonDefaults.buttonColors(
                disabledContainerColor = Color.White.copy(alpha = 0.12f),
                disabledContentColor = Color.White.copy(alpha = 0.6f),
            ),
            onClick = {
                if (command.trim().lowercase() in safeLocalQueries) execute() else confirm = true
            },
        ) { Text(if (busy) "Aguardando…" else "Executar") }
        answer?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        Text("Não compartilhe respostas que contenham dados privados.", style = MaterialTheme.typography.labelSmall)
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Executar comando no rádio?") },
            text = { Text("Este comando pode alterar configurações ou interromper a conexão. Confirme somente se conhece seus efeitos.") },
            confirmButton = { TextButton(onClick = { execute() }) { Text("Executar") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancelar") } },
        )
    }
}
