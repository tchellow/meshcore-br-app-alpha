package io.github.thatsfguy.meshcore.presentation

import io.github.thatsfguy.meshcore.util.fixed
import io.github.thatsfguy.meshcore.engine.EngineState
import io.github.thatsfguy.meshcore.firmware.VersionOrder

/**
 * One row on the Settings hub. [route] is the sub-route appended to
 * `settings/`.
 *
 * [needsRadio] rows are the ones that read or write the connected
 * node. They stay visible and tappable when nothing is connected —
 * their subtitle says so, and the screen behind says so — because
 * hiding them would make the app look like it has fewer settings than
 * it does, and a user who cannot find the radio page cannot tell
 * whether the app has one.
 */
data class SettingsTile(
    val route: String,
    val title: String,
    val subtitle: String,
    val needsRadio: Boolean = false,
)

/** A titled run of tiles on the hub. */
data class SettingsGroup(
    val title: String,
    val tiles: List<SettingsTile>,
)

/**
 * The Settings information architecture.
 *
 * This replaced a single screen of eleven expandable sections, several
 * of which (App in particular) were a second mega-screen inside the
 * first: theme, storage-encryption status, map tiles, notifications
 * and their two sub-switches, the diagnostics log AND its viewer,
 * backup, blocking and retention, all under one chevron.
 *
 * That is the accretion LESSONS §13 describes — adding to an existing
 * screen is free, creating one feels like work, and it is the other
 * way round. Every group below is one screen; "a new one" was the
 * right answer to "where does this live?" about fifteen times.
 *
 * Subtitles here are the STATIC fallback. The hub replaces them with
 * live values where there is one worth showing — see
 * [connectionSubtitle] and friends, which is why those are pure
 * functions rather than inline string building.
 */
fun settingsGroups(): List<SettingsGroup> = listOf(
    SettingsGroup(
        "Conexão com o rádio",
        listOf(
            SettingsTile("connection", "Conexão", "Conectar, desconectar e rádios salvos"),
            SettingsTile("transports", "Meios de conexão", "Tipos de conexão que podem ser utilizados"),
            // Abaixo de Radio link rather than This node: someone hunting
            // for the Bluetooth PIN is thinking about how they connect,
            // not about the node's identity. Thin screen, but the
            // thinness is earned — it is a credential with a public
            // default and a consequence that needs room to state.
            SettingsTile("pin", "PIN do Bluetooth", "PIN de pareamento deste rádio", needsRadio = true),
        ),
    ),
    SettingsGroup(
        "Este rádio",
        listOf(
            SettingsTile("identity", "Identidade", "Nome, posição, anúncio e QR Code", needsRadio = true),
            SettingsTile("policies", "Políticas da rede Mesh", "Anúncios, acesso à telemetria e regiões", needsRadio = true),
            SettingsTile("autoadd", "Adicionar contatos automaticamente", "Quais anúncios serão adicionados como contatos", needsRadio = true),
            SettingsTile("customvars", "Variáveis personalizadas", "GPS e outras variáveis do firmware", needsRadio = true),
            SettingsTile("firmware", "Firmware", "Atualizar este rádio via Bluetooth", needsRadio = true),
        ),
    ),
    SettingsGroup(
        "Rádio e energia",
        listOf(
            SettingsTile("battery", "Bateria", "Tipo, tensão e estimativa de carga", needsRadio = true),
            SettingsTile("radio", "Rádio", "Frequência, largura de banda, espalhamento e potência", needsRadio = true),
            SettingsTile("clock", "Relógio", "Consultar e corrigir o relógio do rádio", needsRadio = true),
        ),
    ),
    SettingsGroup(
        "Mensagens",
        listOf(
            SettingsTile("channels", "Canais", "Grupos com chave compartilhada"),
            SettingsTile("blocking", "Remetentes bloqueados", "Mensagens de quem serão descartadas"),
        ),
    ),
    SettingsGroup(
        "Aplicativo",
        listOf(
            // Appearance, notifications, privacy and the diagnostics
            // switch are one screen, not four.
            //
            // The first cut gave each its own. On a 384dp phone that
            // produced pages like "Privacy and network": one toggle, two
            // lines of text, and 70% empty screen — a spoke holding less
            // than the tile that led to it. Splitting a mega-screen is
            // right; splitting past the content is just a different way
            // to make someone tap more.
            SettingsTile("app", "Aparência e notificações", "Tema, notificações, privacidade e registros"),
            SettingsTile("backup", "Backup", "Exportar ou restaurar a configuração"),
            SettingsTile("data", "Dados e armazenamento", "Por quanto tempo as mensagens são mantidas"),
            SettingsTile("about", "Sobre", "Versão, licenças e informações sobre o aplicativo"),
            SettingsTile("help", "Ajuda", "Site e comunidade MeshCore Brasil"),
            SettingsTile("crashlogs", "Crash Logs", "Registros locais de falhas e encerramentos inesperados"),
        ),
    ),
)

/** Every route the hub can reach — used to keep the NavHost honest. */
fun settingsRoutes(): List<String> = settingsGroups().flatMap { it.tiles }.map { it.route }

// ----------------------------------------------------------------------
// Live subtitles
//
// A tile that reports the current value is worth several taps: it
// answers the question without opening anything. Pure functions so the
// wording is testable, and so a wrong unit shows up in a test rather
// than on a screen (LESSONS §5 — the frequency label was wrong for
// months).
// ----------------------------------------------------------------------

fun connectionSubtitle(state: EngineState, label: String?): String = when (state) {
    EngineState.Ready -> "Conectado a ${label ?: "um rádio"}"
    EngineState.Handshaking -> "Negociando conexão com ${label ?: "um rádio"}…"
    EngineState.Connecting -> "Conectando…"
    EngineState.Detached -> "Desconectado"
}

fun transportsSubtitle(ble: Boolean, usb: Boolean, tcp: Boolean): String {
    val on = buildList {
        if (ble) add("Bluetooth")
        if (usb) add("USB")
        if (tcp) add("TCP")
    }
    return when {
        on.isEmpty() -> "Todos os meios de conexão estão desativados"
        // TCP is named last and named explicitly: it is the only one
        // that is plaintext, and the hub is the place a user scans for
        // "is anything unsafe switched on".
        tcp -> on.joinToString(", ") + " — TCP não é criptografado"
        else -> on.joinToString(", ")
    }
}

fun identitySubtitle(name: String?): String =
    if (name.isNullOrBlank()) "Nenhum nome de identificação configurado" else name

/**
 * Frequência in **kHz**, rendered as MHz.
 *
 * `freqKhz` is kHz because the reference client computes it
 * `freqMHz * 1000` — the field is named `freqHz` across the ecosystem
 * and that name cost this project every regional preset for months
 * (LESSONS §5). Dividing by 1000 here is the only correct reading.
 */
fun radioSubtitle(freqKhz: Long?, sf: Int?, txPowerDbm: Int?): String {
    if (freqKhz == null || freqKhz <= 0) return "Conecte-se a um rádio para consultar os parâmetros"
    val mhz = freqKhz / 1000.0
    return buildString {
        append(fixed(mhz, 3) + " MHz")
        if (sf != null && sf > 0) append(" · SF$sf")
        if (txPowerDbm != null && txPowerDbm > 0) append(" · ${txPowerDbm}dBm")
    }
}

/**
 * The Firmware row.
 *
 * It reports the version the radio is running, and says plainly when
 * este rádio cannot be updated over the air at all rather than leading
 * someone into a screen that ends in "not supported". Only nRF52 boards
 * on companion v1.15+ carry the DFU service, and [updateCapable] is the
 * honest answer to that: whether the service is actually there on the
 * link we have, not a guess from the board name.
 *
 * An available update is stated but never as an instruction. Firmware
 * on a repeater at the top of a mast is not something to nudge someone
 * into on a Tuesday.
 */
fun firmwareSubtitle(
    currentVersion: String?,
    latestVersion: String?,
    updateCapable: Boolean,
    connected: Boolean,
): String {
    if (!connected) return "Conecte-se a um rádio"
    val current = currentVersion?.takeIf { it.isNotBlank() }
    if (!updateCapable) {
        val prefix = current?.let { "$it · " } ?: ""
        return "${prefix}Este rádio não oferece atualização sem fio"
    }
    if (current == null) return "Este rádio não informa a versão do firmware"
    if (latestVersion != null && VersionOrder.isNewer(latestVersion, current)) {
        return "$current · versão $latestVersion disponível"
    }
    return if (latestVersion == null) current else "$current · atualizado"
}

fun channelsSubtitle(count: Int): String = when (count) {
    0 -> "Nenhum canal configurado"
    1 -> "1 canal"
    else -> "$count canais"
}

fun blockingSubtitle(count: Int): String = when (count) {
    0 -> "Ninguém bloqueado"
    1 -> "1 remetente bloqueado"
    else -> "$count remetentes bloqueados"
}

fun appearanceSubtitle(theme: String): String = when (theme) {
    "light" -> "Claro"
    "dark" -> "Escuro"
    else -> "Seguir o sistema"
}

/**
 * The one App row, summarising four sections.
 *
 * An unencrypted database still wins outright: it is the single fact
 * on this screen nobody should have to open a page to discover, and
 * folding privacy into a shared row must not bury it. Otherwise the
 * row reports the two things that change most — theme and whether
 * anything will interrupt you.
 */
fun appSubtitle(
    theme: String,
    notificationsEnabled: Boolean,
    storageEncrypted: Boolean,
): String {
    if (!storageEncrypted) return "⚠ O armazenamento de mensagens NÃO está criptografado"
    val alerts = if (notificationsEnabled) "notificações ativadas" else "notificações desativadas"
    return "${appearanceSubtitle(theme)} · $alerts"
}
