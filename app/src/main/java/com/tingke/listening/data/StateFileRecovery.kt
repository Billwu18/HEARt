package com.tingke.listening.data

import java.io.File

/**
 * Loads the newest trustworthy local snapshot and, when needed, restores the primary
 * file from the last known-good backup or a rollback left by interrupted replacement.
 * The backup is never moved or overwritten here.
 */
internal object StateFileRecovery {

    fun load(primaryFile: File, backupFile: File): PersistedState {
        readValid(primaryFile)?.let {
            DiagnosticsLog.event("state", "primary_valid")
            return it
        }

        val candidates = listOf(
            backupFile to false,
            File(primaryFile.parentFile, "${primaryFile.name}.rollback") to true,
            File(backupFile.parentFile, "${backupFile.name}.rollback") to true,
        )
        for ((sourceFile, removeSource) in candidates) {
            val state = readValid(sourceFile) ?: continue
            val source = when {
                sourceFile == backupFile -> "backup"
                sourceFile.name == "${primaryFile.name}.rollback" -> "primary_rollback"
                else -> "backup_rollback"
            }
            restorePrimary(primaryFile, sourceFile, removeSource)
            DiagnosticsLog.event("state", "recovered", "source=$source sessions=${state.sessions.size}")
            return state
        }
        DiagnosticsLog.event("state", "no_valid_snapshot")
        return PersistedState()
    }

    private fun readValid(file: File): PersistedState? {
        if (!file.isFile) return null
        return try {
            StateJson.decode(file.readText())
        } catch (_: Exception) {
            null
        }
    }

    private fun restorePrimary(primaryFile: File, sourceFile: File, removeSource: Boolean) {
        val directory = primaryFile.parentFile ?: return
        val restoreFile = File(directory, "${primaryFile.name}.restore.tmp")
        val corruptFile = nextCorruptFile(primaryFile)

        try {
            sourceFile.copyTo(restoreFile, overwrite = true)

            // Keep the damaged primary for diagnosis. If it cannot be moved aside,
            // leave it untouched; the recovered in-memory state is still usable.
            val hadPrimary = primaryFile.exists()
            if (hadPrimary && !primaryFile.renameTo(corruptFile)) {
                restoreFile.delete()
                DiagnosticsLog.event("state", "recovery_restore_deferred", "primary_rename_failed")
                return
            }

            if (restoreFile.renameTo(primaryFile)) {
                if (removeSource) sourceFile.delete()
            } else {
                // The recovery source remains intact. Try to put the original file back too.
                DiagnosticsLog.event("state", "recovery_restore_failed", "promote_failed")
                if (hadPrimary && corruptFile.exists()) {
                    corruptFile.renameTo(primaryFile)
                }
                restoreFile.delete()
            }
        } catch (_: Exception) {
            DiagnosticsLog.event("state", "recovery_restore_failed", "exception")
            restoreFile.delete()
            if (corruptFile.exists() && !primaryFile.exists()) {
                corruptFile.renameTo(primaryFile)
            }
        }
    }

    private fun nextCorruptFile(primaryFile: File): File {
        val directory = primaryFile.parentFile ?: return File("${primaryFile.name}.corrupt")
        var suffix = System.currentTimeMillis()
        var candidate = File(directory, "${primaryFile.name}.corrupt-$suffix")
        while (candidate.exists()) {
            suffix += 1
            candidate = File(directory, "${primaryFile.name}.corrupt-$suffix")
        }
        return candidate
    }

    /** Removes recovery copies of recorded history when the user clears all local data. */
    fun deleteCorruptCopies(primaryFile: File) {
        val directory = primaryFile.parentFile ?: return
        val prefix = "${primaryFile.name}.corrupt-"
        directory.listFiles()
            ?.filter { it.isFile && it.name.startsWith(prefix) }
            ?.forEach { it.delete() }
    }
}
