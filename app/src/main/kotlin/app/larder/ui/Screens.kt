package app.larder.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.flow.drop
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.larder.HomeState
import app.larder.Place
import app.larder.data.Category
import app.larder.data.DriveAccount
import app.larder.data.Files
import app.larder.data.Item
import app.larder.data.Kind
import coil.compose.AsyncImage

internal fun icon(k: Kind): ImageVector = when (k) {
    Kind.Folder -> Icons.Outlined.Folder
    Kind.Image -> Icons.Outlined.Image
    Kind.Video -> Icons.Outlined.Movie
    Kind.Audio -> Icons.Outlined.MusicNote
    Kind.Document -> Icons.Outlined.Description
    Kind.Archive -> Icons.Outlined.FolderZip
    Kind.Apk -> Icons.Outlined.Android
    Kind.Other -> Icons.AutoMirrored.Outlined.InsertDriveFile
}

internal fun icon(c: Category): ImageVector = when (c) {
    Category.Images -> Icons.Outlined.Image
    Category.Videos -> Icons.Outlined.Movie
    Category.Audio -> Icons.Outlined.MusicNote
    Category.Documents -> Icons.Outlined.Description
    Category.Downloads -> Icons.Outlined.Download
    Category.Apks -> Icons.Outlined.Android
}

internal fun now() = System.currentTimeMillis() / 1000

/** Shown until "All files access" is on. */
@Composable
fun AccessScreen(onAllow: () -> Unit) {
    Column(
        Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = Gutter, vertical = 48.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        PageHeader("Larder", Modifier.offset(x = -Gutter))
        Text("Larder needs access to your files before it can show them.", style = MaterialTheme.typography.titleLarge)
        Text(
            "On the next screen, switch on \"Allow access to manage all files\", then come back. Nothing leaves this phone unless you send it to Google Drive yourself.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge,
        )
        SolidButton(onAllow) { Text("Give access") }
    }
}

/** What Home can do. */
class HomeActions(val go: (Place) -> Unit = {}, val open: (Item) -> Unit = {}, val pick: (Item) -> Unit = {}, val drive: (DriveAccount?) -> Unit = {}, val update: () -> Unit = {})

@Composable
fun HomeScreen(state: HomeState, on: HomeActions) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).systemBarsPadding().padding(bottom = 24.dp)) {
        PageHeader("Larder", titleModifier = Modifier.sevenTaps { on.go(Place.Graph) }) {
            SquareButton(Icons.Outlined.Search, "Search") { on.go(Place.Search) }
            SquareButton(Icons.Outlined.Settings, "Settings") { on.go(Place.Settings) }
        }
        state.update?.let { u ->
            Row(Modifier.padding(horizontal = Gutter, vertical = 8.dp).fillMaxWidth().panel().padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Larder ${u.version} is out", Modifier.weight(1f))
                SolidButton(on.update) { Text("Download") }
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = Gutter, end = Gutter - 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Eyebrow(Files.recentTitle(state.newCount))
            if (state.newCount > 0) Box(Modifier.padding(start = 8.dp).size(7.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
            Spacer(Modifier.weight(1f))
            TextButton({ on.go(Place.Recent) }, shape = MaterialTheme.shapes.small, contentPadding = PaddingValues(12.dp)) { Text("See all") }
        }
        val recent = state.recent
        when {
            recent == null -> Box(Modifier.height(TileSize + 70.dp))
            recent.isEmpty() -> Text("Nothing yet. New files show up here.", Modifier.padding(horizontal = Gutter, vertical = 24.dp), color = quiet)
            else -> {
                val row = rememberLazyListState()
                val first = recent.first().let { "${it.path} ${it.added}" } // the same name can be downloaded again
                var shown by rememberSaveable { mutableStateOf(first) }
                // New arrivals are put in view, unless you've scrolled along the row since opening Larder.
                var follow by rememberSaveable { mutableStateOf(true) }
                LaunchedEffect(row) { snapshotFlow { row.isScrollInProgress }.drop(1).collect { if (!it) follow = row.firstVisibleItemIndex <= 1 } }
                LifecycleEventEffect(Lifecycle.Event.ON_STOP) { follow = true }
                LaunchedEffect(first) {
                    if (first != shown && follow) row.scrollToItem(0)
                    shown = first
                }
                LazyRow(Modifier.testTag("recents"), row, contentPadding = PaddingValues(horizontal = Gutter), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(recent, key = { it.path }) { RecentTile(it, isNew = it.added > state.seenUpTo, { on.open(it) }, { on.pick(it) }) }
                }
            }
        }

        Heading("Categories")
        Column(Modifier.padding(horizontal = Gutter), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Category.entries.chunked(3).forEach { three ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    three.forEach { c ->
                        Column(
                            Modifier.weight(1f).fillMaxHeight().panel().clickable { on.go(Place.InCategory(c)) }.padding(vertical = 18.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(icon(c), null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
                            Text(c.title, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }

        Heading("Storage")
        Column(Modifier.padding(horizontal = Gutter), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            state.volumes.forEach { v -> VolumeCard(v.name, if (v.internal) Icons.Outlined.PhoneAndroid else Icons.Outlined.SdCard, "${Files.size(v.used)} / ${Files.size(v.total)}", v.used, v.total) { on.go(Place.InFolder(v.path, v.name)) } }
            if (state.drive.accounts.isEmpty()) VolumeCard("Google Drive", Icons.Outlined.Cloud, if (state.drive.ready) "Not signed in" else "Not set up", 0, 0) { on.drive(null) }
            state.drive.accounts.forEach { a -> DriveCard(state.drive.title(a), a) { on.drive(a) } }
        }

        if (state.favourites.isNotEmpty()) {
            Heading("Favourites")
            Column(Modifier.padding(horizontal = Gutter).fillMaxWidth().panel()) {
                state.favourites.forEachIndexed { i, f ->
                    if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    LineRow(icon(f.kind), f.name) { on.open(f) }
                }
            }
        }

        Heading("Utilities")
        Column(Modifier.padding(horizontal = Gutter).fillMaxWidth().panel()) {
            LineRow(Icons.Outlined.Delete, "Recycle bin", if (state.binned == 0) "Empty" else "${state.binned}") { on.go(Place.InBin) }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            LineRow(Icons.Outlined.PieChart, "Manage storage") { on.go(Place.Storage) }
        }
    }
}

@Composable
internal fun Heading(text: String) = Eyebrow(text, Modifier.padding(start = Gutter, end = Gutter, top = 26.dp, bottom = 12.dp))

/** A row in a grouped card: icon, name and a quiet note. */
@Composable
internal fun LineRow(icon: ImageVector?, text: String, note: String? = null, onClick: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DriveCard(name: String, d: DriveAccount, onClick: () -> Unit) {
    val note = when {
        d.problem != null -> d.problem
        !d.on -> "Not signed in"
        d.space == null -> ""
        d.space.total == null -> "${Files.size(d.space.used)} used"
        else -> "${Files.size(d.space.used)} / ${Files.size(d.space.total)}"
    }
    VolumeCard(name, Icons.Outlined.Cloud, note, d.space?.used ?: 0, d.space?.total ?: 0, below = d.problem != null || name == d.email, onClick = onClick)
}

private val TileSize = 112.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecentTile(item: Item, isNew: Boolean, onClick: () -> Unit, onHold: () -> Unit) {
    Column(Modifier.width(TileSize).combinedClickable(onLongClickLabel = "Select", onLongClick = onHold, onClick = onClick), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Thumb(item, TileSize)
        Row(Modifier.padding(top = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (isNew) Box(Modifier.size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).semantics { contentDescription = "New" })
            Text(Files.ago(item.added, now()), style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
        Text(item.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** The picture itself, a frame of the video, or an icon for its kind. */
@Composable
internal fun Thumb(item: Item, size: Dp, modifier: Modifier = Modifier.size(size)) {
    Box(modifier.panel(), contentAlignment = Alignment.Center) {
        Icon(icon(item.kind), null, Modifier.size(size * 0.3f), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        if (item.drive == null && (item.kind == Kind.Image || item.kind == Kind.Video)) AsyncImage(item.file, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
private fun VolumeCard(name: String, icon: ImageVector, note: String, used: Long, total: Long, below: Boolean = false, onClick: () -> Unit) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().panel().clickable(onClick = onClick).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(icon, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            if (!below) Text(note, style = MaterialTheme.typography.bodySmall, color = quiet)
        }
        if (below) Text(note, style = MaterialTheme.typography.bodySmall, color = quiet)
        if (total > 0) Meter(used.toFloat() / total)
    }
}

@Composable
internal fun Meter(full: Float, modifier: Modifier = Modifier) = Box(modifier.fillMaxWidth().height(3.dp).background(MaterialTheme.colorScheme.outlineVariant)) {
    Box(Modifier.fillMaxWidth(full.coerceIn(0f, 1f)).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
}

@Composable
internal fun Note(text: String) = Text(text, Modifier.padding(horizontal = Gutter, vertical = 24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
