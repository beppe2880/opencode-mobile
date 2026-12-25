package io.github.beppe2880.opencodemobile.core.ui.components

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.util.Base64

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProjectIconDecodingTest {

    private fun png(width: Int, height: Int): String {
        val out = ByteArrayOutputStream()
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }.compress(Bitmap.CompressFormat.PNG, 100, out)
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(out.toByteArray())
    }

    private fun svg(content: String) = decodeProjectIcon("data:image/svg+xml,<svg viewBox='0 0 10 10'>$content</svg>", 60)

    @Test
    fun `images are decoded at the size shown`() {
        val icon = decodeProjectIcon(png(500, 250), 60)!!
        assertEquals(60 to 30, icon.bitmap.width to icon.bitmap.height)
        assertEquals(false, icon.transparent)
        assertEquals(16, decodeProjectIcon(png(16, 16), 60)!!.bitmap.width)
    }

    @Test
    fun `an svg fills the icon with the colors of its style sheet`() {
        val icon = svg("<style>.a{fill:%2300ff00}</style><rect class='a' width='10' height='10'/>")!!
        assertEquals(Color.GREEN, icon.bitmap.asAndroidBitmap().getPixel(59, 59))
        val dot = svg("<circle cx='5' cy='5' r='2'/>")!!
        assertTrue(dot.transparent && dot.brightness < 0.01f)
    }

    @Test
    fun `damaged, huge and empty images give nothing`() {
        assertNull(decodeProjectIcon(png(MAX_ICON_SIDE + 1, 1), 60))
        assertNull(decodeProjectIcon("data:image/png;base64,iVBORw0KGgoAAAANSUhEUg==", 60))
        assertNull(decodeProjectIcon("data:image/x-icon;base64,AAABAAEAEBA=", 60))
        val whole = dataUrl(png(200, 200))!!.second
        assertTrue(isWholeImage(whole))
        assertNull(decodeProjectIcon("data:image/png;base64," + Base64.getEncoder().encodeToString(whole.copyOf(whole.size - 20)), 60))
        assertNull(svg(""))
        assertNull(svg("<path d='M0 0h10v10z' fill='none'/>"))
        assertNotNull(svg("<path d='M0 0h10v10z'/>"))
    }
}
