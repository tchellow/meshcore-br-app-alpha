package io.github.thatsfguy.meshcore.android.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Badge
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.github.thatsfguy.meshcore.android.ui.ConversationRow
import io.github.thatsfguy.meshcore.android.storage.MessageRepository
import io.github.thatsfguy.meshcore.android.ui.MeshCoreViewModel
import io.github.thatsfguy.meshcore.engine.EngineState
import io.github.thatsfguy.meshcore.protocol.Codes
import java.text.DateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Merged conversation list: direct-message threads and channels, newest
 * first, with unread badges. FAB opens the channel-add / community-join
 * sheet or the Nova mensagem picker.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatsScreen(vm: MeshCoreViewModel, nav: NavController) {
    // Modo simples leaves out Public and anything that isn't a person
    // (presentation/AppMode); the filter lives in the view model so the
    // tab badge counts the same threads.
    val conversations by vm.shownConversations.collectAsState()
    val mode by vm.prefs.appModeFlow.collectAsState()
    var showMyCode by remember { mutableStateOf(false) }
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val engineState by vm.engineState.collectAsState()
    var showChannelSheet by remember { mutableStateOf(false) }
    var showStart by remember { mutableStateOf(false) }
    var showNewMessage by remember { mutableStateOf(false) }
    var conversationFilter by rememberSaveable { mutableStateOf("all") }
    // Saveable, not remember: opening a node or a conversation takes this
    // screen off the composition, and coming back used to start the search
    // over — the term typed to find it was gone (reported 2026-09-25).
    var query by rememberSaveable { mutableStateOf("") }
    var pinned by remember { mutableStateOf(vm.prefs.pinnedThreads) }
    var nicknameFor by remember { mutableStateOf<ConversationRow?>(null) }

    val communityScanLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        com.journeyapps.barcodescanner.ScanContract(),
    ) { result ->
        result.contents?.let { vm.importScannedCode(it) }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = "Conversas",
                vm = vm,
                menuActions = if (mode == io.github.thatsfguy.meshcore.presentation.AppMode.Simple) {
                    // Modo simples: the three ways contacts get exchanged.
                    listOf(
                        MenuAction("Meu código…") { showMyCode = true },
                        MenuAction("Ler um código…") {
                            communityScanLauncher.launch(
                                meshScanOptions("Ler código MeshCore — contato ou canal"),
                            )
                        },
                        MenuAction("Colar um código") { vm.importPastedText(clipboard.getText()?.text) },
                    )
                } else listOf(
                    // Adverts live here as well as on Settings -> Identity.
                    // Announcing yourself is a frequent, situational thing
                    // ("nobody can see me, say hello again"), and the tidy
                    // answer to "which screen does this belong on" had put
                    // it three taps deep behind a settings page. Being
                    // reachable from the screen you are already on beats
                    // being filed correctly.
                    MenuAction("Enviar anúncio (0 saltos)") { vm.sendSelfAdvert(flood = false) },
                    MenuAction("Enviar anúncio (flood)") { vm.sendSelfAdvert(flood = true) },
                    MenuAction("Adicionar canal…") { showChannelSheet = true },
                    MenuAction("Entrar por QR Code da comunidade…") {
                        communityScanLauncher.launch(
                            meshScanOptions("Ler QR Code MeshCore — contato, canal ou comunidade"),
                        )
                    },
                ),
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showStart = true }) {
                Icon(Icons.Filled.Add, contentDescription = "Nova mensagem ou canal")
            }
        },
    ) { padding ->
        if (showMyCode) SelfQrDialog(vm, onDismiss = { showMyCode = false })
        if (showStart) {
            StartChooserDialog(
                onMessage = { showStart = false; showNewMessage = true },
                onChannel = { showStart = false; showChannelSheet = true },
                onDismiss = { showStart = false },
            )
        }
        if (showNewMessage) {
            NewMessageDialog(
                vm = vm,
                onPick = { c ->
                    showNewMessage = false
                    nav.navigate(conversationRoute(MessageRepository.KIND_DM, c.keyHex))
                },
                onDismiss = { showNewMessage = false },
            )
        }
        if (conversations.isEmpty()) {
            EmptyHint(
                modifier = Modifier.padding(padding),
                text = if (engineState == EngineState.Ready) {
                    "Nenhuma conversa ainda.\nToque em + para enviar mensagem a um contato ou adicionar um canal."
                } else {
                    "Rádio não conectado.\nConecte em Configurações → Conexão."
                },
            )
        } else {
            val textFiltered = conversations.filter { row ->
                query.isBlank() ||
                    row.title.contains(query, ignoreCase = true) ||
                    row.subtitle.contains(query, ignoreCase = true)
            }
            val filtered = textFiltered.filter { row ->
                when (conversationFilter) {
                    "channels" -> row.isChannel
                    "rooms" -> !row.isChannel && row.contactType == Codes.ADV_TYPE_ROOM
                    "direct" -> !row.isChannel && row.contactType != Codes.ADV_TYPE_ROOM
                    else -> true
                }
            }
            val pinnedRows = filtered.filter { "${it.kind}|${it.key}" in pinned }
            val kinds by vm.channelKinds.collectAsState()
            val rest = filtered.filter { "${it.kind}|${it.key}" !in pinned }

            Column(Modifier.fillMaxSize().padding(padding)) {
                SearchField(
                    query = query,
                    onQueryChange = { query = it },
                    label = "Buscar conversas",
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                )
                ConversationFilterRow(
                    selected = conversationFilter,
                    onSelect = { conversationFilter = it },
                )
                if (filtered.isEmpty()) {
                    EmptyHint(
                        modifier = Modifier.weight(1f),
                        text = if (query.isNotBlank()) {
                            "Nenhuma conversa corresponde à busca."
                        } else {
                            "Não há conversas nesta categoria ainda."
                        },
                    )
                } else LazyColumn(Modifier.fillMaxSize()) {
                    if (pinnedRows.isNotEmpty()) {
                        item("pinned_header") { SectionHeader("Fixadas") }
                        items(pinnedRows, key = { "p|${it.kind}|${it.key}" }) { row ->
                            ConversationRowItem(
                                row,
                                channelKind = if (row.isChannel) kinds[row.key.toIntOrNull()] else null,
                                pinned = true,
                                onClick = { nav.navigate(conversationRoute(row.kind, row.key)) },
                                onTogglePin = {
                                    vm.prefs.setThreadPinned("${row.kind}|${row.key}", false)
                                    pinned = vm.prefs.pinnedThreads
                                },
                                onNickname = { nicknameFor = row },
                            )
                        }
                        item("recent_header") { SectionHeader("Recentes") }
                    }
                    items(rest, key = { "${it.kind}|${it.key}" }) { row ->
                        ConversationRowItem(
                            row,
                            channelKind = if (row.isChannel) kinds[row.key.toIntOrNull()] else null,
                            pinned = false,
                            onClick = { nav.navigate(conversationRoute(row.kind, row.key)) },
                            onTogglePin = {
                                vm.prefs.setThreadPinned("${row.kind}|${row.key}", true)
                                pinned = vm.prefs.pinnedThreads
                            },
                            onNickname = { nicknameFor = row },
                        )
                    }
                }
            }
        }
    }

    if (showChannelSheet) {
        ChannelAddSheet(vm, onDismiss = { showChannelSheet = false })
    }

    nicknameFor?.let { row ->
        NicknameDialog(
            current = vm.nicknameFor(row.key).orEmpty(),
            subject = row.title,
            onSave = { name ->
                vm.setNickname(row.key, name)
                nicknameFor = null
            },
            onDismiss = { nicknameFor = null },
        )
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun ConversationRowItem(
    row: ConversationRow,
    channelKind: io.github.thatsfguy.meshcore.protocol.ChannelKind? = null,
    pinned: Boolean = false,
    onClick: () -> Unit,
    onTogglePin: () -> Unit = {},
    onNickname: () -> Unit = {},
) {
    var menuOpen by remember { mutableStateOf(false) }
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = onClick, onLongClick = { menuOpen = true })
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .width(3.dp)
                    .height(48.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        if (row.isChannel) MaterialTheme.colorScheme.primary
                        else Color.Transparent,
                    ),
            )
            Spacer(Modifier.width(10.dp))
            NodeAvatar(
                // Channels seed from a stable per-slot tag (PSKs stay in the
                // vault); DMs seed from the contact pubkey.
                seed = if (row.isChannel) "channel|${row.key}|${row.title}" else row.key,
                label = row.title,
                type = row.contactType,
                isChannel = row.isChannel,
                channelKind = channelKind,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = row.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (row.unread > 0 || row.isChannel) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    softWrap = false,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                Text(
                    row.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                if (pinned) {
                    Text("★", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                if (row.timestamp > 0) {
                    Text(
                        conversationTimestamp(row.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (row.unread > 0) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (row.unread > 0) {
                    Badge(containerColor = MaterialTheme.colorScheme.primary) {
                        Text(if (row.unread > 99) "99+" else row.unread.toString())
                    }
                }
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(if (pinned) "Desafixar" else "Fixar no topo") },
                    onClick = { menuOpen = false; onTogglePin() },
                )
                if (!row.isChannel) {
                    DropdownMenuItem(
                        text = { Text("Apelido privado…") },
                        onClick = { menuOpen = false; onNickname() },
                    )
                }
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(start = 78.dp, end = 16.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.26f),
        )
    }
}

@Composable
private fun ConversationFilterRow(selected: String, onSelect: (String) -> Unit) {
    val filters = listOf(
        "all" to "Tudo",
        "channels" to "Canais",
        "direct" to "Direto",
        "rooms" to "Salas",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        filters.forEach { (key, label) ->
            val active = selected == key
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .clickable { onSelect(key) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (active) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun conversationTimestamp(timestampSeconds: Long): String {
    val locale = Locale.forLanguageTag("pt-BR")
    val messageDay = Calendar.getInstance().apply { timeInMillis = timestampSeconds * 1000 }
    val today = Calendar.getInstance()
    val yesterday = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
    return when {
        messageDay.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
            messageDay.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR) ->
            DateFormat.getTimeInstance(DateFormat.SHORT, locale).format(Date(timestampSeconds * 1000))
        messageDay.get(Calendar.YEAR) == yesterday.get(Calendar.YEAR) &&
            messageDay.get(Calendar.DAY_OF_YEAR) == yesterday.get(Calendar.DAY_OF_YEAR) -> "Ontem"
        else -> DateFormat.getDateInstance(DateFormat.SHORT, locale).format(Date(timestampSeconds * 1000))
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp),
    )
}

/**
 * Local-only rename. Distinct from the contact Rename action, which
 * rewrites the record on the radio and is visible to the mesh; this
 * never leaves the phone.
 */
@Composable
private fun NicknameDialog(
    current: String,
    subject: String,
    onSave: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(current) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Apelido privado") },
        text = {
            Column {
                Text(
                    "Shown only on this phone, in place of \"$subject\". " +
                        "Nada é enviado ao rádio ou à rede Mesh.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Apelido") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = {
                onSave(text.trim().ifBlank { null })
            }) { Text("Salvar") }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}

@Composable
fun EmptyHint(modifier: Modifier = Modifier, text: String) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(32.dp),
        ) {
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
