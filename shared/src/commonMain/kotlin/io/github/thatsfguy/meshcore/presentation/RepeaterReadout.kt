package io.github.thatsfguy.meshcore.presentation

import io.github.thatsfguy.meshcore.engine.LoginOutcome
import io.github.thatsfguy.meshcore.protocol.Codes
import io.github.thatsfguy.meshcore.protocol.NodeRole
import io.github.thatsfguy.meshcore.protocol.RepeaterStatus
import io.github.thatsfguy.meshcore.protocol.StatusCodec
import io.github.thatsfguy.meshcore.util.fixed

/**
 * The pieces of repeater admin that are decisions rather than plumbing,
 * pure so iOS gets them tested: which role a contact type is, what a
 * login answer grants, how a sign-in failure reads, and the Status
 * screen as labelled rows (the same labels and units Android's
 * RepeaterStatusPanel shows).
 */
object RepeaterReadout {

    /**
     * [AdminSession.None] under a name Swift can reach unambiguously —
     * `.none` on a Kotlin enum collides with `Optional.none` there.
     */
    val signedOut: AdminSession get() = AdminSession.None

    data class Row(val label: String, val value: String)
    data class Group(val title: String, val rows: List<Row>)

    fun roleOf(advType: Int): NodeRole = when (advType) {
        Codes.ADV_TYPE_REPEATER -> NodeRole.Repeater
        Codes.ADV_TYPE_ROOM -> NodeRole.Room
        Codes.ADV_TYPE_SENSOR -> NodeRole.Sensor
        else -> NodeRole.Companion
    }

    /** What a login answer grants, or [AdminSession.None] when it granted nothing. */
    fun session(advType: Int, outcome: LoginOutcome): AdminSession =
        if (!outcome.accepted) {
            AdminSession.None
        } else {
            grantedSession(roleOf(advType), outcome.isAdmin, outcome.permissions, outcome.aclPermissions)
        }

    /**
     * Why sign-in did not work, in words. A refusal and silence look
     * alike on some firmware (CLAUDE.md, 2026-08-24), so "no answer"
     * must not claim the password was wrong.
     */
    fun failure(outcome: LoginOutcome): String? = when {
        outcome.accepted -> null
        outcome.answered -> "O nó recusou essa senha."
        else -> "O nó não respondeu. Pode estar fora de alcance ou ter recusado, " +
            "alguns firmwares não respondem quando a senha está incorreta."
    }

    fun status(s: RepeaterStatus): List<Group> = listOf(
        Group(
            "Status",
            listOf(
                Row("Bateria", BatteryLevel.label(s.batteryMillivolts)),
                Row("Tempo ligado", StatusCodec.formatUptime(s.uptimeSeconds)),
                Row("Tamanho da fila", s.queueLength.toString()),
                Row("Último RSSI / SNR", "${s.lastRssi} dBm / ${fixed(s.lastSnr, 1)} dB"),
                // dBm: an absolute power, like RSSI. SNR is the ratio.
                Row("Nível de ruído", "${s.noiseFloor} dBm"),
                Row("Utilização do canal", "${fixed(s.channelUtilizationPercent, 1)} %"),
            ),
        ),
        Group(
            "Packets",
            listOf(
                Row("Recebidos / enviados", "${s.packetsReceived} / ${s.packetsSent}"),
                Row("Flood enviado / recebido", "${s.floodTx} / ${s.floodRx}"),
                Row("Direto enviado / recebido", "${s.directTx} / ${s.directRx}"),
                Row("Duplicados (direto/flood)", "${s.directDuplicates} / ${s.floodDuplicates}"),
                Row("Tempo de transmissão / recepção", "${s.txAirSeconds}s / ${s.rxAirSeconds}s"),
                Row("Eventos de erro", s.errorEvents.toString()),
            ),
        ),
    )
}
