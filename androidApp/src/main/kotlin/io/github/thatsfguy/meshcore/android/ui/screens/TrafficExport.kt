package io.github.thatsfguy.meshcore.android.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import io.github.thatsfguy.meshcore.engine.RxPacketRecord
import java.io.File
import java.io.IOException

internal enum class TrafficExportFormat(val mime: String, val extension: String) {
    CSV("text/csv", ".csv"),
    JSON("application/json", ".json"),
}

private val exportFields = listOf(
    "sequence", "received_at_ms", "size_bytes", "decoded", "payload_type",
    "route_type", "path_count", "snr_db", "rssi_dbm",
)

internal fun trafficExport(records: List<RxPacketRecord>, format: TrafficExportFormat): String {
    val rows = records.map { record ->
        val packet = record.packet
        listOf(
            record.sequence.toString(),
            packet.receivedAtMillis.toString(),
            packet.packetSizeBytes.takeIf { it > 0 }?.toString(),
            packet.parsed.toString(),
            packet.payloadType.takeIf { packet.parsed }?.toString(),
            packet.routeType.takeIf { packet.parsed }?.toString(),
            packet.hopCount.takeIf { packet.parsed }?.toString(),
            packet.snr.takeIf { it.isFinite() }?.toString(),
            packet.rssi.toString(),
        )
    }
    return when (format) {
        TrafficExportFormat.CSV -> buildString {
            appendLine(exportFields.joinToString(","))
            rows.forEach { appendLine(it.joinToString(",") { value -> value ?: "" }) }
        }
        TrafficExportFormat.JSON -> rows.joinToString(prefix = "[\n", postfix = "\n]\n", separator = ",\n") { row ->
            exportFields.zip(row).joinToString(prefix = "  {", postfix = "}", separator = ", ") { (key, value) ->
                "\"$key\": ${value ?: "null"}"
            }
        }
    }
}

internal fun trafficShareIntent(uri: Uri, format: TrafficExportFormat): Intent {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = format.mime
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return Intent.createChooser(send, "Compartilhar pacotes RX")
}

internal fun shareTraffic(context: Context, records: List<RxPacketRecord>, format: TrafficExportFormat) {
    val dir = File(context.cacheDir, "traffic-exports")
    if (!dir.isDirectory && !dir.mkdirs()) throw IOException("Não foi possível criar o arquivo.")
    val file = File.createTempFile("trafego-rx-", format.extension, dir)
    file.writeText(trafficExport(records, format), Charsets.UTF_8)
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.traffic-files", file)
    val chooser = trafficShareIntent(uri, format)
    if (context !is android.app.Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(chooser)
    } catch (e: ActivityNotFoundException) {
        throw IOException("Nenhum aplicativo disponível para compartilhar.", e)
    }
}
