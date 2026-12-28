package com.tingke.listening.data

import java.io.File
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Writes a validated snapshot while preserving the last known-good primary/backup pair.
 * File operations are injectable so JVM tests can fail individual stages deterministically.
 */
internal class AtomicStateFileWriter(
    private val stateFile: File,
    private val backupFile: File,
    private val files: StateFileOperations = RealStateFileOperations,
) {
    fun write(snapshot: PersistedState) {
        val directory = stateFile.parentFile ?: error("State directory is unavailable")
        val encoded = StateJson.encode(snapshot)
        val stagedPrimary = File(directory, "${stateFile.name}.tmp")
        val stagedBackup = File(directory, "${backupFile.name}.tmp")

        try {
            files.writeSynced(stagedPrimary, encoded)
            // A corrupt primary must never replace the last known-good backup.
            if (files.readValidState(stateFile) != null) {
                files.copySynced(stateFile, stagedBackup)
                files.replaceFile(stagedBackup, backupFile)
            }
            files.replaceFile(stagedPrimary, stateFile)
        } finally {
            files.delete(stagedPrimary)
            files.delete(stagedBackup)
        }
    }
}

internal interface StateFileOperations {
    fun writeSynced(file: File, content: String)
    fun copySynced(source: File, destination: File)
    fun readValidState(file: File): PersistedState?
    fun replaceFile(staged: File, target: File)
    fun delete(file: File)
}

internal object RealStateFileOperations : StateFileOperations {
    override fun writeSynced(file: File, content: String) {
        FileOutputStream(file, false).use { stream ->
            stream.write(content.toByteArray(Charsets.UTF_8))
            stream.flush()
            stream.fd.sync()
        }
    }

    override fun copySynced(source: File, destination: File) {
        FileOutputStream(destination, false).use { output ->
            source.inputStream().use { input -> input.copyTo(output) }
            output.flush()
            output.fd.sync()
        }
    }

    override fun readValidState(file: File): PersistedState? {
        if (!file.isFile) return null
        return try { StateJson.decode(file.readText()) } catch (_: Exception) { null }
    }

    override fun replaceFile(staged: File, target: File) {
        try {
            Files.move(staged.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            return
        } catch (_: AtomicMoveNotSupportedException) {
            // Fall through to rollback-based same-directory rename.
        }

        val rollback = File(target.parentFile, "${target.name}.rollback")
        if (rollback.exists() && !rollback.delete()) error("Cannot clear stale rollback file for ${target.name}")
        val hadTarget = target.exists()
        if (hadTarget && !target.renameTo(rollback)) error("Cannot stage existing ${target.name} for replacement")
        if (!staged.renameTo(target)) {
            if (hadTarget && !rollback.renameTo(target)) error("Replacement failed and previous ${target.name} could not be restored")
            error("Cannot promote staged file to ${target.name}")
        }
        if (hadTarget && !rollback.delete()) {
            // A stale rollback is safer than risking the successfully replaced target.
        }
    }

    override fun delete(file: File) { file.delete() }
}
