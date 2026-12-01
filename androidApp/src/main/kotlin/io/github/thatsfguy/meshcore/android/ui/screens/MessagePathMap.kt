package io.github.thatsfguy.meshcore.android.ui.screens

import android.graphics.Color as AndroidColor
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.animation.ValueAnimator
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.sin
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.github.thatsfguy.meshcore.android.storage.MessageEntity
import io.github.thatsfguy.meshcore.android.ui.MeshCoreViewModel
import io.github.thatsfguy.meshcore.engine.LastRxPacket
import io.github.thatsfguy.meshcore.protocol.Codes
import io.github.thatsfguy.meshcore.protocol.PathSketch
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

/**
 * The route a received message took, on a map.
 *
 * Sits above the ordered "Arrived via" list in the message info sheet —
 * the list is the authority on what the chain was, the map is the shape
 * of it. Where a node cannot be placed, the LIST still names it, so
 * nothing is lost by the map being unable to draw it.
 *
 * Three visual states, matching [PathSketch]:
 *
 *  - solid line, filled pin — the node advertised this position;
 *  - dotted line, hollow pin with `?` — we know which node it is but
 *    not where, so it is drawn approximately as a drawing aid;
 *  - dashed line, no pin at all — we could not identify the hop, and
 *    dashed is what this app's map already uses for "no route is being
 *    claimed here".
 *
 * The map is skipped entirely when nothing can be placed: an empty
 * grey rectangle communicates less than the sentence that replaces it.
 */
@Composable
fun MessagePathMap(vm: MeshCoreViewModel, m: MessageEntity, senderLabel: String) {
    val contacts by vm.dbContacts.collectAsState()
    val self by vm.selfInfo.collectAsState()
    val deviceInfo by vm.deviceInfo.collectAsState()

    val sketch = remember(m.id, contacts, self, deviceInfo) {
        vm.sketchArrival(m, senderLabel)
    }
    PathSketchMap(vm, sketch)
}

/**
 * A contact's stored outbound route, on the same map.
 *
 * The routing sheet's own view of the route it is editing. This used to
 * be a "Show route on map" button that set a flag the Map tab read: it
 * navigated nowhere, said nothing, and the banner it drew was painted
 * over by the MapView itself (see the clipToBounds note below — the same
 * defect, one screen up). Drawing it where the route is being edited
 * removes the round trip and the flag with it.
 */
@Composable
fun StoredRoutePathMap(
    vm: MeshCoreViewModel,
    keyHex: String,
    heading: String = "Rota no mapa",
) {
    val contacts by vm.dbContacts.collectAsState()
    val self by vm.selfInfo.collectAsState()
    val liveContacts by vm.liveContacts.collectAsState()

    val sketch = remember(keyHex, contacts, self, liveContacts) {
        vm.sketchStoredPath(keyHex)
    }
    PathSketchMap(vm, sketch, heading = heading)
}

/**
 * Mapa do caminho completo preservado no último pacote recebido pelo rádio.
 */
@Composable
fun LastReceivedPathMap(vm: MeshCoreViewModel, packet: LastRxPacket) {
    val contacts by vm.dbContacts.collectAsState()
    val self by vm.selfInfo.collectAsState()
    val sketch = remember(packet, contacts, self) {
        vm.sketchLastReceivedPath(packet)
    }

    if (sketch == null || sketch.isEmpty) {
        Text(
            "Não há pontos de rota suficientes para desenhar este pacote. " +
                "Os saltos sem identificação ou sem coordenadas não são inventados.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 8.dp),
        )
    } else {
        PathSketchMap(vm, sketch, heading = "Trajeto do último pacote", animationKey = packet)
    }
}

/**
 * The shared body: draw a [PathSketch.Sketch] on an osmdroid map.
 *
 * Skipped entirely when nothing can be placed — an empty grey rectangle
 * communicates less than the sentence that replaces it.
 */
@Composable
private fun PathSketchMap(
    vm: MeshCoreViewModel,
    sketch: PathSketch.Sketch?,
    // NOT `title`: inside the Marker { } builder below that name binds
    // to Marker.title, and the assignment silently retargets.
    heading: String = "Rota",
    animationKey: Any? = null,
) {
    if (sketch == null || sketch.isEmpty) return

    val context = LocalContext.current
    val tilesEnabled = vm.prefs.mapTilesEnabled
    val mapView = remember {
        // Without this the tiles never arrive — see OsmdroidSetup.
        OsmdroidSetup.apply(context)
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            setUseDataConnection(tilesEnabled)
            zoomController.setVisibility(
                org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER,
            )
        }
    }

    val renderState = remember(mapView) { PathMapRenderState() }

    Spacer(Modifier.height(12.dp))
    Text(heading, style = MaterialTheme.typography.titleSmall)
    Text(
        sketch.summary(),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(6.dp))
    // clipToBounds is load-bearing. A MapView draws its tiles AND its
    // overlays across the whole canvas it is given and does not clip
    // itself, so without this the route lines and pins paint straight
    // over the rows above and below — and a pinch-zoom sends them all
    // over the sheet.
    Box(
        Modifier
            .fillMaxWidth()
            .height(200.dp)
            .clip(RoundedCornerShape(10.dp))
            .clipToBounds(),
    ) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxWidth().height(200.dp),
            update = { map ->
                val newPacket = animationKey != null &&
                    animationKey != renderState.animationKey
                val needsRebuild = sketch != renderState.sketch ||
                    newPacket ||
                    tilesEnabled != renderState.tilesEnabled

                map.setUseDataConnection(tilesEnabled)

                if (needsRebuild) {
                    renderState.animator?.cancel()
                    renderState.animator = null
                    map.overlays.removeAll { it is Marker || it is Polyline }

                    val animate = newPacket
                    val lines = mutableListOf<Polyline>()
                    val segments = sketch.segments

                    for (segment in segments) {
                        val from = GeoPoint(segment.from.latitude, segment.from.longitude)
                        val to = GeoPoint(segment.to.latitude, segment.to.longitude)

                        val line = Polyline(map).apply {
                            setPoints(if (animate) listOf(from, from) else listOf(from, to))
                            outlinePaint.strokeWidth = 7f
                            outlinePaint.color = when (segment.style) {
                                PathSketch.Style.Solid ->
                                    AndroidColor.argb(220, 0x4F, 0xC3, 0xF7)
                                else ->
                                    AndroidColor.argb(140, 0x4F, 0xC3, 0xF7)
                            }
                            outlinePaint.style = Paint.Style.STROKE
                            outlinePaint.pathEffect = when (segment.style) {
                                PathSketch.Style.Solid -> null
                                PathSketch.Style.Dotted ->
                                    DashPathEffect(floatArrayOf(3f, 9f), 0f)
                                PathSketch.Style.Dashed ->
                                    DashPathEffect(floatArrayOf(18f, 12f), 0f)
                            }
                        }
                        lines.add(line)
                        map.overlays.add(line)
                    }

                    // O último hop colocado antes do rádio local é o repetidor
                    // mais próximo do receptor que pode ser destacado.
                    val lastHopIndex = if (sketch.nodes.size > 2) {
                        (1 until sketch.nodes.lastIndex)
                            .lastOrNull { sketch.nodes[it].point != null }
                    } else {
                        null
                    }

                    var pulseMarker: Marker? = null

                    for ((index, node) in sketch.nodes.withIndex()) {
                        val point = node.point ?: continue
                        val marker = Marker(map).apply {
                            position = GeoPoint(point.latitude, point.longitude)
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                            title = when (node.certainty) {
                                PathSketch.Certainty.Inferred ->
                                    "${node.label} — posição aproximada (GPS desconhecido)"
                                else -> node.label
                            }
                            icon = PathPins.forNode(
                                context,
                                inferred = node.certainty == PathSketch.Certainty.Inferred,
                                isEndpoint = node.isEndpoint,
                                isRepeater = node.nodeType == Codes.ADV_TYPE_REPEATER,
                            )
                        }
                        if (animate && index == lastHopIndex) {
                            pulseMarker = marker
                        }
                        map.overlays.add(marker)
                    }

                    // Enquadra a rota apenas na primeira exibição.
                    // Pacotes seguintes não interrompem o movimento manual do mapa.
                    if (!renderState.hasCamera) {
                        val points = sketch.nodes.mapNotNull { it.point }
                            .map { GeoPoint(it.latitude, it.longitude) }

                        if (points.size == 1) {
                            map.controller.setZoom(13.0)
                            map.controller.setCenter(points.first())
                            renderState.hasCamera = true
                        } else if (points.size > 1) {
                            val box = org.osmdroid.util.BoundingBox.fromGeoPointsSafe(points)
                            renderState.hasCamera = true
                            map.post {
                                runCatching { map.zoomToBoundingBox(box, false, 96) }
                                if (map.zoomLevelDouble > MAX_ROUTE_ZOOM) {
                                    map.controller.setZoom(MAX_ROUTE_ZOOM)
                                }
                            }
                        }
                    }

                    renderState.sketch = sketch
                    renderState.animationKey = animationKey
                    renderState.tilesEnabled = tilesEnabled

                    if (animate) {
                        // Desenha os segmentos em sequência, do remetente ao receptor.
                        val animator = ValueAnimator.ofFloat(0f, segments.size.toFloat()).apply {
                            duration = maxOf(900L, segments.size * 420L)
                            interpolator = LinearInterpolator()

                            addUpdateListener { value ->
                                val progress = value.animatedValue as Float

                                lines.forEachIndexed { index, line ->
                                    val fraction = (progress - index).coerceIn(0f, 1f)
                                    val segment = segments[index]
                                    val from = segment.from
                                    val to = segment.to

                                    val current = GeoPoint(
                                        from.latitude + (to.latitude - from.latitude) * fraction,
                                        from.longitude + (to.longitude - from.longitude) * fraction,
                                    )
                                    line.setPoints(
                                        listOf(
                                            GeoPoint(from.latitude, from.longitude),
                                            current,
                                        ),
                                    )
                                }

                                pulseMarker?.icon?.alpha = if (value.animatedFraction < 1f) {
                                    val wave = 0.5 + 0.5 * sin(value.animatedFraction * PI * 6.0)
                                    (120 + 135 * wave).toInt()
                                } else {
                                    255
                                }

                                map.invalidate()
                            }
                        }

                        renderState.animator = animator
                        animator.start()
                    }

                    map.invalidate()
                }
            },
        )
    }
    if (sketch.inferred > 0 || sketch.unplaced > 0) {
        Spacer(Modifier.height(4.dp))
        Text(
            PathSketch.LEGEND,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}


/** Estado de renderização preservado entre atualizações do Compose. */
private class PathMapRenderState {
    var sketch: PathSketch.Sketch? = null
    var animationKey: Any? = null
    var tilesEnabled: Boolean? = null
    var hasCamera: Boolean = false
    var animator: ValueAnimator? = null
}

/** MAPNIK's deepest usable level; past it the map is a blank grid. */
private const val MAX_ROUTE_ZOOM = 17.0
