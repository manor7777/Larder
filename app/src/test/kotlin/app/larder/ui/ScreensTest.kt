package app.larder.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.larder.HomeState
import app.larder.Listing
import app.larder.Place
import app.larder.data.Category
import app.larder.data.Item
import app.larder.data.Volume
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Draws each screen with made-up files, into app/build/screens. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
class ScreensTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val now = System.currentTimeMillis() / 1000
    private fun file(name: String, age: Long, size: Long = 2_400_000, dir: Boolean = false) = Item("/storage/emulated/0/$name", name, size, now - age, dir)
    private val files = listOf(
        file("holiday-list.pdf", 20), file("Voice note 14.m4a", 900), file("backup.zip", 4000), file("larder-0.1.1.apk", 9000), file("notes.txt", 90_000),
    )
    private val home = HomeState(files, now - 1000, listOf(Volume("Internal storage", "/storage/emulated/0", 197_000_000_000, 256_000_000_000, true)))

    private fun draw(name: String, mode: String = "dark", content: @Composable () -> Unit) {
        rule.setContent { LarderTheme(mode = mode) { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { content() } } }
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(Canvas(bmp)) }
        File("build/screens").apply { mkdirs() }.resolve("$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun home() {
        val went = mutableListOf<Place>()
        draw("home") { HomeScreen(home, { went += it }, {}) }
        rule.onNodeWithText("2 NEW FILES").assertExists()
        rule.onNodeWithText("Downloads").performClick()
        assertEquals(listOf<Place>(Place.InCategory(Category.Downloads)), went)
    }

    @Test fun homeLight() = draw("home-light", "light") { HomeScreen(home, {}, {}) }

    @Test fun plainTextIsReadableInEveryMode() {
        val seen = mutableListOf<Pair<Int, Int>>()
        rule.setContent {
            listOf("light", "dark", "black").forEach { m ->
                LarderTheme(mode = m) { seen += LocalContentColor.current.toArgb() to MaterialTheme.colorScheme.background.toArgb() }
            }
        }
        rule.runOnIdle { assertTrue(seen.size >= 3 && seen.all { (text, page) -> Palette.contrast(text, page) >= 4.5 }) }
    }

    @Test fun access() = draw("access") { AccessScreen {} }

    @Test fun folder() {
        val place = Place.InFolder("/storage/emulated/0", "Internal storage")
        val opened = mutableListOf<String>()
        draw("folder") { ListScreen(Listing(place, listOf(file("DCIM", 5000, dir = true), file("Download", 60, dir = true)) + files), {}, { opened += it.name }) }
        rule.onNodeWithText("Download").performClick()
        assertEquals(listOf("Download"), opened)
    }

    @Test fun closedFolder() {
        draw("closed") { ListScreen(Listing(Place.InFolder("/storage/emulated/0/Android/data", "data"), emptyList(), closed = true), {}, {}) }
        rule.onNodeWithText("Android doesn't let any app look in this folder.").assertExists()
    }
}
