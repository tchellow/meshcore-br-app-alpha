package io.github.thatsfguy.meshcore.android.ui.screens

import io.github.thatsfguy.meshcore.presentation.AdminSession
import io.github.thatsfguy.meshcore.presentation.encodePrefill
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Switch
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.github.thatsfguy.meshcore.android.storage.MessageEntity
import io.github.thatsfguy.meshcore.android.storage.MessageRepository
import io.github.thatsfguy.meshcore.android.ui.MeshCoreViewModel
import io.github.thatsfguy.meshcore.protocol.Codes
import io.github.thatsfguy.meshcore.protocol.NodeRole
import io.github.thatsfguy.meshcore.protocol.RepeaterStatus
import io.github.thatsfguy.meshcore.protocol.PathCodec
import io.github.thatsfguy.meshcore.protocol.RoutingMode
import io.github.thatsfguy.meshcore.presentation.LastHeard
import io.github.thatsfguy.meshcore.engine.EngineState
import kotlinx.coroutines.launch

/**
 * The spokes of [RepeaterHubScreen] — one tool per screen.
 *
 * Each was a tab on the old `RepeaterAdminScreen`. The panels
 * themselves are unchanged; what changed is that each now owns a
 * screen, has a back button to the hub, and states in its own app bar
 * which node it is acting on — which the shared tab strip could not do
 * (REBUILD-PLAYBOOK §6.2).
 */

/** Everything a spoke needs to resolve about its target node. */
private data class SpokeContext(
    val name: String,
    val role: NodeRole,
    val session: AdminSession,
)

@Composable
private fun rememberSpokeContext(vm: MeshCoreViewModel, keyHex: String): SpokeContext {
    val contacts by vm.dbContacts.collectAsState()
    val contact = contacts.firstOrNull { it.keyHex == keyHex }
    val sessions by vm.adminSessions.collectAsState()
    return SpokeContext(
        name = contact?.name?.ifBlank { null } ?: keyHex.take(12),
        role = when (contact?.type) {
            Codes.ADV_TYPE_ROOM -> NodeRole.Room
            Codes.ADV_TYPE_SENSOR -> NodeRole.Sensor
            else -> NodeRole.Repeater
        },
        session = sessions[keyHex] ?: AdminSession.None,
    )
}

/**
 * A spoke's chrome: title on the left, the node it acts on as the
 * subtitle, back to the hub.
 */
@Composable
private fun SpokeScaffold(
    title: String,
    vm: MeshCoreViewModel,
    nav: NavController,
    nodeName: String,
    menuActions: List<MenuAction> = emptyList(),
    content: @Composable (Modifier) -> Unit,
) {
    Scaffold(
        topBar = {
            AppTopBar(
                title = title,
                vm = vm,
                nav = nav,
                subtitle = nodeName,
                menuActions = menuActions,
            )
        },
    ) { padding ->
        content(Modifier.fillMaxSize().padding(padding))
    }
}

@Composable
fun RepeaterStatusScreen(vm: MeshCoreViewModel, nav: NavController, keyHex: String) {
    val ctx = rememberSpokeContext(vm, keyHex)
    SpokeScaffold(
        title = "Status",
        vm = vm,
        nav = nav,
        nodeName = ctx.name,
        menuActions = listOf(
            MenuAction("Solicitar status") { vm.requestRepeaterStatus(keyHex) },
        ),
    ) { modifier ->
        Box(modifier) { RepeaterStatusPanel(vm, keyHex) }
    }
}

@Composable
fun RepeaterAdvertScreen(vm: MeshCoreViewModel, nav: NavController, keyHex: String) {
    val ctx = rememberSpokeContext(vm, keyHex)
    val contacts by vm.dbContacts.collectAsState()
    val live by vm.liveContacts.collectAsState()
    val engineState by vm.engineState.collectAsState()
    val revision by vm.pinnedRoutesRevision.collectAsState()
    val contact = contacts.firstOrNull { it.keyHex == keyHex }
    val current = live[keyHex]
    val pinned = remember(keyHex, revision) { vm.prefs.isRoutePinned(keyHex) }
    val ready = engineState == EngineState.Ready && ctx.session.isAdmin
    val scope = rememberCoroutineScope()
    var login by remember { mutableStateOf(false) }
    var routing by remember { mutableStateOf(false) }
    var reset by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }

    if (login) RepeaterLoginDialog(vm, keyHex, ctx.name, refreshExisting = true, onDismiss = { login = false })
    if (routing && contact != null) RoutingSheet(vm, contact, onDismiss = { routing = false })
    if (reset) AlertDialog(
        onDismissRequest = { reset = false },
        title = { Text("Redefinir caminho?") },
        text = { Text("O caminho armazenado será apagado e o modo manual desativado.") },
        confirmButton = {
            TextButton(onClick = {
                reset = false
                vm.setRouting(keyHex, RoutingMode.Auto)
            }) { Text("Redefinir") }
        },
        dismissButton = { TextButton(onClick = { reset = false }) { Text("Cancelar") } },
    )
    SpokeScaffold("Anúncio", vm, nav, ctx.name) { modifier ->
        Column(modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!ctx.session.isAdmin) {
                AdminOnlyNotice()
            } else {
                HintText("Solicita que a repetidora anuncie a própria identidade por Flood.")
                ButtonFlowRow {
                    Button(enabled = ready && !busy, onClick = {
                        scope.launch {
                            busy = true
                            result = "Solicitando anúncio…"
                            val reply = vm.cliQuery(keyHex, "advert")
                            result = if (reply == null) {
                                "Sem resposta: não é possível confirmar o anúncio."
                            } else {
                                "Resposta CLI recebida, mas sem identificador não é possível confirmar que pertence a esta solicitação."
                            }
                            busy = false
                        }
                    }) { Text("Anúncio") }
                    TextButton(enabled = ready && !busy, onClick = { login = true }) { Text("Atualizar sessão") }
                }
                if (!ready) HintText("Conecte-se ao rádio para usar estas ações.")
                result?.let { HintText(it) }
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Caminho", style = MaterialTheme.typography.titleMedium)
                        val lastHeard = contact?.let { LastHeard.seconds(it) }?.takeIf { it > 0 }
                        Text("Última detecção: ${lastHeard?.let(::relativeAge) ?: "—"}", style = MaterialTheme.typography.bodySmall)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Manual", Modifier.weight(1f))
                            Switch(checked = pinned, enabled = ready && contact != null, onCheckedChange = {
                                if (it) routing = true else reset = true
                            })
                        }
                        ButtonFlowRow {
                            TextButton(enabled = ready && !busy, onClick = { reset = true }) { Text("Redefinir") }
                            TextButton(enabled = ready && !busy, onClick = {
                                scope.launch {
                                    busy = true
                                    result = try {
                                        if (vm.refreshStoredPath(keyHex)) "Caminho consultado no rádio."
                                        else "Não foi possível consultar o caminho no rádio."
                                    } catch (e: kotlinx.coroutines.CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        "Erro ao consultar o caminho: ${e.message ?: "erro de comunicação"}"
                                    }
                                    busy = false
                                }
                            }) { Text("Atualizar") }
                        }
                        HintText("Atualizar consulta o caminho armazenado no rádio; não procura uma nova rota.")
                        if (current == null) {
                            Text("Caminho: —")
                        } else {
                            val info = current.pathInfo
                            when {
                                info.isFlood -> Text("Flood")
                                info.hops == 0 -> Text("Direto (sem saltos)")
                                current.storedPath.size != info.byteLength -> Text("Caminho incompleto: —")
                                else -> PathCodec.resolveHops(
                                    current.storedPath, info.hashWidth,
                                    live.values.associate { it.publicKeyHex to it.name },
                                ).forEachIndexed { index, hop ->
                                    Text("${index + 1}. ${hop.label}")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Remote packet counters exposed by the repeater's binary status response. */
@Composable
fun RepeaterPacketsScreen(vm: MeshCoreViewModel, nav: NavController, keyHex: String) {
    val ctx = rememberSpokeContext(vm, keyHex)
    val scope = rememberCoroutineScope()
    var status by remember(keyHex) { mutableStateOf<RepeaterStatus?>(null) }
    var loading by remember(keyHex) { mutableStateOf(false) }
    var requested by remember(keyHex) { mutableStateOf(false) }
    var updatedAt by remember(keyHex) { mutableStateOf<Long?>(null) }

    suspend fun refresh() {
        loading = true
        requested = true
        status = vm.repeaterStatus(keyHex)
        updatedAt = if (status != null) System.currentTimeMillis() else null
        loading = false
    }

    LaunchedEffect(keyHex) { refresh() }

    SpokeScaffold(
        title = "Pacotes",
        vm = vm,
        nav = nav,
        nodeName = ctx.name,
    ) { modifier ->
        Column(
            modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            if (!ctx.session.isAdmin) {
                AdminOnlyNotice()
                return@Column
            }

            ButtonFlowRow {
                TextButton(enabled = !loading, onClick = { scope.launch { refresh() } }) {
                    Text("Atualizar")
                }
            }
            if (loading) {
                SectionSpinner("Consultando estatísticas da repetidora…")
                RequestProgressHint(vm, keyHex)
            }

            status?.let { stats ->
                Text(
                    "Contadores informados pela repetidora",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        PacketCountRow("Pacotes recebidos", stats.packetsReceived)
                        HorizontalDivider(Modifier.padding(vertical = 8.dp))
                        PacketCountRow("Pacotes transmitidos", stats.packetsSent)
                        HorizontalDivider(Modifier.padding(vertical = 8.dp))
                        PacketCountRow("Recebidos por Flood", stats.floodRx)
                        PacketCountRow("Recebidos diretamente", stats.directRx)
                        HorizontalDivider(Modifier.padding(vertical = 8.dp))
                        PacketCountRow("Transmitidos por Flood", stats.floodTx)
                        PacketCountRow("Transmitidos diretamente", stats.directTx)
                        HorizontalDivider(Modifier.padding(vertical = 8.dp))
                        PacketCountRow("Duplicados (Flood)", stats.floodDuplicates.toLong())
                        PacketCountRow("Duplicados (diretos)", stats.directDuplicates.toLong())
                        PacketCountRow("Erros de recepção", stats.errorEvents.toLong())
                    }
                }
                updatedAt?.let { timestamp ->
                    Text(
                        "Atualizado às ${java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale("pt", "BR")).format(java.util.Date(timestamp))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }

            if (requested && status == null && !loading) {
                HintText("A repetidora não respondeu. Verifique o alcance e tente atualizar novamente.")
            }

            Spacer(Modifier.height(16.dp))
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = MaterialTheme.shapes.medium,
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Limite do firmware", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Por acesso remoto, o firmware informa os totais e as categorias Flood/Direto exibidos acima, mas não fornece a lista detalhada por tipo de pacote. O comando `log` para ler esse histórico é restrito ao console serial; o registro documentado captura pacotes recebidos.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun PacketCountRow(label: String, count: Long) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(
            label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(count.toString(), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun RepeaterFirmwareScreen(vm: MeshCoreViewModel, nav: NavController, keyHex: String) {
    val ctx = rememberSpokeContext(vm, keyHex)
    SpokeScaffold(title = "Firmware", vm = vm, nav = nav, nodeName = ctx.name) { modifier ->
        Box(modifier) { RepeaterFirmwarePanel(vm, nav, keyHex, ctx.role) }
    }
}

@Composable
fun RepeaterSettingsScreen(vm: MeshCoreViewModel, nav: NavController, keyHex: String) {
    val ctx = rememberSpokeContext(vm, keyHex)
    val contacts by vm.dbContacts.collectAsState()
    val contact = contacts.firstOrNull { it.keyHex == keyHex }
    SpokeScaffold(
        title = "Configurações",
        vm = vm,
        nav = nav,
        nodeName = ctx.name,
    ) { modifier ->
        Box(modifier) {
            if (ctx.session.isAdmin) {
                RemoteSettingsForm(vm, keyHex, contact, ctx.role, isAdmin = true)
            } else {
                AdminOnlyNotice()
            }
        }
    }
}

@Composable
fun RepeaterRegionsScreen(vm: MeshCoreViewModel, nav: NavController, keyHex: String) {
    val ctx = rememberSpokeContext(vm, keyHex)
    SpokeScaffold(
        title = "Regiões",
        vm = vm,
        nav = nav,
        nodeName = ctx.name,
    ) { modifier ->
        Box(modifier) {
            if (ctx.session.isAdmin) {
                RepeaterRegionsPanel(vm, keyHex, isAdmin = true)
            } else {
                AdminOnlyNotice()
            }
        }
    }
}

/**
 * What Settings and Regions show without an admin session. The hub no
 * longer offers them to a guest, but a session can drop to guest (or
 * out) while one is open, and the form would then sit on requests the
 * node never answers: it runs CLI text from admins only
 * (`simple_repeater/MyMesh.cpp:689`).
 */
@Composable
private fun AdminOnlyNotice() {
    Column(Modifier.padding(16.dp)) {
        HintText(
            "Este nó só responde a consultas de configurações feitas por um administrador. " +
                "Conecte-se com a senha de administrador para consultar ou alterá-las.",
        )
    }
}

@Composable
fun RepeaterIdentityScreen(vm: MeshCoreViewModel, nav: NavController, keyHex: String) {
    val ctx = rememberSpokeContext(vm, keyHex)
    SpokeScaffold(
        title = "Identidade",
        vm = vm,
        nav = nav,
        nodeName = ctx.name,
    ) { modifier ->
        Column(
            modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            RepeaterIdentityPanel(vm, keyHex, ctx.session.isAdmin)
            Spacer(Modifier.height(24.dp))
        }
    }
}

/**
 * The command catalogue. Choosing one lands it in the console ready to
 * edit rather than running it — plenty of these are destructive, and
 * the placeholders still need filling in.
 */
@Composable
fun RepeaterHelpScreen(vm: MeshCoreViewModel, nav: NavController, keyHex: String) {
    val ctx = rememberSpokeContext(vm, keyHex)
    SpokeScaffold(
        title = "Ajuda dos comandos",
        vm = vm,
        nav = nav,
        nodeName = ctx.name,
    ) { modifier ->
        Box(modifier) {
            CliHelpPanel(role = ctx.role, session = ctx.session) { usage ->
                nav.navigate("repeater/$keyHex/console?prefill=${encodePrefill(usage)}")
            }
        }
    }
}

@Composable
fun RepeaterConsoleScreen(
    vm: MeshCoreViewModel,
    nav: NavController,
    keyHex: String,
    prefill: String = "",
) {
    val ctx = rememberSpokeContext(vm, keyHex)
    // CLI traffic only, in local arrival order — NOT the DM thread. On a
    // room server that thread also carries the room's chat, and it is
    // ordered by a clock the node does not have. See MessageDao.cliThread.
    val messages by remember(keyHex) { vm.cliThread(keyHex) }.collectAsState()

    SpokeScaffold(
        title = "Console",
        vm = vm,
        nav = nav,
        nodeName = ctx.name,
        menuActions = listOf(
            MenuAction("Ajuda dos comandos") { nav.navigate("repeater/$keyHex/help") },
            MenuAction("Limpar Console", destructive = true) { vm.clearCliThread(keyHex) },
        ),
    ) { modifier ->
        CliConsole(
            modifier = modifier.imePadding(),
            vm = vm,
            keyHex = keyHex,
            messages = messages,
            prefill = prefill,
        )
    }
}

@Composable
private fun CliConsole(
    modifier: Modifier,
    vm: MeshCoreViewModel,
    keyHex: String,
    messages: List<MessageEntity>,
    prefill: String,
) {
    var cli by remember { mutableStateOf("") }
    // A command chosen from Help arrives here ready to edit — the arg
    // placeholders still need filling in, so it is never auto-sent.
    LaunchedEffect(prefill) {
        if (prefill.isNotBlank()) cli = prefill
    }
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    Column(modifier) {
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items(messages, key = { it.id }) { m ->
                Text(
                    text = (if (m.outgoing) "> " else "") + m.text,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = if (m.outgoing) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = cli,
                onValueChange = { cli = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("CLI command (e.g. get freq)") },
                singleLine = true,
                keyboardOptions = VERBATIM_KEYBOARD,
            )
            IconButton(
                onClick = {
                    val command = cli.trim()
                    if (command.isNotEmpty()) {
                        vm.sendCli(keyHex, command)
                        cli = ""
                    }
                },
                enabled = cli.isNotBlank(),
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send CLI command")
            }
        }
    }
}
