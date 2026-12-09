package io.github.thatsfguy.meshcore.android.ui

import io.github.thatsfguy.meshcore.android.ui.screens.AndroidCliHelpCatalog
import io.github.thatsfguy.meshcore.protocol.NodeRole
import io.github.thatsfguy.meshcore.util.LogRedaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidCliHelpCatalogTest {

    @Test
    fun firmware19CommandsAreShownOnlyForSupportedCliRoles() {
        val repeater = AndroidCliHelpCatalog.forRoleByCategory(NodeRole.Repeater).values.flatten()
        val room = AndroidCliHelpCatalog.forRoleByCategory(NodeRole.Room).values.flatten()
        val sensor = AndroidCliHelpCatalog.forRoleByCategory(NodeRole.Sensor).values.flatten()
        val companion = AndroidCliHelpCatalog.forRoleByCategory(NodeRole.Companion).values.flatten()

        assertTrue(repeater.any { it.id == "advert.loc" })
        assertTrue(room.any { it.id == "advert.loc" })
        assertTrue(sensor.any { it.id == "advert.loc" })
        assertTrue(repeater.any { it.id == "gps once" })
        assertTrue(room.any { it.id == "gps once" })
        assertTrue(sensor.any { it.id == "gps once" })
        assertTrue(repeater.any { it.id == "gps guard" })
        assertTrue(sensor.any { it.id == "gps setloc" })
        assertFalse((repeater + room + sensor + companion).any { it.id == "ro.password" })
        assertFalse(
            companion.any { it.id in setOf("advert.loc", "gps once") },
        )
    }

    @Test
    fun advertLocationUsesFirmware19GetSetSyntax() {
        val command = AndroidCliHelpCatalog.forRoleByCategory(NodeRole.Repeater)
            .values.flatten().single { it.id == "advert.loc" }

        assertEquals("get advert.loc", command.getCommand())
        assertEquals("set advert.loc share", command.buildCommand("share"))
    }

    @Test
    fun readOnlyPasswordSettingIsWriteOnlyAndRoleGated() {
        assertTrue(AndroidCliHelpCatalog.supportsReadOnlyPassword(NodeRole.Repeater))
        assertTrue(AndroidCliHelpCatalog.supportsReadOnlyPassword(NodeRole.Sensor))
        assertFalse(AndroidCliHelpCatalog.supportsReadOnlyPassword(NodeRole.Room))
        val command = AndroidCliHelpCatalog.readOnlyPasswordCommand(NodeRole.Repeater, "  secret  ")
        assertEquals(
            "set ro.password secret",
            command,
        )
        assertEquals(
            "set ro.password secret",
            AndroidCliHelpCatalog.readOnlyPasswordCommand(NodeRole.Sensor, "secret"),
        )
        assertEquals(null, AndroidCliHelpCatalog.readOnlyPasswordCommand(NodeRole.Room, "secret"))
        assertEquals(null, AndroidCliHelpCatalog.readOnlyPasswordCommand(NodeRole.Repeater, "  "))
        assertFalse("secret" in LogRedaction.redact(command.orEmpty()))
    }

    @Test
    fun gpsMutationCommandsAreMarkedAsChangingNodeState() {
        val repeaterCommands = AndroidCliHelpCatalog.forRoleByCategory(NodeRole.Repeater)
            .values.flatten().associateBy { it.id }

        assertTrue(AndroidCliHelpCatalog.changesState(repeaterCommands.getValue("gps on")))
        assertTrue(AndroidCliHelpCatalog.changesState(repeaterCommands.getValue("gps off")))
        assertTrue(AndroidCliHelpCatalog.changesState(repeaterCommands.getValue("gps period")))
        assertTrue(AndroidCliHelpCatalog.changesState(repeaterCommands.getValue("gps once")))
        assertTrue(AndroidCliHelpCatalog.changesState(repeaterCommands.getValue("gps sync")))
        assertTrue(AndroidCliHelpCatalog.changesState(repeaterCommands.getValue("gps guard on")))
        assertTrue(AndroidCliHelpCatalog.changesState(repeaterCommands.getValue("gps fence")))
        assertFalse(AndroidCliHelpCatalog.changesState(repeaterCommands.getValue("gps fix")))
    }
}
