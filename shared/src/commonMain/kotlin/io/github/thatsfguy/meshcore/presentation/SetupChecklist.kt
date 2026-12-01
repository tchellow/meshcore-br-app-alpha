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
        "não há como enviar mensagens — não existe alternativa pela internet, por decisão de projeto."
    const val MODE_QUESTION = "Como você pretende usar o aplicativo?"
    const val MODE_SIMPLE = "Simples: conversas e canais do meu grupo"
    const val MODE_FULL = "Completo: nós, mapa, repetidores e configurações do rádio"
    const val MODE_NOTE = "Você pode mudar essa opção a qualquer momento em Configurações. Nada será perdido."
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
            "Seu nome vai em todo anúncio — a malha inteira vê. " +
                "Escolha um nome com o qual você se sinta bem sendo conhecido."))
        add(Step(RADIO, 3, "Coincidir as configurações do rádio", connected && matchingPresets.isNotEmpty(),
            if (connected && matchingPresets.isNotEmpty()) "Atualmente em ${matchingPresets.joinToString(", ")}."
            else "Todos os nós da malha devem usar a mesma frequência, largura de banda, fator de espalhamento " +
                "e taxa de codificação. Se não coincidirem, você verá o app vazio em vez de um erro."))
        if (simple) {
            add(Step(GROUP, 4, "Entre no canal do seu grupo", inAGroup,
                "Seu grupo conversa num canal próprio. Leia o código do canal que alguém do grupo " +
                    "mostrar, ou toque no link que enviaram."))
        }
        add(Step(PROTECTS, if (simple) 5 else 4, "Saiba o que este aplicativo protege", false,
            "Mensagens diretas têm criptografia de ponta a ponta. Canais são apenas ofuscados — AES-ECB " +
                "com MAC de 2 bytes e uma chave que nunca muda — então trate um canal como uma sala " +
                "com a porta destrancada, não como uma sala selada."))
    }
}
