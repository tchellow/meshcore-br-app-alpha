package io.github.thatsfguy.meshcore.presentation

/**
 * "Purge local data" (PARITY §1), worded once for both apps (2026-11-18).
 *
 * A purge removes this phone's copy only. The radio keeps its contact
 * list, channel slots and identity — and the wording must never imply
 * otherwise. Message history is the one thing that cannot be re-synced
 * afterwards, so the confirmation lists what goes and asks for a typed
 * word: "Are you sure?" is not consent when you can't see the list.
 */
object Purge {
    const val TITLE = "Apagar dados locais"
    const val HINT = "Apaga somente a cópia de todos os dados armazenados neste celular. O rádio NÃO é afetado: " +
        "a lista de contatos, os canais e a identidade permanecem no dispositivo."
    const val CONFIRM_WORD = "APAGAR"

    val DELETES = listOf(
        "Todas as mensagens, de todas as conversas",
        "A lista de contatos em cache e os nomes dos canais",
        "O histórico de rotas e a caixa de descoberta",
        "Apelidos, itens fixados, conversas silenciadas e nomes das regiões",
    )
    val KEEPS = listOf(
        "Nada que esteja no rádio — contatos, canais e identidade permanecem",
        "Mensagens que outras pessoas receberam de você",
    )
    const val NO_RECOVERY = "O histórico de mensagens não pode ser recuperado — o rádio não mantém uma cópia para sincronização."
    const val SECRETS_TOGGLE = "Apagar também as chaves e senhas armazenadas"

    fun secretsWarning(what: String): String =
        "$what também serão apagados. Os canais cujas chaves não tenham outra cópia ficarão inacessíveis."

    /** Whether the typed confirmation arms the Purge button. */
    fun armed(typed: String): Boolean = typed.trim().equals(CONFIRM_WORD, ignoreCase = true)

    /** What a purge removed, as facts. Null counts are stores this phone doesn't keep. */
    fun result(messages: Int, contacts: Int?, channels: Int?, alsoSecrets: Boolean): String = buildString {
        val parts = listOfNotNull("$messages mensagem(ns)", contacts?.let { "$it contato(s)" }, channels?.let { "$it canal(is)" })
        append("Dados apagados: ")
        append(parts.joinToString(", "))
        if (alsoSecrets) append(", incluindo todas as chaves e senhas armazenadas")
        append(". O rádio não foi afetado.")
    }
}
