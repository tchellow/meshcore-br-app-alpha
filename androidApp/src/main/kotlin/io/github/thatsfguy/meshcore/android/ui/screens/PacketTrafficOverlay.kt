package io.github.thatsfguy.meshcore.android.ui.screens

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Point
import android.graphics.Color
import android.os.SystemClock
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Overlay
import kotlin.math.hypot
import kotlin.math.sin

internal data class TrafficSegment(
    val from: GeoPoint,
    val to: GeoPoint,
)

internal data class TrafficPacketPath(
    val sequence: Long,
    val segments: List<TrafficSegment>,
)

/**
 * Camada visual de tráfego observado pelo rádio local.
 *
 * Não intercepta gestos e é desenhada abaixo dos marcadores.
 * Cada segmento representa somente dois saltos consecutivos
 * efetivamente localizados; lacunas nunca são conectadas.
 */
internal class PacketTrafficOverlay : Overlay() {

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(40, 220, 255)
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 8f
        alpha = 65
    }

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(80, 225, 255)
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 2.5f
        alpha = 125
    }

    private val particleGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(40, 220, 255)
        style = Paint.Style.FILL
        alpha = 100
    }

    private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private val pulsePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(40, 220, 255)
        style = Paint.Style.STROKE
        strokeWidth = 2f
        alpha = 150
    }

    private val pointA = Point()
    private val pointB = Point()
    private val starts = LinkedHashMap<Long, Double>()

    private var paths: List<TrafficPacketPath> = emptyList()
    private var accumulatedMs = 0.0
    private var clockBaseMs = SystemClock.elapsedRealtime().toDouble()
    private var playing = true
    private var speed = 1f

    private fun clockNow(): Double {
        val elapsed = SystemClock.elapsedRealtime().toDouble() - clockBaseMs
        return accumulatedMs + if (playing) elapsed * speed else 0.0
    }

    fun setPlayback(isPlaying: Boolean, newSpeed: Float) {
        val now = SystemClock.elapsedRealtime().toDouble()
        if (playing) {
            accumulatedMs += (now - clockBaseMs) * speed
        }
        clockBaseMs = now
        playing = isPlaying
        speed = newSpeed.coerceIn(0.5f, 3f)
    }

    fun updatePaths(newPaths: List<TrafficPacketPath>) {
        val now = clockNow()
        val incoming = newPaths.takeLast(12)
        val isInitial = starts.isEmpty()

        incoming.forEachIndexed { index, path ->
            if (!starts.containsKey(path.sequence)) {
                starts[path.sequence] = if (isInitial) {
                    now - (incoming.size - 1 - index) * 260.0
                } else {
                    now
                }
            }
        }

        val retained = incoming.mapTo(HashSet()) { it.sequence }
        starts.keys.retainAll(retained)
        paths = incoming
    }

    override fun draw(canvas: Canvas, mapView: MapView, shadow: Boolean) {
        if (shadow || paths.isEmpty()) return

        val now = clockNow()
        val projection = mapView.projection
        val durationMs = 2600.0

        for (path in paths) {
            val startedAt = starts[path.sequence] ?: continue
            val elapsed = now - startedAt
            if (elapsed < 0.0 || elapsed >= durationMs) continue

            val progress = elapsed / durationMs
            val segmentCount = path.segments.size
            if (segmentCount == 0) continue

            val localProgress = progress * segmentCount

            path.segments.forEachIndexed { index, segment ->
                projection.toPixels(segment.from, pointA)
                projection.toPixels(segment.to, pointB)

                val dx = (pointB.x - pointA.x).toFloat()
                val dy = (pointB.y - pointA.y).toFloat()
                val length = hypot(dx, dy)
                if (length < 1f) return@forEachIndexed

                canvas.drawLine(
                    pointA.x.toFloat(), pointA.y.toFloat(),
                    pointB.x.toFloat(), pointB.y.toFloat(),
                    glowPaint,
                )
                canvas.drawLine(
                    pointA.x.toFloat(), pointA.y.toFloat(),
                    pointB.x.toFloat(), pointB.y.toFloat(),
                    linePaint,
                )

                val segmentProgress = localProgress - index
                if (segmentProgress in 0.0..1.0) {
                    val x = pointA.x + dx * segmentProgress.toFloat()
                    val y = pointA.y + dy * segmentProgress.toFloat()
                    val pulse = (sin(elapsed / 120.0) + 1.0) * 0.5

                    canvas.drawCircle(x, y, 9f + 3f * pulse.toFloat(), particleGlowPaint)
                    canvas.drawCircle(x, y, 4f, particlePaint)

                    canvas.drawCircle(
                        pointA.x.toFloat(), pointA.y.toFloat(),
                        5f + 2f * pulse.toFloat(), pulsePaint,
                    )
                    canvas.drawCircle(
                        pointB.x.toFloat(), pointB.y.toFloat(),
                        5f + 2f * pulse.toFloat(), pulsePaint,
                    )
                }
            }
        }
    }
}
