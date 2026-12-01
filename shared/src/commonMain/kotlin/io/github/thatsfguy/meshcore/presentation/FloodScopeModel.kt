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
        "O firmware deste rádio não informa um escopo padrão salvo."
    RadioDefaultScope.None -> "O rádio não tem um escopo padrão salvo."
    is RadioDefaultScope.Set -> if (default.isPublicRegion) {
        "O escopo padrão salvo no rádio é a região ${default.name}."
    } else {
        "O escopo padrão salvo no rádio é \"${default.name}\", mas a chave não é a da região pública " +
            "com esse nome — repetidores que só conhecem o nome não vão reconhecê-la."
    }
}
