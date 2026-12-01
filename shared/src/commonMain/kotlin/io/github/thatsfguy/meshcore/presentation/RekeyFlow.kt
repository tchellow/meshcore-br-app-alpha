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
            "Sem resposta. The change may or may not have applied — a node keeps its old key " +
                "até que reinicie; por isso, não há como confirmar a alteração lendo os dados novamente.",
        )

        r.mismatchedWith?.let { expected ->
            return listOf(
                "Atenção: o nó informou $key, mas a chave enviada deveria gerar " +
                    "O resultado esperado era $expected. A resposta veio de outro nó ou a chave não corresponde " +
                    "à identidade esperada, ou o comando foi alterado no caminho. Nenhuma alteração " +
                    "foi feita neste aplicativo.",
            )
        }

        val lines = mutableListOf("O n? aceitou a chave. Sua nova identidade ? $key.")

        if (r.adopted) {
            lines += "Adicionada como novo contato, mantendo o nome antigo, " +
                "favourite mark, its Bluetooth address and its saved password — so it " +
                "? necess?rio aguardar que o nó seja detectado novamente."
        } else {
            lines += "The new identity could NOT be written to este rádio's contact " +
                "ela s? aparecer? quando o nó anunciar novamente."
        }

        when {
            !r.rebootRequested ->
                lines += "O n? não foi reiniciado e ainda está usando a chave antiga. A " +
                    "nova chave ser? aplicada na pr?xima reinicializa??oo."

            !r.rebootSent ->
                lines += "The reboot was NOT sent — este rádio would not transmit it. The " +
                    "n? continua usando a chave antiga."

            else -> lines += when (r.probe) {
                Probe.CONFIRMED ->
                    "Reiniciado: a nova identidade respondeu ao login, confirmando que está " +
                        "ativa e usando a nova chave."

                Probe.REJECTED ->
                    "A nova identidade respondeu, mas recusou a senha. " +
                        "O nó reiniciou; a senha não foi mantida. Entre " +
                        "novamente de forma manual."

                Probe.NO_PASSWORD ->
                    "Reinicialização enviada. Não há senha salva para este nó, portanto não foi possível " +
                        "not be checked — sign in to the new entry to confirm."

                Probe.SILENT, Probe.NOT_ATTEMPTED ->
                    "Reboot sent, and not yet confirmed — nothing answered as the new " +
                        "identidade. O nó pode demorar para voltar, e a reinicialização não " +
                        "gera confirmação, portanto isso ainda não significa falha. Entre " +
                        "na nova identificação dentro de um ou dois minutos."
            }
        }

        if (r.adopted) {
            lines += "A identificação antiga foi mantida: até que o nó reinicie de fato, ela " +
                "continua ativa. Remova-a quando a nova identidade responder."
        }
        return lines
    }
}
