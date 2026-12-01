package io.github.thatsfguy.meshcore.android.ui.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import io.github.thatsfguy.meshcore.android.ui.MeshCoreViewModel
import io.github.thatsfguy.meshcore.engine.EngineState
import io.github.thatsfguy.meshcore.protocol.DevicePin

/**
 * Change the radio's Bluetooth pairing PIN.
 *
 * Worth its own place rather than a row among the radio parameters:
 * it is the only setting here that is a *credential*, the default is
 * public, and getting it wrong costs you Bluetooth access to the node.
 *
 * The current PIN is never shown, because the firmware offers no way
 * to read it. An app that displayed "123456" because that is the usual
 * default would be guessing at a security setting, which is the one
 * place guessing is least acceptable.
 */
@Composable
fun DevicePinSection(vm: MeshCoreViewModel) {
    val engineState by vm.engineState.collectAsState()
    val deviceInfo by vm.deviceInfo.collectAsState()
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    var bluetoothPrompt by remember { mutableStateOf(false) }
    var rebootPrompt by remember { mutableStateOf(false) }
    val context = LocalContext.current

    if (engineState != EngineState.Ready) {
        HintText("Conecte-se a um rádio para alterar seu PIN de pareamento.")
        return
    }

    Text("PIN de pareamento Bluetooth", style = MaterialTheme.typography.titleSmall)
    // The node reports its configured PIN in DEVICE_INFO. 0.6.4 claimed
    // this could not be read and showed nothing — the four bytes were
    // simply being skipped by the parser.
    HintText("Configurado: " + DevicePin.describe(deviceInfo?.blePin))
    ExpandableHint(
        "Rádios sem tela vêm de fábrica com o PIN ${DevicePin.FACTORY_DEFAULT}, que é público.",
    ) {
        DetailText(
            "Até que seja alterado, qualquer pessoa dentro do alcance Bluetooth poderá parear com este rádio e " +
                "ler seus contatos, mensagens e configurações — o PIN padrão é igual em todos os " +
                "nós sem tela, portanto é uma informação pública, não um segredo. " +
                "Não é possível consultar o PIN atualmente configurado no rádio. Por isso, esta tela pode " +
                "apenas definir um novo PIN, nunca exibir o PIN em uso.",
        )
    }
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = pin,
        onValueChange = { typed -> pin = typed.filter { it in '0'..'9' }.take(DevicePin.LENGTH) },
        label = { Text("Novo PIN (${DevicePin.LENGTH} dígitos)") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        supportingText = {
            val why = DevicePin.rejection(pin)
            when {
                why != null -> Text(why)
                DevicePin.isUseDefault(pin) ->
                    Text("Remova o PIN — o nó volta a usar o PIN padrão de fábrica.")
                DevicePin.isFactoryDefault(pin) ->
                    Text("Esse é o PIN padrão de fábrica — ele não oferece proteção.")
            }
        },
        isError = DevicePin.rejection(pin) != null,
        modifier = Modifier.fillMaxWidth(),
    )
    ButtonFlowRow {
        TextButton(
            onClick = { confirm = true },
            enabled = DevicePin.isAcceptable(pin),
        ) { Text("Alterar PIN") }
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Alterar o PIN de pareamento?") },
            text = {
                Text(
                    (
                        if (DevicePin.isUseDefault(pin)) {
                            "O rádio apagará o PIN armazenado e voltará a usar o " +
                                "padrão de fábrica.\n\n"
                        } else {
                            "A partir de agora, o rádio usará o PIN $pin.\n\n"
                        }
                        ) +
                        "• O rádio continuará aceitando o PIN ANTIGO até que o nó seja " +
                        "reiniciado — o firmware define o PIN ativo durante a inicialização " +
                        "e definir um novo PIN não o altera imediatamente. Será oferecida a opção de " +
                        "reiniciar o rádio.\n" +
                        "• Este celular já está pareado usando o PIN ANTIGO, e somente o " +
                        "Android pode remover esse pareamento — use \"Esquecer dispositivo\" nas configurações de " +
                        "Bluetooth do sistema. Isso não é a mesma coisa que tocar em Remover na lista de nós " +
                        "salvos deste aplicativo. Até fazer isso, o celular continuará se reconectando com o " +
                        "pareamento antigo, dando a impressão de que a alteração não funcionou.\n" +
                        "• Todos os outros celulares pareados com este rádio também precisarão fazer o mesmo.\n" +
                        "• Nenhum recurso consegue recuperar o PIN diretamente do rádio. Se você esquecê-lo, " +
                        "você perderá o acesso Bluetooth até conseguir acessar o nó por outro meio — " +
                        "USB ou uma restauração de fábrica, que também apagará a identidade do dispositivo.\n\n" +
                        "Anote o PIN antes de continuar.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.setDevicePin(pin)
                    confirm = false
                    pin = ""
                    rebootPrompt = true
                }) { Text("Alterar") }
            },
            dismissButton = {
                TextButton(onClick = { confirm = false }) { Text("Cancelar") }
            },
        )
    }

    if (rebootPrompt) {
        AlertDialog(
            onDismissRequest = { rebootPrompt = false },
            title = { Text("Reiniciar para aplicar a alteração?") },
            text = {
                Text(
                    "O novo PIN foi armazenado, mas o rádio continuará aceitando o PIN antigo " +
                        "até ser reiniciado.\n\nApós a reinicialização, seu celular continuará " +
                        "se reconectando sem solicitar o novo PIN, pois o Android " +
                        "memoriza o pareamento antigo, que somente o Android pode remover. Para " +
                        "testar o novo PIN, você precisa remover o pareamento nas configurações de " +
                        "Bluetooth do sistema, usando \"Esquecer dispositivo\". Isso NÃO é a mesma coisa que " +
                        "Remover na lista de nós salvos deste aplicativo.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.rebootRadio()
                    rebootPrompt = false
                    bluetoothPrompt = true
                }) { Text("Reiniciar agora") }
            },
            dismissButton = {
                TextButton(onClick = { rebootPrompt = false }) { Text("Mais tarde") }
            },
        )
    }

    if (bluetoothPrompt) {
        AlertDialog(
            onDismissRequest = { bluetoothPrompt = false },
            title = { Text("Remover o pareamento antigo?") },
            text = {
                Text(
                    "O Android mantém um pareamento feito com o PIN ANTIGO, e um aplicativo " +
                        "não consegue excluí-lo. Até que você o remova, este celular continuará se conectando sem " +
                        "solicitar o novo PIN — por isso, a alteração pode parecer que não " +
                        "funcionou.\n\nNas configurações de Bluetooth, localize este rádio e escolha " +
                        "\"Esquecer dispositivo\". Na próxima conexão, o novo PIN será solicitado.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    bluetoothPrompt = false
                    runCatching {
                        context.startActivity(
                            android.content.Intent(
                                android.provider.Settings.ACTION_BLUETOOTH_SETTINGS,
                            ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                }) { Text("Abrir configurações do Bluetooth") }
            },
            dismissButton = {
                TextButton(onClick = { bluetoothPrompt = false }) { Text("Agora não") }
            },
        )
    }
}
