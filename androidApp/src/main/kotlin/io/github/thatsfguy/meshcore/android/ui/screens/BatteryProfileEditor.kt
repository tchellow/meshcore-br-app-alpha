package io.github.thatsfguy.meshcore.android.ui.screens

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.thatsfguy.meshcore.android.ui.MeshCoreViewModel
import io.github.thatsfguy.meshcore.presentation.BatteryChemistry
import io.github.thatsfguy.meshcore.presentation.BatteryProfile
import kotlin.math.roundToInt

/** App-local battery estimate profile for one node identity. */
@Composable
internal fun BatteryProfileEditor(vm: MeshCoreViewModel, nodeKeyHex: String) {
    val savedProfile = remember(nodeKeyHex) { vm.batteryProfile(nodeKeyHex) }
    var chemistry by remember(nodeKeyHex) { mutableStateOf(savedProfile.chemistry) }
    var emptyVolts by remember(nodeKeyHex) {
        mutableStateOf(savedProfile.emptyMillivolts.asVolts())
    }
    var fullVolts by remember(nodeKeyHex) {
        mutableStateOf(savedProfile.fullMillivolts.asVolts())
    }
    var saved by remember(nodeKeyHex) { mutableStateOf(false) }

    Text("Tipo de bateria", style = MaterialTheme.typography.labelLarge)
    ChoiceChips(
        options = BatteryChemistry.entries.map { it.label },
        selected = BatteryChemistry.entries.indexOf(chemistry),
    ) { index ->
        chemistry = BatteryChemistry.entries[index]
        val defaults = BatteryProfile.defaults(chemistry)
        emptyVolts = defaults.emptyMillivolts.asVolts()
        fullVolts = defaults.fullMillivolts.asVolts()
        saved = false
    }

    Row(Modifier.fillMaxWidth()) {
        SettingsTextField("Mínima (V)", emptyVolts, Modifier.weight(1f)) {
            emptyVolts = it
            chemistry = BatteryChemistry.CUSTOM
            saved = false
        }
        Spacer(Modifier.width(8.dp))
        SettingsTextField("Máxima (V)", fullVolts, Modifier.weight(1f)) {
            fullVolts = it
            chemistry = BatteryChemistry.CUSTOM
            saved = false
        }
    }

    val minMv = emptyVolts.toMillivolts()
    val maxMv = fullVolts.toMillivolts()
    val candidate = if (minMv != null && maxMv != null) {
        BatteryProfile(chemistry, minMv, maxMv)
    } else {
        null
    }
    val valid = candidate?.isValid == true

    HintText("A tensão mínima representa 0%; a máxima, 100%. O perfil fica salvo neste app para este nó.")
    HintText("Isso altera apenas a estimativa exibida pelo app; não muda a bateria nem a configuração do firmware.")
    TextButton(
        enabled = valid && !saved,
        onClick = {
            candidate?.let {
                vm.saveBatteryProfile(nodeKeyHex, it)
                saved = true
            }
        },
    ) {
        Text(if (saved) "Perfil salvo" else "Salvar perfil da bateria")
    }
    if (!valid) {
        Text(
            "Informe tensões entre 0,5 e 30 V, com a máxima pelo menos 0,2 V acima da mínima.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

private fun Int.asVolts(): String = "%.2f".format(this / 1000.0)

private fun String.toMillivolts(): Int? {
    val volts = trim().replace(',', '.').toDoubleOrNull() ?: return null
    if (!volts.isFinite() || volts !in 0.5..30.0) return null
    return (volts * 1000).roundToInt()
}
