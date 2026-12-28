package com.tingke.listening.data

import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Serializes snapshot writes on one draining task. Only the latest snapshot is kept;
 * a newer snapshot that arrived during a failed write is still attempted, while the
 * snapshot that just failed is retained without automatically spinning.
 */
internal class SnapshotSaveScheduler(
    private val enqueue: (() -> Unit) -> Unit,
    private val write: (PersistedState) -> Unit,
    private val onResult: (Throwable?) -> Unit,
) {
    private val pending = AtomicReference<PersistedState?>(null)
    private val saving = AtomicBoolean(false)

    fun submit(snapshot: PersistedState) {
        pending.set(snapshot)
        if (saving.compareAndSet(false, true)) enqueue(::drain)
    }

    fun hasPending(): Boolean = pending.get() != null

    private fun drain() {
        var failedSnapshot: PersistedState? = null
        try {
            while (true) {
                val snapshot = pending.getAndSet(null) ?: break
                try {
                    write(snapshot)
                    onResult(null)
                } catch (error: Exception) {
                    pending.compareAndSet(null, snapshot)
                    onResult(error)
                    failedSnapshot = snapshot
                    break
                }
            }
        } finally {
            saving.set(false)
            // Do not spin on the snapshot that just failed. A newer snapshot that
            // arrived while the write was in flight must still be attempted.
            val queued = pending.get()
            val hasNewerSnapshot = queued != null &&
                (failedSnapshot == null || queued !== failedSnapshot)
            if (hasNewerSnapshot && saving.compareAndSet(false, true)) {
                enqueue(::drain)
            }
        }
    }
}
