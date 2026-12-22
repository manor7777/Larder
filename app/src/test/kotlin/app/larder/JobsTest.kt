package app.larder

import app.larder.data.Item
import app.larder.data.OpFailed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class JobsTest {
    private val items = List(1200) { Item("/$it", "$it", 1, 1) }

    @Test fun oneBadFileDoesNotStopTheRestAndOnlyItIsRetried() = runBlocking {
        val jobs = Jobs(CoroutineScope(Dispatchers.IO))
        val tried = mutableListOf<String>(); var broken = true
        jobs.start("Deleting", "Deleted", items) { i, _ -> tried += i.name; if (i.name == "7" && broken) throw OpFailed("Locked") }.join()
        val s = jobs.state.value!!
        assertTrue(s.finished); assertEquals(1200, tried.size); assertEquals(1199, s.succeeded); assertEquals("Locked", s.failures.single().why)
        tried.clear(); broken = false; s.retry!!()
        while (jobs.state.value!!.let { it.id == s.id || !it.finished }) kotlinx.coroutines.delay(5)
        assertEquals(listOf("7"), tried); assertEquals(0, jobs.state.value!!.failures.size)
    }

    @Test fun cancelStopsAndReportsWhatWasDone() = runBlocking {
        val jobs = Jobs(CoroutineScope(Dispatchers.IO))
        jobs.start("Copying", "Copied", items) { i, tick -> if (i.name == "5") jobs.cancel(); tick.on(1) }.join()
        val s = jobs.state.value!!
        assertTrue(s.finished && s.cancelled); assertEquals(5, s.done); assertEquals(0, s.failures.size)
    }
}
