package io.github.thatsfguy.meshcore.android.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import io.github.thatsfguy.meshcore.android.platform.PortraitCaptureActivity
import io.github.thatsfguy.meshcore.android.storage.ChannelEntity
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.asImageBitmap
import io.github.thatsfguy.meshcore.android.platform.Qr
import io.github.thatsfguy.meshcore.protocol.ShareUri
import io.github.thatsfguy.meshcore.android.ui.MeshCoreViewModel
import io.github.thatsfguy.meshcore.presentation.ChannelSetup
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight

/** The add sheet's choices, in the order Liam's MeshCore app offers them. */
private enum class AddChannelChoice { Public, CreatePrivate, JoinPrivate, Hashtag }

/**
 * Channel add sheet: four named choices, each a short form of its own,
 * plus the community QR scan.
 *
 * It was one form with two hidden rules — a name starting with '#' derived
 * the key, and a blank key field meant "make a random one" — and nothing
 * said that the KEY is the channel. That is how two radios end up holding
 * one channel under two names without anyone knowing. The choices and
 * their one-line descriptions follow the mainstream MeshCore app; the
 * security wording stays ours (obfuscated, not secure).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelAddSheet(vm: MeshCoreViewModel, onDismiss: () -> Unit) {
    var choice by remember { mutableStateOf<AddChannelChoice?>(null) }

    val communityScanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        result.contents?.let { vm.importScannedCode(it) }
        onDismiss()
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
            when (val c = choice) {
                null -> {
                    Text("Adicionar um canal", style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Um canal é uma conversa em grupo pela rede mesh. O que define o canal é sua chave secreta: " +
                            "todos que usam a mesma chave estão no mesmo canal, independentemente do nome " +
                            "escolhido por cada pessoa.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(8.dp))
                    ChoiceRow("Entrar no canal público", "Qualquer pessoa pode entrar neste canal.") {
                        choice = AddChannelChoice.Public
                    }
                    ChoiceRow("Criar um canal privado", "Somente pessoas para quem você fornecer a chave poderão entrar.") {
                        choice = AddChannelChoice.CreatePrivate
                    }
                    ChoiceRow("Entrar em um canal privado", "Digite a chave secreta compartilhada com você.") {
                        choice = AddChannelChoice.JoinPrivate
                    }
                    ChoiceRow("Entrar em um canal com hashtag", "Qualquer pessoa pode entrar em canais com hashtag.") {
                        choice = AddChannelChoice.Hashtag
                    }
                    ChoiceRow("Ler QR Code de canal ou comunidade", "Entre usando um código apresentado por outra pessoa.") {
                        communityScanLauncher.launch(
                            meshScanOptions("Ler QR Code MeshCore — contato, canal ou comunidade"),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "As mensagens dos canais são ofuscadas, mas não são seguras (AES-ECB com MAC de 2 bytes). Não " +
                            "envie informações que não poderiam ser lidas por terceiros.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                else -> AddChannelForm(vm, c, onBack = { choice = null }, onDone = onDismiss)
            }
        }
    }
}

@Composable
private fun ChoiceRow(title: String, description: String, onClick: () -> Unit) {
    androidx.compose.foundation.layout.Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        androidx.compose.material3.Icon(
            androidx.compose.material.icons.Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AddChannelForm(
    vm: MeshCoreViewModel,
    choice: AddChannelChoice,
    onBack: () -> Unit,
    onDone: () -> Unit,
) {
    var name by remember(choice) { mutableStateOf("") }
    var key by remember(choice) { mutableStateOf("") }

    val title = when (choice) {
        AddChannelChoice.Public -> "Entrar no canal público"
        AddChannelChoice.CreatePrivate -> "Criar um canal privado"
        AddChannelChoice.JoinPrivate -> "Entrar em um canal privado"
        AddChannelChoice.Hashtag -> "Entrar em um canal com hashtag"
    }
    Text(title, style = MaterialTheme.typography.headlineSmall)
    Spacer(Modifier.height(8.dp))

    // Validation runs as you type, but only complains once there is
    // something to complain about.
    val nameResult = when (choice) {
        AddChannelChoice.Hashtag -> ChannelSetup.hashtag(name)
        AddChannelChoice.CreatePrivate, AddChannelChoice.JoinPrivate -> ChannelSetup.privateName(name)
        AddChannelChoice.Public -> null
    }
    val keyResult = if (choice == AddChannelChoice.JoinPrivate) ChannelSetup.privateKey(key) else null
    fun problem(r: ChannelSetup.Result<*>?, typed: String) =
        (r as? ChannelSetup.Result.Problem)?.message?.takeIf { typed.isNotBlank() }

    when (choice) {
        AddChannelChoice.Public -> Explain(
            "O canal público usa uma chave conhecida por todos os rádios MeshCore. Qualquer pessoa ao alcance pode ler " +
                "e enviar mensagens nele.",
        )
        AddChannelChoice.Hashtag -> Explain(
            "Os canais com hashtag são públicos. Qualquer pessoa pode entrar digitando o mesmo nome, pois a " +
                "chave é gerada a partir do nome. São permitidos apenas a–z, 0–9 e hífens.",
        )
        AddChannelChoice.CreatePrivate -> Explain(
            "Uma nova chave aleatória será criada neste celular. Somente quem receber essa chave poderá entrar. Depois de " +
                "criar o canal, compartilhe-o em suas configurações → Compartilhar QR Code do canal.",
        )
        AddChannelChoice.JoinPrivate -> Explain(
            "O nome pode ser qualquer um — ele fica armazenado somente neste celular. Apenas a chave secreta " +
                "precisa ser igual.",
        )
    }

    if (choice != AddChannelChoice.Public) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(if (choice == AddChannelChoice.Hashtag) "Nome do canal" else "Nome") },
            prefix = if (choice == AddChannelChoice.Hashtag) ({ Text("#") }) else null,
            singleLine = true,
            isError = problem(nameResult, name) != null,
            supportingText = problem(nameResult, name)?.let { { Text(it) } },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    if (choice == AddChannelChoice.JoinPrivate) {
        OutlinedTextField(
            value = key,
            onValueChange = { key = it },
            label = { Text("Chave secreta (32 caracteres hexadecimais)") },
            singleLine = true,
            isError = problem(keyResult, key) != null,
            supportingText = problem(keyResult, key)?.let { { Text(it) } },
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.fillMaxWidth(),
        )
    }

    val okName = (nameResult as? ChannelSetup.Result.Ok)?.value
    val okKey = (keyResult as? ChannelSetup.Result.Ok)?.value
    val ready = when (choice) {
        AddChannelChoice.Public -> true
        AddChannelChoice.JoinPrivate -> okName != null && okKey != null
        else -> okName != null
    }
    androidx.compose.foundation.layout.Row {
        TextButton(onClick = onBack) { Text("Voltar") }
        Spacer(Modifier.weight(1f))
        TextButton(
            enabled = ready,
            onClick = {
                when (choice) {
                    AddChannelChoice.Public -> vm.joinPublicChannel()
                    AddChannelChoice.Hashtag -> vm.joinHashtagChannel(okName!!)
                    AddChannelChoice.CreatePrivate -> vm.createPrivateChannel(okName!!)
                    AddChannelChoice.JoinPrivate -> vm.joinPrivateChannel(okName!!, okKey!!)
                }
                onDone()
            },
        ) { Text(if (choice == AddChannelChoice.CreatePrivate) "Criar" else "Entrar") }
    }
}

@Composable
private fun Explain(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium)
    Spacer(Modifier.height(8.dp))
}

/** Channel editor (rename / change PSK / remove) for Settings. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelEditSheet(vm: MeshCoreViewModel, channel: ChannelEntity, onDismiss: () -> Unit) {
    // See the confirmation below for why sharing needs one.
    var name by remember { mutableStateOf(channel.name) }
    var pskHex by remember { mutableStateOf("") }
    var pskLoaded by remember { mutableStateOf(false) }
    var shareConfirm by remember { mutableStateOf(false) }
    var shareQr by remember { mutableStateOf(false) }

    LaunchedEffect(channel.idx) {
        vm.channelPskHex(channel)?.let { pskHex = it }
        pskLoaded = true
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
            Text("Canal ${channel.idx}", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nome") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = pskHex,
                onValueChange = { pskHex = it },
                label = { Text(if (pskLoaded) "PSK (32 caracteres hexadecimais)" else "Carregando PSK…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                "A PSK é armazenada protegida no armazenamento seguro do dispositivo e no rádio.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = FontFamily.Default,
            )
            Spacer(Modifier.height(12.dp))
            // The region is local-only routing state (PARITY §8): it
            // scopes which repeaters carry this channel's traffic and is
            // never written to the radio's channel slot.
            ChannelRegionPicker(vm, channel.idx)
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = {
                vm.editChannel(channel.idx, name.trim(), pskHex.trim())
                onDismiss()
            }) { Text("Salvar") }
            TextButton(
                onClick = { shareConfirm = true },
                enabled = pskLoaded && pskHex.isNotBlank(),
            ) { Text("Compartilhar QR Code do canal…") }
            TextButton(onClick = {
                vm.deleteChannel(channel.idx)
                onDismiss()
            }) { Text("Remover canal", color = MaterialTheme.colorScheme.error) }
        }
    }

    // Sharing a channel hands over its key, and the key IS the channel.
    // Make that a decision, not a tap.
    if (shareConfirm) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { shareConfirm = false },
            title = { Text("Compartilhar este canal?") },
            text = {
                Text(
                    "O código contém a chave secreta do canal. Qualquer pessoa que o ler poderá " +
                        "acessar todas as mensagens do canal — inclusive as enviadas antes " +
                        "da leitura, pois a chave nunca muda e a criptografia não oferece " +
                        "sigilo futuro (forward secrecy).\n\nNão há como revogar esse acesso: " +
                        "para desfazer o compartilhamento, é necessário trocar a chave em " +
                        "todos os dispositivos que usam o canal.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(onClick = { shareConfirm = false; shareQr = true }) {
                    Text("Exibir o código", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { shareConfirm = false }) { Text("Cancelar") }
            },
        )
    }

    if (shareQr) {
        ChannelQrDialog(
            name = name.ifBlank { "Canal ${channel.idx}" },
            pskHex = pskHex.trim(),
            // Share the scope along with the key: a code that omits it
            // hands someone a channel that behaves differently from the
            // one you are running, and neither of you can see why.
            regionScope = vm.prefs.channelRegion(channel.idx).orEmpty(),
            onDismiss = { shareQr = false },
        )
    }
}

/** QR for `meshcore://channel/add?…` — the form other MeshCore apps scan. */
@Composable
private fun ChannelQrDialog(
    name: String,
    pskHex: String,
    regionScope: String,
    onDismiss: () -> Unit,
) {
    val uri = remember(name, pskHex, regionScope) {
        ShareUri.encodeChannel(name, pskHex, regionScope)
    }
    val qr = remember(uri) { runCatching { Qr.encode(uri) }.getOrNull() }
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Compartilhar $name", maxLines = 2) },
        text = {
            Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                qr?.let {
                    androidx.compose.foundation.Image(
                        it.asImageBitmap(),
                        contentDescription = "QR Code do canal",
                        modifier = Modifier.size(280.dp),
                    )
                }
                Text(
                    "Qualquer pessoa que ler este QR Code poderá acessar o canal. Mostre-o somente " +
                        "a quem você deseja fornecer essa chave.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Concluído") } },
        dismissButton = {
            TextButton(onClick = {
                clipboard.setText(androidx.compose.ui.text.AnnotatedString(uri))
            }) { Text("Copiar link") }
        },
    )
}
