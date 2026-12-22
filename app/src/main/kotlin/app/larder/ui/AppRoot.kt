package app.larder.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.larder.AppViewModel
import app.larder.Clip
import app.larder.JobState
import app.larder.Place
import app.larder.SearchState
import app.larder.data.Item
import app.larder.data.Sort
import kotlinx.coroutines.delay

@Composable
fun AppRoot(vm: AppViewModel, askForAccess: () -> Unit) {
    val allowed by vm.allowed.collectAsStateWithLifecycle()
    val home by vm.home.collectAsStateWithLifecycle()
    val stack by vm.stack.collectAsStateWithLifecycle()
    val picked by vm.picked.collectAsStateWithLifecycle()
    val clip by vm.clip.collectAsStateWithLifecycle()
    val job by vm.jobs.state.collectAsStateWithLifecycle()
    val search by vm.search.collectAsStateWithLifecycle()
    val storage by vm.storage.collectAsStateWithLifecycle()
    val look by vm.prefs.look.collectAsStateWithLifecycle()
    val hidden by vm.prefs.showHidden.collectAsStateWithLifecycle()
    val quiet by vm.prefs.quiet.collectAsStateWithLifecycle()
    val favourites by vm.prefs.favourites.collectAsStateWithLifecycle()
    val updates by vm.prefs.checkUpdates.collectAsStateWithLifecycle()
    val checking by vm.checking.collectAsStateWithLifecycle()
    val actions = remember(vm) { VmActions(vm) }
    // Remembers how far each page was scrolled while you're deeper in.
    val pages = rememberSaveableStateHolder()

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).tapHaptics(LocalView.current).imePadding()) {
        if (!allowed) { AccessScreen(askForAccess); return@Column }
        val top = stack.lastOrNull()
        BackHandler(top != null, vm::back)
        Box(Modifier.weight(1f)) {
            val key = "${stack.size} ${top?.place}"
            pages.SaveableStateProvider(key) {
                when (val p = top?.place) {
                    null -> HomeScreen(home, remember(vm) { HomeActions(vm::open, vm::openItem, vm::pickFromRecent, vm::openDrive, vm::getUpdate) })
                    Place.Storage -> StorageScreen(storage, vm::open, vm::back)
                    Place.Settings -> SettingsScreen(
                        look, vm.prefs::setLook, hidden, vm.prefs::setShowHidden, quiet, vm::unquieten, home.drive, vm::openDrive, { vm.open(Place.DriveSetup) }, { vm.disconnect(it) }, versionName(), home.update, checking, updates, vm.prefs::setCheckUpdates, vm::checkNow, vm::getUpdate, { vm.open(Place.Graph) }, vm::back,
                    )
                    Place.Graph -> GraphScreen(vm::back)
                    Place.DriveSetup -> DriveSetupScreen(remember(home.drive) { vm.driveId }, home.drive, vm::saveKeys, vm::signIn, vm::forgetKeys, vm::openGuide, vm::back)
                    else -> CompositionLocalProvider(LocalDriveSearch provides (p == Place.Search && search.onDrive)) {
                        ListScreen(top, picked, actions, search.takeIf { p == Place.Search }, home.drive, favourites)
                    }
                }
            }
        }
        clip?.let { PasteBar(it, top?.place, vm::paste, vm::dropClip) }
        job?.let { JobPanel(it, vm.jobs::cancel) { vm.jobs.dismiss(it.id) } }
    }
}

private class VmActions(private val vm: AppViewModel) : ListActions {
    override fun back() = vm.back()
    override fun open(item: Item) = vm.openItem(item)
    override fun toggle(item: Item) = vm.toggle(item)
    override fun pickAll() = vm.pickAll()
    override fun pickExtras() = vm.pickExtras()
    override fun hold(move: Boolean) = vm.hold(move)
    override fun share() = vm.share()
    override fun delete(forever: Boolean) = vm.delete(forever)
    override fun restore() = vm.restore()
    override fun emptyBin() = vm.emptyBin()
    override fun rename(name: String) = vm.rename(name)
    override fun newFolder(name: String) = vm.newFolder(name)
    override fun zip() = vm.zip()
    override fun unzip(item: Item) = vm.unzip(item)
    override fun favourite() = vm.favourite()
    override fun quieten() = vm.quieten()
    override fun sort(s: Sort) = vm.setSort(s)
    override fun grid(on: Boolean) = vm.setGrid(on)
    override fun search(s: SearchState) = vm.searchFor(s)
    override fun goSearch() = vm.open(Place.Search)
    override fun reload() = vm.reload()
    override fun switchDrive(id: String) = vm.switchDrive(id)
}

private fun items(n: Int) = "$n item${if (n == 1) "" else "s"}"

/** Files waiting to be put somewhere. */
@Composable
fun PasteBar(clip: Clip, place: Place?, paste: () -> Unit, drop: () -> Unit) = Bar {
    val verb = if (clip.move) "Move" else "Copy"
    val ready = place?.takesFiles == true
    Text(if (ready) "$verb ${items(clip.items.size)} here?" else "Open a folder to ${verb.lowercase()} ${items(clip.items.size)} into.", Modifier.weight(1f))
    LineButton(drop) { Text("Cancel") }
    if (ready) SolidButton(paste) { Text(verb) }
}

@Composable
private fun Bar(content: @Composable RowScope.() -> Unit) = Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer)) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Gutter, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

/** Progress, then how it went. Failures stay until you've read them. */
@Composable
fun JobPanel(s: JobState, cancel: () -> Unit, dismiss: () -> Unit) {
    if (s.finished && s.failures.isNotEmpty()) {
        Box2(if (!s.counted) "That didn't work" else if (s.failures.size == 1) "1 item failed" else "${s.failures.size} items failed", dismiss, { Buttons { LineButton(dismiss) { Text("Close") }; s.retry?.let { SolidButton(it) { Text("Try again") } } } }) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (s.succeeded > 0) Text("The other ${s.succeeded} went through.")
                LazyColumn(Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(s.failures) { f -> Column { Text(f.item.name, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis); Text(f.why, style = MaterialTheme.typography.bodySmall) } }
                }
            }
        }
        return
    }
    if (s.finished) {
        LaunchedEffect(s.id) { delay(if (s.undo != null) 7000 else 2500); dismiss() }
        Bar {
            Text(if (!s.counted) (if (s.cancelled) "Cancelled" else s.did) else (if (s.cancelled) "Cancelled. " else "") + "${s.did} ${items(s.succeeded)}", Modifier.weight(1f))
            if (s.undo != null && s.succeeded > 0) LineButton({ dismiss(); s.undo.invoke() }) { Text("Undo") }
        }
        return
    }
    Column(Modifier.background(MaterialTheme.colorScheme.surfaceContainer)) {
        if (s.counted) Meter(s.fraction)
        Bar {
            Column(Modifier.weight(1f)) {
                Text(s.title)
                Text(s.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            LineButton(cancel) { Text("Cancel") }
        }
    }
}
