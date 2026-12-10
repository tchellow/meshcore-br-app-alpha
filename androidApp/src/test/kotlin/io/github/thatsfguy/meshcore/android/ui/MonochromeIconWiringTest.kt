package io.github.thatsfguy.meshcore.android.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import androidx.test.core.app.ApplicationProvider
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MonochromeIconWiringTest {
    private val res = File("src/main/res")
    private val android = "http://schemas.android.com/apk/res/android"

    @Test
    fun notificationAndLauncherUseCenteredOfficialSilhouette() {
        val service = File("src/main/kotlin/io/github/thatsfguy/meshcore/android/service/MeshCoreService.kt").readText()
        assertEquals(3, Regex("""\.setSmallIcon\(R\.drawable\.ic_stat_message\)""").findAll(service).count())
        assertIcon("ic_stat_message", 20, 13, 24)
        assertIcon("ic_launcher_monochrome", 54, 35, 108)
        for (name in listOf("ic_launcher", "ic_launcher_round")) {
            assertTrue(File(res, "mipmap-anydpi-v26/$name.xml").readText().contains("@drawable/ic_launcher_monochrome"))
        }
        assertTrue(File(res, "values/strings.xml").readText().contains(">MeshCore Brasil</string>"))
    }

    @Test
    fun monochromePreservesOriginalAlphaAndUsesOnlyWhite() {
        val original = BitmapFactory.decodeFile(File(res, "drawable-nodpi/meshcore_brasil_logo.png").path)
        val mono = BitmapFactory.decodeFile(File(res, "drawable-nodpi/meshcore_brasil_logo_monochrome.png").path)
        assertEquals(original.width, mono.width)
        assertEquals(original.height, mono.height)
        var opaquePixels = 0
        for (y in 0 until original.height) for (x in 0 until original.width) {
            val source = original.getPixel(x, y)
            val pixel = mono.getPixel(x, y)
            assertEquals(source ushr 24, pixel ushr 24)
            if (pixel ushr 24 != 0) {
                assertEquals(0xFFFFFF, pixel and 0xFFFFFF)
                opaquePixels++
            }
        }
        assertTrue(opaquePixels > 0)
    }

    @Test
    fun iconsRenderCenteredInsideTheirSafeBounds() {
        assertRendered(24, 20, 13)
        assertRendered(108, 54, 35)
    }

    private fun assertRendered(canvasDp: Int, widthDp: Int, heightDp: Int) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val density = context.resources.displayMetrics.density
        val size = (canvasDp * density).roundToInt()
        val source = BitmapFactory.decodeFile(File(res, "drawable-nodpi/meshcore_brasil_logo_monochrome.png").path)
        val bitmap = BitmapDrawable(context.resources, source).apply { gravity = Gravity.FILL }
        val drawable = LayerDrawable(arrayOf(bitmap)).apply {
            setLayerSize(0, (widthDp * density).roundToInt(), (heightDp * density).roundToInt())
            setLayerGravity(0, Gravity.CENTER)
        }
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(Canvas(output))
        var left = size
        var top = size
        var right = -1
        var bottom = -1
        for (y in 0 until size) for (x in 0 until size) {
            if (output.getPixel(x, y) ushr 24 != 0) {
                left = minOf(left, x)
                top = minOf(top, y)
                right = maxOf(right, x)
                bottom = maxOf(bottom, y)
            }
        }
        assertTrue("logo is visible", right >= left && bottom >= top)
        assertTrue("logo is centered horizontally", kotlin.math.abs(left + right - (size - 1)) <= density * 2)
        assertTrue("logo is centered vertically", kotlin.math.abs(top + bottom - (size - 1)) <= density * 2)
        assertTrue("logo stays inside horizontal bounds", left >= (canvasDp - widthDp) * density / 2 - 1 && right < size - (canvasDp - widthDp) * density / 2 + 1)
        assertTrue("logo stays inside vertical bounds", top >= (canvasDp - heightDp) * density / 2 - 1 && bottom < size - (canvasDp - heightDp) * density / 2 + 1)
        assertTrue("logo is not too small", right - left + 1 >= widthDp * density * 0.9f)
    }

    private fun assertIcon(name: String, width: Int, height: Int, canvas: Int) {
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val document = factory.newDocumentBuilder().parse(File(res, "drawable/$name.xml"))
        val item = document.getElementsByTagName("item").item(0) as org.w3c.dom.Element
        val bitmap = document.getElementsByTagName("bitmap").item(0) as org.w3c.dom.Element
        assertEquals("${width}dp", item.getAttributeNS(android, "width"))
        assertEquals("${height}dp", item.getAttributeNS(android, "height"))
        assertEquals("center", item.getAttributeNS(android, "gravity"))
        assertEquals("@drawable/meshcore_brasil_logo_monochrome", bitmap.getAttributeNS(android, "src"))
        assertEquals("fill", bitmap.getAttributeNS(android, "gravity"))
        assertTrue(width <= canvas && height <= canvas)
        assertTrue(kotlin.math.abs(width.toDouble() / height - 300.0 / 196.0) < 0.02)
    }
}
