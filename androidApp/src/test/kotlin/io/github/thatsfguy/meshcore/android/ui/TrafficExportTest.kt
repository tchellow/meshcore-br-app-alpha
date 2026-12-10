package io.github.thatsfguy.meshcore.android.ui.screens

import android.content.Intent
import android.net.Uri
import io.github.thatsfguy.meshcore.engine.LastRxPacket
import io.github.thatsfguy.meshcore.engine.RxChannelMessageRef
import io.github.thatsfguy.meshcore.engine.RxPacketRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TrafficExportTest {
    @Test
    fun `exports only metadata and represents undecodable values honestly`() {
        val record = RxPacketRecord(
            7, LastRxPacket(5, 1, 2, "aabb", "aabbcc", 1, Double.NaN, -100, 123, 20, false),
            RxChannelMessageRef("SECRET_RADIO_KEY", 1, "SECRET_CONTENT_KEY"),
        )
        val csv = trafficExport(listOf(record), TrafficExportFormat.CSV)
        assertEquals(
            "sequence,received_at_ms,size_bytes,decoded,payload_type,route_type,path_count,snr_db,rssi_dbm\n" +
                "7,123,20,false,,,,,-100\n", csv,
        )
        val json = trafficExport(listOf(record), TrafficExportFormat.JSON)
        assertEquals(
            "[\n  {\"sequence\": 7, \"received_at_ms\": 123, \"size_bytes\": 20, \"decoded\": false, " +
                "\"payload_type\": null, \"route_type\": null, \"path_count\": null, \"snr_db\": null, \"rssi_dbm\": -100}\n]\n",
            json,
        )
        for (export in listOf(csv, json)) {
            assertFalse(export.contains("SECRET"))
            assertFalse(export.contains("aabb"))
            assertFalse(export.contains("NaN"))
        }
    }

    @Test
    fun `decoded readings are exported with their real values`() {
        val record = RxPacketRecord(1, LastRxPacket(5, 1, 0, null, "", 1, -3.25, -113, 42, 17))
        val csv = trafficExport(listOf(record), TrafficExportFormat.CSV)
        assertEquals("1,42,17,true,5,1,0,-3.25,-113", csv.lines()[1])
        val unknownSize = record.copy(packet = record.packet.copy(packetSizeBytes = 0))
        assertTrue(trafficExport(listOf(unknownSize), TrafficExportFormat.JSON).contains("\"size_bytes\": null"))
        assertEquals("[\n\n]\n", trafficExport(emptyList(), TrafficExportFormat.JSON))
    }

    @Test
    @Suppress("DEPRECATION")
    fun `sharing sends a content uri with read access`() {
        val uri = Uri.parse("content://example.traffic-files/traffic/example.json")
        val chooser = trafficShareIntent(uri, TrafficExportFormat.JSON)
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        val send = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("application/json", send.type)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertEquals(uri, send.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
    }
}
