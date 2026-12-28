package com.tingke.listening

import com.tingke.listening.data.PersistedState
import com.tingke.listening.data.SnapshotSaveScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class SnapshotSaveSchedulerTest {

    private class ManualQueue {
        private val tasks = ArrayDeque<() -> Unit>()

        fun enqueue(task: () -> Unit) {
            tasks.addLast(task)
        }

        fun runAll() {
            while (tasks.isNotEmpty()) tasks.removeFirst()()
        }
    }

    @Test
    fun failedWriteIsRetainedWithoutSpinningAndNextSubmitRetries() {
        val queue = ManualQueue()
        val written = mutableListOf<PersistedState>()
        val results = mutableListOf<Throwable?>()
        var fail = true
        val scheduler = SnapshotSaveScheduler(
            enqueue = queue::enqueue,
            write = { snapshot ->
                if (fail) throw IOException("disk full")
                written += snapshot
            },
            onResult = { results += it },
        )
        val first = PersistedState(onboardingSeen = true, weeklyBudgetMinutes = 60)
        val second = first.copy(weeklyBudgetMinutes = 120)

        scheduler.submit(first)
        queue.runAll()

        assertTrue(written.isEmpty())
        assertTrue(scheduler.hasPending())
        assertEquals(1, results.size)
        assertTrue(results.single() is IOException)

        // The failed snapshot is retained, but no automatic retry loop was scheduled.
        queue.runAll()
        assertEquals(1, results.size)

        fail = false
        scheduler.submit(second)
        queue.runAll()

        assertEquals(listOf(second), written)
        assertFalse(scheduler.hasPending())
        assertNull(results.last())
    }

    @Test
    fun newerSnapshotQueuedDuringFailedWriteIsAttemptedWithoutAnotherSubmit() {
        val queue = ManualQueue()
        val written = mutableListOf<PersistedState>()
        val results = mutableListOf<Throwable?>()
        val first = PersistedState(onboardingSeen = true, weeklyBudgetMinutes = 60)
        val second = first.copy(weeklyBudgetMinutes = 120)
        lateinit var scheduler: SnapshotSaveScheduler
        scheduler = SnapshotSaveScheduler(
            enqueue = queue::enqueue,
            write = { snapshot ->
                if (snapshot === first) {
                    scheduler.submit(second)
                    throw IOException("disk full")
                }
                written += snapshot
            },
            onResult = { results += it },
        )

        scheduler.submit(first)
        queue.runAll()

        assertEquals(listOf(second), written)
        assertFalse(scheduler.hasPending())
        assertEquals(1, results.count { it != null })
        assertNull(results.last())
    }

    @Test
    fun newerSnapshotQueuedDuringSuccessfulWriteIsDrainedInOrder() {
        val queue = ManualQueue()
        val written = mutableListOf<PersistedState>()
        val results = mutableListOf<Throwable?>()
        val first = PersistedState(onboardingSeen = true, weeklyBudgetMinutes = 60)
        val second = first.copy(weeklyBudgetMinutes = 120)
        lateinit var scheduler: SnapshotSaveScheduler
        scheduler = SnapshotSaveScheduler(
            enqueue = queue::enqueue,
            write = { snapshot ->
                if (snapshot === first) scheduler.submit(second)
                written += snapshot
            },
            onResult = { results += it },
        )

        scheduler.submit(first)
        queue.runAll()

        assertEquals(listOf(first, second), written)
        assertFalse(scheduler.hasPending())
        assertTrue(results.all { it == null })
    }
}
