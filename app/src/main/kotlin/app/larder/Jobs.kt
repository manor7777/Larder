package app.larder

import app.larder.data.Item
import app.larder.data.Ops
import app.larder.data.Tick
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class Failure(val item: Item, val why: String)

/** What a job is doing, or how it ended. [doing] is "Deleting", [did] "Deleted". Jobs that aren't about files aren't [counted]. */
data class JobState(
    val id: Long, val doing: String, val did: String, val total: Int, val done: Int = 0, val name: String = "", val bytes: Long = 0, val itemSize: Long = 0,
    val finished: Boolean = false, val cancelled: Boolean = false, val failures: List<Failure> = emptyList(), val undo: (() -> Unit)? = null, val retry: (() -> Unit)? = null, val counted: Boolean = true,
) {
    val fraction: Float get() = if (total == 0) 1f else ((done + if (itemSize > 0) (bytes.toFloat() / itemSize).coerceAtMost(1f) else 0f) / total).coerceIn(0f, 1f)
    val title: String get() = if (counted) "$doing ${minOf(done + 1, total)} of $total" else doing
    val succeeded: Int get() = done - failures.size
}

/**
 * Runs long work one job at a time, whatever screen you're on. Each file is handled alone: one that fails is noted and skipped, never
 * stopping the rest, and only the failures are tried again.
 */
class Jobs(private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO), private val onStart: () -> Unit = {}) {
    private val _state = MutableStateFlow<JobState?>(null)
    val state: StateFlow<JobState?> = _state.asStateFlow()
    private val turn = Mutex()
    private var running: Job? = null
    private var ids = 0L

    fun start(
        doing: String, did: String, items: List<Item>, size: (Item) -> Long = { it.size }, undo: (() -> Unit)? = null, counted: Boolean = true,
        after: suspend (failed: List<Failure>) -> Unit = {}, each: suspend (Item, Tick) -> Unit,
    ): Job = scope.launch {
        turn.withLock {
            val id = ++ids
            running = coroutineContext[Job]
            _state.value = JobState(id, doing, did, items.size, counted = counted)
            onStart()
            val failures = ArrayList<Failure>()
            var cancelled = false
            try {
                for (item in items) {
                    ensureActive()
                    _state.update { it?.copy(name = item.name, bytes = 0, itemSize = 0) }
                    try {
                        val s = size(item)
                        var sum = 0L
                        var shown = 0L
                        each(item) { n ->
                            ensureActive()
                            sum += n
                            if (sum - shown > 1_000_000) { shown = sum; _state.update { it?.copy(bytes = sum, itemSize = s) } }
                        }
                    } catch (e: CancellationException) { throw e } catch (e: Exception) {
                        ensureActive() // cancelling can surface as some other error
                        failures += Failure(item, Ops.explain(e))
                    }
                    _state.update { it?.copy(done = it.done + 1, bytes = 0, failures = failures.toList()) }
                }
            } catch (e: CancellationException) { cancelled = true }
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { runCatching { after(failures) } }
            val again = failures.map { it.item }
            _state.update {
                it?.copy(
                    finished = true, cancelled = cancelled, undo = undo,
                    retry = if (again.isEmpty()) null else ({ start(doing, did, again, size, undo, counted, after, each); Unit }),
                )
            }
            running = null
        }
    }

    fun cancel() { running?.cancel() }
    fun dismiss(id: Long) = _state.update { if (it?.id == id && it.finished) null else it }
}
