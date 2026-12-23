package app.larder.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.lifecycle.Lifecycle
import app.larder.Clip
import app.larder.DriveState
import app.larder.Failure
import app.larder.HomeState
import app.larder.JobState
import app.larder.Listing
import app.larder.Place
import app.larder.SearchState
import app.larder.Slice
import app.larder.StorageState
import app.larder.data.Category
import app.larder.data.Item
import app.larder.data.DriveAccount
import app.larder.data.DriveApi
import app.larder.data.DriveKeys
import app.larder.data.DriveRef
import app.larder.data.DriveSpace
import app.larder.data.Look
import app.larder.data.Release
import app.larder.data.Sort
import app.larder.data.SortBy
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
    private val home = HomeState(files, now - 1000, listOf(Volume("Internal storage", "/storage/emulated/0", 197_000_000_000, 256_000_000_000, true)), files.take(1), 12)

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
        draw("home") { HomeScreen(home, HomeActions(go = { went += it })) }
        rule.onNodeWithText("2 NEW FILES").assertExists()
        rule.onNodeWithText("Downloads").performClick()
        assertEquals(listOf<Place>(Place.InCategory(Category.Downloads)), went)
    }

    private val many = (1..20).map { file("old$it.txt", 1000L * it) }
    private fun arrive(state: MutableState<HomeState>, vararg names: String) {
        state.value = state.value.copy(recent = names.map { file(it, 0) } + state.value.recent!!); rule.waitForIdle()
    }

    @Test fun recentsShowTheNewestAfterSeveralArrive() {
        val state = mutableStateOf(home.copy(recent = many))
        draw("recents") { HomeScreen(state.value, HomeActions()) }
        arrive(state, "app.apk", "shot3.png", "shot2.png", "shot1.png")
        rule.onNodeWithText("app.apk").assertIsDisplayed()
    }

    @Test fun recentsStayPutWhileYouLookButNotOnceYouLeave() {
        val state = mutableStateOf(home.copy(recent = many))
        draw("recents") { HomeScreen(state.value, HomeActions()) }
        rule.onNodeWithTag("recents").performTouchInput { swipeLeft() }; rule.waitForIdle()
        rule.onNodeWithText("old1.txt").assertDoesNotExist()
        arrive(state, "a.png")
        rule.onNodeWithText("a.png").assertDoesNotExist() // still looking further along
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED).moveToState(Lifecycle.State.RESUMED); rule.waitForIdle()
        rule.onNodeWithText("a.png").assertDoesNotExist() // nothing newer came while away
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED).moveToState(Lifecycle.State.RESUMED)
        arrive(state, "app.apk")
        rule.onNodeWithText("app.apk").assertIsDisplayed()
    }

    @Test fun homeLight() = draw("home-light", "light") { HomeScreen(home, HomeActions()) }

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

    private val folder = Place.InFolder("/storage/emulated/0", "Internal storage")
    private val listing = Listing(folder, listOf(file("DCIM", 5000, dir = true), file("Download", 60, dir = true)) + files, sort = Sort(SortBy.Name, false))

    @Test fun folder() {
        val opened = mutableListOf<String>()
        draw("folder") { ListScreen(listing, emptySet(), object : ListActions { override fun open(item: Item) { opened += item.name } }) }
        rule.onNodeWithText("Download").performClick()
        assertEquals(listOf("Download"), opened)
    }

    @Test fun choosingAndDeleting() {
        val asked = mutableListOf<Boolean>()
        draw("choosing") { ListScreen(listing, files.take(2).map { it.path }.toSet(), object : ListActions { override fun delete(forever: Boolean) { asked += forever } }) }
        rule.onNodeWithText("2 SELECTED").assertExists()
        rule.onNodeWithText("Delete").performClick()
        assertEquals(0, asked.size) // it asks first
        rule.onNodeWithText("Move to bin").performClick()
        assertEquals(listOf(false), asked)
    }

    @Test fun grid() = draw("grid") { ListScreen(listing.copy(grid = true), setOf(files[0].path), object : ListActions {}) }

    @Test fun closedFolder() {
        draw("closed") { ListScreen(listing.copy(items = emptyList(), problem = "Android doesn't let any app look in this folder."), emptySet(), object : ListActions {}) }
        rule.onNodeWithText("Android doesn't let any app look in this folder.").assertExists()
    }

    private val two = DriveState(true, listOf(
        DriveAccount("", "someone@gmail.com", space = DriveSpace("someone@gmail.com", 9_000_000_000, 15_000_000_000)),
        DriveAccount("2", "someone.longer@workplace.example.co.uk", space = DriveSpace("", 41_000_000_000, null)),
    ))

    @Test fun twoGoogleAccounts() {
        val opened = mutableListOf<String?>()
        draw("home-accounts") { HomeScreen(home.copy(recent = emptyList(), drive = two), HomeActions(drive = { opened += it?.email })) }
        rule.onNodeWithText("someone.longer@workplace.example.co.uk").performScrollTo().performClick()
        assertEquals(listOf<String?>("someone.longer@workplace.example.co.uk"), opened)
    }

    @Test fun sharedDrives() {
        val went = mutableListOf<String>()
        val teams = listOf("Marketing", "Finance").map { Item("drive:2:$it", it, 0, 0, true, drive = DriveRef(it, DriveApi.FOLDER, null, null, "2", it, true)) }
        val state = two.with("2") { it.copy(teams = true) }
        draw("shared-drives") { ListScreen(Listing(Place.InDrive("2", DriveApi.TEAMS, "someone.longer@workplace.example.co.uk"), teams, sort = Sort(SortBy.Name, false)), emptySet(), object : ListActions { override fun switchDrive(id: String) { went += id } }, drive = state) }
        rule.onNodeWithText("Marketing").assertExists(); rule.onNodeWithText("years ago", substring = true).assertDoesNotExist(); rule.onNodeWithContentDescription("New folder").assertDoesNotExist()
        rule.onNodeWithText("Shared with me").performClick(); assertEquals(listOf(DriveApi.SHARED), went)
    }

    @Test fun deletingSharedFilesWarns() {
        val f = Item("drive:2:1", "plan.pdf", 9, 9, drive = DriveRef("1", "application/pdf", null, null, "2", null, true))
        draw("shared-delete") { ListScreen(Listing(Place.InDrive("2", "root", "Google Drive"), listOf(f)), setOf(f.path), object : ListActions {}, drive = two) }
        rule.onNodeWithText("Delete").performClick()
        rule.onNodeWithText("will lose it too", substring = true).assertExists()
    }

    @Test fun disconnectingOneAccount() {
        val off = mutableListOf<String>(); var added = 0
        val mixed = two.with("2") { it.copy(on = false, problem = "Sign in to Google Drive again") }
        draw("settings-accounts", "light") { Box { SettingsScreen(Look("#9FC1D6", "light", "square"), {}, false, {}, emptyList(), {}, mixed, {}, { added++ }, { off += it.id }, "0.1.2", null, false, true, {}, {}, {}, {}) } }
        rule.onNodeWithContentDescription("Disconnect someone@gmail.com").performScrollTo().performClick()
        rule.onNodeWithText("Add another account").performScrollTo().performClick()
        assertEquals(listOf(""), off); assertEquals(1, added)
    }

    @Test fun search() = draw("search") { ListScreen(Listing(Place.Search, files.take(2)), emptySet(), object : ListActions {}, SearchState("o", "2"), drive = two) }

    @Test fun storage() = draw("storage") {
        StorageScreen(StorageState(256_000_000_000, 197_000_000_000, listOf(Slice("Apps and Android", 120_000_000_000, null), Slice("Videos", 52_000_000_000, null), Slice("Images", 21_000_000_000, null), Slice("Recycle bin", 4_000_000_000, null))), {}, {})
    }

    @Test fun settings() {
        draw("settings") { SettingsScreen(Look("#9FC1D6", "dark", "square"), {}, false, {}, listOf("/storage/emulated/0/Pictures/Screenshots"), {}, two, {}, {}, {}, "0.1.2", null, false, true, {}, {}, {}, {}) }
    }

    @Test fun sevenTapsOnTheTitleOpenTheGraph() {
        val went = mutableListOf<Place>()
        draw("home") { HomeScreen(home, HomeActions(go = { went += it })) }
        repeat(6) { rule.onNodeWithText("LARDER").performTouchInput { click() }; rule.waitForIdle() }
        assertEquals(emptyList<Place>(), went)
        rule.onNodeWithText("LARDER").performTouchInput { click() }; rule.waitForIdle()
        assertEquals(listOf<Place>(Place.Graph), went)
    }

    /** With any other size the page and the view each wait for the other, and nothing shows. */
    @Test fun theGraphFillsItsSpace() {
        draw("graph") { GraphScreen {} }
        fun find(v: android.view.View): android.webkit.WebView? = v as? android.webkit.WebView ?: (v as? android.view.ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { find(g.getChildAt(it)) } }
        val web = find(rule.activity.window.decorView)!!
        assertEquals(android.view.ViewGroup.LayoutParams.MATCH_PARENT, web.layoutParams.height)
    }

    @Test fun progress() = draw("progress") {
        Column { Box(Modifier.weight(1f)) { HomeScreen(home, HomeActions()) }; PasteBar(Clip(files, true), folder, {}, {}); JobPanel(JobState(1, "Deleting", "Deleted", 1500, 612, "IMG_20261201_101500.jpg"), {}, {}) }
    }

    @Test fun failures() {
        var again = 0
        draw("failures") { JobPanel(JobState(1, "Deleting", "Deleted", 1500, 1500, finished = true, failures = listOf(Failure(files[0], "Android doesn't allow it here")), retry = { again++ }), {}, {}) }
        rule.onNodeWithText("The other 1499 went through.").assertExists()
        rule.onNodeWithText("Try again").performClick(); assertEquals(1, again)
    }

    @Test fun updateOnHome() {
        var got = 0
        draw("update") { HomeScreen(home.copy(update = Release(9, "0.1.9", "")), HomeActions(update = { got++ })) }
        rule.onNodeWithText("Larder 0.1.9 is out").assertExists(); rule.onNodeWithText("Download").performClick(); assertEquals(1, got)
    }

    @Test fun pastingGooglesFileFillsBothBoxes() {
        val saved = mutableListOf<DriveKeys>()
        draw("drive-setup") { DriveSetupScreen(null, DriveState(), { saved += it }, {}, {}, {}, {}) }
        rule.onNodeWithText("Client ID, or the whole file").performTextInput("""{"installed":{"client_id":"1-a.apps.googleusercontent.com","client_secret":"shh"}}""")
        rule.onNodeWithText("Save keys").performScrollTo().performClick()
        assertEquals(listOf(DriveKeys("1-a.apps.googleusercontent.com", "shh")), saved)
    }

    @Test fun driveSignIn() = draw("drive-signin") { DriveSetupScreen("1-a.apps.googleusercontent.com", DriveState(ready = true), {}, {}, {}, {}, {}) }
}
