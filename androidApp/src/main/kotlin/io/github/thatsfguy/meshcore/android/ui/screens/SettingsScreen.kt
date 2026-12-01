package io.github.thatsfguy.meshcore.android.ui.screens

import io.github.thatsfguy.meshcore.presentation.appSubtitle
import io.github.thatsfguy.meshcore.presentation.blockingSubtitle
import io.github.thatsfguy.meshcore.presentation.channelsSubtitle
import io.github.thatsfguy.meshcore.presentation.connectionSubtitle
import io.github.thatsfguy.meshcore.presentation.firmwareSubtitle
import io.github.thatsfguy.meshcore.presentation.identitySubtitle
import io.github.thatsfguy.meshcore.presentation.radioSubtitle
import io.github.thatsfguy.meshcore.presentation.settingsGroups
import io.github.thatsfguy.meshcore.presentation.transportsSubtitle
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.github.thatsfguy.meshcore.android.storage.DatabaseKey
import io.github.thatsfguy.meshcore.android.ui.MeshCoreViewModel
import io.github.thatsfguy.meshcore.engine.EngineState

/**
 * Settings — a hub of grouped tiles, each opening one screen.
 *
 * It was eleven expandable sections on a single scroll, with the App
 * section holding another eight surfaces inside it. Nothing designed
 * that; it accumulated, one feature at a time, because adding a
 * section to an existing screen costs nothing and making a screen
 * feels like work (LESSONS §13, REBUILD-PLAYBOOK §6.2).
 *
 * The structure is [settingsGroups]; the tiles report their current
 * value so the common question — *is TCP on? is the map fetching
 * tiles? what frequency am I on?* — is answered without opening
 * anything.
 *
 * Per the app-wide header contract, device actions with no natural
 * home live in the ⋮ menu. Adverts and the node QR are NOT among them
 * any more: they belong to Identity, and now have a screen to live on.
 */
@Composable
fun SettingsScreen(vm: MeshCoreViewModel, nav: NavController) {
    var rebootConfirm by remember { mutableStateOf(false) }

    val engineState by vm.engineState.collectAsState()
    val connectionLabel by vm.connectionLabel.collectAsState()
    val self by vm.selfInfo.collectAsState()
    val channels by vm.dbChannels.collectAsState()
    val blocked by vm.blockedKeys.collectAsState()
    val isReady = engineState == EngineState.Ready

    // Read once per composition — these are plain prefs, not flows, and
    // the hub recomposes when it is returned to.
    val subtitles: Map<String, String> = mapOf(
        "connection" to connectionSubtitle(engineState, connectionLabel),
        "transports" to transportsSubtitle(
            ble = vm.prefs.bleEnabled,
            usb = vm.prefs.usbEnabled,
            tcp = vm.prefs.tcpEnabled,
        ),
        "identity" to if (isReady) identitySubtitle(self?.name) else "Conecte-se a um rádio",
        "battery" to if (isReady) "Tipo e faixa de tensão da bateria deste nó" else "Conecte-se para configurar a bateria do nó",
        "radio" to radioSubtitle(self?.freqKhz, self?.sf, self?.txPowerDbm),
        "firmware" to firmwareSubtitle(
            currentVersion = vm.deviceInfo.collectAsState().value?.firmwareVersion,
            latestVersion = vm.firmware.latestVersion.collectAsState().value,
            updateCapable = vm.firmwareUpdatesSupported(),
            connected = isReady,
        ),
        "channels" to channelsSubtitle(channels.size),
        "blocking" to blockingSubtitle(blocked.size),
        "app" to appSubtitle(
            theme = vm.prefs.theme,
            notificationsEnabled = vm.prefs.notificationsEnabled,
            storageEncrypted = DatabaseKey.encryptionUnavailableReason == null,
        ),
        "help" to "Site e comunidade oficial do MeshCore Brasil",
        "crashlogs" to "Registros locais de falhas e encerramentos inesperados",
    )

    Scaffold(
        topBar = {
            AppTopBar(
                title = "Configurações",
                vm = vm,
                menuActions = if (vm.prefs.appModeFlow.collectAsState().value ==
                    io.github.thatsfguy.meshcore.presentation.AppMode.Simple
                ) {
                    emptyList()
                } else {
                    listOf(MenuAction("Reiniciar rádio…", destructive = true) { rebootConfirm = true })
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            // Simple or full app. First, because it decides what the rest of
            // this screen holds; a row rather than a spoke because it is one
            // switch (presentation/AppMode).
            val mode by vm.prefs.appModeFlow.collectAsState()
            val simple = mode == io.github.thatsfguy.meshcore.presentation.AppMode.Simple
            SettingsTileRow(
                title = if (simple) "Modo simples ativado" else "Modo simples",
                subtitle = if (simple) {
                    "Toque para exibir o aplicativo completo. Nada será perdido."
                } else {
                    "Somente conversas e canais, para quem deseja apenas se comunicar."
                },
                dimmed = false,
                iconRoute = "simple",
                onClick = {
                    vm.prefs.appMode = if (simple) {
                        io.github.thatsfguy.meshcore.presentation.AppMode.Full
                    } else {
                        io.github.thatsfguy.meshcore.presentation.AppMode.Simple
                    }
                },
            )
            Spacer(Modifier.height(8.dp))
            val groups = settingsGroups().map { g ->
                g.copy(
                    tiles = g.tiles.filter {
                        io.github.thatsfguy.meshcore.presentation.AppModes.showsSettingsTile(mode, it.route)
                    },
                )
            }.filter { it.tiles.isNotEmpty() }
            for ((index, group) in groups.withIndex()) {
                if (index > 0) Spacer(Modifier.height(8.dp))
                GroupLabel(group.title)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                ) {
                    Column {
                        for ((tileIndex, tile) in group.tiles.withIndex()) {
                            SettingsTileRow(
                                title = tile.title,
                                subtitle = subtitles[tile.route] ?: tile.subtitle,
                                // NOT dimmed. Driving this disconnected, six of the
                                // ten rows on the first screen were greyed — the
                                // majority of the app's Settings reading as broken
                                // before you have done anything wrong. The subtitle
                                // already says "Conecte-se a um rádio"; that is the
                                // whole message, and it does not need the row to
                                // look disabled to carry it.
                                dimmed = false,
                                iconRoute = tile.route,
                                onClick = { nav.navigate("settings/${tile.route}") },
                            )
                            if (tileIndex < group.tiles.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 68.dp, end = 16.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }

    if (rebootConfirm) {
        AlertDialog(
            onDismissRequest = { rebootConfirm = false },
            title = { Text("Reiniciar o rádio?") },
            text = { Text("A conexão será interrompida e restabelecida quando o rádio voltar a funcionar.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.rebootRadio()
                    rebootConfirm = false
                }) { Text("Reiniciar") }
            },
            dismissButton = {
                TextButton(onClick = { rebootConfirm = false }) { Text("Cancelar") }
            },
        )
    }
}

@Composable
private fun GroupLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 14.dp, bottom = 8.dp),
    )
}

/** Also used by the firmware picker, which is a list of the same shape. */
@Composable
internal fun SettingsTileRow(
    title: String,
    subtitle: String,
    dimmed: Boolean,
    iconRoute: String? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (iconRoute != null) SettingsIconBadge(iconRoute)
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (dimmed) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                color = if (subtitle.startsWith("⚠")) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
        )
    }
}

@Composable
private fun SettingsIconBadge(route: String) {
    val (glyph, accent) = when (route) {
        "channels" -> "#" to Color(0xFF35C96F)
        "blocking" -> "⊘" to Color(0xFF35C96F)
        "identity" -> "◎" to Color(0xFF35C96F)
        "connection" -> "⌁" to Color(0xFF35C96F)
        "transports" -> "◉" to Color(0xFF35C96F)
        "pin" -> "⌑" to Color(0xFF35C96F)
        "policies", "autoadd" -> "+" to Color(0xFF35C96F)
        "radio", "clock" -> "◷" to Color(0xFF26B6C8)
        "battery" -> "▰" to Color(0xFF35C96F)
        "customvars" -> "{}" to Color(0xFF26B6C8)
        "firmware", "backup" -> "⇧" to Color(0xFFFFA21A)
        "app", "simple" -> "⚙" to Color(0xFF35C96F)
        "data" -> "▤" to Color(0xFFFFA21A)
        "about" -> "i" to Color(0xFF26B6C8)
        "help" -> "?" to Color(0xFF26B6C8)
        "crashlogs" -> "!" to Color(0xFFFFA21A)
        else -> "•" to MaterialTheme.colorScheme.primary
    }
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.17f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            glyph,
            color = accent,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}
