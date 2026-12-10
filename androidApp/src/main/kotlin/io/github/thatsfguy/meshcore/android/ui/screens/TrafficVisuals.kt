package io.github.thatsfguy.meshcore.android.ui.screens

import android.animation.ValueAnimator
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Point
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.thatsfguy.meshcore.engine.RxPacketRecord
import io.github.thatsfguy.meshcore.protocol.PathSketch
import kotlinx.coroutines.delay
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Overlay
import org.osmdroid.views.overlay.Polyline
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

private val SignalRssi = Color(0xFF1680D4)
private val SignalSnr = Color(0xFF198754)

@Composable
internal fun TrafficSignalChart(records: List<RxPacketRecord>, paused: Boolean = false) {
    val now by produceState(System.currentTimeMillis(), paused) {
        value = System.currentTimeMillis()
        while (!paused) {
            delay(1_000)
            value = System.currentTimeMillis()
        }
    }
    val samples = remember(records, now) { trafficSignalSamples(records, now) }
    val slots = remember(samples, now) { trafficSignalSlots(samples, now) }
    Text("Sinal recebido · últimos 60 s", style = MaterialTheme.typography.titleSmall)
    val rssiMin = samples.minOfOrNull { it.rssi.toDouble() }
    val rssiMax = samples.maxOfOrNull { it.rssi.toDouble() }
    val snrs = samples.mapNotNull { it.snr }
    val snrMin = snrs.minOrNull()
    val snrMax = snrs.maxOrNull()
    Text(
        "RSSI mín/máx: ${formatRange(rssiMin, rssiMax, "dBm")} · " +
            "SNR mín/máx: ${formatRange(snrMin, snrMax, "dB")}",
        style = MaterialTheme.typography.labelSmall,
    )
    val grid = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
    val background = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
    Canvas(
        Modifier.fillMaxWidth().height(130.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(background)
            .semantics { contentDescription = "Gráfico de RSSI e SNR para ${samples.size} pacotes recebidos nos últimos 60 segundos. Linha de base: sem sinal, sem pacote recebido." },
    ) {
        val padding = 8.dp.toPx()
        val width = (size.width - 2 * padding).coerceAtLeast(1f)
        val height = (size.height - 2 * padding).coerceAtLeast(1f)
        val baseline = padding + height
        val plotHeight = height * 0.78f
        for (i in 0..4) {
            val y = padding + plotHeight * i / 4
            drawLine(grid, Offset(padding, y), Offset(padding + width, y), strokeWidth = 1.dp.toPx())
        }
        val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))
        slots.forEachIndexed { index, slot ->
            if (slot.isEmpty()) {
                drawLine(
                    grid,
                    Offset(padding + width * index / 60f, baseline),
                    Offset(padding + width * (index + 1) / 60f, baseline),
                    strokeWidth = 2.dp.toPx(),
                )
            }
        }
        fun y(value: Double, low: Double, high: Double): Float {
            val margin = max((high - low) * 0.1, 1.0)
            return padding + plotHeight * (1f - ((value - (low - margin)) / (high - low + 2 * margin)).toFloat())
        }
        fun drawSeries(color: Color, low: Double, high: Double, value: (TrafficSignalSample) -> Double?) {
            var previous: Pair<TrafficSignalSample, Offset>? = null
            for ((index, slot) in slots.withIndex()) {
                for (sample in slot) {
                    val reading = value(sample)
                    if (reading == null) {
                        previous = null
                        continue
                    }
                    val x = padding + width * ((sample.timestampMillis - (now - TRAFFIC_SIGNAL_WINDOW_MS)).toFloat() / TRAFFIC_SIGNAL_WINDOW_MS)
                    val point = Offset(x, y(reading, low, high))
                    val prior = previous
                    if (prior != null && sample.timestampMillis - prior.first.timestampMillis <= 1_000L) {
                        drawLine(color, prior.second, point, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                    }
                    if (index == 0 || slots[index - 1].none { value(it) != null }) {
                        drawLine(color.copy(alpha = 0.55f), Offset(x, baseline), point, strokeWidth = 1.dp.toPx(), pathEffect = dash)
                    }
                    if (index == slots.lastIndex || slots[index + 1].none { value(it) != null }) {
                        drawLine(color.copy(alpha = 0.55f), point, Offset(x, baseline), strokeWidth = 1.dp.toPx(), pathEffect = dash)
                    }
                    drawCircle(color, radius = 3.dp.toPx(), center = point)
                    previous = sample to point
                }
            }
        }
        if (rssiMin != null && rssiMax != null) drawSeries(SignalRssi, rssiMin, rssiMax) { it.rssi.toDouble() }
        if (snrMin != null && snrMax != null) drawSeries(SignalSnr, snrMin, snrMax) { it.snr }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("−60 s", style = MaterialTheme.typography.labelSmall)
        Text("agora", style = MaterialTheme.typography.labelSmall)
    }
    Text(
        "● RSSI (azul) · ● SNR (verde). Escalas independentes; pontos são pacotes RX. " +
            "Base: sem sinal (nenhum pacote RX no segundo), não é 0 dBm nem 0 dB. " +
            "Traços ligando pontos à base não são medições.",
        style = MaterialTheme.typography.labelSmall,
    )
}

private fun formatRange(low: Double?, high: Double?, unit: String): String =
    if (low == null || high == null) "não medido"
    else String.format(Locale.US, "%.1f / %.1f %s", low, high, unit)

@Composable
internal fun TrafficRouteMap(sketch: PathSketch.Sketch?, tilesEnabled: Boolean) {
    Text("Trajeto recebido", style = MaterialTheme.typography.titleSmall)
    if (sketch == null || sketch.isEmpty) {
        Text(
            "Trajeto não disponível: o pacote não informa um caminho percorrido localizável.",
            style = MaterialTheme.typography.bodySmall,
        )
        return
    }
    Text(
        "${sketch.known} ponto(s) localizado(s); ${sketch.unplaced} sem posição ou identificação. " +
            "A origem não é identificada; nomes são correspondências de hash, não prova de identidade.",
        style = MaterialTheme.typography.bodySmall,
    )
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val map = remember {
        OsmdroidSetup.apply(context)
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            configureTrafficMap(this)
            zoomController.setVisibility(org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER)
        }
    }
    DisposableEffect(map) {
        onDispose { map.onDetach() }
    }
    DisposableEffect(map, tilesEnabled) {
        map.setUseDataConnection(tilesEnabled)
        onDispose { }
    }
    DisposableEffect(map, sketch, owner) {
        map.overlays.clear()
        for (segment in sketch.segments) {
            map.overlays.add(Polyline(map).apply {
                setPoints(listOf(GeoPoint(segment.from.latitude, segment.from.longitude), GeoPoint(segment.to.latitude, segment.to.longitude)))
                outlinePaint.color = AndroidColor.rgb(32, 132, 220)
                outlinePaint.strokeWidth = 6f
            })
        }
        val arrows = TrafficArrowOverlay(sketch.segments)
        map.overlays.add(arrows)
        for (node in sketch.nodes) {
            val point = node.point ?: continue
            map.overlays.add(Marker(map).apply {
                position = GeoPoint(point.latitude, point.longitude)
                title = node.label
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                icon = PathPins.forNode(context, inferred = false, isEndpoint = node.isEndpoint, isRepeater = node.nodeType == io.github.thatsfguy.meshcore.protocol.Codes.ADV_TYPE_REPEATER)
            })
        }
        val points = sketch.nodes.mapNotNull { it.point }.map { GeoPoint(it.latitude, it.longitude) }
        val camera = TrafficRouteCamera(map, points)
        camera.start()
        val animator = if (sketch.segments.isNotEmpty()) {
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 1800L
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener {
                    arrows.progress = it.animatedValue as Float
                    map.invalidate()
                }
            }
        } else null
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> { map.onResume(); animator?.start() }
                Lifecycle.Event.ON_PAUSE -> { animator?.cancel(); map.onPause() }
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            map.onResume()
            animator?.start()
        }
        map.invalidate()
        onDispose {
            camera.stop()
            owner.lifecycle.removeObserver(observer)
            animator?.cancel()
            map.onPause()
        }
    }
    Box(
        modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(10.dp)).clipToBounds(),
    ) {
        AndroidView(factory = { map }, modifier = Modifier.fillMaxWidth().height(200.dp))
    }
    Text(
        "Setas mostram apenas ligações entre pontos adjacentes conhecidos; lacunas não são conectadas.",
        style = MaterialTheme.typography.labelSmall,
    )
}

internal fun configureTrafficMap(map: MapView) {
    map.setHorizontalMapRepetitionEnabled(false)
    map.setVerticalMapRepetitionEnabled(false)
}

internal class TrafficRouteCamera(private val map: MapView, private val points: List<GeoPoint>) {
    private val listener = View.OnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
        if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) fit()
    }

    fun start() {
        map.addOnLayoutChangeListener(listener)
        fit()
    }

    fun stop() {
        map.removeOnLayoutChangeListener(listener)
    }

    private fun fit() {
        if (points.isEmpty() || map.width <= 0 || map.height <= 0) return
        if (points.all { it.latitude == points.first().latitude && it.longitude == points.first().longitude }) {
            map.controller.setZoom(13.0)
            map.controller.setCenter(points.first())
        } else {
            val padding = min(64, (min(map.width, map.height) - 1) / 4)
            map.zoomToBoundingBox(BoundingBox.fromGeoPointsSafe(points), false, padding, 17.0, null)
        }
    }
}

private class TrafficArrowOverlay(private val segments: List<PathSketch.Segment>) : Overlay() {
    var progress: Float = 0f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        strokeWidth = 4f
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    override fun draw(canvas: AndroidCanvas, mapView: MapView, shadow: Boolean) {
        if (shadow) return
        val projection = mapView.projection
        for (segment in segments) {
            val from = projection.toPixels(GeoPoint(segment.from.latitude, segment.from.longitude), Point())
            val to = projection.toPixels(GeoPoint(segment.to.latitude, segment.to.longitude), Point())
            val dx = (to.x - from.x).toFloat()
            val dy = (to.y - from.y).toFloat()
            val length = hypot(dx, dy)
            if (length < 1f) continue
            val ux = dx / length
            val uy = dy / length
            val fraction = 0.2f + 0.6f * progress
            val x = from.x + dx * fraction
            val y = from.y + dy * fraction
            val size = min(16f * mapView.resources.displayMetrics.density, length * 0.25f)
            canvas.drawLine(x, y, x - ux * size - uy * size * 0.55f, y - uy * size + ux * size * 0.55f, paint)
            canvas.drawLine(x, y, x - ux * size + uy * size * 0.55f, y - uy * size - ux * size * 0.55f, paint)
        }
    }
}
