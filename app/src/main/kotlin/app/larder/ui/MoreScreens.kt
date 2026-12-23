package app.larder.ui

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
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
import app.larder.data.DriveAccount
import app.larder.data.DriveKeys
import app.larder.data.OpFailed
import app.larder.data.Release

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
    drive: DriveState, onDrive: (DriveAccount?) -> Unit, addDrive: () -> Unit, offDrive: (DriveAccount) -> Unit, version: String,
    update: Release?, checking: Boolean, autoUpdate: Boolean, setAutoUpdate: (Boolean) -> Unit, onCheck: () -> Unit, onUpdate: () -> Unit, back: () -> Unit,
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
        drive.accounts.forEach { a ->
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(a.email ?: "Google Drive", style = MaterialTheme.typography.bodyLarge)
                    if (a.problem != null || !a.on) Text(a.problem ?: "Not signed in", color = muted, style = MaterialTheme.typography.bodySmall)
                }
                if (!a.on) TextButton({ onDrive(a) }) { Text("Sign in") }
                TextButton({ offDrive(a) }, Modifier.semantics { contentDescription = "Disconnect ${a.email ?: "Google Drive"}" }) { Text("Disconnect") }
            }
            Rule()
        }
        if (drive.accounts.isEmpty()) LineRow(Icons.Outlined.Cloud, if (drive.ready) "Sign in" else "Set up", null) { onDrive(null) }
        else LineRow(Icons.Outlined.Add, "Add another account", null, addDrive)
    }
    Heading("Updates")
    Group {
        if (update != null) LineRow(Icons.Outlined.Download, "Download Larder ${update.version}", "In your browser", onUpdate)
        else LineRow(Icons.Outlined.Refresh, if (checking) "Checking" else "Check for updates", null, if (checking) null else onCheck)
        Rule()
        Row(Modifier.fillMaxWidth().toggleable(autoUpdate, role = Role.Switch, onValueChange = setAutoUpdate).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Check once a day", Modifier.weight(1f)); Switch(autoUpdate, null)
        }
    }
    Heading("About")
    Group {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Image(painterResource(R.drawable.ic_launcher_foreground), "Larder logo", Modifier.size(64.dp).clip(MaterialTheme.shapes.medium).background(Color(0xFF0D0F11)))
            Column { Text("Larder File Manager", style = MaterialTheme.typography.titleMedium); Text("Version $version", color = muted, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

/** Where your own Google keys go. */
@Composable
fun DriveSetupScreen(savedId: String?, drive: DriveState, save: (DriveKeys) -> Unit, signIn: () -> Unit, forget: () -> Unit, guide: () -> Unit, back: () -> Unit) = Page("Google Drive", back) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.padding(horizontal = Gutter, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (savedId != null) {
            Text(if (drive.accounts.isEmpty()) "Your keys are saved. Sign in to let Larder use your Drive." else "Choose the account you want when Google asks. It uses the keys you've already saved.", style = MaterialTheme.typography.titleMedium)
            Text(savedId, color = muted, style = MaterialTheme.typography.bodySmall)
            Text("Google opens in your browser and warns that it hasn't checked this app. That's expected, because the project is your own: choose Advanced, then Go to Larder.", color = muted)
            SolidButton(signIn) { Text("Sign in with Google") }
            LineButton(forget) { Text(if (drive.accounts.isEmpty()) "Remove these keys" else "Remove these keys and every account") }
        } else {
            Text("Larder uses your own Google project, so nobody else's use counts against you, or yours against them.", style = MaterialTheme.typography.titleMedium)
            Text("The guide shows how to make one. At the end Google offers a file to download: paste its contents here, or paste the ID and secret one at a time.", color = muted)
            LineButton(guide) { Text("Open the guide") }
            var id by remember { mutableStateOf("") }
            var secret by remember { mutableStateOf("") }
            var wrong by remember { mutableStateOf<String?>(null) }
            // The whole file can go in either box.
            fun take(text: String, plain: (String) -> Unit) = try {
                wrong = null
                val k = DriveKeys.fromFile(text)
                if (k != null) { id = k.id; secret = k.secret } else plain(text)
            } catch (e: OpFailed) { wrong = e.message }
            val typing = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password)
            OutlinedTextField(id, { take(it) { t -> id = t } }, Modifier.fillMaxWidth(), label = { Text("Client ID, or the whole file") }, shape = MaterialTheme.shapes.small, keyboardOptions = typing, maxLines = 3)
            OutlinedTextField(secret, { take(it) { t -> secret = t } }, Modifier.fillMaxWidth(), label = { Text("Client secret") }, shape = MaterialTheme.shapes.small, keyboardOptions = typing, visualTransformation = PasswordVisualTransformation(), singleLine = true)
            wrong?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            SolidButton({ wrong = DriveKeys.problem(id, secret); if (wrong == null) save(DriveKeys(id, secret)) }, enabled = id.isNotBlank()) { Text("Save keys") }
            Text("They're encrypted and stay on this phone.", color = muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Larder's own code as a map you can drag about. Everything it needs is inside the app, and the page can't reach the internet. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun GraphScreen(back: () -> Unit) = Column(Modifier.fillMaxSize().systemBarsPadding()) {
    PageHeader("Larder, inside", leading = { SquareButton(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onClick = back) })
    val leave by rememberUpdatedState(back)
    val c = MaterialTheme.colorScheme
    fun hex(x: Color) = "%06x".format(x.toArgb() and 0xFFFFFF)
    val look = "accent=${hex(c.primary)}&bg=${hex(c.background)}&panel=${hex(c.surfaceContainer)}&text=${hex(c.onSurface)}&muted=${hex(c.onSurfaceVariant)}&line=${hex(c.outlineVariant)}"
    AndroidView(
        { ctx ->
            WebView(ctx).apply {
                // Without this Android sizes the view to the page, while the page sizes itself to the view, and both end up with no height.
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                // If the phone's web engine crashes, leave the page rather than let it take Larder down too.
                webViewClient = object : WebViewClient() {
                    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean { leave(); return true }
                }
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
