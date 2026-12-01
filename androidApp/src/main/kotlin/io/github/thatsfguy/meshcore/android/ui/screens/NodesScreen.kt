package io.github.thatsfguy.meshcore.android.ui.screens

import io.github.thatsfguy.meshcore.presentation.AdminSession
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import io.github.thatsfguy.meshcore.android.platform.PortraitCaptureActivity
import io.github.thatsfguy.meshcore.android.platform.Qr
import io.github.thatsfguy.meshcore.android.storage.ContactEntity
import io.github.thatsfguy.meshcore.android.storage.MessageRepository
import io.github.thatsfguy.meshcore.android.ui.MeshCoreViewModel
import io.github.thatsfguy.meshcore.presentation.BatteryLevel
import io.github.thatsfguy.meshcore.presentation.TelemetryFetch
import io.github.thatsfguy.meshcore.presentation.LastHeard
import io.github.thatsfguy.meshcore.presentation.NodeListModel
import io.github.thatsfguy.meshcore.presentation.SelfPosition
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import io.github.thatsfguy.meshcore.presentation.NodeTab
import io.github.thatsfguy.meshcore.presentation.NodeTabsModel
import io.github.thatsfguy.meshcore.presentation.encodePrefill
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import io.github.thatsfguy.meshcore.util.RelativeTime
import io.github.thatsfguy.meshcore.presentation.Units
import io.github.thatsfguy.meshcore.util.haversineMetres
import io.github.thatsfguy.meshcore.util.isPlausiblePosition
import io.github.thatsfguy.meshcore.protocol.BlockList
import io.github.thatsfguy.meshcore.protocol.PathCodec
import io.github.thatsfguy.meshcore.protocol.Codes
import java.text.DateFormat
import java.util.Date

/**
 * Contacts/nodes list grouped by type, QR import via the + FAB, and the
 * contact detail sheet (pubkey, QR share, rename, reset path, remove;
 * repeaters/rooms add the admin entry point). SCOPE.md "Contacts /
 * nodes" + "Repeater / room administration" entry.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NodesScreen(vm: MeshCoreViewModel, nav: NavController) {
    val contacts by vm.dbContacts.collectAsState()
    val receivedSignalSamples by vm.receivedSignalSamples.collectAsState()
    val receivedPackets by vm.rxPacketHistory.collectAsState()
    val signalRevision by vm.nodeSignalRevision.collectAsState()
    val savedSignals = remember(contacts, signalRevision) {
        contacts.mapNotNull { contact ->
            vm.nodeSignal(contact.keyHex)?.let { contact.keyHex.lowercase() to it }
        }.toMap()
    }
    val savedRelaySignals = remember(signalRevision) { vm.relaySignalReadings() }
    val receivedSnrByNode = remember(contacts, receivedSignalSamples, savedSignals, savedRelaySignals, receivedPackets) {
        latestContactSnr(contacts, receivedSignalSamples, savedSignals, savedRelaySignals, receivedPackets)
    }
    var detail by remember { mutableStateOf<ContactEntity?>(null) }
    var quickActionsFor by remember { mutableStateOf<ContactEntity?>(null) }
    // A room being signed into on the way to its conversation.
    var roomSignIn by remember { mutableStateOf<ContactEntity?>(null) }
    // A room is one thing — sign in, then read and post — so it opens
    // its conversation, through the sign-in when this app has no
    // session (RoomModel.kt says why the sign-in is not optional).
    // Management is inside the room, for an admin.
    fun openRoom(room: ContactEntity) {
        if ((vm.adminSessions.value[room.keyHex] ?: AdminSession.None).signedIn) {
            nav.navigate(conversationRoute(MessageRepository.KIND_DM, room.keyHex))
        } else {
            roomSignIn = room
        }
    }
    // A heard-but-not-added node's sheet, and the key of one just added
    // from it: when the radio's contact list gains that key, its full
    // contact sheet opens in the heard sheet's place.
    var heardDetail by remember {
        mutableStateOf<io.github.thatsfguy.meshcore.android.storage.DiscoveredEntity?>(null)
    }
    var openWhenAdded by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(contacts, openWhenAdded) {
        val key = openWhenAdded ?: return@LaunchedEffect
        contacts.firstOrNull { it.keyHex == key }?.let {
            detail = it
            openWhenAdded = null
        }
    }
    LaunchedEffect(openWhenAdded) {
        // An Add the radio refused never appears; stop waiting for it.
        if (openWhenAdded != null) {
            kotlinx.coroutines.delay(30_000)
            openWhenAdded = null
        }
    }
    var staleOpen by remember { mutableStateOf(false) }
    // A far heard-only node waiting on "Adicionar anyway?".
    var confirmFarAdd by remember {
        mutableStateOf<io.github.thatsfguy.meshcore.android.storage.DiscoveredEntity?>(null)
    }
    val reach by vm.reachability.collectAsState()
    val ownPosition = vm.selfInfo.collectAsState().value.let { SelfPosition(it?.latitude, it?.longitude) }
    val distanceUnits by vm.unitSystem.collectAsState()
    fun isFar(d: io.github.thatsfguy.meshcore.android.storage.DiscoveredEntity): Boolean =
        reach[d.keyHex]?.let {
            io.github.thatsfguy.meshcore.presentation.Reachability.isFarHeardOnly(
                it,
                d.minHops,
                ownPosition.metresTo(d.latitude, d.longitude),
            )
        } == true

    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        result.contents?.let { vm.importScannedCode(it) }
    }
    var showSelfQr by remember { mutableStateOf(false) }
    var discovering by remember { mutableStateOf(false) }
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current

    Scaffold(
        topBar = {
            AppTopBar(
                title = "Nós",
                vm = vm,
                menuActions = listOf(
                    MenuAction("Importar QR Code de contato…") {
                        scanLauncher.launch(
                            meshScanOptions("Ler QR Code MeshCore — contato, canal ou comunidade"),
                        )
                    },
                    // The camera is not the only way a code arrives, and
                    // for contacts shared between clients it is not even
                    // the usual one — they get copied as a link. Same
                    // decoder, same confirmations; only the way in is new.
                    MenuAction("Colar um código") {
                        vm.importPastedText(clipboard.getText()?.text)
                    },
                    MenuAction("Compartilhar QR Code do meu nó…") { showSelfQr = true },
                    // Active discovery (PARITY §2): a broadcast asking
                    // nearby repeaters to speak up, as opposed to the
                    // passive advert inbox shown on each type's tab.
                    MenuAction("Descobrir repetidores próximos") { discovering = true },
                    // The other direction from "Discover": not who is
                    // out there, but who is carrying MY traffic.
                    MenuAction("Quem retransmite minhas mensagens") { nav.navigate(HEARD_REPEATS_ROUTE) },
                    // The only bulk-destructive action in the app, and
                    // it lives where the list it prunes is.
                    MenuAction("Remover nós antigos…") { staleOpen = true },
                ),
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                scanLauncher.launch(
                    meshScanOptions("Ler QR Code MeshCore — contato, canal ou comunidade"),
                )
            }) {
                Icon(Icons.Filled.Add, contentDescription = "Importar QR Code de contato")
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            // Selection persists across tab switches and restarts. A
            // position saved for the retired "New" tab opens on Contacts.
            var tab by remember { mutableStateOf(NodeTab.fromSaved(vm.prefs.nodesTab)) }
            val discovered by vm.discovered.collectAsState()
            // Saveable, not remember: opening a node or a conversation takes this
            // screen off the composition, and coming back used to start the search
            // over — the term typed to find it was gone (reported 2026-09-25).
            var query by rememberSaveable { mutableStateOf("") }
            // Order and narrowing survive tab switches and restarts, the
            // same as the tab itself: a list you had to arrange once is
            // one you should not have to arrange again.
            var sort by remember { mutableStateOf(vm.prefs.nodesSort) }
            var filters by remember { mutableStateOf(vm.prefs.nodesFilters) }
            // Muting newcomers: nodes heard but not added, and their badges.
            var hideHeard by remember { mutableStateOf(vm.prefs.nodesHideHeard) }
            // Contacts tab folds in sensors/unknown types.
            val ofThisType = contacts.filter { NodeTab.of(it.type) == tab }
            // Searching, narrowing and ordering are all NodeListModel's,
            // so the rules are pinned by tests rather than by driving a
            // phone (CLAUDE.md — logic that carries decisions is pure).
            // Distance is measured from the radio's own advertised
            // position — the same one the sheets measure from.
            val selfInfo by vm.selfInfo.collectAsState()
            val units by vm.unitSystem.collectAsState()
            val selfPos = SelfPosition(selfInfo?.latitude, selfInfo?.longitude)
            val distanceOf = { lat: Double?, lon: Double? ->
                selfPos.metresTo(lat, lon)?.let { Units.distance(it, units) }
            }
            val tabContacts = NodeListModel.arrange(
                items = ofThisType,
                query = query,
                sort = sort,
                filters = filters,
                nowSeconds = vm.nowSeconds(),
                self = selfPos,
            )
            // Heard but not added: on the tab for their own kind, not in a
            // tab of their own. See [NodeTab].
            val newCounts = NodeTabsModel.counts(discovered, hidden = hideHeard)
            val signals by vm.heardSignals.collectAsState()
            // In the chosen order. Only the default one also floats the
            // useful ones — relayed your traffic or heard direct — then the
            // rest newest first (the sort is stable); any other choice is
            // a request for that key alone, as it is for contacts.
            val heard = NodeTabsModel.heardFor(
                tab = tab,
                heard = discovered,
                query = query,
                filtersActive = filters.isNotEmpty(),
                hidden = hideHeard,
                sort = sort,
                self = selfPos,
            ).let { list ->
                if (sort != NodeListModel.Sort.Activity) {
                    list
                } else {
                    list.sortedByDescending { d ->
                        signals[d.keyHex]?.let { it.provenRelay || it.heardDirect } == true
                    }
                }
            }

            // ScrollableTabRow, not TabRow: a fixed row divides the width
            // evenly and WRAPS labels ("Repeat/ers") once the user raises
            // the font or display size. Scrollable tabs size to their text
            // and scroll if they overflow, so the user's accessibility
            // setting is respected rather than fought.
            ScrollableTabRow(selectedTabIndex = tab.ordinal, edgePadding = 12.dp) {
                for (t in NodeTab.entries) {
                    val count = newCounts[t] ?: 0
                    Tab(
                        selected = tab == t,
                        onClick = {
                            tab = t
                            vm.prefs.nodesTab = t.ordinal
                        },
                        modifier = Modifier.semantics {
                            contentDescription = NodeTabsModel.spokenLabel(t, count)
                        },
                        text = {
                            // An overlapping badge, taking no width. A word
                            // ("Repeaters · 3 new") or even a badge beside
                            // the label pushed Sensors off the edge of a
                            // 384 dp screen — the way "New" used to be —
                            // because each tab also has a 90 dp minimum.
                            BadgedBox(
                                // Nudged into the tab's own 16 dp side
                                // padding so it clears the last letter.
                                badge = {
                                    if (count > 0) {
                                        Badge(Modifier.offset(x = 12.dp, y = (-2).dp)) {
                                            Text("$count")
                                        }
                                    }
                                },
                            ) {
                                Text(t.title, maxLines = 1, softWrap = false)
                            }
                        },
                    )
                }
            }

            NodeListControls(
                query = query,
                onQueryChange = { query = it },
                sort = sort,
                filters = filters,
                onSortChange = {
                    sort = it
                    vm.prefs.nodesSort = it
                },
                onToggleFilter = { f ->
                    filters = if (f in filters) filters - f else filters + f
                    vm.prefs.nodesFilters = filters
                },
                onClearFilters = {
                    filters = emptySet()
                    vm.prefs.nodesFilters = filters
                },
                hideHeard = hideHeard,
                hiddenNote = NodeTabsModel.hiddenNote(tab, discovered, hideHeard),
                onHideHeardChange = {
                    hideHeard = it
                    vm.prefs.nodesHideHeard = it
                },
            )

            if (sort == NodeListModel.Sort.Distance && !selfPos.isKnown) {
                // Otherwise "Nearest" silently becomes A–Z and looks broken.
                Text(
                    "O rádio não tem posição configurada; não é possível ordenar por distância.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }

            if (tabContacts.isEmpty() && heard.isEmpty()) {
                EmptyHint(
                    // An empty list with an active filter is the app
                    // working, and it looks exactly like the app being
                    // broken. Say which it is, and say what to undo.
                    text = when {
                        filters.isNotEmpty() && ofThisType.isNotEmpty() ->
                            "Não há resultados para " +
                                filters.joinToString(" e ") { it.label.lowercase() } +
                                ".\nLimpe os filtros no menu ao lado da busca."
                        query.isNotBlank() && ofThisType.isNotEmpty() ->
                            "Nenhum resultado corresponde a \"$query\"."
                        hideHeard && discovered.any { NodeTab.of(it.type) == tab } ->
                            "Ainda não há itens aqui, e os nós não adicionados estão ocultos.\n" +
                                "Toque em Mostrar acima para visualizá-los."
                        tab == NodeTab.Repeaters -> "Nenhum repetidor detectado ainda."
                        tab == NodeTab.Rooms -> "Nenhum servidor de sala detectado ainda."
                        else -> "Nenhum contato ainda.\nOs contatos aparecem quando nós próximos enviam anúncios ou quando você lê um QR Code de contato pelo botão +."
                    },
                )
            } else {
                // Collapsed state is kept: someone who has chosen not to
                // auto-add a kind may still not want its newcomers above
                // their list every time they open it.
                var heardCollapsed by remember { mutableStateOf(vm.prefs.nodesHeardCollapsed) }
                var farCollapsed by remember { mutableStateOf(vm.prefs.nodesFarCollapsed) }
                val radioFull by vm.contactsFull.collectAsState()
                LazyColumn(Modifier.fillMaxSize()) {
                    if (heard.isNotEmpty()) {
                        item(key = "heard_header") {
                            HeardHeader(
                                count = heard.size,
                                collapsed = heardCollapsed,
                                radioFull = radioFull,
                                onToggle = {
                                    heardCollapsed = !heardCollapsed
                                    vm.prefs.nodesHeardCollapsed = heardCollapsed
                                },
                                onDismissAll = { heard.forEach { vm.dismissDiscovered(it.keyHex) } },
                            )
                        }
                        // Far away and heard only — the Chicago case — fold
                        // into their own group: still one tap away, no
                        // longer crowding the nodes that can answer.
                        val (far, near) = heard.partition { isFar(it) }
                        if (!heardCollapsed) {
                            items(near, key = { "heard_${it.keyHex}" }) { d ->
                                DiscoveredRow(
                                    node = d,
                                    distance = distanceOf(d.latitude, d.longitude),
                                    signalSnr = d.directSnr,
                                    signals = signals[d.keyHex],
                                    verdict = reach[d.keyHex],
                                    onOpen = { heardDetail = d },
                                    onAdd = { vm.addDiscovered(d.keyHex) },
                                    onDismiss = { vm.dismissDiscovered(d.keyHex) },
                                )
                            }
                            if (far.isNotEmpty()) {
                                item(key = "far_header") {
                                    FarHeader(
                                        count = far.size,
                                        collapsed = farCollapsed,
                                        onToggle = {
                                            farCollapsed = !farCollapsed
                                            vm.prefs.nodesFarCollapsed = farCollapsed
                                        },
                                    )
                                }
                                if (!farCollapsed) {
                                    items(far, key = { "far_${it.keyHex}" }) { d ->
                                        DiscoveredRow(
                                            node = d,
                                            distance = distanceOf(d.latitude, d.longitude),
                                            signalSnr = d.directSnr,
                                            signals = signals[d.keyHex],
                                            verdict = reach[d.keyHex],
                                            onOpen = { heardDetail = d },
                                            onAdd = { confirmFarAdd = d },
                                            onDismiss = { vm.dismissDiscovered(d.keyHex) },
                                        )
                                    }
                                }
                            }
                        }
                        item(key = "heard_divider") { HorizontalDivider() }
                    }
                    items(tabContacts, key = { it.keyHex }) { c ->
                        // Infrastructure rows go straight to administration —
                        // the reference client does this
                        // (`contacts_screen._showRepeaterLogin`), and driving
                        // both on hardware put us two taps and a scroll behind
                        // it on the commonest admin task: the detail sheet sat
                        // in the way and "Administer" was below the fold.
                        // Long-press still opens the sheet for the things that
                        // live there (routing, rename, favourite, QR).
                        //
                        // A room is the exception: what you come to a room
                        // for is its conversation, so that is where a tap
                        // goes, signing in first.
                        val adminable = c.type == Codes.ADV_TYPE_REPEATER ||
                            c.type == Codes.ADV_TYPE_SENSOR
                        ContactRow(
                            c = c,
                            distance = distanceOf(c.latitude, c.longitude),
                            signalSnr = receivedSnrByNode[c.keyHex.lowercase()],
                            verdict = reach[c.keyHex],
                            onClick = {
                                when {
                                    c.type == Codes.ADV_TYPE_ROOM -> openRoom(c)
                                    adminable -> nav.navigate("repeater/${c.keyHex}")
                                    else -> detail = c
                                }
                            },
                            onLongClick = { quickActionsFor = c },
                        )
                    }
                }
            }
        }
    }

    if (showSelfQr) {
        SelfQrDialog(vm, onDismiss = { showSelfQr = false })
    }
    if (discovering) {
        DiscoverNodesDialog(vm, nav, onDismiss = { discovering = false })
    }
    if (staleOpen) {
        StaleNodesDialog(vm, onDismiss = { staleOpen = false })
    }

    quickActionsFor?.let { contact ->
        ContactQuickActionsSheet(
            contact = contact,
            onDismiss = { quickActionsFor = null },
            onShowMap = {
                quickActionsFor = null
                if (isPlausiblePosition(contact.latitude, contact.longitude)) {
                    vm.requestMapFocus(contact.keyHex)
                    nav.navigate("map") { launchSingleTop = true }
                } else {
                    vm.transientMessage.value = "Este nó ainda não anunciou uma localização GPS."
                }
            },
            onSendMessage = {
                quickActionsFor = null
                if (contact.type == Codes.ADV_TYPE_ROOM) openRoom(contact)
                else nav.navigate(conversationRoute(MessageRepository.KIND_DM, contact.keyHex))
            },
            onDetails = {
                quickActionsFor = null
                detail = contact
            },
        )
    }

    heardDetail?.let { node ->
        HeardDetailSheet(
            vm = vm,
            node = node,
            signals = vm.heardSignals.collectAsState().value[node.keyHex],
            verdict = reach[node.keyHex],
            onDismiss = { heardDetail = null },
            onAdd = {
                heardDetail = null
                if (isFar(node)) {
                    confirmFarAdd = node
                } else {
                    openWhenAdded = node.keyHex
                    vm.addDiscovered(node.keyHex)
                }
            },
            onForget = {
                heardDetail = null
                vm.dismissDiscovered(node.keyHex)
            },
        )
    }

    confirmFarAdd?.let { node ->
        AlertDialog(
            onDismissRequest = { confirmFarAdd = null },
            title = { Text("Adicionar ${node.name.ifBlank { "este nó" }}?") },
            text = {
                Text(
                    io.github.thatsfguy.meshcore.presentation.Reachability.addWarning(
                        node.minHops,
                        ownPosition.metresTo(node.latitude, node.longitude)
                            ?.let { Units.distance(it, distanceUnits) },
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmFarAdd = null
                    openWhenAdded = node.keyHex
                    vm.addDiscovered(node.keyHex)
                }) { Text("Adicionar mesmo assim") }
            },
            dismissButton = {
                TextButton(onClick = { confirmFarAdd = null }) { Text("Cancelar") }
            },
        )
    }

    roomSignIn?.let { room ->
        RepeaterLoginDialog(
            vm = vm,
            keyHex = room.keyHex,
            nodeName = room.name.ifBlank { room.keyHex.take(12) },
            isRoom = true,
            onDismiss = {
                roomSignIn = null
                // Called on success and on cancel alike; only a session
                // the room actually granted goes on into it.
                if ((vm.adminSessions.value[room.keyHex] ?: AdminSession.None).signedIn) {
                    nav.navigate(conversationRoute(MessageRepository.KIND_DM, room.keyHex))
                }
            },
        )
    }

    detail?.let { contact ->
        ContactDetailSheet(
            vm = vm,
            contact = contact,
            onDismiss = { detail = null },
            onOpenChat = {
                detail = null
                if (contact.type == Codes.ADV_TYPE_ROOM) {
                    openRoom(contact)
                } else {
                    nav.navigate(conversationRoute(MessageRepository.KIND_DM, contact.keyHex))
                }
            },
            onOpenAdmin = {
                detail = null
                nav.navigate("repeater/${contact.keyHex}")
            },
            // Straight to the transfer, using the address the node
            // announced. A node stuck in update mode cannot be reached
            // through its admin session — that route needs the mesh,
            // and it left the mesh.
            onFlashFirmware = {
                detail = null
                val role = if (contact.type == Codes.ADV_TYPE_ROOM) "room" else "repeater"
                // Everything known about the node travels with the
                // route; what is not known is scanned for. The node key
                // is always present, so the screen can read the board
                // and address from the contact record as they arrive.
                nav.navigate(
                    "firmware/node?role=$role&node=${contact.keyHex}" +
                        (contact.otaAddress?.let { "&mac=$it" } ?: "") +
                        (contact.boardName?.let { "&board=${encodePrefill(it)}" } ?: ""),
                )
            },
        )
    }
}

/**
 * Search box plus the list menu that orders and narrows what is below.
 *
 * The menu sits beside the search field rather than in the top bar's
 * overflow because it acts on this list, and the overflow already holds
 * seven actions that act on the mesh — importing, sharing, syncing,
 * discovering. Mixing "what do I see" into "what do I do" is how that
 * menu became a place nobody reads.
 *
 * Active filters are named in a line under the box. A filter is a piece
 * of hidden state that changes what the app appears to contain, and one
 * left on from a previous session, invisible behind an icon, is
 * indistinguishable from missing contacts.
 */
@Composable
private fun NodeListControls(
    query: String,
    onQueryChange: (String) -> Unit,
    sort: NodeListModel.Sort,
    filters: Set<NodeListModel.Filter>,
    onSortChange: (NodeListModel.Sort) -> Unit,
    onToggleFilter: (NodeListModel.Filter) -> Unit,
    onClearFilters: () -> Unit,
    hideHeard: Boolean,
    hiddenNote: String?,
    onHideHeardChange: (Boolean) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SearchField(
            query = query,
            onQueryChange = onQueryChange,
            label = "Buscar nome ou chave",
            modifier = Modifier.weight(1f),
        )
        Box {
            IconButton(onClick = { open = true }) {
                Icon(
                    Icons.AutoMirrored.Filled.List,
                    contentDescription = "Ordenar e filtrar — " +
                        sort.label.lowercase() +
                        (if (filters.isEmpty()) "" else ", ${filters.size} filtro(s) ativo(s)") +
                        (if (hideHeard) ", nós não adicionados ocultos" else ""),
                    // Tinted when something is hidden, so the state is
                    // visible without opening the menu.
                    tint = if (filters.isEmpty() && !hideHeard) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.primary,
                )
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                MenuHeading("Ordenar por")
                for (option in NodeListModel.Sort.entries) {
                    DropdownMenuItem(
                        text = { Text(option.label) },
                        onClick = {
                            onSortChange(option)
                            open = false
                        },
                        trailingIcon = { if (option == sort) SelectedTick() },
                    )
                }
                HorizontalDivider()
                MenuHeading("Mostrar apenas")
                for (option in NodeListModel.Filter.entries) {
                    DropdownMenuItem(
                        text = { Text(option.label) },
                        // Filters stack, so the menu stays open — closing
                        // it after each one turns "favourites, heard
                        // today" into three trips.
                        onClick = { onToggleFilter(option) },
                        trailingIcon = { if (option in filters) SelectedTick() },
                    )
                }
                HorizontalDivider()
                MenuHeading("Nós novos")
                // A standing choice rather than a filter: Clear filters
                // leaves it alone, and the list says so while it is on.
                DropdownMenuItem(
                    text = { Text("Ocultar nós não adicionados") },
                    onClick = { onHideHeardChange(!hideHeard) },
                    trailingIcon = { if (hideHeard) SelectedTick() },
                )
                if (filters.isNotEmpty()) {
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Limpar filtros") },
                        onClick = {
                            onClearFilters()
                            open = false
                        },
                    )
                }
            }
        }
    }
    if (filters.isNotEmpty()) {
        Text(
            "Exibindo " + filters.joinToString(" e ") { it.label.lowercase() },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp),
        )
    }
    // Muted newcomers stay one tap from view — the "discover" step is
    // turning this off, not digging through a menu to remember it's on.
    hiddenNote?.let { note ->
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                note,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { onHideHeardChange(false) }) { Text("Mostrar") }
        }
    }
}

@Composable
private fun MenuHeading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun SelectedTick() {
    Icon(Icons.Filled.Check, contentDescription = "Selecionado", modifier = Modifier.size(18.dp))
}

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun DiscoveredRow(
    node: io.github.thatsfguy.meshcore.android.storage.DiscoveredEntity,
    distance: String? = null,
    signalSnr: Double? = null,
    signals: io.github.thatsfguy.meshcore.presentation.RepeaterSignals.Signals? = null,
    verdict: io.github.thatsfguy.meshcore.presentation.Reachability.Verdict? = null,
    onOpen: () -> Unit,
    onAdd: () -> Unit,
    onDismiss: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            // Tap and long-press both open the node's sheet. A contact's
            // tap can go to administration; this node can't be
            // administered until it is added, so both mean "tell me more".
            .combinedClickable(onClick = onOpen, onLongClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NodeAvatar(
            seed = node.keyHex,
            label = node.name.ifBlank { node.keyHex },
            type = node.type,
        )
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SignalQualityIndicator(signalSnr)
                Spacer(Modifier.width(4.dp))
                NodeNameText(
                    node.name.ifBlank { node.keyHex.take(12) },
                    Modifier.weight(1f),
                )
            }
            // Hops, not the latest copy's SNR: after a relay that is the
            // last repeater's signal, not the node's (HeardReach).
            Text(
                listOfNotNull(
                    typeLabel(node.type).dropLast(1),
                    io.github.thatsfguy.meshcore.presentation.HeardReach.of(node.minHops, node.directSnr),
                    distance,
                    DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(node.lastHeardAt)),
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // Why it may be worth adding. Only a repeater relays, so the relay
            // count is shown for those only.
            signals?.let {
                // "direct" is already on the line above.
                (if (node.type == Codes.ADV_TYPE_REPEATER) it else it.copy(relayed = 0))
                    .copy(heardDirect = false)
            }?.let { io.github.thatsfguy.meshcore.presentation.RepeaterSignals.describe(it) }?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            // A ping that came back. "Repeats your messages" is already
            // said by the line above, so only a dated proof adds anything.
            verdict?.takeIf { it.isTwoWay && signals?.provenRelay != true }?.let {
                ReachLine(it)
            }
        }
        TextButton(onClick = onAdd) { Text("Adicionar") }
        TextButton(onClick = onDismiss) { Text("×", color = MaterialTheme.colorScheme.error) }
    }
}

/**
 * The top of a tab's "heard, not added" section: what it is, how many,
 * and a way to fold it away or clear it. The full-radio warning lives
 * here because a full radio is why most of these are here, and Add
 * cannot succeed until something is removed.
 */
@Composable
private fun HeardHeader(
    count: Int,
    collapsed: Boolean,
    radioFull: Boolean,
    onToggle: () -> Unit,
    onDismissAll: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Detectados, não adicionados · $count",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onDismissAll) {
                Text("Dispensar todos", color = MaterialTheme.colorScheme.error)
            }
            Icon(
                if (collapsed) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowUp,
                contentDescription = if (collapsed) "Mostrar nós" else "Ocultar nós",
            )
        }
        if (radioFull) {
            Text(
                "A lista de contatos do rádio está cheia e não permite adicionar novos nós. " +
                    "Remova alguns nós (⋮ → Remover nós antigos) para liberar espaço.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
    }
}

/** The fold inside the heard section for far-away nodes nothing shows can hear you. */
@Composable
private fun FarHeader(count: Int, collapsed: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Distantes, apenas detectados · $count", style = MaterialTheme.typography.titleSmall)
            Text(
                "Muitos saltos ou grande distância, sem indicação de que conseguem ouvir você.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            if (collapsed) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowUp,
            contentDescription = if (collapsed) "Mostrar nós" else "Ocultar nós",
        )
    }
}

/**
 * The answer to "can I talk to this node?" — green-ish when both ways are
 * proven, quiet otherwise. [short] for list rows, the full sentence for
 * sheets.
 */
@Composable
private fun ReachLine(
    verdict: io.github.thatsfguy.meshcore.presentation.Reachability.Verdict,
    short: Boolean = false,
) {
    val text = (if (short) verdict.short else verdict.line)?.takeIf { it.isNotBlank() } ?: return
    Text(
        text,
        style = if (short) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium,
        color = if (verdict.isTwoWay) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        maxLines = if (short) 1 else Int.MAX_VALUE,
    )
}

internal fun typeLabel(type: Int): String = when (type) {
    Codes.ADV_TYPE_CHAT -> "Contatos"
    Codes.ADV_TYPE_REPEATER -> "Repetidores"
    Codes.ADV_TYPE_ROOM -> "Servidores de sala"
    Codes.ADV_TYPE_SENSOR -> "Sensores"
    else -> "Outros"
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun ContactRow(
    c: ContactEntity,
    distance: String? = null,
    signalSnr: Double? = null,
    verdict: io.github.thatsfguy.meshcore.presentation.Reachability.Verdict? = null,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NodeAvatar(
            seed = c.keyHex,
            label = c.name.ifBlank { c.keyHex },
            type = c.type,
        )
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SignalQualityIndicator(signalSnr)
                Spacer(Modifier.width(4.dp))
                NodeNameText(
                    (if (c.flags and Codes.CONTACT_FLAG_FAVORITE != 0) "★ " else "") +
                        c.name.ifBlank { c.keyHex.take(12) },
                    Modifier.weight(1f),
                    androidx.compose.ui.text.font.FontWeight.SemiBold,
                )
            }
            Text(
                buildString {
                    append(c.keyHex.take(12))
                    val info = PathCodec.decodePathLen(c.pathLen)
                    if (!info.isFlood) append(" · ${info.hops} hop path")
                    else append(" · flood")
                    distance?.let { append(" · $it") }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            verdict?.short?.let { ReachLine(verdict, short = true) }
        }
        if (LastHeard.seconds(c) > 0) {
            // "14 min ago", not "8/19/26". A date answers a question
            // nobody asks of a mesh node: what matters is whether it was
            // heard recently enough to be worth sending to, and a date
            // makes the reader do that subtraction. Today's adverts all
            // rendered as the same date, which is the case where the
            // column said nothing at all.
            //
            // From OUR radio's clock, not the node's own — a repeater
            // heard this morning read "20688 days ago" here because its
            // RTC is unset (LastHeard).
            Text(
                relativeAge(LastHeard.seconds(c)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContactQuickActionsSheet(
    contact: ContactEntity,
    onDismiss: () -> Unit,
    onShowMap: () -> Unit,
    onSendMessage: () -> Unit,
    onDetails: () -> Unit,
) {
    val hasLocation = isPlausiblePosition(contact.latitude, contact.longitude)
    val canMessage = contact.type == Codes.ADV_TYPE_CHAT ||
        contact.type == Codes.ADV_TYPE_REPEATER ||
        contact.type == Codes.ADV_TYPE_ROOM

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NodeAvatar(
                        seed = contact.keyHex,
                        label = contact.name.ifBlank { contact.keyHex },
                        type = contact.type,
                        size = 54.dp,
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            contact.name.ifBlank { "Nó sem nome" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            typeLabel(contact.type),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (LastHeard.seconds(contact) > 0) {
                            Text(
                                "Ouvido ${relativeAge(LastHeard.seconds(contact))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Text(
                "Ações rápidas",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp),
            )
            QuickActionTile(
                title = "Ver no mapa",
                subtitle = if (hasLocation) "Centralizar na localização anunciada" else "Este nó ainda não informou a localização GPS",
                icon = Icons.Filled.LocationOn,
                enabled = hasLocation,
                emphasized = false,
                onClick = onShowMap,
            )
            QuickActionTile(
                title = if (contact.type == Codes.ADV_TYPE_ROOM) "Abrir sala" else "Enviar mensagem",
                subtitle = if (canMessage) "Iniciar uma conversa com este nó" else "Este tipo de nó não recebe mensagens diretas",
                icon = Icons.AutoMirrored.Filled.Send,
                enabled = canMessage,
                emphasized = true,
                onClick = onSendMessage,
            )
            QuickActionTile(
                title = "Mais detalhes",
                subtitle = "Sinal, rota, localização e opções do nó",
                icon = Icons.Filled.Info,
                enabled = true,
                emphasized = false,
                onClick = onDetails,
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    enabled: Boolean,
    emphasized: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    val background = when {
        emphasized && enabled -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (enabled) 0.82f else 0.42f)
    }
    val foreground = if (enabled) MaterialTheme.colorScheme.onSurface
    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick),
        shape = shape,
        color = background,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (emphasized && enabled) MaterialTheme.colorScheme.primary else foreground,
                modifier = Modifier.size(26.dp),
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = foreground)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = foreground.copy(alpha = 0.78f),
                )
            }
        }
    }
}

/** Draw bars only when this node has a real received reading from the last week. */
@Composable
private fun SignalQualityIndicator(snr: Double?) {
    val validSnr = snr?.takeIf { it.isFinite() }
    val level = when {
        validSnr == null -> 0
        validSnr >= 7.0 -> 4
        validSnr >= 2.0 -> 3
        validSnr >= -3.0 -> 2
        else -> 1
    }
    val description = when (level) {
        4 -> "muito bom"
        3 -> "bom"
        2 -> "regular"
        1 -> "fraco"
        else -> "sem leitura recente"
    }
    Row(
        modifier = Modifier
            .padding(start = 6.dp, end = 2.dp)
            .semantics {
                contentDescription = validSnr?.let { "Sinal $description, SNR ${it.toInt()} dB" }
                    ?: "Sem leitura recente do sinal"
            },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        val heights = listOf(5.dp, 8.dp, 11.dp, 14.dp)
        heights.forEachIndexed { index, height ->
            Box(
                Modifier
                    .width(3.dp)
                    .height(height)
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        if (index < level) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.24f),
                    ),
            )
        }
    }
}

/** Shrink only this label when needed so long node names remain on one line. */
@Composable
private fun NodeNameText(
    text: String,
    modifier: Modifier = Modifier,
    weight: androidx.compose.ui.text.font.FontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
) {
    var fontSize by remember(text) { mutableStateOf(14.sp) }
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium,
        fontSize = fontSize,
        fontWeight = weight,
        maxLines = 1,
        softWrap = false,
        overflow = androidx.compose.ui.text.style.TextOverflow.Clip,
        onTextLayout = { layout ->
            if (layout.didOverflowWidth && fontSize > 10.sp) {
                fontSize = (fontSize.value - 0.5f).sp
            }
        },
    )
}

/** Match a sample only to a direct peer or an unambiguous final repeater hop. */
private fun latestContactSnr(
    contacts: List<ContactEntity>,
    samples: List<io.github.thatsfguy.meshcore.android.storage.ReceivedSignalSample>,
    savedSignals: Map<String, io.github.thatsfguy.meshcore.android.storage.NodeSignalReading>,
    savedRelaySignals: Map<String, io.github.thatsfguy.meshcore.android.storage.NodeSignalReading>,
    packets: List<io.github.thatsfguy.meshcore.engine.RxPacketRecord>,
): Map<String, Double> {
    val readings = LinkedHashMap<String, Pair<Long, Double>>()
    fun keepIfNewer(key: String, at: Long, snr: Double) {
        if (snr.isFinite() && at > (readings[key]?.first ?: 0L)) readings[key] = at to snr
    }

    val repeaters = contacts.filter { it.type == Codes.ADV_TYPE_REPEATER }
    val knownContacts = contacts.associateBy { it.keyHex.lowercase() }
    val now = System.currentTimeMillis()
    savedSignals.forEach { (key, reading) ->
        if (now - reading.receivedAtMillis <= 30L * 24 * 60 * 60 * 1000) {
            keepIfNewer(key, reading.receivedAtMillis, reading.snr)
        }
    }
    savedRelaySignals.forEach { (lastHop, reading) ->
        if (now - reading.receivedAtMillis <= 30L * 24 * 60 * 60 * 1000) {
            val matches = repeaters.filter { it.keyHex.lowercase().startsWith(lastHop) }
            if (matches.size == 1) {
                keepIfNewer(matches.single().keyHex.lowercase(), reading.receivedAtMillis, reading.snr)
            }
        }
    }

    for (sample in samples) {
        val snr = sample.snr ?: continue
        if (sample.kind == MessageRepository.KIND_DM && sample.hops == 0) {
            val peer = sample.peerKey.lowercase()
            if (peer in knownContacts) keepIfNewer(peer, sample.receivedAt, snr)
        }

        if ((sample.hops ?: 0) > 0) {
            val path = sample.arrivalPathHex ?: continue
            val width = sample.arrivalHashWidth ?: continue
            val lastHop = io.github.thatsfguy.meshcore.presentation.RepeaterSignals
                .hopHashes(path, width).lastOrNull() ?: continue
            val matches = repeaters.filter { it.keyHex.lowercase().startsWith(lastHop) }
            if (matches.size == 1) keepIfNewer(matches.single().keyHex.lowercase(), sample.receivedAt, snr)
        }
    }

    // The raw RX log is authoritative for a repeater row: SNR/RSSI belong
    // to the last hop heard by this radio, not the packet's origin node.
    for (record in packets) {
        val packet = record.packet
        val lastHop = packet.lastHopHashHex?.lowercase() ?: continue
        if (!packet.parsed || packet.hopCount <= 0 || !packet.snr.isFinite()) continue
        val matches = repeaters.filter { it.keyHex.lowercase().startsWith(lastHop) }
        if (matches.size == 1) {
            keepIfNewer(matches.single().keyHex.lowercase(), packet.receivedAtMillis, packet.snr)
        }
    }
    return readings.mapValues { it.value.second }
}

/**
 * Whether a node of advert [type] can answer a ping. A ping is a trace,
 * and only a node that forwards packets passes a trace on: repeaters and
 * room servers do (`allowPacketForward`, off only when the operator has
 * set `disable_fwd`), while sensors and chat nodes do not.
 */
private fun canPing(type: Int): Boolean =
    type == Codes.ADV_TYPE_REPEATER || type == Codes.ADV_TYPE_ROOM

/**
 * Ping, for either node sheet (issue #5): can this node be reached
 * directly, and how well. One copy, as with [PositionRows].
 */
@Composable
private fun PingSection(vm: MeshCoreViewModel, keyHex: String) {
    val scope = rememberCoroutineScope()
    var pinging by remember(keyHex) { mutableStateOf(false) }
    var result by remember(keyHex) { mutableStateOf<String?>(null) }
    val contacts by vm.dbContacts.collectAsState()
    val heard by vm.discovered.collectAsState()
    val width = vm.deviceInfo.collectAsState().value?.pathHashByteWidth ?: 1
    Spacer(Modifier.height(12.dp))
    Text("Ping", style = MaterialTheme.typography.titleSmall)
    HintText(
        "Verifica se este nó consegue ouvir você diretamente e se você também consegue ouvi-lo, " +
            "medindo o sinal nos dois sentidos. Útil para escolher o primeiro salto de uma rota.",
    )
    TextButton(
        enabled = !pinging,
        onClick = {
            scope.launch {
                pinging = true
                result = null
                val outcome = vm.ping(keyHex)
                val shared = io.github.thatsfguy.meshcore.presentation.Ping.path(keyHex, width)
                    ?.let { path ->
                        io.github.thatsfguy.meshcore.presentation.Ping.sharedPrefixCount(
                            io.github.thatsfguy.meshcore.presentation.Ping.hashHex(path),
                            keyHex,
                            contacts.map { it.keyHex } + heard.map { it.keyHex },
                        )
                    } ?: 0
                result = io.github.thatsfguy.meshcore.presentation.Ping.describe(outcome, shared)
                pinging = false
            }
        },
    ) { Text(if (pinging) "Enviando ping…" else "Ping") }
    if (pinging) SectionSpinner("Aguardando resposta…")
    result?.let {
        Text(it, style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * "Check" on a person's or sensor's sheet: a path discovery, which asks
 * the node for both routes between you. It transmits, so it runs only on
 * the tap; silence is explained, never called "unreachable".
 */
@Composable
private fun CheckSection(vm: MeshCoreViewModel, keyHex: String, type: Int) {
    val scope = rememberCoroutineScope()
    var checking by remember(keyHex) { mutableStateOf(false) }
    var result by remember(keyHex) { mutableStateOf<String?>(null) }
    TextButton(
        enabled = !checking,
        onClick = {
            scope.launch {
                checking = true
                result = null
                result = vm.checkReachability(keyHex, type)
                checking = false
            }
        },
    ) { Text(if (checking) "Verificando…" else "Verificar se consegue ouvir você") }
    if (checking) SectionSpinner("Solicitando a rota nos dois sentidos…")
    result?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
}

/**
 * Position and distance, for either node sheet. One copy on purpose: the
 * two rows once used different rules and contradicted each other in the
 * same sheet (a node a few microdegrees from Null Island printed
 * "0.00000, 0.00000" over a Distance of "Desconhecida"; reported 2026-09-07).
 */
@Composable
private fun PositionRows(
    lat: Double?,
    lon: Double?,
    selfLat: Double?,
    selfLon: Double?,
    units: io.github.thatsfguy.meshcore.presentation.UnitSystem,
) {
    if (!isPlausiblePosition(lat, lon)) return
    Spacer(Modifier.height(8.dp))
    DetailRow("Posição", "%.5f, %.5f".format(lat, lon))
    val distance = if (isPlausiblePosition(selfLat, selfLon)) {
        Units.distance(haversineMetres(selfLat!!, selfLon!!, lat!!, lon!!), units)
    } else {
        "Desconhecida"
    }
    DetailRow("Distância", distance)
}

/**
 * A node heard over the air but not in the radio's contacts: what is
 * known about it, laid out as a contact's sheet is, and Add.
 *
 * Messaging, administration, routes, favourites, permissions and rename
 * all act on a contact the RADIO holds (CMD_SEND_LOGIN, CMD_SEND_TXT_MSG
 * and the rest look it up by key), so they can't be offered here. The
 * sheet says so, and Add opens the full contact sheet once the radio has
 * the node — the one step between this and every other option.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HeardDetailSheet(
    vm: MeshCoreViewModel,
    node: io.github.thatsfguy.meshcore.android.storage.DiscoveredEntity,
    signals: io.github.thatsfguy.meshcore.presentation.RepeaterSignals.Signals?,
    verdict: io.github.thatsfguy.meshcore.presentation.Reachability.Verdict? = null,
    onDismiss: () -> Unit,
    onAdd: () -> Unit,
    onForget: () -> Unit,
) {
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val self = vm.selfInfo.collectAsState().value
    val units by vm.unitSystem.collectAsState()
    val stamp = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(node.name.ifBlank { "Nó sem nome" }, style = MaterialTheme.typography.headlineSmall)
            Text(
                io.github.thatsfguy.meshcore.messaging.DiscoveredBook.kindLine(node.type),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            verdict?.let {
                Spacer(Modifier.height(4.dp))
                ReachLine(it)
            }
            Spacer(Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Chave pública", style = MaterialTheme.typography.labelLarge)
                    Text(node.keyHex, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                }
                TextButton(onClick = {
                    clipboard.setText(androidx.compose.ui.text.AnnotatedString(node.keyHex))
                }) { Text("Copiar") }
            }

            PositionRows(node.latitude, node.longitude, self?.latitude, self?.longitude, units)

            // Local arrival times — never the advert's own timestamp,
            // which is the node's clock (see LastHeard).
            DetailRow(
                "Última detecção",
                relativeAge(node.lastHeardAt / 1000) + " · " + stamp.format(Date(node.lastHeardAt)),
            )
            if (node.firstHeardAt in 1 until node.lastHeardAt) {
                DetailRow("Primeira detecção", stamp.format(Date(node.firstHeardAt)))
            }
            // Hops, and the node's own signal only when heard direct: after
            // a relay the latest SNR is the last repeater's (HeardReach).
            io.github.thatsfguy.meshcore.presentation.HeardReach.of(node.minHops, node.directSnr)
                ?.let { DetailRow("Saltos de distância", it) }
            signals?.let {
                (if (node.type == Codes.ADV_TYPE_REPEATER) it else it.copy(relayed = 0))
                    .copy(heardDirect = false)
            }?.let { io.github.thatsfguy.meshcore.presentation.RepeaterSignals.describe(it) }
                ?.let { DetailRow("Por que adicionar", it) }

            // Before Add, not after: whether you can reach it directly is
            // the question that decides whether it is worth adding.
            if (canPing(node.type)) PingSection(vm, node.keyHex)

            Spacer(Modifier.height(12.dp))
            Text(
                io.github.thatsfguy.meshcore.messaging.DiscoveredBook.addHint(node.type),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onAdd) { Text("Adicionar aos contatos") }
            TextButton(onClick = onForget) {
                Text("Esquecer este nó", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactDetailSheet(
    vm: MeshCoreViewModel,
    contact: ContactEntity,
    onDismiss: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenAdmin: () -> Unit,
    onFlashFirmware: () -> Unit = {},
) {
    var renameOpen by remember { mutableStateOf(false) }
    var routingOpen by remember { mutableStateOf(false) }
    var removeConfirm by remember { mutableStateOf(false) }
    var shareQrOpen by remember { mutableStateOf(false) }
    var updateModeOpen by remember { mutableStateOf(false) }
    var updateModeNote by remember { mutableStateOf<String?>(null) }
    var updateModeBusy by remember { mutableStateOf(false) }
    val units by vm.unitSystem.collectAsState()
    var permissionsOpen by remember { mutableStateOf(false) }
    var telemetryOpen by remember { mutableStateOf(false) }
    // Sensors run the same CLI (PARITY §7): login, settings, telemetry.
    val isAdminable = contact.type == Codes.ADV_TYPE_REPEATER ||
        contact.type == Codes.ADV_TYPE_ROOM ||
        contact.type == Codes.ADV_TYPE_SENSOR
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val live = vm.liveContacts.collectAsState().value[contact.keyHex]
    val self = vm.selfInfo.collectAsState().value
    val hashWidth = vm.deviceInfo.collectAsState().value?.pathHashByteWidth

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                contact.name.ifBlank { "Nó sem nome" },
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                typeLabel(contact.type).dropLast(1),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            // First, because it is the question the sheet is opened for.
            vm.reachability.collectAsState().value[contact.keyHex]?.let {
                Spacer(Modifier.height(4.dp))
                ReachLine(it)
            }
            // Repeaters and rooms answer a ping (below); people and
            // sensors are asked for both routes instead.
            if (!canPing(contact.type)) CheckSection(vm, contact.keyHex, contact.type)
            Spacer(Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Chave pública", style = MaterialTheme.typography.labelLarge)
                    Text(
                        contact.keyHex,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                TextButton(onClick = {
                    clipboard.setText(androidx.compose.ui.text.AnnotatedString(contact.keyHex))
                }) { Text("Copiar") }
            }

            // `isPlausiblePosition`, not a null check. These two rows
            // used different rules and contradicted each other in the
            // same sheet: a node a few microdegrees from Null Island is
            // non-null, so Position printed "0.00000, 0.00000" while
            // Distance directly underneath it said "Desconhecida". Reported
            // from the Public channel, 2026-09-07.
            PositionRows(contact.latitude, contact.longitude, self?.latitude, self?.longitude, units)

            if (canPing(contact.type)) PingSection(vm, contact.keyHex)

            if (LastHeard.seconds(contact) > 0) {
                DetailRow(
                    "Última detecção",
                    relativeAge(LastHeard.seconds(contact)) + " · " +
                        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                            .format(Date(LastHeard.seconds(contact) * 1000)),
                )
            }
            // The node's own claim, shown ONLY when it disagrees with
            // what we observed. It is not a second opinion about when we
            // heard it — it is a fact about that node's clock, and the
            // thing its owner would otherwise be chasing as a bug in
            // every client they try.
            if (LastHeard.claimDisagrees(contact)) {
                DetailRow(
                    "O relógio do próprio nó indica",
                    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                        .format(Date(contact.lastSeen * 1000)) + " — o relógio deste nó está incorreto",
                )
            }

            // Path, mirroring what the radio actually holds for this
            // contact rather than what we last asked for.
            val pathInfo = PathCodec.decodePathLen(live?.pathLen ?: contact.pathLen)
            DetailRow(
                "Saltos de distância",
                when {
                    pathInfo.isFlood -> "Flood (sem rota armazenada)"
                    pathInfo.hops == 0 -> "Direta (0 saltos)"
                    pathInfo.hops == 1 -> "1 salto"
                    else -> "${pathInfo.hops} saltos"
                },
            )
            live?.storedPath?.takeIf { it.isNotEmpty() }?.let { bytes ->
                val known = vm.liveContacts.collectAsState().value
                    .mapValues { (_, c) -> c.name }
                val hops = PathCodec.resolveHops(bytes, pathInfo.hashWidth, known)
                Column(Modifier.padding(top = 8.dp)) {
                    Text("Rota de saída", style = MaterialTheme.typography.labelLarge)
                    for ((index, hop) in hops.withIndex()) {
                        Text(
                            "${index + 1}. ${hop.label}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = if (hop.isResolved) null else FontFamily.Monospace,
                            color = if (hop.isAmbiguous) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                        // A two-byte hash is 16 bits: more than one node
                        // can own it, so list the candidates rather than
                        // asserting one of them is the hop.
                        if (hop.isAmbiguous) {
                            Text(
                                "   " + hop.candidates.joinToString(" ou "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            // The contact's own record says how wide ITS hashes are; the
            // device setting only applies to new paths.
            val width = if (pathInfo.isFlood) hashWidth else pathInfo.hashWidth
            width?.let { DetailRow("Tamanho do hash da rota", "$it-byte${if (it == 1) "" else "s"} por salto") }

            Spacer(Modifier.height(16.dp))

            if (contact.type == Codes.ADV_TYPE_CHAT) {
                TextButton(onClick = onOpenChat) { Text("Abrir conversa") }
            }
            // A room is where you read and post, so that comes first —
            // but it is also a node someone configures (and may run as
            // a repeater too), so its owner keeps a direct way in.
            if (contact.type == Codes.ADV_TYPE_ROOM) {
                TextButton(onClick = onOpenChat) { Text("Abrir sala") }
            }
            if (isAdminable) {
                TextButton(onClick = onOpenAdmin) { Text("Administrar este nó") }
            }
            // Recovery lives here, on the node, because this is where
            // someone looks for it — and because everything else that
            // reaches a repeater goes through the mesh, which is the one
            // thing a node in update mode no longer has.
            //
            // Offered whether or not an address was recorded: a node can
            // enter update mode from a session this app never saw, and
            // "no address stored" is the case that most needs a way in,
            // not the case to withhold one from.
            if (isAdminable) {
                // Labelled for what it is. "Update-mode address" read as
                // a statement about the node's current state; it is the
                // node's Bluetooth address, learned in update mode and
                // true whatever the node is doing now.
                contact.otaAddress?.let { DetailRow("Endereço Bluetooth", it) }
                TextButton(onClick = { updateModeOpen = true }) {
                    Text("Recuperação / firmware…")
                }
            }
            val isFav = contact.flags and Codes.CONTACT_FLAG_FAVORITE != 0
            TextButton(onClick = {
                vm.setFavourite(contact.keyHex, !isFav)
                onDismiss()
            }) { Text(if (isFav) "★ Remover dos favoritos" else "☆ Adicionar aos favoritos") }
            TextButton(onClick = { permissionsOpen = !permissionsOpen }) {
                Text(if (permissionsOpen) "Ocultar permissões" else "Permissões…")
            }
            if (permissionsOpen) {
                ContactPermissions(vm, contact)
            }
            TextButton(onClick = { shareQrOpen = true }) { Text("Compartilhar QR Code do contato…") }
            TextButton(onClick = { telemetryOpen = true }) { Text("Telemetria…") }
            TextButton(onClick = { routingOpen = true }) { Text("Roteamento / rotas…") }
            TextButton(onClick = { renameOpen = true }) { Text("Renomear") }
            // Blocking is local and key-based: it drops their direct
            // messages before they are written down. Removing the
            // contact does NOT block them — the radio would happily
            // re-add them on the next advert.
            //
            // Offered only where there is something to block. It used to
            // appear on every node, including repeaters, where it could
            // not do the thing its name promised (relayed traffic
            // carries the original sender's key) and did do one thing
            // nobody wanted: swallow the node's console replies.
            // ...but never hidden while a block is in force, or a
            // repeater blocked by an older build would have no way back.
            // Hiding the only "Desbloquear" is how a setting becomes
            // permanent by accident.
            val blocked = vm.isBlocked(contact.keyHex)
            if (BlockList.isBlockableNodeType(contact.type) || blocked) {
                TextButton(onClick = { vm.setBlocked(contact.keyHex, !blocked) }) {
                    Text(
                        if (blocked) "Desbloquear" else "Bloquear",
                        color = if (blocked) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    )
                }
            }
            TextButton(onClick = { removeConfirm = true }) {
                Text("Remover contato", color = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (updateModeOpen) {
        val otaAddress = contact.otaAddress
        AlertDialog(
            onDismissRequest = { if (!updateModeBusy) updateModeOpen = false },
            title = { Text("Recuperar ${contact.name.ifBlank { "este nó" }}") },
            text = {
                Column {
                    Text(
                        if (otaAddress != null) {
                            "Este nó informou o endereço $otaAddress quando recebeu a solicitação de atualização, portanto " +
                                "pode ser identificado com precisão."
                        } else {
                            "Nenhum endereço do modo de atualização foi registrado para este nó. Portanto, ele será " +
                                "identificado pelo anúncio que transmitir — e terá sua identidade confirmada antes que " +
                                "qualquer gravação seja realizada nele."
                        } +
                            "\n\nUm nó no modo de atualização fica fora da rede Mesh e só pode ser " +
                            "acessado por Bluetooth, estando dentro do alcance.\n\n" +
                            "A opção \"Reiniciar\" solicita ao bootloader que inicialize o firmware que " +
                            "já está instalado. Isso funciona quando a transferência não chegou a " +
                            "apagar nada — situação comum quando uma atualização falha " +
                            "no início. Se o firmware já tiver sido apagado, o resultado " +
                            "depende do bootloader: o OTAFIX retorna ao modo de atualização, " +
                            "pronto para receber o firmware novamente, mas o bootloader padrão retorna " +
                            "como uma unidade USB e deixa de responder via Bluetooth. Em um " +
                            "bootloader padrão, não use esta opção em um nó cuja transferência " +
                            "já tenha sido iniciada.",
                    )
                    updateModeNote?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !updateModeBusy,
                    onClick = {
                        updateModeBusy = true
                        updateModeNote = "Procurando o nó…"
                        vm.exitUpdateMode(contact.keyHex) { result ->
                            updateModeNote = result
                            updateModeBusy = false
                        }
                    },
                ) { Text(if (updateModeBusy) "Processando…" else "Reiniciar") }
            },
            dismissButton = {
                Row {
                    TextButton(
                        enabled = !updateModeBusy,
                        onClick = {
                            updateModeOpen = false
                            onFlashFirmware()
                        },
                    ) { Text("Gravar firmware…") }
                    TextButton(enabled = !updateModeBusy, onClick = { updateModeOpen = false }) {
                        Text("Fechar")
                    }
                }
            },
        )
    }

    if (shareQrOpen) {
        ContactQrDialog(vm, contact, onDismiss = { shareQrOpen = false })
    }
    if (telemetryOpen) {
        ContactTelemetryDialog(vm, contact, onDismiss = { telemetryOpen = false })
    }
    if (routingOpen) {
        RoutingSheet(vm, contact, onDismiss = { routingOpen = false })
    }

    if (renameOpen) {
        var name by remember { mutableStateOf(contact.name) }
        AlertDialog(
            onDismissRequest = { renameOpen = false },
            title = { Text("Renomear contato") },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.renameContact(contact, name.trim())
                    renameOpen = false
                    onDismiss()
                }) { Text("Salvar") }
            },
            dismissButton = {
                TextButton(onClick = { renameOpen = false }) { Text("Cancelar") }
            },
        )
    }

    if (removeConfirm) {
        AlertDialog(
            onDismissRequest = { removeConfirm = false },
            title = { Text("Remover contato?") },
            text = { Text("Remover ${contact.name.ifBlank { contact.keyHex.take(12) }} da lista de contatos do rádio.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.removeContact(contact.keyHex)
                    removeConfirm = false
                    onDismiss()
                }) { Text("Remover", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { removeConfirm = false }) { Text("Cancelar") }
            },
        )
    }
}

/** One label/value line in the contact sheet. */
@Composable
private fun DetailRow(label: String, value: String, mono: Boolean = false) {
    Column(Modifier.padding(top = 8.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = if (mono) FontFamily.Monospace else null,
        )
    }
}

/** "9 hours ago" — wording shared with the heard-repeats list. */
internal fun relativeAge(epochSeconds: Long): String =
    RelativeTime.ago(System.currentTimeMillis() / 1000 - epochSeconds)

/**
 * Telemetry published by a node (Cayenne LPP over a binary request).
 *
 * The node decides whether to answer at all: telemetry is permissioned
 * on its side, so silence is a normal outcome, not an error — say that
 * rather than showing a failure.
 */
@Composable
private fun ContactTelemetryDialog(
    vm: MeshCoreViewModel,
    contact: ContactEntity,
    onDismiss: () -> Unit,
) {
    var readings by remember {
        mutableStateOf<List<io.github.thatsfguy.meshcore.protocol.TelemetryReading>?>(null)
    }
    var failure by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var attempt by remember { mutableIntStateOf(0) }
    val units by vm.unitSystem.collectAsState()
    val batteryProfileRevision by vm.batteryProfileRevision.collectAsState()
    val batteryProfile = remember(contact.keyHex, batteryProfileRevision) {
        vm.batteryProfile(contact.keyHex)
    }
    LaunchedEffect(contact.keyHex, attempt) {
        loading = true
        when (val r = vm.fetchTelemetry(contact.keyHex, contact.type)) {
            is TelemetryFetch.Readings -> { readings = r.readings; failure = null }
            else -> { readings = null; failure = r.message }
        }
        loading = false
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Telemetria", maxLines = 1) },
        text = {
            Column {
                Text(
                    contact.name.ifBlank { contact.keyHex.take(12) },
                    style = MaterialTheme.typography.labelLarge,
                )
                Spacer(Modifier.height(8.dp))
                when {
                    loading -> Column {
                        Text(
                            "Consultando o nó…",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        RequestProgressHint(vm, contact.keyHex)
                    }
                    readings.isNullOrEmpty() -> Text(
                        failure ?: "Sem resposta.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    else -> for (r in readings!!) {
                        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                            Text(
                                r.label,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                // Converted here and only here: the reading
                                // keeps the unit the sensor encoded.
                                if (BatteryLevel.isSelfBattery(r)) {
                                    BatteryLevel.label(BatteryLevel.millivolts(r), batteryProfile)
                                } else {
                                    Units.reading(r.value, r.unit, units).let { (v, u) ->
                                        formatReading(v) + (if (u.isBlank()) "" else " $u")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
        dismissButton = if (!loading) {
            {
                TextButton(onClick = { attempt++ }) { Text("Tentar novamente") }
            }
        } else {
            null
        },
    )
}

/** Trim trailing zeros: "23.0" reads better than "23.000000". */
private fun formatReading(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString() else "%.2f".format(value)

/** Self-share QR dialog (used from Settings). */
@Composable
fun SelfQrDialog(vm: MeshCoreViewModel, onDismiss: () -> Unit) =
    ShareQrDialog(
        title = "Compartilhar este nó",
        hint = "Leia com outro aplicativo MeshCore para adicionar este nó como contato ou envie " +
            "o link por mensagem de texto.",
        load = { vm.selfShareUri() },
        onDismiss = onDismiss,
        sendable = true,
    )

/** Share an existing contact so someone else can add the same node. */
@Composable
fun ContactQrDialog(vm: MeshCoreViewModel, contact: ContactEntity, onDismiss: () -> Unit) =
    ShareQrDialog(
        title = "Compartilhar ${contact.name.ifBlank { "contato" }}",
        hint = "Leia com qualquer aplicativo MeshCore para adicionar este nó como contato.",
        load = { vm.contactShareUri(contact) },
        onDismiss = onDismiss,
    )

/**
 * Confirmation for a scanned contact card.
 *
 * A card is unsigned — the name is whatever the sender typed, and only
 * the public key identifies anyone — so the app shows the key in full
 * and makes the user accept it rather than adding the contact silently.
 */
@Composable
internal fun ContactCardConfirmDialog(
    card: io.github.thatsfguy.meshcore.protocol.ShareUri.Decoded.Contact,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adicionar contato?") },
        text = {
            Column {
                Text(
                    card.name.ifBlank { "(sem nome)" },
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    typeLabel(card.type).dropLast(1),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(12.dp))
                Text("Chave pública", style = MaterialTheme.typography.labelLarge)
                Text(
                    card.pubKeyHex,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    if (card.signed) {
                        "Este código é assinado pela chave, portanto veio de quem possui " +
                            "essa chave — mas qualquer pessoa pode escolher qualquer nome. Adicione somente se " +
                            "veio de alguém em quem você confia e confirme se a chave corresponde à dessa pessoa."
                    } else {
                        "Este código não possui assinatura — o nome foi definido " +
                            "por quem o enviou. Adicione somente se ele veio de " +
                            "alguém em quem você confia e confirme se a chave corresponde à dessa pessoa."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Adicionar contato") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/**
 * QR for a `meshcore://contact/add?…` card — the form the mainstream
 * MeshCore app scans. Built from local state, so it works whether or not
 * the radio is answering.
 */
@Composable
private fun ShareQrDialog(
    title: String,
    hint: String,
    load: suspend () -> String?,
    onDismiss: () -> Unit,
    sendable: Boolean = false,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var qr by remember { mutableStateOf<Bitmap?>(null) }
    var uri by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    LaunchedEffect(Unit) {
        val text = load()
        if (text != null) {
            uri = text
            qr = Qr.encode(text)
        } else {
            failed = true
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                qr?.let {
                    Image(
                        it.asImageBitmap(),
                        contentDescription = "QR Code do contato",
                        modifier = Modifier.size(280.dp),
                    )
                    Text(hint, style = MaterialTheme.typography.bodySmall)
                }
                if (failed) Text("O rádio não retornou os dados para exportação. Ele está conectado?")
                if (qr == null && !failed) Text("Solicitando exportação do rádio…")
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Concluído") } },
        dismissButton = {
            uri?.let { text ->
                Row {
                    // Through the share sheet, so it can go by text message,
                    // where tapping it opens this app on the other phone.
                    if (sendable) {
                        TextButton(onClick = {
                            val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(android.content.Intent.EXTRA_TEXT, text)
                            }
                            context.startActivity(android.content.Intent.createChooser(send, "Enviar seu link"))
                        }) { Text("Enviar link") }
                    }
                    TextButton(onClick = {
                        clipboard.setText(androidx.compose.ui.text.AnnotatedString(text))
                    }) { Text("Copiar link") }
                }
            }
        },
    )
}

/**
 * Per-contact permissions (PARITY §2, `ContactPermissionsScreen`).
 *
 * These are the CONTACT_FLAG_TELE_* bits on the radio's contact record:
 * which parts of THIS node's telemetry that contact may read. They only
 * take effect when the matching global policy is set to "Flags" — a
 * per-contact grant cannot widen a global Deny, and a switch that
 * silently does nothing is worse than no switch, so the state is said
 * out loud.
 */
@Composable
private fun ContactPermissions(
    vm: io.github.thatsfguy.meshcore.android.ui.MeshCoreViewModel,
    contact: io.github.thatsfguy.meshcore.android.storage.ContactEntity,
) {
    val self by vm.selfInfo.collectAsState()
    val modes = self?.telemetryModes ?: 0
    val live by vm.liveContacts.collectAsState()
    val flags = live[contact.keyHex]?.flags ?: contact.flags

    HintText(
        "Quais dados da sua telemetria este contato pode consultar. Você também pode silenciar as notificações " +
            "aqui — essa configuração é local e não sai deste telefone.",
    )
    for ((label, flag, shift) in listOf(
        Triple("Battery", Codes.CONTACT_FLAG_TELE_BASE, 0),
        Triple("Localização", Codes.CONTACT_FLAG_TELE_LOC, 2),
        Triple("Ambiente", Codes.CONTACT_FLAG_TELE_ENV, 4),
    )) {
        val globalMode = (modes shr shift) and 0x03
        SettingRow("Telemetria: $label", flags and flag != 0) {
            vm.setContactTelemetryFlag(contact.keyHex, flag, it)
        }
        // 0 = Deny everyone, 1 = per-contact flags, 2 = allow all.
        HintText(
            when (globalMode) {
                1 -> "A política global é Flags — esta opção define a permissão."
                2 -> "A política global é All: todos podem consultar, independentemente desta opção."
                else -> "A política global é Deny: ninguém pode consultar, independentemente desta opção."
            },
        )
    }

    var muted by remember(contact.keyHex) {
        mutableStateOf(vm.prefs.isContactMuted(contact.keyHex))
    }
    SettingRow("Silenciar notificações", muted) {
        muted = it
        vm.prefs.setContactMuted(contact.keyHex, it)
    }
}

/**
 * Active discovery (PARITY §2, `DiscoverScreen`/`DiscoverNodesScreen`).
 *
 * A broadcast asking nearby repeaters to answer, as opposed to the
 * passive advert inbox on each type's tab. Responders identify themselves
 * with a public-key PREFIX, which is not an identity (PARITY §12) — so
 * this only reports contacts already known, and says plainly that a
 * silent node is not necessarily an absent one.
 */
@Composable
private fun DiscoverNodesDialog(
    vm: MeshCoreViewModel,
    nav: NavController,
    onDismiss: () -> Unit,
) {
    var found by remember { mutableStateOf<List<ContactEntity>?>(null) }
    LaunchedEffect(Unit) { found = vm.discoverNodes() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Repetidores próximos") },
        text = {
            val list = found
            Column {
                when {
                    list == null -> SectionSpinner("Aguardando respostas…")
                    list.isEmpty() -> Text(
                        "Nenhum nó respondeu. Isso pode significar que não há repetidores ao alcance, que eles " +
                            "responderam com um prefixo de chave que não corresponde a nenhum contato salvo ou " +
                            "que estão usando um firmware sem suporte à descoberta.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    else -> {
                        Text(
                            "Responderam dentro do alcance. Estes são contatos que você já possui " +
                                "e cujas chaves correspondem ao prefixo de um respondente — esse prefixo não " +
                                "é uma prova de identidade.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        for (contact in list) {
                            TextButton(onClick = {
                                onDismiss()
                                nav.navigate("repeater/${contact.keyHex}")
                            }) {
                                Text(contact.name.ifBlank { contact.keyHex.take(12) })
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
    )
}
