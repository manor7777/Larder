package app.larder.ui

import android.annotation.SuppressLint
import android.os.Build
import android.view.HapticFeedbackConstants
import android.webkit.WebView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.larder.DriveState
import app.larder.Place
import app.larder.R
import app.larder.StorageState
import app.larder.data.Files
import app.larder.data.Look

@Composable
private fun Page(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxSize().statusBarsPadding()) {
    PageHeader(title, leading = { SquareButton(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onClick = onBack) })
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp), content = content)
}

@Composable
private fun Group(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.padding(horizontal = Gutter).fillMaxWidth().panel(), content = content)

@Composable
private fun Rule() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

@Composable
fun StorageScreen(s: StorageState, go: (Place) -> Unit, back: () -> Unit) = Page("Manage storage", back) {
    val slices = s.slices
    if (slices == null) { Note("Adding it all up."); return@Page }
    Column(Modifier.padding(horizontal = Gutter, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("${Files.size(s.total - s.used)} free", style = MaterialTheme.typography.displaySmall)
        Text("${Files.size(s.used)} of ${Files.size(s.total)} used", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Heading("What's using it")
    Group {
        slices.forEachIndexed { i, x ->
            if (i > 0) Rule()
            Column(Modifier.then(if (x.place != null) Modifier.clickable { go(x.place) } else Modifier).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row { Text(x.label, Modifier.weight(1f)); Text(Files.size(x.bytes), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Meter(x.bytes.toFloat() / s.used.coerceAtLeast(1))
            }
        }
    }
    Heading("Free up space")
    Group {
        LineRow(Icons.Outlined.Scale, "Large files", "Over 100 MB") { go(Place.Large) }
        Rule()
        LineRow(Icons.Outlined.FileCopy, "Duplicates") { go(Place.Duplicates) }
        Rule()
        LineRow(Icons.Outlined.Delete, "Recycle bin") { go(Place.InBin) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    look: Look, setLook: (Look) -> Unit, hidden: Boolean, setHidden: (Boolean) -> Unit, quiet: List<String>, unquiet: (String) -> Unit,
    drive: DriveState, onDrive: () -> Unit, offDrive: () -> Unit, version: String, egg: () -> Unit, back: () -> Unit,
) = Page("Settings", back) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Heading("Accent")
    FlowRow(Modifier.padding(horizontal = Gutter), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AccentPresets.forEach { (name, hex) ->
            val c = Color(Palette(parseAccent(hex)!!.toArgb(), LocalPalette.current.dark).accent)
            val on = look.accent == hex
            Box(
                Modifier.size(44.dp).clip(MaterialTheme.shapes.small).background(c).border(if (on) 2.dp else 1.dp, if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small)
                    .selectable(on, role = Role.RadioButton) { setLook(look.copy(accent = hex)) }.semantics { contentDescription = name },
                contentAlignment = Alignment.Center,
            ) { if (on) Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.onPrimary) }
        }
        ChoiceChip(look.accent == "dynamic", { setLook(look.copy(accent = "dynamic")) }, "Wallpaper", Modifier.heightIn(min = 44.dp))
    }
    Heading("Theme")
    Row(Modifier.padding(horizontal = Gutter), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("system" to "System", "light" to "Light", "dark" to "Dark", "black" to "Black").forEach { (k, n) -> ChoiceChip(look.mode == k, { setLook(look.copy(mode = k)) }, n) }
    }
    Heading("Corners")
    Row(Modifier.padding(horizontal = Gutter), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(CORNERS_SQUARE to "Square", CORNERS_SOFT to "Soft").forEach { (k, n) -> ChoiceChip(look.corners == k, { setLook(look.copy(corners = k)) }, n) }
    }
    Heading("Files")
    Group {
        Row(Modifier.fillMaxWidth().toggleable(hidden, role = Role.Switch, onValueChange = setHidden).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Show hidden files in folders", Modifier.weight(1f)); Switch(hidden, null)
        }
    }
    if (quiet.isNotEmpty()) {
        Heading("Hidden from Recent files")
        Group {
            quiet.forEachIndexed { i, f ->
                if (i > 0) Rule()
                Row(Modifier.padding(start = 16.dp, end = 4.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(f.substringAfter("/emulated/0/"), Modifier.weight(1f)); TextButton({ unquiet(f) }) { Text("Show again") }
                }
            }
        }
    }
    Heading("Google Drive")
    Group {
        if (drive.on) {
            LineRow(Icons.Outlined.Cloud, drive.space?.email ?: "Connected", null, null)
            if (drive.problem != null) Text(drive.problem, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp), color = muted)
            Rule(); LineRow(Icons.Outlined.CloudOff, "Disconnect", onClick = offDrive)
        } else LineRow(Icons.Outlined.Cloud, "Connect", drive.problem, onDrive)
    }
    Heading("About")
    Group {
        val view = LocalView.current
        var taps by remember { mutableIntStateOf(0) }
        var last by remember { mutableLongStateOf(0L) }
        Row(
            Modifier.fillMaxWidth().tap {
                val t = System.currentTimeMillis()
                taps = if (t - last < 1500) taps + 1 else 1
                last = t
                if (taps == 7) { taps = 0; view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS); egg() }
            }.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Image(painterResource(R.drawable.ic_launcher_foreground), "Larder logo", Modifier.size(64.dp).clip(MaterialTheme.shapes.medium).background(Color(0xFF0D0F11)))
            Column { Text("Larder File Manager", style = MaterialTheme.typography.titleMedium); Text("Version $version", color = muted, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

/** Larder's own code as a map you can drag about. Everything it needs is inside the app, and the page can't reach the internet. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun GraphScreen(back: () -> Unit) = Column(Modifier.fillMaxSize().systemBarsPadding()) {
    PageHeader("Larder, inside", leading = { SquareButton(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onClick = back) })
    val c = MaterialTheme.colorScheme
    fun hex(x: Color) = "%06x".format(x.toArgb() and 0xFFFFFF)
    val look = "accent=${hex(c.primary)}&bg=${hex(c.background)}&panel=${hex(c.surfaceContainer)}&text=${hex(c.onSurface)}&muted=${hex(c.onSurfaceVariant)}&line=${hex(c.outlineVariant)}"
    AndroidView(
        { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.blockNetworkLoads = true
                setBackgroundColor(c.background.toArgb())
                loadUrl("file:///android_asset/graph/index.html#$look")
            }
        },
        Modifier.weight(1f).fillMaxWidth(), onRelease = { it.destroy() },
    )
}

@Composable
internal fun versionName(): String { val ctx = LocalContext.current; return remember { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "" } }
