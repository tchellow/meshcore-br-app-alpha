package io.github.thatsfguy.meshcore.android.ui.screens

import io.github.thatsfguy.meshcore.protocol.CliCatalog
import io.github.thatsfguy.meshcore.protocol.CliCommand
import io.github.thatsfguy.meshcore.protocol.CliKind
import io.github.thatsfguy.meshcore.protocol.NodeRole

/** Android-only CLI entries for firmware commands not yet in the shared catalog. */
internal object AndroidCliHelpCatalog {

    const val RO_PASSWORD_ID = "ro.password"
    const val RO_PASSWORD_FIELD = "ro.password.new"

    private val infrastructureRoles = setOf(NodeRole.Repeater, NodeRole.Room, NodeRole.Sensor)
    private val mutatingGpsCommands = setOf(
        "gps on", "gps off", "gps period", "gps once", "gps sync", "gps setloc",
        "gps guard on", "gps guard off", "gps guard accept", "gps fence",
    )

    private val firmware19Commands = listOf(
        CliCommand(
            "advert.loc", CliKind.GetSet, "Advert location",
            "Firmware 1.9+: location policy for node adverts: none, share, or prefs.",
            infrastructureRoles, "Advert", argHint = "<none|share|prefs>",
        ),
        CliCommand(
            "gps", CliKind.Action, "GPS status",
            "Firmware 1.9+, when GPS is compiled: report GPS state, activity, last fix, and mode.",
            infrastructureRoles, "GPS",
        ),
        CliCommand(
            "gps on", CliKind.Action, "Turn GPS on",
            "Firmware 1.9+, when GPS is compiled: enable the GPS receiver.",
            infrastructureRoles, "GPS",
        ),
        CliCommand(
            "gps off", CliKind.Action, "Turn GPS off",
            "Firmware 1.9+, when GPS is compiled: disable the GPS receiver.",
            infrastructureRoles, "GPS",
        ),
        CliCommand(
            "gps period", CliKind.Action, "GPS acquisition period",
            "Firmware 1.9+, when GPS is compiled: read the period or append seconds to change it.",
            infrastructureRoles, "GPS",
        ),
        CliCommand(
            "gps once", CliKind.Action, "Acquire GPS fix",
            "Firmware 1.9+, when GPS is compiled: acquire a fix now; append -s to sync the clock too.",
            infrastructureRoles, "GPS",
        ),
        CliCommand(
            "gps fix", CliKind.Action, "Last GPS fix",
            "Firmware 1.9+, when GPS is compiled: show the current or most recent valid fix.",
            infrastructureRoles, "GPS",
        ),
        CliCommand(
            "gps sync", CliKind.Action, "Sync clock from GPS",
            "Firmware 1.9+, when GPS is compiled: set this node's clock from GPS time.",
            infrastructureRoles, "GPS",
        ),
        CliCommand(
            "gps fix_stats", CliKind.Action, "GPS fix statistics",
            "Firmware 1.9+, when GPS is compiled: show time-to-first-fix statistics.",
            infrastructureRoles, "GPS",
        ),
        CliCommand(
            "gps diag", CliKind.Action, "GPS diagnostics",
            "Firmware 1.9+, when GPS is compiled: show GPS diagnostic details.",
            infrastructureRoles, "GPS",
        ),
        CliCommand(
            "gps setloc", CliKind.Action, "Set position from GPS",
            "Firmware 1.9+, when GPS is compiled: save the current GPS position as this node's location.",
            infrastructureRoles, "GPS",
        ),
        CliCommand(
            "gps guard", CliKind.Action, "GPS guard status",
            "Firmware 1.9+, when GPS_GUARD is compiled: show GPS fix and clock plausibility status.",
            infrastructureRoles, "GPS",
        ),
        CliCommand(
            "gps guard on", CliKind.Action, "Enable GPS guard",
            "Firmware 1.9+, when GPS_GUARD is compiled: validate GPS fixes and time before accepting them.",
            infrastructureRoles, "GPS",
        ),
        CliCommand(
            "gps guard off", CliKind.Action, "Disable GPS guard",
            "Firmware 1.9+, when GPS_GUARD is compiled: accept GPS fixes and time without plausibility checks.",
            infrastructureRoles, "GPS",
        ),
        CliCommand(
            "gps guard accept", CliKind.Action, "Accept GPS clock alert",
            "Firmware 1.9+, when GPS_GUARD is compiled: apply the flagged GPS time to the node clock.",
            infrastructureRoles, "GPS",
        ),
        CliCommand(
            "gps fence", CliKind.Action, "GPS guard fence",
            "Firmware 1.9+, when GPS_GUARD is compiled: read the fence or append metres to change it.",
            infrastructureRoles, "GPS",
        ),
        CliCommand(
            "gps ref", CliKind.Action, "GPS reference position",
            "Firmware 1.9+, when GPS_GUARD is compiled: show the configured reference position.",
            infrastructureRoles, "GPS",
        ),
    )

    fun forRoleByCategory(role: NodeRole): Map<String, List<CliCommand>> {
        val commands = CliCatalog.forRole(role) + firmware19Commands.filter { role in it.roles }
        val grouped = LinkedHashMap<String, MutableList<CliCommand>>()
        for (command in commands) {
            grouped.getOrPut(command.category) { mutableListOf() }.add(command)
        }
        return grouped
    }

    fun supportsReadOnlyPassword(role: NodeRole): Boolean =
        role == NodeRole.Repeater || role == NodeRole.Sensor

    fun changesState(command: CliCommand): Boolean =
        command.changesState || command.id in mutatingGpsCommands

    fun readOnlyPasswordCommand(role: NodeRole, password: String?): String? {
        if (!supportsReadOnlyPassword(role)) return null
        val value = password?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return "set $RO_PASSWORD_ID $value"
    }
}
