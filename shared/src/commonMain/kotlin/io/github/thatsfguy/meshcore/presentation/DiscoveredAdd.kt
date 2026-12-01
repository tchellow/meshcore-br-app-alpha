package io.github.thatsfguy.meshcore.presentation

import io.github.thatsfguy.meshcore.engine.MeshCoreEngine.AddOutcome

/**
 * What the New tab says after Add.
 *
 * Each failure gets its own wording. The old single message, "Import
 * failed (bad signature?)", was shown for every one of them, and it was
 * wrong every time: the signature was never the reason. A full radio
 * especially needs saying — the user can do something about it.
 */
object DiscoveredAdd {
    fun message(outcome: AddOutcome, name: String): String = when (outcome) {
        AddOutcome.Added -> "$name adicionado"
        AddOutcome.TableFull ->
            "A lista de contatos do rádio está cheia. Remova um nó para abrir espaço para $name."
        AddOutcome.Unverified ->
            "Não foi possível adicionar $name: o anúncio salvo não pôde ser validado. Aguarde para recebê-lo novamente."
        AddOutcome.Failed -> "Não foi possível adicionar $name: o rádio não respondeu."
    }
}
