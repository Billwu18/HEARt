package com.tingke.listening

import com.tingke.listening.data.DiagnosticsLog
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class DiagnosticsLogTest {

    @After
    fun tearDown() {
        DiagnosticsLog.resetForTest()
    }

    private fun tempFile(): File = File(Files.createTempDirectory("tingke-diag").toFile(), DiagnosticsLog.FILE_NAME)

    @Test
    fun eventsArePersistedLocallyWithSanitizedDetail() {
        val file = tempFile()
        DiagnosticsLog.initForTest(file, 32 * 1024)
        DiagnosticsLog.event("service", "command", "PAUSE\nnext line\r\t")
        DiagnosticsLog.event("state", "recovered", "source=backup sessions=3")

        val text = DiagnosticsLog.snapshot()
        assertTrue(text.contains("service | command | PAUSE next line"))
        assertTrue(text.contains("state | recovered | source=backup sessions=3"))
        assertFalse(text.contains("\nnext line"))
    }

    @Test
    fun journalIsCappedAndDropsOldestLinesFirst() {
        val file = tempFile()
        DiagnosticsLog.initForTest(file, 600)
        for (i in 0 until 80) {
            DiagnosticsLog.event("status", "tick_$i", "x".repeat(80))
        }

        val text = DiagnosticsLog.snapshot()
        assertTrue("journal should be bounded", file.length() <= 600)
        assertTrue(text.contains("tick_79"))
        assertFalse(text.contains("tick_0 |"))
    }

    @Test
    fun loggingIsANoOpBeforeInitialization() {
        assertTrue(DiagnosticsLog.snapshot().isEmpty())
        DiagnosticsLog.event("service", "create")
        assertTrue(DiagnosticsLog.snapshot().isEmpty())
    }
}
