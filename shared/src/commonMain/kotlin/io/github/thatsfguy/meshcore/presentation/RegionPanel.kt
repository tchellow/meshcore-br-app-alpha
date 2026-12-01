package io.github.thatsfguy.meshcore.presentation

import io.github.thatsfguy.meshcore.protocol.Regions

/**
 * A repeater's Regions screen, for iOS (Phase 5, 2026-11-18): the
 * wording and command-building of Android's RepeaterRegionsPanel, behind
 * functions that never throw. `Regions`' builders throw on an invalid
 * name (they are the injection guard), and a Kotlin exception crossing
 * into Swift is a crash, not an error — so every builder call is caught
 * here and an unusable step is simply not offered.
 */
object RegionPanel {

    /** One write: the command, a confirmation when it is hard to undo, and what to say after. */
    data class Step(val command: String, val confirmTitle: String?, val confirmText: String?, val done: String)

    fun label(action: RegionAdmin.Action): String = when (action) {
        RegionAdmin.Action.MakeDefault -> "Definir como região padr?o"
        RegionAdmin.Action.SetHome -> "Definir como região inicial"
        RegionAdmin.Action.AddChild -> "Adicionar uma região subordinada"
        RegionAdmin.Action.AllowFlood -> "Permitir inunda??oo"
        RegionAdmin.Action.DenyFlood -> "Bloquear inunda??oo"
        RegionAdmin.Action.Remove -> "Remover"
    }

    /** The step for [action] on region [name]; null for AddChild (its own dialog) or a name a command can't carry. */
    fun step(action: RegionAdmin.Action, name: String): Step? = runCatching {
        when (action) {
            RegionAdmin.Action.MakeDefault -> Step(Regions.setDefault(name), null, null, "#$name é a região padrão")
            RegionAdmin.Action.SetHome -> Step(Regions.setHome(name), null, null, "#$name é a região principal")
            RegionAdmin.Action.AllowFlood -> Step(Regions.allowFlood(name), null, null, "Flood permitido para #$name")
            RegionAdmin.Action.DenyFlood -> Step(
                Regions.denyFlood(name),
                "Bloquear o tr?fego Flood da regi?o $name?",
                "This repeater will stop relaying flood traffic tagged #$name. Nothing becomes unreadable — it just stops being carried by this node.",
                "Flood bloqueado para #$name",
            )
            RegionAdmin.Action.Remove -> Step(
                Regions.remove(name),
                "Remover $name?",
                "Remove a regi?o deste repetidor, que deixar? de retransmitir o tr?fego marcado com ela.",
                "Região #$name removida",
            )
            RegionAdmin.Action.AddChild -> null
        }
    }.getOrNull()

    /** Add [name] under [parent] (`*` = top level); null when the name is not a region name. */
    fun add(name: String, parent: String): Step? = runCatching {
        Step(Regions.put(name, parent), null, null, "Região #${Regions.canonical(name)} adicionada")
    }.getOrNull()

    fun clearDefault(): Step = Step(
        Regions.setDefault(null),
        "Limpar a regi?o padr?o?",
        "Os an?ncios e as respostas deste repetidor deixar?o de informar uma regi?o.",
        "Regi?o padr?o removida",
    )

    fun saveCommand(): String = Regions.save()
    fun treeCommand(): String = Regions.tree()
    fun defaultCommand(): String = Regions.default()

    /** "Nível principal" for the global selector, else the name. */
    fun parentLabel(name: String): String = if (name == Regions.GLOBAL_SELECTOR) "Nível principal" else "#$name"

    fun defaultLine(asked: Boolean, defaultReply: String?): String {
        if (!asked) return "Ainda não consultado."
        val scope = Regions.parseDefaultScope(defaultReply)
        return when {
            scope == null -> "A resposta do nó não foi reconhecida — use o console."
            scope == Regions.GLOBAL_SELECTOR -> "Nenhuma — os anúncios e as respostas deste repetidor são enviados sem identificação de região."
            else -> "#$scope — toque em uma região abaixo para alterá-la."
        }
    }

    fun rowTags(entry: Regions.RegionEntry, defaultScope: String?): String = listOfNotNull(
        "padrão".takeIf { entry.name == defaultScope },
        "principal".takeIf { entry.home },
        if (entry.floodAllowed) "Flood permitido" else "Flood bloqueado",
    ).joinToString(" · ")

    /**
     * Null when [reply] means the write was taken; otherwise the sentence
     * saying it wasn't. One rule for every region write — silence, "Err"
     * and "??o" all stop (Android's panel checked "Err" only).
     */
    fun refusal(command: String, reply: String?): String? = when {
        reply == null -> "Nenhuma resposta ao comando `$command` — você está conectado e ao alcance?"
        RegionAdmin.treeStepRefused(reply) ->
            "`$command`: ${reply.trim()}" + if (reply.trim().startsWith("??o")) " (é necessário firmware 1.16 ou superior)" else ""
        else -> null
    }

    const val UNSAVED =
        "Não salvo: as alterações de região ficam na memória RAM até executar \"Salvar no nó\". Se o nó reiniciar antes disso, as alterações serão perdidas."
    const val NOT_A_TREE =
        "A resposta do nó não contém uma estrutura de regiões. Firmwares sem suporte a regiões respondem \"??o: region\"."
    const val EMPTY = "Nenhuma região definida."
    const val TRUNCATED =
        "A lista ocupou todo o espaço da resposta do nó, por isso algumas regiões não foram exibidas. O comando `region list allowed` no console mostra todos os nomes."
    const val NOT_ACTIONABLE = "Use apenas letras minúsculas, números e hífens — edite esse nome pelo console."
    const val HINT = "Define o que este repetidor retransmite por Flood — isso controla o roteamento, não o acesso. Uma região que o repetidor " +
        "não retransmite ainda pode ser recebida por qualquer pessoa ao alcance do rádio."

    // --- Untagged traffic (flood with no region) ---

    /** For Swift, which must not spell Kotlin enum entries. */
    fun isNearby(mode: RegionAdmin.Untagged?): Boolean = mode == RegionAdmin.Untagged.Nearby
    fun isRemove(action: RegionAdmin.Action): Boolean = action == RegionAdmin.Action.Remove
    fun isAddChild(action: RegionAdmin.Action): Boolean = action == RegionAdmin.Action.AddChild

    fun untaggedLabel(mode: RegionAdmin.Untagged): String = when (mode) {
        RegionAdmin.Untagged.RelayAll -> "Retransmitir tudo"
        RegionAdmin.Untagged.Nearby -> "Retransmitir apenas o tráfego próximo"
        RegionAdmin.Untagged.Refuse -> "Recusar"
    }

    /** The choices to offer: Nearby only where the firmware has the hop limit. */
    fun untaggedChoices(limitSupported: Boolean?): List<RegionAdmin.Untagged> =
        if (limitSupported == true) RegionAdmin.Untagged.entries.toList()
        else listOf(RegionAdmin.Untagged.RelayAll, RegionAdmin.Untagged.Refuse)

    /**
     * The commands to move to [target], as one step; null when nothing
     * needs sending or the input is out of range (the builder's throw is
     * caught here, never in Swift). Refusing is confirmed.
     */
    fun untaggedStep(
        target: RegionAdmin.Untagged,
        hops: Int,
        wildcardFloodAllowed: Boolean,
        hopLimit: Int?,
        limitSupported: Boolean,
    ): List<Step>? {
        val commands = runCatching {
            RegionAdmin.commandsFor(target, hops, wildcardFloodAllowed, hopLimit, limitSupported)
        }.getOrNull() ?: return null
        if (commands.isEmpty()) return null
        val refuse = target == RegionAdmin.Untagged.Refuse
        return commands.mapIndexed { i, c ->
            Step(
                c,
                if (refuse && i == 0) "Recusar tráfego sem região?" else null,
                if (refuse && i == 0) {
                    "Este repetidor deixará de retransmitir tráfego Flood sem região — inclusive o tráfego de rádios próximos " +
                        "que não estejam configurados para uma das regiões abaixo. O tráfego identificado com uma região permitida continuará sendo retransmitido."
                } else null,
                if (refuse) "Tráfego sem região recusado" else "Configuração de tráfego sem região atualizada",
            )
        }
    }

    const val UNTAGGED_HINT = "Tráfego sem identificação de região — usado por redes Mesh que não utilizam regiões."
    const val UNTAGGED_UNKNOWN =
        "O nó não respondeu à consulta do limite de saltos para tráfego sem região. Portanto, não é possível saber se ele retransmite todo esse tráfego ou apenas o tráfego próximo. Consulte novamente."
    const val UNTAGGED_NEEDS_116 = "A retransmissão apenas de tráfego próximo exige firmware de repetidor versão 1.16 ou superior."
}
