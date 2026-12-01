package io.github.thatsfguy.meshcore.presentation

/**
 * What to tell the user after replacing a repeater's identity key.
 *
 * The sequence has four steps that can each half-succeed — the node
 * takes the key, the app writes the new identity locally, the reboot
 * goes out, the new identity answers — and the failure that matters is
 * not any one of them failing. It is the report claiming more than
 * happened: "rebooted" when nothing acknowledged the reboot (nothing
 * ever does — `IdentityKey.REBOOT_HAS_NO_ANSWER`), or "done" when the
 * n? continua usando a chave antiga.
 *
 * So the wording is a pure function of what is actually known, pinned by
 * tests, rather than assembled from string concatenation at the call
 * site. iOS inherits it.
 */
object RekeyFlow {

    /** How the attempt to sign in to the NEW identity ended. */
    enum class Probe {
        /** Not tried — the user did not ask for a reboot, or it failed. */
        NOT_ATTEMPTED,

        /** No saved password, so there was nothing to sign in with. */
        NO_PASSWORD,

        /** The new identity answered and granted a session. It rebooted. */
        CONFIRMED,

        /** Nothing answered. Expected while it is still booting. */
        SILENT,

        /** Something answered and refused the password. */
        REJECTED,
    }

    /**
     * Everything the app learned, and nothing it assumed.
     *
     * [mismatchedWith] is the public key this phone computed for the key
     * it sent, when the node reported a different one. That is not a
     * cosmetic disagreement — one of the two is not the node we think we
     * are talking to — so it outranks every other line.
     */
    data class Report(
        val newPublicKeyHex: String? = null,
        val refusal: String? = null,
        val mismatchedWith: String? = null,
        val adopted: Boolean = false,
        val rebootRequested: Boolean = false,
        val rebootSent: Boolean = false,
        val probe: Probe = Probe.NOT_ATTEMPTED,
    )

    /** True when the node took the key and nothing contradicted it. */
    fun succeeded(r: Report): Boolean =
        r.newPublicKeyHex != null && r.refusal == null && r.mismatchedWith == null

    /**
     * The report, as lines for the panel. First line first: a refusal or
     * a mismatch is the whole story and nothing else is worth saying
     * underneath it.
     */
    fun describe(r: Report): List<String> {
        r.refusal?.let { return listOf(it) }

        val key = r.newPublicKeyHex ?: return listOf(
            "Sem resposta. A alteração pode ou não ter sido aplicada — o nó mantém a chave antiga " +
                "até reiniciar, então não há nada que possa ser lido de volta para confirmar.",
        )

        r.mismatchedWith?.let { expected ->
            return listOf(
                "Pare. O nó informou $key, mas a chave enviada deveria ter gerado " +
                    "$expected. Quem respondeu não é o nó para o qual esta chave foi " +
                    "gerada, ou o comando foi alterado no caminho. Nada foi alterado " +
                    "neste aplicativo.",
            )
        }

        val lines = mutableListOf("O nó aceitou a chave. A nova identidade dele é $key.")

        if (r.adopted) {
            lines += "Adicionado aqui como um novo contato, com o nome do antigo, a marca " +
                "de favorito, o endereço Bluetooth e a senha salva — então não é preciso " +
                "esperar que ele anuncie."
        } else {
            lines += "A nova identidade NÃO pôde ser gravada na lista de contatos deste " +
                "rádio, então ela só vai aparecer quando o nó anunciar novamente."
        }

        when {
            !r.rebootRequested ->
                lines += "Não reiniciado, então o nó continua usando a chave antiga. Ele " +
                    "passa a usar a nova na próxima reinicialização."

            !r.rebootSent ->
                lines += "A reinicialização NÃO foi enviada — este rádio não a transmitiu. O " +
                    "nó continua usando a chave antiga."

            else -> lines += when (r.probe) {
                Probe.CONFIRMED ->
                    "Reiniciado: a nova identidade respondeu a um login, o que prova que ela " +
                        "está ativa e usando a nova chave."

                Probe.REJECTED ->
                    "Algo respondeu como a nova identidade e recusou a senha. " +
                        "O nó reiniciou; a senha não foi mantida, então entre " +
                        "novamente à mão."

                Probe.NO_PASSWORD ->
                    "Reinicialização enviada. Não há senha salva para este nó, então não foi " +
                        "possível verificar — entre no novo contato para confirmar."

                Probe.SILENT, Probe.NOT_ATTEMPTED ->
                    "Reinicialização enviada, ainda sem confirmação — nada respondeu como a nova " +
                        "identidade. Um nó demora para voltar, e uma reinicialização nunca é " +
                        "confirmada, então isso ainda não é uma falha. Entre no novo contato " +
                        "em um ou dois minutos."
            }
        }

        if (r.adopted) {
            lines += "O contato antigo foi mantido: até o nó reiniciar de fato, ele ainda " +
                "é o que está ativo. Apague-o quando a nova identidade estiver respondendo."
        }
        return lines
    }
}
