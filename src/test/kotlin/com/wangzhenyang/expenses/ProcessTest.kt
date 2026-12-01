package com.wangzhenyang.expenses

import java.nio.file.Path
import java.util.concurrent.TimeUnit
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class ProcessTest {
    @TempDir lateinit var folder: Path

    private fun execute(arguments: List<String>): Pair<Int, String> {
        val java = Path.of(System.getProperty("java.home"), "bin", "java").toString()
        val command = listOf(java, "-cp", System.getProperty("app.classpath"),
            "com.wangzhenyang.expenses.MainKt", "--db", folder.resolve("process.db").toString()) + arguments
        val process = ProcessBuilder(command).redirectErrorStream(true).start()
        if (!process.waitFor(20, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            throw AssertionError("CLI process exceeded 20 seconds")
        }
        return process.exitValue() to process.inputStream.bufferedReader().readText()
    }

    @Test fun `separate Java processes preserve data and return real exit codes`() {
        val added = execute(listOf("add", "--date", "2026-12-01", "--amount", "0.10", "--category", "food"))
        assertEquals(0, added.first)
        val listed = execute(listOf("list"))
        assertEquals(0, listed.first)
        assertTrue(listed.second.contains("0.10 | food"))
        val rejected = execute(listOf("delete", "999"))
        assertEquals(2, rejected.first)
        assertTrue(rejected.second.contains("not found"))
    }
}
