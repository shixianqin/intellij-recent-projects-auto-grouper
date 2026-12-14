package recentprojectgroups

import org.junit.Assert.assertEquals
import org.junit.Test

class SyncRequestCoalescerTest {

    @Test
    fun `coalesces requests while a sync is queued`() {
        val scheduled = mutableListOf<() -> Unit>()
        var syncCount = 0
        val coalescer = SyncRequestCoalescer({ task -> scheduled.add(task) }) { syncCount++ }

        coalescer.request()
        coalescer.request()

        assertEquals(1, scheduled.size)
        scheduled.removeAt(0).invoke()
        assertEquals(1, syncCount)
    }

    @Test
    fun `allows a new request after a sync completes`() {
        val scheduled = mutableListOf<() -> Unit>()
        val coalescer = SyncRequestCoalescer({ task -> scheduled.add(task) }) { }

        coalescer.request()
        scheduled.removeAt(0).invoke()
        coalescer.request()

        assertEquals(1, scheduled.size)
    }

    @Test
    fun `allows a new request after a sync fails`() {
        val scheduled = mutableListOf<() -> Unit>()
        val coalescer = SyncRequestCoalescer({ task -> scheduled.add(task) }) { error("sync failed") }

        coalescer.request()
        runCatching { scheduled.removeAt(0).invoke() }
        coalescer.request()

        assertEquals(1, scheduled.size)
    }

    @Test
    fun `allows a new request after scheduling fails`() {
        val scheduled = mutableListOf<() -> Unit>()
        var failScheduling = true
        val coalescer = SyncRequestCoalescer(
            { task ->
                if (failScheduling) {
                    failScheduling = false
                    error("scheduling failed")
                }
                scheduled.add(task)
            },
        ) { }

        runCatching { coalescer.request() }
        coalescer.request()

        assertEquals(1, scheduled.size)
    }

    @Test
    fun `runs one additional sync after other queued tasks`() {
        val scheduled = mutableListOf<() -> Unit>()
        val events = mutableListOf<String>()
        lateinit var coalescer: SyncRequestCoalescer
        coalescer = SyncRequestCoalescer({ task -> scheduled.add(task) }) {
            events.add("sync")
            if (events.size == 1) {
                coalescer.request()
                coalescer.request()
            }
        }

        coalescer.request()
        scheduled.add { events.add("UI") }
        while (scheduled.isNotEmpty()) scheduled.removeAt(0).invoke()

        assertEquals(listOf("sync", "UI", "sync"), events)
    }

    @Test
    fun `reschedules a request made before a sync fails`() {
        val scheduled = mutableListOf<() -> Unit>()
        var syncCount = 0
        lateinit var coalescer: SyncRequestCoalescer
        coalescer = SyncRequestCoalescer({ task -> scheduled.add(task) }) {
            syncCount++
            if (syncCount == 1) {
                coalescer.request()
                error("sync failed")
            }
        }

        coalescer.request()
        val error = runCatching { scheduled.removeAt(0).invoke() }.exceptionOrNull()

        assertEquals("sync failed", error?.message)
        assertEquals(1, scheduled.size)
        scheduled.removeAt(0).invoke()
        assertEquals(2, syncCount)
    }
}
