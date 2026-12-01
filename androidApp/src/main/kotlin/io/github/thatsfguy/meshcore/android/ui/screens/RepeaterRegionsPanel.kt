package io.github.thatsfguy.meshcore.android.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import io.github.thatsfguy.meshcore.android.ui.MeshCoreViewModel
import io.github.thatsfguy.meshcore.presentation.RegionAdmin
import io.github.thatsfguy.meshcore.presentation.RegionAdmin.Action
import io.github.thatsfguy.meshcore.presentation.RegionAdmin.Untagged
import io.github.thatsfguy.meshcore.protocol.Regions
import kotlinx.coroutines.launch

/**
 * Region administration on a repeater (PARITY.md §8, second row).
 *
 * The firmware keeps a tree of named regions and a per-region flood
 * permission; this is the `region …` CLI surface with the guesswork
 * taken out. The rules — what a region offers, where a new one can hang,
 * what each untagged-traffic choice sends — are [RegionAdmin], tested in
 * `shared`. Two things it deliberately does not do:
 *
 *  - **`region load`** is not offered. It puts the node into a
 *    multi-line mode where each following line is a region name; a
 *    one-shot CLI message would strand it there.
 *  - **Nothing is auto-saved.** `region save` is the only thing that
 *    persists region edits across a reboot, and running it silently after
 *    every change would make an experiment permanent. The panel says so
 *    instead. (`region default` and `set flood.max.unscoped` save
 *    themselves — that is the firmware's choice, and the banner follows
 *    it.)
 *
 * After every change the node is read again, so the screen shows what
 * the node now holds rather than what the app expects it to.
 */
@Composable
fun RepeaterRegionsPanel(vm: MeshCoreViewModel, keyHex: String, isAdmin: Boolean) {
    val scope = rememberCoroutineScope()
    var tree by remember(keyHex) { mutableStateOf<Regions.RegionTree?>(null) }
    var rawReply by remember(keyHex) { mutableStateOf<String?>(null) }
    var defaultScope by remember(keyHex) { mutableStateOf<String?>(null) }
    var defaultKnown by remember(keyHex) { mutableStateOf(false) }
    /** Null until `ver` has been read; the hop limit depends on it. */
    var limitSupported by remember(keyHex) { mutableStateOf<Boolean?>(null) }
    var hopLimit by remember(keyHex) { mutableStateOf<Int?>(null) }
    var loading by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    var pendingEdits by remember(keyHex) { mutableStateOf(false) }

    var chosenMode by remember(keyHex) { mutableStateOf<Untagged?>(null) }
    var chosenHops by remember(keyHex) { mutableIntStateOf(RegionAdmin.SUGGESTED_HOPS) }
    var actionsFor by remember { mutableStateOf<Regions.RegionEntry?>(null) }
    var addBelow by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<PendingRegionAction?>(null) }

    suspend fun read() {
        val listing = vm.cliQuery(keyHex, Regions.tree())
        rawReply = listing
        tree = Regions.parseRegionTree(listing)
        val default = vm.cliQuery(keyHex, Regions.default())
        defaultScope = Regions.parseDefaultScope(default)
        defaultKnown = default != null
        if (limitSupported == null) {
            limitSupported = RegionAdmin.supportsHopLimit(vm.cliQuery(keyHex, "ver"))
        }
        hopLimit = if (limitSupported == true) {
            RegionAdmin.parseHopLimit(vm.cliQuery(keyHex, RegionAdmin.GET_HOP_LIMIT))
        } else {
            null
        }
        tree?.let { t ->
            chosenMode = RegionAdmin.currentUntagged(t.wildcardFloodAllowed, hopLimit, limitSupported)
            hopLimit?.takeIf { it in RegionAdmin.NEARBY_HOPS }?.let { chosenHops = it }
        }
        if (listing == null) note = "Sem resposta — você está conectado e ao alcance?"
    }

    fun refresh() {
        scope.launch {
            loading = true
            note = null
            read()
            loading = false
        }
    }

    /**
     * Send [commands] in order, stopping at the first the node refuses or
     * doesn't answer, then read the node again.
     */
    fun run(commands: List<String>, describe: String) {
        if (commands.isEmpty()) return
        scope.launch {
            loading = true
            note = null
            var failed: String? = null
            for (command in commands) {
                val reply = vm.cliQuery(keyHex, command)
                when {
                    reply == null -> failed = "Sem resposta ao comando `$command` — você está conectado e ao alcance?"
                    reply.trim().startsWith("Err", ignoreCase = true) ->
                        failed = "`$command`: ${reply.trim()}"
                    RegionAdmin.savesRegions(command) -> pendingEdits = false
                    RegionAdmin.needsRegionSave(command) -> pendingEdits = true
                }
                if (failed != null) break
            }
            note = failed ?: describe
            read()
            loading = false
        }
    }

    fun run(command: String, describe: String) = run(listOf(command), describe)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        ExpandableHint(
            "Define o que este repetidor retransmite por Flood — isso controla o roteamento, não o acesso.",
        ) {
            DetailText(
                "Uma região que o repetidor não retransmite por Flood ainda pode ser ouvida por qualquer pessoa " +
                    "ao alcance do rádio.",
            )
        }

        ButtonFlowRow {
            TextButton(enabled = !loading, onClick = { refresh() }) { Text("Consultar regiões") }
            TextButton(
                enabled = !loading && isAdmin,
                onClick = { run(Regions.save(), describe = "Salvo") },
            ) { Text("Salvar no nó") }
        }
        if (loading) SectionSpinner("Consultando o nó…")
        note?.let { HintText(it) }

        if (pendingEdits) {
            Text(
                "Não salvo: as alterações nas regiões ficam na RAM até executar \"Salvar no nó\". Uma reinicialização " +
                    "antes disso irá descartá-las.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        // --- Untagged traffic -----------------------------------------------
        val parsed = tree
        if (parsed != null) {
            Spacer(Modifier.height(12.dp))
            Text("Tráfego sem região", style = MaterialTheme.typography.titleSmall)
            HintText("Tráfego sem identificação de região — usado por redes Mesh que não utilizam regiões.")
            val current =
                RegionAdmin.currentUntagged(parsed.wildcardFloodAllowed, hopLimit, limitSupported)
            if (current == null) {
                HintText(
                    "O nó não respondeu à consulta do limite de saltos para tráfego sem região. Portanto, não se sabe se " +
                        "ele retransmite todo esse tráfego ou somente o tráfego próximo. Consulte novamente.",
                )
            }
            UntaggedChoices(
                current = current,
                currentHops = hopLimit,
                chosen = chosenMode,
                hops = chosenHops,
                limitSupported = limitSupported == true,
                enabled = isAdmin && !loading,
                onChoose = { chosenMode = it },
                onHops = { chosenHops = it },
            )
            if (limitSupported == false) {
                HintText("A retransmissão somente do tráfego próximo exige firmware de repetidor 1.16 ou superior.")
            }
            val target = chosenMode
            if (isAdmin && target != null) {
                val commands = runCatching {
                    RegionAdmin.commandsFor(
                        target,
                        chosenHops,
                        parsed.wildcardFloodAllowed,
                        hopLimit,
                        limitSupported == true,
                    )
                }.getOrDefault(emptyList())
                TextButton(
                    enabled = !loading && commands.isNotEmpty(),
                    onClick = {
                        if (target == Untagged.Refuse) {
                            confirm = PendingRegionAction(
                                title = "Recusar tr?fego sem identifica??oo de região?",
                                body = "This repeater will stop relaying flood traffic that " +
                                    "carries no region — including anyone nearby whose " +
                                    "radio isn't set to one of the regions below. Traffic " +
                                    "tagged with an allowed region is still relayed.",
                                confirmLabel = "Refuse",
                                destructive = true,
                                commands = commands,
                                describe = "Tráfego sem região recusado",
                            )
                        } else {
                            run(commands, describe = "Tráfego sem região atualizado")
                        }
                    },
                ) { Text("Aplicar") }
            }
        }

        // --- Default scope --------------------------------------------------
        Spacer(Modifier.height(12.dp))
        Text("Região padrão", style = MaterialTheme.typography.titleSmall)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                HintText(
                    when {
                        !defaultKnown -> "Ainda não consultado."
                        defaultScope == Regions.GLOBAL_SELECTOR ->
                            "Nenhuma — os anúncios e as respostas deste repetidor são enviados sem identificação de região."
                        defaultScope != null -> "#$defaultScope — toque em uma região abaixo para alterá-la."
                        // A reply we couldn't parse is unknown, never "cleared":
                        // the two lead to opposite decisions.
                        else -> "A resposta do nó não foi reconhecida — use o Console."
                    },
                )
            }
            if (isAdmin && defaultScope != null && defaultScope != Regions.GLOBAL_SELECTOR) {
                TextButton(enabled = !loading, onClick = {
                    confirm = PendingRegionAction(
                        title = "Limpar a região padrão?",
                        body = "Os anúncios e as respostas deste repetidor voltarão a ser enviados " +
                            "sem identificação de região.",
                        confirmLabel = "Limpar",
                        destructive = false,
                        commands = listOf(Regions.setDefault(null)),
                        describe = "Região padrão removida",
                    )
                }) { Text("Limpar") }
            }
        }

        // --- Region tree ----------------------------------------------------
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Regiões",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            if (isAdmin && parsed != null) {
                TextButton(enabled = !loading, onClick = { addBelow = Regions.GLOBAL_SELECTOR }) {
                    Text("Adicionar região")
                }
            }
        }
        if (parsed == null && rawReply != null) {
            HintText(
                "A resposta do nó não contém uma estrutura de regiões. O firmware sem suporte a regiões responde " +
                    "\"??o: region\" — resposta original:",
            )
            rawReply?.lineSequence()?.filter { it.isNotBlank() }?.forEach { line ->
                Text(
                    line,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (parsed != null && parsed.regions.isEmpty()) HintText("Nenhuma região definida.")
        if (parsed != null && isAdmin && parsed.regions.isNotEmpty()) {
            HintText("Toque em uma região para defini-la como padrão, adicionar uma região subordinada ou alterá-la.")
        }
        for (entry in parsed?.regions.orEmpty()) {
            val tappable = isAdmin && entry.actionable && !loading
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable(enabled = tappable) { actionsFor = entry }
                    .padding(start = (16 * (entry.depth - 1)).dp, top = 6.dp, bottom = 6.dp),
            ) {
                Text(entry.name, fontFamily = FontFamily.Monospace)
                HintText(
                    listOfNotNull(
                        "default".takeIf { entry.name == defaultScope },
                        "home".takeIf { entry.home },
                        if (entry.floodAllowed) "flood allowed" else "flood denied",
                    ).joinToString(" · "),
                )
                if (!entry.actionable) {
                    HintText("Use apenas letras minúsculas, números e hífens; edite pelo console.")
                }
            }
        }
        if (parsed?.truncated == true) {
            HintText(
                "The list filled the node's reply, so regions past the end are missing. " +
                    "`region list allowed` in the console lists every name.",
            )
        }
        if (!isAdmin) {
            Spacer(Modifier.height(12.dp))
            HintText("Entre como administrador para adicionar, remover ou alterar o escopo das regiões.")
        }
        Spacer(Modifier.height(24.dp))
    }

    // --- Dialogs -------------------------------------------------------------

    actionsFor?.let { entry ->
        val t = tree
        val actions = if (t == null) emptyList() else RegionAdmin.actionsFor(entry, t, defaultScope)
        AlertDialog(
            onDismissRequest = { actionsFor = null },
            title = { Text(entry.name, fontFamily = FontFamily.Monospace) },
            text = {
                Column {
                    for (action in actions) {
                        TextButton(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                actionsFor = null
                                when (action) {
                                    Action.MakeDefault -> run(
                                        Regions.setDefault(entry.name),
                                        describe = "#${entry.name} é a região padrão",
                                    )
                                    Action.SetHome -> run(
                                        Regions.setHome(entry.name),
                                        describe = "#${entry.name} é a região principal",
                                    )
                                    Action.AddChild -> addBelow = entry.name
                                    Action.AllowFlood -> run(
                                        Regions.allowFlood(entry.name),
                                        describe = "Flood permitido para #${entry.name}",
                                    )
                                    Action.DenyFlood -> confirm = PendingRegionAction(
                                        title = "Bloquear Flood para ${entry.name}?",
                                        body = "Este repetidor deixará de retransmitir tráfego Flood " +
                                            "identificado com #${entry.name}. As mensagens continuarão legíveis — " +
                                            "apenas deixarão de ser encaminhadas por este nó.",
                                        confirmLabel = "Bloquear",
                                        destructive = true,
                                        commands = listOf(Regions.denyFlood(entry.name)),
                                        describe = "Flood bloqueado para #${entry.name}",
                                    )
                                    Action.Remove -> confirm = PendingRegionAction(
                                        title = "Remover ${entry.name}?",
                                        body = "Remove a região deste repetidor. Depois disso, ele deixará de retransmitir o tráfego identificado com essa região.",
                                        confirmLabel = "Remover",
                                        destructive = true,
                                        commands = listOf(Regions.remove(entry.name)),
                                        describe = "Região #${entry.name} removida",
                                    )
                                }
                            },
                        ) {
                            Text(
                                actionLabel(action),
                                modifier = Modifier.fillMaxWidth(),
                                color = if (action == Action.Remove) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { actionsFor = null }) { Text("Fechar") } },
        )
    }

    addBelow?.let { preset ->
        AddRegionDialog(
            choices = RegionAdmin.parentChoices(tree),
            initialParent = preset,
            onDismiss = { addBelow = null },
            onAdd = { name, parent ->
                addBelow = null
                run(Regions.put(name, parent), describe = "Região #${Regions.canonical(name)} adicionada")
            },
        )
    }

    confirm?.let { action ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(action.title) },
            text = { Text(action.body) },
            confirmButton = {
                TextButton(onClick = {
                    run(action.commands, describe = action.describe)
                    confirm = null
                }) {
                    Text(
                        action.confirmLabel,
                        color = if (action.destructive) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    )
                }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancelar") } },
        )
    }
}

private fun actionLabel(action: Action): String = when (action) {
    Action.MakeDefault -> "Definir como região padrão"
    Action.SetHome -> "Definir como região principal"
    Action.AddChild -> "Adicionar região subordinada"
    Action.AllowFlood -> "Permitir Flood"
    Action.DenyFlood -> "Bloquear Flood"
    Action.Remove -> "Remover"
}

/** Relay all · only nearby (N hops) · refuse — one control for two firmware settings. */
@Composable
private fun UntaggedChoices(
    current: Untagged?,
    currentHops: Int?,
    chosen: Untagged?,
    hops: Int,
    limitSupported: Boolean,
    enabled: Boolean,
    onChoose: (Untagged) -> Unit,
    onHops: (Int) -> Unit,
) {
    val options = buildList {
        add(Untagged.RelayAll)
        if (limitSupported) add(Untagged.Nearby)
        add(Untagged.Refuse)
    }
    for (option in options) {
        Row(
            Modifier
                .fillMaxWidth()
                .selectable(
                    selected = chosen == option,
                    enabled = enabled,
                    role = Role.RadioButton,
                    onClick = { onChoose(option) },
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = chosen == option, onClick = null, enabled = enabled)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    when (option) {
                        Untagged.RelayAll -> "Relay all"
                        Untagged.Nearby -> "Relay only nearby"
                        Untagged.Refuse -> "Refuse"
                    } + if (option == current) "  (now)" else "",
                )
                if (option == Untagged.Nearby && (chosen == option || current == option)) {
                    HintText(RegionAdmin.describeNearby(if (chosen == option) hops else currentHops ?: hops))
                }
            }
        }
        if (option == Untagged.Nearby && chosen == option && enabled) {
            Row(
                Modifier.padding(start = 40.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    enabled = hops > RegionAdmin.NEARBY_HOPS.first,
                    onClick = { onHops(hops - 1) },
                ) { Text("−") }
                Text("$hops hop${if (hops == 1) "" else "s"}")
                TextButton(
                    enabled = hops < RegionAdmin.NEARBY_HOPS.last,
                    onClick = { onHops(hops + 1) },
                ) { Text("+") }
            }
        }
    }
}

/** Name, plus a parent chosen from the tree rather than retyped. */
@Composable
private fun AddRegionDialog(
    choices: List<RegionAdmin.ParentChoice>,
    initialParent: String,
    onDismiss: () -> Unit,
    onAdd: (name: String, parent: String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var parent by remember { mutableStateOf(initialParent) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adicionar região") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome") },
                    singleLine = true,
                    keyboardOptions = VERBATIM_KEYBOARD,
                    isError = name.isNotBlank() && !Regions.isValid(name),
                    supportingText = { Text("Letras minúsculas, n?meros e hífens") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Text("Abaixo de", style = MaterialTheme.typography.titleSmall)
                for (choice in choices) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = parent == choice.name,
                                role = Role.RadioButton,
                                onClick = { parent = choice.name },
                            )
                            .padding(start = (16 * choice.depth).dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = parent == choice.name, onClick = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (choice.name == Regions.GLOBAL_SELECTOR) "Top level" else choice.name,
                            fontFamily = if (choice.name == Regions.GLOBAL_SELECTOR) {
                                null
                            } else {
                                FontFamily.Monospace
                            },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = Regions.isValid(name),
                onClick = { onAdd(name, parent) },
            ) { Text("Adicionar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** Region commands held back until the user confirms them. */
private data class PendingRegionAction(
    val title: String,
    val body: String,
    val confirmLabel: String,
    val destructive: Boolean,
    val commands: List<String>,
    val describe: String,
)
