package io.github.thatsfguy.meshcore.presentation

/**
 * First-run setup (PARITY.md §1, `SetupScreen`), as a pure model so
 * Android and iOS show the same steps in the same words (2026-11-18).
 *
 * A checklist, not a wizard: each step says whether it is done and the
 * screen offers the one action that does it. Plenty of users arrive
 * with a radio someone else configured and should be able to skip
 * straight past.
 */
object SetupChecklist {

    /** [key] picks the step's action on each platform. */
    data class Step(val key: String, val number: Int, val title: String, val done: Boolean, val detail: String)

    const val CONNECT = "connect"
    const val NAME = "name"
    const val RADIO = "radio"
    const val GROUP = "group"
    const val PROTECTS = "protects"

    const val TITLE = "Configurar o MeshCore BR Alpha"
    const val INTRO = "Este aplicativo se comunica com um rádio MeshCore LoRa por Bluetooth ou USB. Sem um rádio, " +
        "there is nothing to send messages with — there is no internet fallback, by design."
    const val MODE_QUESTION = "Como voc? pretende usar o aplicativo?"
    const val MODE_SIMPLE = "Simples: conversas e canais do meu grupo"
    const val MODE_FULL = "Completo: n?s, mapa, repetidores e configurações do rádio"
    const val MODE_NOTE = "Voc? pode mudar essa op??oo a qualquer momento em Configura??oes. Nada ser? perdido."
    const val NEEDS_RADIO = "Conecte um rádio primeiro."

    /** A group's own channel — what "Entre no canal do seu grupo" waits for. */
    fun isGroupChannel(kind: io.github.thatsfguy.meshcore.protocol.ChannelKind): Boolean =
        kind == io.github.thatsfguy.meshcore.protocol.ChannelKind.Private

    fun finishLabel(connected: Boolean): String = if (connected) "Concluído" else "Pular por enquanto"

    fun steps(
        connected: Boolean,
        connectionLabel: String?,
        nodeName: String?,
        /** Names of the regional presets the radio's four values match. */
        matchingPresets: List<String>,
        simple: Boolean,
        /** Whether the radio holds a private (group) channel. */
        inAGroup: Boolean,
    ): List<Step> = buildList {
        add(Step(CONNECT, 1, "Conectar um rádio", connected,
            if (connected) "Conectado a ${connectionLabel?.takeIf { it.isNotBlank() } ?: "um rádio"}."
            else "Faça o pareamento por Bluetooth ou conecte um rádio por USB."))
        add(Step(NAME, 2, "Dê um nome a este nó", connected && !nodeName.isNullOrBlank(),
            "Your name is broadcast in every advert — the whole mesh sees it. " +
                "Pick something you're happy being known by out there."))
        add(Step(RADIO, 3, "Coincidir as configurações do rádio", connected && matchingPresets.isNotEmpty(),
            if (connected && matchingPresets.isNotEmpty()) "Currently on ${matchingPresets.joinToString(", ")}."
            else "Todos os n?s da malha devem usar a mesma frequ?ncia, largura de banda, fator de espalhamento " +
                "and coding rate. Mismatched, you'll see an empty app rather than an error."))
        if (simple) {
            add(Step(GROUP, 4, "Entre no canal do seu grupo", inAGroup,
                "Your group talks on its own channel. Scan the channel code someone in the group " +
                    "shows you, or tap the link they sent."))
        }
        add(Step(PROTECTS, if (simple) 5 else 4, "Saiba o que este aplicativo protege", false,
            "Direct messages are end-to-end encrypted. Channels are only obfuscated — AES-ECB " +
                "with a 2-byte MAC and a key that never changes — so treat a channel as a room " +
                "com a porta destrancada, não como uma sala selada."))
    }
}
