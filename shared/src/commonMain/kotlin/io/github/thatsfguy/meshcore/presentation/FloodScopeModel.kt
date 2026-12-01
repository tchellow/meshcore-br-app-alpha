package io.github.thatsfguy.meshcore.presentation

import io.github.thatsfguy.meshcore.protocol.RadioDefaultScope

/**
 * One line for the radio's saved default scope, or null while it has not
 * been read. See [RadioDefaultScope] for why the app has to show it: with
 * no scope set in the app, this is what the radio tags floods with.
 */
fun radioDefaultScopeLine(default: RadioDefaultScope): String? = when (default) {
    RadioDefaultScope.NotRead -> null
    RadioDefaultScope.Unsupported ->
        "Este rádio's firmware n?o informa um escopo padr?o salvo."
    RadioDefaultScope.None -> "O rádio não tem um escopo padrão salvo."
    is RadioDefaultScope.Set -> if (default.isPublicRegion) {
        "O escopo padr?o salvo no r?dio ? a regi?o ${default.name}."
    } else {
        "O escopo padr?o salvo no r?dio ? \"${default.name}\", mas a chave n?o corresponde ? regi?o. " +
            "name's public one — repeaters that only know the name won't match it."
    }
}
