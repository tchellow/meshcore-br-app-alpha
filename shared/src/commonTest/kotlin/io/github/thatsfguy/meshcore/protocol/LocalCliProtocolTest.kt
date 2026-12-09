package io.github.thatsfguy.meshcore.protocol

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class LocalCliProtocolTest {
    @Test
    fun frameAndReplyMatchFirmware() {
        assertContentEquals(byteArrayOf(66) + "get radio".encodeToByteArray(), Frames.runLocalCli("get radio"))
        assertEquals("OK", assertIs<DeviceEvent.LocalCliReply>(ResponseParser.parse(byteArrayOf(29, 79, 75))).text)
        assertEquals("", assertIs<DeviceEvent.LocalCliReply>(ResponseParser.parse(byteArrayOf(29))).text)
    }

    @Test
    fun invalidOrOversizedCommandsAreRejected() {
        for (command in listOf("", "v", "get\nradio", "get\u0000radio", "x".repeat(129), "é".repeat(65))) {
            assertFailsWith<IllegalArgumentException> { Frames.runLocalCli(command) }
        }
        assertEquals(129, Frames.runLocalCli("x".repeat(128)).size)
    }
}
