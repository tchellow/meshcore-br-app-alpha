package io.github.thatsfguy.meshcore.android.ui.screens

import io.github.thatsfguy.meshcore.protocol.TelemetryReading
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ContactDetailsCardsTest {
    @Test
    fun coordinatesRequireMatchedGpsReadingsAndRejectUnsetValues() {
        fun reading(ch: Int, label: String, value: Double) = TelemetryReading(ch, 0x88, label, value, "°")
        val lat = reading(1, "Latitude", 42.96)
        val lon = reading(1, "Longitude", -85.66)
        assertEquals(ContactLocation(42.96, -85.66), telemetryLocation(listOf(lat, lon)))
        assertNull(telemetryLocation(listOf(lat, reading(2, "Longitude", -85.66))))
        assertNull(telemetryLocation(listOf(reading(1, "Latitude", 0.0), reading(1, "Longitude", 0.0))))
    }

    @Test
    fun directionIsFromTheLocalRadioTowardTheContact() {
        assertEquals("N", cardinalDirection(40.0, -85.0, 41.0, -85.0))
        assertEquals("L", cardinalDirection(40.0, -85.0, 40.0, -84.0))
        assertEquals("S", cardinalDirection(40.0, -85.0, 39.0, -85.0))
        assertEquals("O", cardinalDirection(40.0, -85.0, 40.0, -86.0))
    }
}
