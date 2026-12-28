package com.tingke.listening.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Process-wide single source of truth. All state mutations happen on the main
 * thread (UI, foreground service, notification action); persistence runs on one
 * background executor using atomic temp-file replacement in the app's private
 * files directory. Nothing here ever leaves the app sandbox.
 */
object TingkeStore {

    private val lock = Any()
    private lateinit var stateFile: File
    private lateinit var backupFile: File
    private var initialized = false

    private val _state = MutableStateFlow(PersistedState())
    val state: StateFlow<PersistedState> = _state

    /**
     * Non-null while the latest snapshot could not be persisted. The in-memory
     * state remains available, but callers should surface this degraded state.
     */
    private val _persistenceError = MutableStateFlow<String?>(null)
    val persistenceError: StateFlow<String?> = _persistenceError

    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "tingke-store").apply { isDaemon = true }
    }
    private val pending = AtomicReference<PersistedState?>(null)
    private val saving = AtomicBoolean(false)

    fun init(context: Context) {
        if (initialized) return
        synchronized(lock) {
            if (initialized) return
            val dir = context.applicationContext.filesDir
            stateFile = File(dir, "tingke-state.json")
            backupFile = File(dir, "tingke-state.backup.json")
            val loaded = StateFileRecovery.load(stateFile, backupFile)
            _state.value = loaded
            initialized = true
            val pruned = Retention.prune(loaded, System.currentTimeMillis())
            if (pruned != loaded) update { pruned }
        }
    }

    /** Returns true when the state actually changed. */
    fun update(save: Boolean = true, transform: (PersistedState) -> PersistedState): Boolean {
        val next: PersistedState
        synchronized(lock) {
            val cur = _state.value
            next = transform(cur)
            if (next == cur) return false
            _state.value = next
        }
        if (save) scheduleSave(next)
        return true
    }

    /** Ask the saver to pick up the latest in-memory state (used after unsaved ticks). */
    fun persistCurrent() {
        if (!initialized) return
        scheduleSave(_state.value)
    }

    /** Explicit retry for a previously failed write, always using the newest state. */
    fun retryPersistence() {
        if (!initialized) return
        scheduleSave(_state.value)
    }

    /**
     * Best-effort bounded flush for service teardown. The single-thread executor
     * orders this barrier after any already scheduled drain. It never blocks
     * indefinitely; false means data is still pending or the last write failed.
     */
    fun flush(timeoutMs: Long = 500L): Boolean {
        if (!initialized) return true
        scheduleSave(_state.value)
        val barrier = CountDownLatch(1)
        return try {
            executor.execute { barrier.countDown() }
            barrier.await(timeoutMs.coerceAtLeast(0L), TimeUnit.MILLISECONDS) &&
                pending.get() == null && _persistenceError.value == null
        } catch (_: Exception) {
            false
        }
    }

    fun applyImport(payload: ImportPayload) {
        update { current -> ExportCodec.applyImport(current, payload) }
    }

    /** Clears all recorded history and weekly choices; keeps onboarding and starts in a paused state. */
    fun clearAllData() {
        update { current ->
            current.copy(
                sessions = emptyList(),
                days = emptyMap(),
                breaks = emptyList(),
                feelings = emptyList(),
                pauseInviteOn = false,
                statsPaused = true,
                weeklyAnchor = null,
                weeklyAnchorWeek = null,
                weeklyOptOutWeek = null,
                lastObservedAt = null,
                volumeCalibrations = emptyList(),
            )
        }
        if (initialized) StateFileRecovery.deleteCorruptCopies(stateFile)
    }

    fun addBreak(nowMs: Long = System.currentTimeMillis()): BreakRecord {
        val record = BreakRecord("br-${nowMs}-${(0..9999).random()}", nowMs, BREAK_SECONDS)
        update { current -> current.copy(breaks = current.breaks + record) }
        return record
    }

    /** Undo a self-reported break; removes only the matching record and never touches sessions. */
    fun removeBreak(id: String) {
        update { current -> current.copy(breaks = current.breaks.filterNot { it.id == id }) }
    }

    /** v0.7.0: one latest calibration profile per headphone key; older profiles for other keys stay. */
    fun upsertVolumeCalibration(profile: VolumeCalibrationProfile) {
        if (!VolumeCalibrationMath.profileIsValid(profile)) return
        update { current ->
            val others = current.volumeCalibrations.filterNot { it.deviceKey == profile.deviceKey }
            current.copy(volumeCalibrations = (others + profile).takeLast(VolumeCalibrationProfile.MAX_PROFILES))
        }
    }

    fun removeVolumeCalibration(deviceKey: String) {
        update { current ->
            current.copy(volumeCalibrations = current.volumeCalibrations.filterNot { it.deviceKey == deviceKey })
        }
    }

    /** Deducts the fixed UI sample deduction from a closed session; the raw estimate is untouched. */
    fun applyCorrection(sessionId: String, deductionMs: Long, reason: String) {
        update { current ->
            current.copy(sessions = current.sessions.map { s ->
                if (s.id != sessionId || s.endMs == null) s
                else {
                    val allowed = deductionMs.coerceIn(0L, (s.countedMs - s.correctedMs).coerceAtLeast(0L))
                    if (allowed <= 0L) s
                    else s.copy(
                        correctedMs = s.correctedMs + allowed,
                        correctionReason = reason.take(MAX_CORRECTION_REASON),
                    )
                }
            })
        }
    }

    fun undoCorrection(sessionId: String) {
        update { current ->
            current.copy(sessions = current.sessions.map { s ->
                if (s.id == sessionId) s.copy(correctedMs = 0L, correctionReason = null) else s
            })
        }
    }

    /**
     * Adds or replaces the single subjective feeling record for a closed session.
     * Values are clamped to 0..2. This never changes the raw session estimate.
     */
    fun setFeeling(
        sessionId: String,
        ringing: Int,
        muffled: Int,
        fullness: Int,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean {
        val r = ringing.coerceIn(0, MAX_FEELING_LEVEL)
        val m = muffled.coerceIn(0, MAX_FEELING_LEVEL)
        val f = fullness.coerceIn(0, MAX_FEELING_LEVEL)
        return update { current ->
            val session = current.sessions.firstOrNull { it.id == sessionId && it.endMs != null }
            if (session == null) {
                current
            } else {
                val existing = current.feelings.firstOrNull { it.sessionId == sessionId }
                val record = HearingFeeling(
                    id = existing?.id ?: "feel-$sessionId",
                    sessionId = sessionId,
                    atMs = nowMs,
                    ringing = r,
                    muffled = m,
                    fullness = f,
                )
                current.copy(feelings = current.feelings.filter { it.sessionId != sessionId } + record)
            }
        }
    }

    fun removeFeeling(sessionId: String) {
        update { current -> current.copy(feelings = current.feelings.filter { it.sessionId != sessionId }) }
    }

    private fun scheduleSave(snapshot: PersistedState) {
        if (!initialized) return
        pending.set(snapshot)
        if (saving.compareAndSet(false, true)) {
            executor.execute { drain() }
        }
    }

    private fun drain() {
        var failedSnapshot: PersistedState? = null
        try {
            while (true) {
                val snapshot = pending.getAndSet(null) ?: break
                try {
                    writeAtomic(snapshot)
                    _persistenceError.value = null
                } catch (error: Exception) {
                    // Do not lose the failed snapshot. A newer queued snapshot wins.
                    pending.compareAndSet(null, snapshot)
                    _persistenceError.value = error.javaClass.simpleName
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
                executor.execute { drain() }
            }
        }
    }

    private fun writeAtomic(snapshot: PersistedState) {
        if (!initialized) return
        val directory = stateFile.parentFile ?: error("State directory is unavailable")
        val encoded = StateJson.encode(snapshot)
        val stagedPrimary = File(directory, "${stateFile.name}.tmp")
        val stagedBackup = File(directory, "${backupFile.name}.tmp")

        writeSynced(stagedPrimary, encoded)

        try {
            // Preserve only a decodable previous primary as backup. A corrupt file
            // must not overwrite the last known-good backup during a later save.
            val previous = try {
                if (stateFile.isFile) StateJson.decode(stateFile.readText()) else null
            } catch (_: Exception) {
                null
            }
            if (previous != null) {
                copySynced(stateFile, stagedBackup)
                replaceFile(stagedBackup, backupFile)
            }
            replaceFile(stagedPrimary, stateFile)
        } finally {
            stagedPrimary.delete()
            stagedBackup.delete()
        }
    }

    private fun writeSynced(file: File, content: String) {
        FileOutputStream(file, false).use { stream ->
            stream.write(content.toByteArray(Charsets.UTF_8))
            stream.flush()
            stream.fd.sync()
        }
    }

    private fun copySynced(source: File, destination: File) {
        FileOutputStream(destination, false).use { output ->
            source.inputStream().use { input -> input.copyTo(output) }
            output.flush()
            output.fd.sync()
        }
    }

    /**
     * Prefer an atomic same-directory replacement. On filesystems that do not
     * support it, move the old target aside and restore it if promotion fails.
     * Never delete the only known-good copy before the staged file is ready.
     */
    private fun replaceFile(staged: File, target: File) {
        try {
            Files.move(
                staged.toPath(),
                target.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
            return
        } catch (_: AtomicMoveNotSupportedException) {
            // Fall through to the rollback-based same-directory rename path.
        }

        val rollback = File(target.parentFile, "${target.name}.rollback")
        if (rollback.exists() && !rollback.delete()) {
            error("Cannot clear stale rollback file for ${target.name}")
        }
        val hadTarget = target.exists()
        if (hadTarget && !target.renameTo(rollback)) {
            error("Cannot stage existing ${target.name} for replacement")
        }
        if (!staged.renameTo(target)) {
            if (hadTarget && !rollback.renameTo(target)) {
                error("Replacement failed and previous ${target.name} could not be restored")
            }
            error("Cannot promote staged file to ${target.name}")
        }
        if (hadTarget && !rollback.delete()) {
            // The new target is valid; a stale rollback copy is harmless and
            // preferable to risking the successfully replaced primary.
        }
    }
}
