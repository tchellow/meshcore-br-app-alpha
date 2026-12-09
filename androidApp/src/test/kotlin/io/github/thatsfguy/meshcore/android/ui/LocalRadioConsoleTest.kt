package io.github.thatsfguy.meshcore.android.ui.screens

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalRadioConsoleTest {
    @Test
    fun sensitiveCommandsAreMaskedAndTheirRepliesHidden() {
        for (command in listOf("set prv.key abc", "get ble.pin", "set ro.password abc", "get SECRET", "get wifi.pwd")) {
            assertTrue(localCliSensitive(command))
        }
        assertFalse(localCliSensitive("get radio"))
        assertFalse(localCliSensitive("ver"))
    }
}
