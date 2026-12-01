package io.github.thatsfguy.meshcore.presentation

import io.github.thatsfguy.meshcore.util.hexToBytesOrNull

/**
 * The channel datagram developer tool (Settings → Diagnostics), parsed and
 * worded once for both apps (2026-11-18). A datagram names an application
 * by its 16-bit data type, not a person — the firmware's
 * docs/number_allocations.md; FF00–FFFF needs no registration.
 */
object DatagramTool {
    const val TITLE = "Datagrama de canal (desenvolvedor)"
    const val SUMMARY = "Envia bytes brutos para um canal. Nenhum recurso deste aplicativo interpreta esses dados."
    const val HINT = "Um datagrama identifica um aplicativo por seu tipo de dados de 16 bits, não por uma pessoa — consulte a " +
        "documentação docs/number_allocations.md do firmware. O intervalo FF00-FFFF não exige registro e pode ser usado para testes. " +
        "Os datagramas recebidos aparecem no registro de diagnóstico com o tipo e o conteúdo em hexadecimal; " +
        "eles nunca são exibidos como texto, pois os bytes pertencem a outro aplicativo e são definidos por quem os enviou.\n\n" +
        "Altere o conteúdo a cada envio. Um datagrama não contém registro de data e hora; portanto, o mesmo tipo e conteúdo geram " +
        "um pacote idêntico, que a rede Mesh descarta por já ter sido recebido. O aplicativo ainda informa \"Enviado\" — " +
        "o rádio realmente transmitiu o pacote —, mas nenhum dispositivo o recebe." +
        "firmware's docs/number_allocations.md. FF00-FFFF needs no registration and is the range to test " +
        "with. Received datagrams appear in the diagnostics log with their type and payload in hex; they " +
        "are never shown as text, because the bytes belong to another application and are chosen by " +
        "whoever sent them.\n\nChange the payload every time. A datagram carries no timestamp, so the same " +
        "type and payload make an identical packet, and the mesh drops it as one it has already seen. It " +
        "still says \"Sent\" — the radio did transmit it — but nothing receives it."
    const val DEFAULT_TYPE = "FF00"
    const val BAD_PAYLOAD = "O conteúdo deve ter uma quantidade par de dígitos hexadecimais."
    const val REFUSED = "Envio recusado. Verifique se o canal existe, se o tipo não é 0000 e se o conteúdo tem de 1 a 163 bytes."

    class Request(val channel: Int, val dataType: Int, val payload: ByteArray)

    /** The send, or null with [problem] saying why not. */
    fun parse(channel: String, typeHex: String, payloadHex: String): Request? {
        val idx = channel.trim().toIntOrNull()?.takeIf { it in 0..255 } ?: return null
        val type = typeHex.trim().takeIf { it.length in 1..4 && it.all { c -> c.isHexDigit() } }?.toInt(16) ?: return null
        val bytes = hexToBytesOrNull(payloadHex.trim())?.takeIf { it.isNotEmpty() } ?: return null
        return Request(idx, type, bytes)
    }

    fun problem(channel: String, typeHex: String, payloadHex: String): String? = when {
        channel.trim().toIntOrNull()?.takeIf { it in 0..255 } == null -> "O canal deve ser informado pelo número do slot."
        typeHex.trim().let { it.isEmpty() || it.length > 4 || !it.all { c -> c.isHexDigit() } } -> "O tipo deve conter até 4 dígitos hexadecimais."
        hexToBytesOrNull(payloadHex.trim()).let { it == null || it.isEmpty() } -> BAD_PAYLOAD
        else -> null
    }

    fun result(ok: Boolean, request: Request): String =
        if (ok) "${request.payload.size} bytes enviados para o canal ${request.channel}." else REFUSED

    private fun Char.isHexDigit(): Boolean = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'
}
