package com.tingke.listening

import com.tingke.listening.data.AtomicStateFileWriter
import com.tingke.listening.data.PersistedState
import com.tingke.listening.data.RealStateFileOperations
import com.tingke.listening.data.StateFileOperations
import com.tingke.listening.data.StateJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException
import java.nio.file.Files

class AtomicStateFileWriterTest {
    private fun withDirectory(block: (File, File, File) -> Unit) {
        val directory = Files.createTempDirectory("tingke-atomic-write").toFile()
        try {
            block(directory, File(directory, "state.json"), File(directory, "backup.json"))
        } finally {
            directory.deleteRecursively()
        }
    }

    private class FailingOperations(
        private val failWrite: Boolean = false,
        private val failReplaceTarget: String? = null,
    ) : StateFileOperations by RealStateFileOperations {
        override fun writeSynced(file: File, content: String) {
            if (failWrite) throw IOException("injected write failure")
            RealStateFileOperations.writeSynced(file, content)
        }

        override fun replaceFile(staged: File, target: File) {
            if (target.name == failReplaceTarget) throw IOException("injected replace failure")
            RealStateFileOperations.replaceFile(staged, target)
        }
    }

    @Test
    fun successfulSecondWriteRotatesPreviousPrimaryIntoBackup() = withDirectory { _, primary, backup ->
        val first = PersistedState(onboardingSeen = true, weeklyBudgetMinutes = 60)
        val second = PersistedState(onboardingSeen = true, weeklyBudgetMinutes = 120)
        AtomicStateFileWriter(primary, backup).write(first)
        AtomicStateFileWriter(primary, backup).write(second)

        assertEquals(second, StateJson.decode(primary.readText()))
        assertEquals(first, StateJson.decode(backup.readText()))
    }

    @Test
    fun corruptPrimaryDoesNotOverwriteValidBackup() = withDirectory { _, primary, backup ->
        val recovered = PersistedState(onboardingSeen = true, weeklyBudgetMinutes = 180)
        val next = PersistedState(onboardingSeen = true, weeklyBudgetMinutes = 240)
        primary.writeText("{corrupt")
        backup.writeText(StateJson.encode(recovered))

        AtomicStateFileWriter(primary, backup).write(next)

        assertEquals(next, StateJson.decode(primary.readText()))
        assertEquals(recovered, StateJson.decode(backup.readText()))
    }

    @Test
    fun stagingWriteFailurePreservesBothKnownGoodFilesAndCleansTemporaryFiles() = withDirectory { directory, primary, backup ->
        val oldPrimary = PersistedState(onboardingSeen = true, weeklyBudgetMinutes = 60)
        val oldBackup = PersistedState(onboardingSeen = true, weeklyBudgetMinutes = 30)
        primary.writeText(StateJson.encode(oldPrimary))
        backup.writeText(StateJson.encode(oldBackup))

        try {
            AtomicStateFileWriter(primary, backup, FailingOperations(failWrite = true))
                .write(PersistedState(weeklyBudgetMinutes = 90))
            throw AssertionError("expected injected failure")
        } catch (_: IOException) { }

        assertEquals(oldPrimary, StateJson.decode(primary.readText()))
        assertEquals(oldBackup, StateJson.decode(backup.readText()))
        assertFalse(File(directory, "state.json.tmp").exists())
        assertFalse(File(directory, "backup.json.tmp").exists())
    }

    @Test
    fun backupPromotionFailureDoesNotChangePrimaryOrExistingBackup() = withDirectory { directory, primary, backup ->
        val oldPrimary = PersistedState(onboardingSeen = true, weeklyBudgetMinutes = 60)
        val oldBackup = PersistedState(onboardingSeen = true, weeklyBudgetMinutes = 30)
        primary.writeText(StateJson.encode(oldPrimary))
        backup.writeText(StateJson.encode(oldBackup))

        try {
            AtomicStateFileWriter(primary, backup, FailingOperations(failReplaceTarget = "backup.json"))
                .write(PersistedState(weeklyBudgetMinutes = 90))
            throw AssertionError("expected injected failure")
        } catch (_: IOException) { }

        assertEquals(oldPrimary, StateJson.decode(primary.readText()))
        assertEquals(oldBackup, StateJson.decode(backup.readText()))
        assertFalse(File(directory, "state.json.tmp").exists())
        assertFalse(File(directory, "backup.json.tmp").exists())
    }

    @Test
    fun primaryPromotionFailureLeavesOldPrimaryAndNewBackupRecoverable() = withDirectory { directory, primary, backup ->
        val oldPrimary = PersistedState(onboardingSeen = true, weeklyBudgetMinutes = 60)
        primary.writeText(StateJson.encode(oldPrimary))

        try {
            AtomicStateFileWriter(primary, backup, FailingOperations(failReplaceTarget = "state.json"))
                .write(PersistedState(weeklyBudgetMinutes = 90))
            throw AssertionError("expected injected failure")
        } catch (_: IOException) { }

        assertEquals(oldPrimary, StateJson.decode(primary.readText()))
        assertEquals(oldPrimary, StateJson.decode(backup.readText()))
        assertFalse(File(directory, "state.json.tmp").exists())
        assertFalse(File(directory, "backup.json.tmp").exists())
    }

    @Test
    fun aLaterSuccessfulWriteCanProceedAfterFailedPromotion() = withDirectory { _, primary, backup ->
        val original = PersistedState(onboardingSeen = true, weeklyBudgetMinutes = 60)
        val next = PersistedState(onboardingSeen = true, weeklyBudgetMinutes = 120)
        primary.writeText(StateJson.encode(original))

        runCatching {
            AtomicStateFileWriter(primary, backup, FailingOperations(failReplaceTarget = "state.json")).write(next)
        }
        AtomicStateFileWriter(primary, backup).write(next)

        assertEquals(next, StateJson.decode(primary.readText()))
        assertEquals(original, StateJson.decode(backup.readText()))
    }
}
