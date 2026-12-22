package app.larder.ui

import app.larder.DriveState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.larder.Listing
import app.larder.Place
import app.larder.SearchState
import app.larder.data.Bin
import app.larder.data.Category
import app.larder.data.DriveApi
import app.larder.data.Files
import app.larder.data.Item
import app.larder.data.Kind
import app.larder.data.Ops
import app.larder.data.Sort
import app.larder.data.SortBy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Everything a list of files can do. Defaults do nothing, for drawing it in tests. */
interface ListActions {
    fun back() {}
    fun open(item: Item) {}
    fun toggle(item: Item) {}
    fun pickAll() {}
    fun pickExtras() {}
    fun hold(move: Boolean) {}
    fun share() {}
    fun delete(forever: Boolean) {}
    fun restore() {}
    fun emptyBin() {}
    fun rename(name: String) {}
    fun newFolder(name: String) {}
    fun zip() {}
    fun unzip(item: Item) {}
    fun favourite() {}
    fun quieten() {}
    fun sort(s: Sort) {}
    fun grid(on: Boolean) {}
    fun search(s: SearchState) {}
    fun goSearch() {}
    fun reload() {}
    fun switchDrive(id: String) {}
}

private sealed interface Ask {
    data object Delete : Ask
    data object Empty : Ask
    data object NewFolder : Ask
    data class Rename(val item: Item) : Ask
    data class Unzip(val item: Item) : Ask
    data class Details(val items: List<Item>) : Ask
}

@Composable
fun ListScreen(listing: Listing, picked: Set<String>, on: ListActions, search: SearchState? = null, drive: DriveState = DriveState(), favourites: List<String> = emptyList()) {
    var ask by remember { mutableStateOf<Ask?>(null) }
    val place = listing.place
    val choosing = picked.isNotEmpty()
    val chosen = remember(listing.items, picked) { listing.items.orEmpty().filter { it.path in picked } }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        when {
            choosing -> PageHeader("${picked.size} selected", leading = { SquareButton(Icons.Outlined.Close, "Stop selecting") { on.back() } }) {
                SquareButton(Icons.Outlined.SelectAll, "Select all") { on.pickAll() }
            }
            search != null -> SearchBar(search, on)
            else -> PageHeader(place.title, leading = { SquareButton(Icons.AutoMirrored.Outlined.ArrowBack, "Back") { on.back() } }) {
                if (place == Place.InBin && !listing.items.isNullOrEmpty()) SquareButton(Icons.Outlined.DeleteForever, "Empty the bin") { ask = Ask.Empty }
                if (place is Place.InFolder || place is Place.InDrive) {
                    SquareButton(Icons.Outlined.Search, "Search") { on.goSearch() }
                    if (place.takesFiles) SquareButton(Icons.Outlined.CreateNewFolder, "New folder") { ask = Ask.NewFolder }
                }
            }
        }
        if (place is Place.InDrive && place.top && !choosing) Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Gutter, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceChip(place.id == "root", { on.switchDrive("root") }, "My Drive")
            ChoiceChip(place.id == DriveApi.SHARED, { on.switchDrive(DriveApi.SHARED) }, "Shared with me")
            if (place.id == DriveApi.TEAMS || drive.accounts.any { it.id == place.account && it.teams }) ChoiceChip(place.id == DriveApi.TEAMS, { on.switchDrive(DriveApi.TEAMS) }, "Shared drives")
        }
        val drives = drive.accounts.filter { it.on }
        if (search != null && drives.isNotEmpty() && !choosing) Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Gutter, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceChip(!search.onDrive, { on.search(search.copy(account = null)) }, "This phone")
            drives.forEach { a -> ChoiceChip(search.account == a.id, { on.search(search.copy(account = a.id)) }, drive.title(a)) }
        }
        Box(Modifier.weight(1f)) {
            val items = listing.items
            when {
                items == null -> Column(Modifier.padding(horizontal = Gutter, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp), trackColor = MaterialTheme.colorScheme.outlineVariant)
                    if (place == Place.Duplicates) Text("Comparing your files. This can take a few minutes the first time.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                listing.problem != null -> Column { Note(listing.problem); if (place is Place.InDrive || search?.onDrive == true) LineButton({ on.reload() }, Modifier.padding(horizontal = Gutter)) { Text("Try again") } }
                items.isEmpty() -> Note(when {
                    search != null -> if (search.text.isBlank()) "Type part of a file or folder's name." else "Nothing found."
                    place == Place.InBin -> "The bin is empty. Deleted files wait here for ${Bin.DAYS} days."
                    place == Place.Duplicates -> "No duplicates."
                    else -> "Nothing here."
                })
                else -> Items(listing, items, picked, choosing, on) { ask = Ask.Unzip(it) }
            }
        }
        if (choosing) Actions(place, chosen, favourites, on) { ask = it }
    }
    ask?.let { a -> Dialogs(a, place, picked.size, chosen.any { it.drive?.shared == true }, on) { ask = null } }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Items(listing: Listing, items: List<Item>, picked: Set<String>, choosing: Boolean, on: ListActions, onZip: (Item) -> Unit) {
    val place = listing.place
    val bottom = if (choosing) 16.dp else WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 16.dp
    val grid = listing.grid
    val edge = if (grid) Gutter else 0.dp
    LazyVerticalGrid(
        if (grid) GridCells.Adaptive(104.dp) else GridCells.Fixed(1), Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = edge, end = edge, bottom = bottom), horizontalArrangement = Arrangement.spacedBy(if (grid) 10.dp else 0.dp), verticalArrangement = Arrangement.spacedBy(if (grid) 10.dp else 0.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }, key = "tools") { Tools(listing, items.size, on, Modifier.padding(start = Gutter - edge, end = Gutter - edge)) }
        itemsIndexed(items, key = { _, i -> i.path }) { n, item ->
            val chosen = item.path in picked
            val tap = Modifier.combinedClickable(
                onLongClickLabel = "Select", onLongClick = { on.toggle(item) },
                onClick = { if (choosing) on.toggle(item) else if (item.kind == Kind.Archive && item.ext == "zip" && item.drive == null && item.binned == null) onZip(item) else on.open(item) },
            ).semantics { if (choosing) selected = chosen }
            if (grid) Column(tap, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box { Thumb(item, 104.dp, Modifier.fillMaxWidth().aspectRatio(1f)); if (chosen) Tick(Modifier.align(Alignment.TopEnd).padding(6.dp)) }
                Text(item.name, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            } else Column {
                if (item.set > 0 && (n == 0 || items[n - 1].set != item.set)) {
                    val same = items.count { it.set == item.set }
                    Eyebrow("$same copies, ${Files.size(item.size)} each", Modifier.padding(start = Gutter, end = Gutter, top = 20.dp, bottom = 6.dp))
                }
                Row(
                    tap.fillMaxWidth().background(if (chosen) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.background).padding(horizontal = Gutter, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Thumb(item, 48.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(item.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val time = Files.ago(item.added, now())
                        val where = if (item.set > 0 || place == Place.Search && item.drive == null) item.file.parent?.substringAfter("/emulated/0", item.file.parent!!)?.ifEmpty { "/" } else null
                        val size = if (item.isDir || item.size == 0L && item.drive != null) null else Files.size(item.size)
                        val line = if (item.binned != null) listOfNotNull(size, "Deleted ${time.replaceFirstChar { it.lowercase() }}").joinToString("  ·  ") else listOfNotNull(size, time.takeIf { item.added > 0 }, where).joinToString("  ·  ") // shared drives have no date
                        if (line.isNotEmpty()) Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    if (chosen) Tick()
                }
            }
        }
    }
}

@Composable
private fun Tick(modifier: Modifier = Modifier) = Box(modifier.size(24.dp).background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small), contentAlignment = Alignment.Center) {
    Icon(Icons.Filled.Check, "Selected", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onPrimary)
}

/** How many there are, sorting, and list or grid. */
@Composable
private fun Tools(listing: Listing, count: Int, on: ListActions, modifier: Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("$count item${if (count == 1) "" else "s"}", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (listing.place == Place.Duplicates) { TextButton({ on.pickExtras() }, shape = MaterialTheme.shapes.small) { Text("Select the extras") }; return@Row }
        var open by remember { mutableStateOf(false) }
        val s = listing.sort
        Box {
            TextButton({ open = true }, shape = MaterialTheme.shapes.small, contentPadding = PaddingValues(horizontal = 10.dp)) {
                Icon(Icons.AutoMirrored.Outlined.Sort, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(s.by.label)
                Icon(if (s.descending) Icons.Outlined.ArrowDownward else Icons.Outlined.ArrowUpward, if (s.descending) "descending" else "ascending", Modifier.padding(start = 4.dp).size(14.dp))
            }
            DropdownMenu(open, { open = false }, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                SortBy.entries.forEach { by ->
                    DropdownMenuItem(
                        { Text(by.label) },
                        // Tapping the one in use turns it round.
                        { open = false; on.sort(if (by == s.by) s.copy(descending = !s.descending) else Sort(by, by == SortBy.Date || by == SortBy.Size)) },
                        trailingIcon = { if (by == s.by) Icon(if (s.descending) Icons.Outlined.ArrowDownward else Icons.Outlined.ArrowUpward, "In use", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary) },
                    )
                }
            }
        }
        IconButton({ on.grid(!listing.grid) }) { Icon(if (listing.grid) Icons.AutoMirrored.Outlined.ViewList else Icons.Outlined.GridView, if (listing.grid) "Show as a list" else "Show as a grid", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary) }
    }
}

@Composable
private fun SearchBar(search: SearchState, on: ListActions) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Row(Modifier.fillMaxWidth().padding(start = Gutter, end = Gutter, top = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SquareButton(Icons.AutoMirrored.Outlined.ArrowBack, "Back") { on.back() }
        Field(search.text, { on.search(search.copy(text = it)) }, "Search files", Modifier.weight(1f).focusRequester(focus))
        if (search.text.isNotEmpty()) SquareButton(Icons.Outlined.Close, "Clear") { on.search(search.copy(text = "")) }
    }
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    BasicTextField(
        value, onChange, modifier.semantics { contentDescription = hint }, singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.onSurface), cursorBrush = SolidColor(c.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        decorationBox = { inner ->
            Box(Modifier.heightIn(min = 44.dp).background(c.surfaceContainerHigh, MaterialTheme.shapes.small).border(1.dp, c.outline, MaterialTheme.shapes.small).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Text(hint, color = c.onSurfaceVariant)
                inner()
            }
        },
    )
}

/** What can be done with the files you've chosen. */
@Composable
private fun Actions(place: Place, chosen: List<Item>, favourites: List<String>, on: ListActions, ask: (Ask) -> Unit) {
    val line = MaterialTheme.colorScheme.outlineVariant
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer)) {
        HorizontalDivider(color = line)
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 6.dp, vertical = 6.dp)) {
            if (place == Place.InBin) {
                Act(Icons.Outlined.RestoreFromTrash, "Restore") { on.restore() }
                Act(Icons.Outlined.DeleteForever, "Delete") { ask(Ask.Delete) }
                return@Row
            }
            Act(Icons.Outlined.ContentCopy, "Copy") { on.hold(false) }
            Act(Icons.AutoMirrored.Outlined.DriveFileMove, "Move") { on.hold(true) }
            Act(Icons.Outlined.Share, "Share") { on.share() }
            Act(Icons.Outlined.Delete, "Delete") { ask(Ask.Delete) }
            Box(Modifier.weight(1f)) {
                var open by remember { mutableStateOf(false) }
                Row { Act(Icons.Outlined.MoreVert, "More") { open = true } }
                DropdownMenu(open, { open = false }, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    @Composable fun entry(text: String, act: () -> Unit) = DropdownMenuItem({ Text(text) }, { open = false; act() })
                    val one = chosen.singleOrNull()
                    val local = chosen.none { it.drive != null }
                    if (one != null) entry("Rename") { ask(Ask.Rename(one)) }
                    if (local) entry(if (favourites.containsAll(chosen.map { it.path })) "Remove from favourites" else "Add to favourites") { on.favourite() }
                    if (local) entry("Zip") { on.zip() }
                    if (one != null && local && one.ext == "zip") entry("Extract") { on.unzip(one) }
                    if (place == Place.Recent) entry(if (chosen.map { it.file.parent }.distinct().size == 1) "Hide this folder from Recent" else "Hide these folders from Recent") { on.quieten() }
                    entry("Details") { ask(Ask.Details(chosen)) }
                }
            }
        }
    }
}

@Composable
private fun RowScope.Act(icon: ImageVector, label: String, onClick: () -> Unit) = Column(
    Modifier.weight(1f).heightIn(min = 52.dp).clickable(role = Role.Button, onClick = onClick).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
) {
    Icon(icon, null, Modifier.size(22.dp))
    Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
}

/** A plain dialog in the app's own shapes. */
@Composable
internal fun Box2(title: String, onClose: () -> Unit, buttons: @Composable () -> Unit, body: @Composable () -> Unit) = AlertDialog(
    onDismissRequest = onClose, confirmButton = buttons, title = { Text(title, style = MaterialTheme.typography.titleLarge) }, text = body,
    shape = MaterialTheme.shapes.medium, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh, titleContentColor = MaterialTheme.colorScheme.onSurface, textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Buttons(content: @Composable () -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }

@Composable
private fun Dialogs(ask: Ask, place: Place, count: Int, shared: Boolean, on: ListActions, close: () -> Unit) {
    val things = if (count == 1) "this item" else "$count items"
    when (ask) {
        Ask.Delete -> when {
            place == Place.InBin -> Box2("Delete $things for good?", close, { Buttons { LineButton(close) { Text("Cancel") }; SolidButton({ close(); on.delete(true) }) { Text("Delete") } } }) { Text("This can't be undone.") }
            place is Place.InDrive || place == Place.Search && count > 0 && ask == Ask.Delete && LocalDriveSearch.current ->
                Box2("Delete $things?", close, { Buttons { LineButton(close) { Text("Cancel") }; SolidButton({ close(); on.delete(false) }) { Text("Delete") } } }) { Text((if (shared) "Other people can see ${if (count == 1) "this" else "some of these"}, and will lose it too. " else "") + "Google keeps deleted files in Drive's own bin for 30 days.") }
            else -> Box2("Delete $things?", close, { Buttons { LineButton({ close(); on.delete(true) }) { Text("Delete for good") }; SolidButton({ close(); on.delete(false) }) { Text("Move to bin") } } }) {
                Text("The bin keeps files for ${Bin.DAYS} days. They still take up space until then.")
            }
        }
        Ask.Empty -> Box2("Empty the bin?", close, { Buttons { LineButton(close) { Text("Cancel") }; SolidButton({ close(); on.emptyBin() }) { Text("Empty") } } }) { Text("Everything in it is deleted for good.") }
        Ask.NewFolder -> NameDialog("New folder", "", "Create", close) { on.newFolder(it) }
        is Ask.Rename -> NameDialog("Rename", ask.item.name, "Rename", close, ask.item.isDir, ask.item.drive != null) { on.rename(it) }
        is Ask.Unzip -> Box2(ask.item.name, close, { Buttons { LineButton({ close(); on.open(ask.item) }) { Text("Open with an app") }; SolidButton({ close(); on.unzip(ask.item) }) { Text("Extract here") } } }) { Text("Extracting puts its contents in a new folder beside it.") }
        is Ask.Details -> Details(ask.items, close)
    }
}

/** True while the search on screen is of Google Drive, where deleting works differently. */
val LocalDriveSearch = compositionLocalOf { false }

@Composable
private fun NameDialog(title: String, start: String, action: String, close: () -> Unit, isDir: Boolean = true, anyName: Boolean = false, done: (String) -> Unit) {
    // The name is selected without its extension, so typing replaces only that.
    var v by remember { mutableStateOf(TextFieldValue(start, TextRange(0, if (isDir || '.' !in start) start.length else start.lastIndexOf('.')))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val bad = if (anyName) (if (v.text.isBlank()) "Type a name" else null) else Ops.badName(v.text.trim())
    Box2(title, close, { Buttons { LineButton(close) { Text("Cancel") }; SolidButton({ close(); done(v.text) }, enabled = bad == null && v.text.trim() != start) { Text(action) } } }) {
        OutlinedTextField(v, { v = it }, Modifier.fillMaxWidth().focusRequester(focus), singleLine = true, shape = MaterialTheme.shapes.small, isError = bad != null && v.text.isNotEmpty(), supportingText = if (bad != null && v.text.isNotEmpty()) ({ Text(bad) }) else null)
    }
}

@Composable
private fun Details(items: List<Item>, close: () -> Unit) {
    val size by produceState<Long?>(null) { value = withContext(Dispatchers.IO) { items.sumOf { if (it.drive == null) Ops.sizeOf(it.file) else it.size } } }
    val one = items.singleOrNull()
    Box2(one?.name ?: "${items.size} items", close, { SolidButton(close) { Text("Close") } }) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Size: ${size?.let(Files::size) ?: "working it out"}")
            if (one != null) {
                val at = java.time.Instant.ofEpochSecond(one.modified).atZone(java.time.ZoneId.systemDefault())
                Text("Changed: ${java.time.format.DateTimeFormatter.ofLocalizedDateTime(java.time.format.FormatStyle.MEDIUM, java.time.format.FormatStyle.SHORT).format(at)}")
                Text(if (one.drive != null) "On Google Drive" else "Folder: ${one.file.parent}")
            }
        }
    }
}
