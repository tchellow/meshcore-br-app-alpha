package io.github.thatsfguy.meshcore.android.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import io.github.thatsfguy.meshcore.android.storage.ConfigBackupRepository
import io.github.thatsfguy.meshcore.android.ui.MeshCoreViewModel
import io.github.thatsfguy.meshcore.protocol.ConfigBackup
import kotlinx.coroutines.launch

/**
 * Config backup / restore — Settings → App. PARITY.md §1.
 *
 * The honest framing, which the copy here has to carry: a backup file
 * has none of the phone's protections. Without a passphrase it holds who
 * you talk to; with one it also holds everything needed to *be* you on
 * this mesh. Both facts are said out loud before anything is written.
 */
@Composable
fun BackupSection(vm: MeshCoreViewModel) {
    val scope = rememberCoroutineScope()
    var exportPrompt by remember { mutableStateOf(false) }
    var pendingExport by remember { mutableStateOf<String?>(null) }
    var importPreview by remember { mutableStateOf<ConfigBackup.Parsed?>(null) }
    var note by remember { mutableStateOf<String?>(null) }

    val createFile = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        val text = pendingExport
        pendingExport = null
        if (uri == null || text == null) return@rememberLauncherForActivityResult
        scope.launch { note = vm.writeBackupFile(uri, text) }
    }

    val openFile = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val parsed = vm.readBackupFile(uri)
            if (parsed == null) {
                note = "Este arquivo não é um backup MeshCore BR Alpha válido ou foi criado em uma versão mais recente."
            } else {
                importPreview = parsed
            }
        }
    }

    HintText(
        "Um backup é um arquivo comum. Ele fica fora do Keystore e de todas as proteções que este " +
            "celular oferece. Por isso, o conteúdo incluído deve ser uma escolha consciente.",
    )
    ButtonFlowRow {
        TextButton(onClick = { exportPrompt = true }) { Text("Exportar configuração…") }
        TextButton(onClick = { openFile.launch(arrayOf("*/*")) }) { Text("Importar configuração…") }
    }
    note?.let { HintText(it) }

    if (exportPrompt) {
        ExportDialog(
            canEncrypt = vm.supportsBackupEncryption,
            onDismiss = { exportPrompt = false },
            onExport = { passphrase ->
                exportPrompt = false
                scope.launch {
                    val text = vm.buildBackup(passphrase)
                    if (text == null) {
                        note = "Não foi possível criar o backup."
                    } else {
                        pendingExport = text
                        createFile.launch(ConfigBackupRepository.suggestedFileName(vm.nowSeconds()))
                    }
                }
            },
        )
    }

    importPreview?.let { parsed ->
        ImportDialog(
            parsed = parsed,
            selfKeyHex = vm.selfKeyHex(),
            onDismiss = { importPreview = null },
            onApply = { options, passphrase ->
                importPreview = null
                scope.launch { note = vm.applyBackup(parsed, options, passphrase) }
            },
        )
    }
}

@Composable
private fun ExportDialog(
    canEncrypt: Boolean,
    onDismiss: () -> Unit,
    onExport: (String?) -> Unit,
) {
    var includeSecrets by remember { mutableStateOf(false) }
    var passphrase by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    val passphraseOk = passphrase.length >= ConfigBackup.MIN_PASSPHRASE_LENGTH &&
        passphrase == confirm

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Exportar configuração") },
        text = {
            Column {
                Text(
                    "Sempre incluídos: suas configurações, nomes das regiões e lista de contatos — " +
                        "nomes e chaves públicas. Essas informações revelam com quem você se comunica. Guarde o " +
                        "arquivo em um local seguro.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = includeSecrets,
                        onCheckedChange = { includeSecrets = it },
                        enabled = canEncrypt,
                    )
                    Text("Incluir chaves dos canais e senhas")
                }
                if (!canEncrypt) {
                    Text(
                        "Esta versão não possui um algoritmo de criptografia autenticada disponível. Por isso, um " +
                            "backup criptografado não pode ser criado. A exportação somente das configurações continua disponível.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (includeSecrets) {
                    Text(
                        "Esses dados são protegidos apenas pela sua frase secreta. Qualquer pessoa " +
                            "que tiver o arquivo e descobrir a frase secreta poderá acessar todos os " +
                            "canais dos quais você participa e entrar em todos os repetidores que administra. " +
                            "Não há como recuperar os dados se você esquecer essa frase.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        label = { Text("Frase secreta (mín. ${ConfigBackup.MIN_PASSPHRASE_LENGTH})") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = confirm,
                        onValueChange = { confirm = it },
                        label = { Text("Confirmar frase secreta") },
                        singleLine = true,
                        isError = confirm.isNotEmpty() && confirm != passphrase,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onExport(if (includeSecrets) passphrase else null) },
                enabled = !includeSecrets || passphraseOk,
            ) { Text(if (includeSecrets) "Exportar com dados secretos" else "Exportar somente configurações") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/**
 * Preview before applying. Nothing in a backup is trustworthy just
 * because it parsed, and the radio-side parts are not undoable — so
 * every destination is a separate, off-by-default choice.
 */
@Composable
private fun ImportDialog(
    parsed: ConfigBackup.Parsed,
    selfKeyHex: String,
    onDismiss: () -> Unit,
    onApply: (ConfigBackupRepository.ApplyOptions, String?) -> Unit,
) {
    var settings by remember { mutableStateOf(true) }
    var regions by remember { mutableStateOf(true) }
    var channels by remember { mutableStateOf(false) }
    var contacts by remember { mutableStateOf(false) }
    var wantSecrets by remember { mutableStateOf(false) }
    var passphrase by remember { mutableStateOf("") }

    val differentRadio = parsed.plain.selfKeyHex.isNotEmpty() &&
        selfKeyHex.isNotEmpty() && parsed.plain.selfKeyHex != selfKeyHex

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Restaurar do backup") },
        text = {
            Column {
                Text(
                    "Contém ${parsed.plain.settings.size} configuração(ões), " +
                        "${parsed.plain.contacts.size} contato(s), " +
                        "${parsed.plain.channels.size} canal(is), " +
                        "${parsed.plain.regions.size} região(ões)" +
                        if (parsed.hasSecrets) ", além de uma seção criptografada." else ".",
                    style = MaterialTheme.typography.bodySmall,
                )
                if (differentRadio) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Este backup foi criado em outro rádio. Restaurar contatos ou " +
                            "canais gravará esses dados no rádio conectado atualmente.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(Modifier.height(8.dp))
                CheckRow("Configurações", settings) { settings = it }
                CheckRow("Regiões", regions) { regions = it }
                CheckRow("Canais (grava no rádio)", channels) { channels = it }
                CheckRow("Contatos (grava no rádio)", contacts) { contacts = it }
                if (parsed.hasSecrets) {
                    CheckRow("Chaves e senhas dos canais", wantSecrets) { wantSecrets = it }
                    if (wantSecrets) {
                        OutlinedTextField(
                            value = passphrase,
                            onValueChange = { passphrase = it },
                            label = { Text("Frase secreta") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                if (channels || contacts) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "As alterações gravadas no rádio não poderão ser desfeitas por aqui.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onApply(
                    ConfigBackupRepository.ApplyOptions(
                        settings = settings,
                        regions = regions,
                        channels = channels,
                        contacts = contacts,
                        secrets = wantSecrets,
                    ),
                    passphrase.ifBlank { null },
                )
            }) { Text("Restaurar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun CheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}
