package app.larder.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import app.larder.Listing
import app.larder.Place
import app.larder.data.Category
import app.larder.data.Files
import app.larder.data.Item
import app.larder.data.Kind
import app.larder.data.Volume
import coil.compose.AsyncImage

private fun icon(k: Kind): ImageVector = when (k) {
    Kind.Folder -> Icons.Outlined.Folder
    Kind.Image -> Icons.Outlined.Image
    Kind.Video -> Icons.Outlined.Movie
    Kind.Audio -> Icons.Outlined.MusicNote
    Kind.Document -> Icons.Outlined.Description
    Kind.Archive -> Icons.Outlined.FolderZip
    Kind.Apk -> Icons.Outlined.Android
    Kind.Other -> Icons.AutoMirrored.Outlined.InsertDriveFile
}

private fun icon(c: Category): ImageVector = when (c) {
    Category.Images -> Icons.Outlined.Image
    Category.Videos -> Icons.Outlined.Movie
    Category.Audio -> Icons.Outlined.MusicNote
    Category.Documents -> Icons.Outlined.Description
    Category.Downloads -> Icons.Outlined.Download
    Category.Apks -> Icons.Outlined.Android
}

private fun now() = System.currentTimeMillis() / 1000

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
            "On the next screen, switch on \"Allow access to manage all files\", then come back. Your files stay on this phone: Larder has no internet permission.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge,
        )
        SolidButton(onAllow) { Text("Give access") }
    }
}

@Composable
fun HomeScreen(state: HomeState, onGo: (Place) -> Unit, onOpen: (Item) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).systemBarsPadding().padding(bottom = 24.dp)) {
        PageHeader("Larder")
        Row(Modifier.fillMaxWidth().padding(start = Gutter, end = Gutter - 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Eyebrow(Files.recentTitle(state.newCount))
            if (state.newCount > 0) Box(Modifier.padding(start = 8.dp).size(7.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
            Spacer(Modifier.weight(1f))
            TextButton({ onGo(Place.Recent) }, shape = MaterialTheme.shapes.small, contentPadding = PaddingValues(12.dp)) { Text("See all") }
        }
        val recent = state.recent
        when {
            recent == null -> Box(Modifier.height(TileSize + 70.dp))
            recent.isEmpty() -> Text("Nothing yet. New files show up here.", Modifier.padding(horizontal = Gutter, vertical = 24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> {
                val row = rememberLazyListState()
                val first = recent.first().path
                // A new arrival is put in view, unless you've scrolled away.
                LaunchedEffect(first) { if (row.firstVisibleItemIndex <= 1) row.scrollToItem(0) }
                LazyRow(state = row, contentPadding = PaddingValues(horizontal = Gutter), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(recent, key = { it.path }) { RecentTile(it, isNew = it.added > state.seenUpTo) { onOpen(it) } }
                }
            }
        }

        Eyebrow("Categories", Modifier.padding(start = Gutter, end = Gutter, top = 26.dp, bottom = 12.dp))
        Column(Modifier.padding(horizontal = Gutter), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Category.entries.chunked(3).forEach { three ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    three.forEach { c ->
                        Column(
                            Modifier.weight(1f).fillMaxHeight().panel().clickable { onGo(Place.InCategory(c)) }.padding(vertical = 18.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(icon(c), null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
                            Text(c.title, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }

        Eyebrow("Storage", Modifier.padding(start = Gutter, end = Gutter, top = 26.dp, bottom = 12.dp))
        Column(Modifier.padding(horizontal = Gutter), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            state.volumes.forEach { v -> VolumeCard(v) { onGo(Place.InFolder(v.path, v.name)) } }
        }
    }
}

private val TileSize = 112.dp

@Composable
private fun RecentTile(item: Item, isNew: Boolean, onClick: () -> Unit) {
    Column(Modifier.width(TileSize).clickable(onClick = onClick), verticalArrangement = Arrangement.spacedBy(3.dp)) {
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
private fun Thumb(item: Item, size: Dp) {
    Box(Modifier.size(size).panel(), contentAlignment = Alignment.Center) {
        Icon(icon(item.kind), null, Modifier.size(size * 0.3f), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        if (item.kind == Kind.Image || item.kind == Kind.Video) AsyncImage(item.file, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
private fun VolumeCard(v: Volume, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().panel().clickable(onClick = onClick).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(if (v.internal) Icons.Outlined.PhoneAndroid else Icons.Outlined.SdCard, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
            Text(v.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text("${Files.size(v.used)} / ${Files.size(v.total)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val full = if (v.total > 0) (v.used.toFloat() / v.total).coerceIn(0f, 1f) else 0f
        Box(Modifier.fillMaxWidth().height(3.dp).background(MaterialTheme.colorScheme.outlineVariant)) {
            Box(Modifier.fillMaxWidth(full).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
        }
    }
}

@Composable
fun ListScreen(listing: Listing, onBack: () -> Unit, onOpen: (Item) -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        PageHeader(listing.place.title, leading = { SquareButton(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onClick = onBack) })
        val items = listing.items
        when {
            items == null -> Unit
            listing.closed -> Note("Android doesn't let any app look in this folder.")
            items.isEmpty() -> Note("Nothing here.")
            else -> key(listing.place) {
                val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 16.dp
                LazyColumn(contentPadding = PaddingValues(bottom = bottom)) {
                    items(items, key = { it.path }) { item ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onOpen(item) }.padding(horizontal = Gutter, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Thumb(item, 48.dp)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(item.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                val time = Files.ago(if (listing.place is Place.InFolder) item.modified else item.added, now())
                                Text(
                                    if (item.isDir) time else "${Files.size(item.size)}  ·  $time",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Note(text: String) = Text(text, Modifier.padding(horizontal = Gutter, vertical = 24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
