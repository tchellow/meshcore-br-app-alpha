package io.github.thatsfguy.meshcore.android.ui.screens

import android.content.Context
import android.graphics.Point
import android.view.View
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TrafficRouteCameraTest {
    private lateinit var map: MapView

    @Before
    fun setUp() {
        map = MapView(ApplicationProvider.getApplicationContext<Context>())
        map.setUseDataConnection(false)
        configureTrafficMap(map)
    }

    @After
    fun tearDown() {
        map.onDetach()
    }

    private fun layout(width: Int, height: Int) {
        map.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
        )
        map.layout(0, 0, width, height)
    }

    @Test
    fun `fits all points after layout and disables world repetition`() {
        val points = listOf(GeoPoint(-23.55, -46.64), GeoPoint(-23.40, -46.45), GeoPoint(-23.48, -46.54))
        val camera = TrafficRouteCamera(map, points)
        camera.start()
        layout(400, 200)

        assertFalse(map.isHorizontalMapRepetitionEnabled)
        assertFalse(map.isVerticalMapRepetitionEnabled)
        assertTrue(map.zoomLevelDouble > 1.0)
        for (point in points) {
            val pixel = map.projection.toPixels(point, Point())
            assertTrue("x=${pixel.x}", pixel.x in 0..400)
            assertTrue("y=${pixel.y}", pixel.y in 0..200)
        }
        camera.stop()
    }

    @Test
    fun `coincident points use a local zoom and center even when already laid out`() {
        layout(400, 200)
        val point = GeoPoint(-23.55, -46.64)
        val camera = TrafficRouteCamera(map, listOf(point, point))
        camera.start()

        assertEquals(13.0, map.zoomLevelDouble, 0.001)
        assertEquals(point.latitude, map.mapCenter.latitude, 0.001)
        assertEquals(point.longitude, map.mapCenter.longitude, 0.001)
        camera.stop()
    }

    @Test
    fun `camera refits on size changes but not after disposal`() {
        val camera = TrafficRouteCamera(map, listOf(GeoPoint(-23.55, -46.64), GeoPoint(-23.40, -46.45)))
        camera.start()
        layout(400, 200)
        val initialZoom = map.zoomLevelDouble
        layout(400, 400)
        assertTrue(map.zoomLevelDouble > initialZoom)

        camera.stop()
        map.controller.setZoom(5.0)
        layout(400, 200)
        assertEquals(5.0, map.zoomLevelDouble, 0.001)
    }
}
