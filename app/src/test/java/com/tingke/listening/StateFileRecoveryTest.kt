package com.tingke.listening

import com.tingke.listening.data.PersistedState
import com.tingke.listening.data.StateFileRecovery
import com.tingke.listening.data.StateJson
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class StateFileRecoveryTest {

    private fun withDirectory(block: (File) -> Unit) {
        val directory = Files.createTempDirectory("tingke-state-recovery").toFile()
        try {
            block(directory)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun validPrimaryTakesPrecedenceOverBackup() = withDirectory { directory ->
        val primary = File(directory, "tingke-state.json")
        val backup = File(directory, "tingke-state.backup.json")
        val primaryState = PersistedState(onboardingSeen = true, weeklyBudgetMinutes = 120)
        val backupState = PersistedState(onboardingSeen = false, weeklyBudgetMinutes = 240)
        primary.writeText(StateJson.encode(primaryState))
        backup.writeText(StateJson.encode(backupState))

        assertEquals(primaryState, StateFileRecovery.load(primary, backup))
        assertEquals(StateJson.encode(backupState), backup.readText())
    }

    @Test
    fun corruptPrimaryRestoresBackupAndPreservesCorruptFile() = withDirectory { directory ->
        val primary = File(directory, "tingke-state.json")
        val backup = File(directory, "tingke-state.backup.json")
        val recovered = PersistedState(onboardingSeen = true, weeklyBudgetMinutes = 360)
        primary.writeText("{ definitely not valid JSON")
        backup.writeText(StateJson.encode(recovered))

        assertEquals(recovered, StateFileRecovery.load(primary, backup))
        assertEquals(recovered, StateJson.decode(primary.readText()))
        assertTrue(directory.listFiles().orEmpty().any {
            it.name.startsWith("tingke-state.json.corrupt-") && it.readText().startsWith("{ definitely")
        })
        assertEquals(recovered, StateJson.decode(backup.readText()))
    }

    @Test
    fun missingPrimaryRestoresBackup() = withDirectory { directory ->
        val primary = File(directory, "tingke-state.json")
        val backup = File(directory, "tingke-state.backup.json")
        val recovered = PersistedState(onboardingSeen = true, weeklyBudgetMinutes = 480)
        backup.writeText(StateJson.encode(recovered))

        assertEquals(recovered, StateFileRecovery.load(primary, backup))
        assertEquals(recovered, StateJson.decode(primary.readText()))
        assertEquals(recovered, StateJson.decode(backup.readText()))
    }

    @Test
    fun invalidPrimaryAndBackupFallBackToEmptyState() = withDirectory { directory ->
        val primary = File(directory, "tingke-state.json")
        val backup = File(directory, "tingke-state.backup.json")
        primary.writeText("{broken")
        backup.writeText("[also broken")

        assertEquals(PersistedState(), StateFileRecovery.load(primary, backup))
    }

    @Test
    fun malformedSessionArrayMakesSnapshotInvalidInsteadOfSilentlyDroppingHistory() {
        val encoded = StateJson.encode(PersistedState(onboardingSeen = true))
        val root = JSONObject(encoded).apply {
            put("sessions", JSONArray().put("not-a-session-object"))
        }

        assertNull(StateJson.decode(root.toString()))
    }

    @Test
    fun validSnapshotStillDecodesWhenOptionalSessionArrayIsAbsent() {
        val root = JSONObject(StateJson.encode(PersistedState(onboardingSeen = true))).apply {
            remove("sessions")
        }

        val decoded = StateJson.decode(root.toString())
        assertNotNull(decoded)
        assertTrue(decoded!!.sessions.isEmpty())
        assertTrue(decoded.onboardingSeen)
    }

    @Test
    fun wrongTypedSessionsFieldInvalidatesSnapshotButNullLegacyValueIsAccepted() {
        val encoded = StateJson.encode(PersistedState(onboardingSeen = true))
        val invalidValues = listOf<Any>(
            JSONObject().put("x", 1),
            "not-an-array",
            1,
            true,
        )

        for (value in invalidValues) {
            val root = JSONObject(encoded).apply { put("sessions", value) }
            assertNull("sessions=$value", StateJson.decode(root.toString()))
        }

        val nullRoot = JSONObject(encoded).apply { put("sessions", JSONObject.NULL) }
        val decoded = StateJson.decode(nullRoot.toString())
        assertNotNull(decoded)
        assertTrue(decoded!!.sessions.isEmpty())
        assertTrue(decoded.onboardingSeen)
    }

    @Test
    fun clearingCorruptCopiesDoesNotTouchOtherFiles() = withDirectory { directory ->
        val primary = File(directory, "tingke-state.json")
        val corrupt = File(directory, "tingke-state.json.corrupt-1").apply { writeText("{broken") }
        val unrelated = File(directory, "tingke-state.backup.json").apply { writeText("{}") }
        val unrelated2 = File(directory, "notes.txt").apply { writeText("keep") }

        StateFileRecovery.deleteCorruptCopies(primary)

        assertTrue(!corrupt.exists())
        assertTrue(unrelated.exists())
        assertTrue(unrelated2.exists())
    }

    @Test
    fun interruptedReplacementRecoversFromPrimaryRollback() = withDirectory { directory ->
        val primary = File(directory, "tingke-state.json")
        val backup = File(directory, "tingke-state.backup.json")
        val rollback = File(directory, "tingke-state.json.rollback")
        val recovered = PersistedState(onboardingSeen = true, weeklyBudgetMinutes = 300)
        rollback.writeText(StateJson.encode(recovered))

        assertEquals(recovered, StateFileRecovery.load(primary, backup))
        assertEquals(recovered, StateJson.decode(primary.readText()))
        assertTrue(!rollback.exists())
    }

    @Test
    fun interruptedBackupReplacementRecoversFromBackupRollback() = withDirectory { directory ->
        val primary = File(directory, "tingke-state.json").apply { writeText("{broken") }
        val backup = File(directory, "tingke-state.backup.json")
        val backupRollback = File(directory, "tingke-state.backup.json.rollback")
        val recovered = PersistedState(onboardingSeen = true, weeklyBudgetMinutes = 420)
        backupRollback.writeText(StateJson.encode(recovered))

        assertEquals(recovered, StateFileRecovery.load(primary, backup))
        assertEquals(recovered, StateJson.decode(primary.readText()))
        assertTrue(!backupRollback.exists())
        assertTrue(directory.listFiles().orEmpty().any { it.name.startsWith("tingke-state.json.corrupt-") })
    }
}
