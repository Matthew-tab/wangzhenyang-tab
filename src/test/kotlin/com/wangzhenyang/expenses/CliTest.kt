package com.wangzhenyang.expenses

import java.io.PrintWriter
import java.io.StringWriter
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class CliTest {
    @TempDir lateinit var folder: Path

    private fun run(vararg args: String): Pair<Int, String> {
        val text = StringWriter()
        val code = ExpenseCli.execute(arrayOf("--db", folder.resolve("expenses.db").toString(), *args),
            PrintWriter(text, true), PrintWriter(text, true))
        return code to text.toString()
    }

    private fun add() = run("add", "--date", "2026-12-01", "--amount", "12.30",
        "--category", "food", "--note", "Lunch with friends")

    @Test fun `help and version do not create a database`() {
        assertTrue(run("--help").second.contains("Record and review"))
        assertEquals(0, run("--version").first)
        assertTrue(run().second.contains("Usage:"))
        assertFalse(Files.exists(folder.resolve("expenses.db")))
    }

    @Test fun `add list update and delete work through the parser`() {
        assertEquals(0, add().first)
        assertTrue(run("list").second.contains("12.30 | food | Lunch with friends"))
        assertEquals(0, run("update", "1", "--date", "2026-12-02", "--amount", "15", "--category", "travel").first)
        assertTrue(run("list").second.contains("15.00 | travel"))
        assertEquals(0, run("delete", "1").first)
        assertTrue(run("list").second.contains("No expenses found"))
    }

    @Test fun `missing required arguments and unknown commands have exit code two`() {
        assertEquals(2, run("add", "--amount", "12").first)
        assertEquals(2, run("unknown").first)
        assertEquals(2, run("list", "--unknown").first)
    }

    @Test fun `invalid input creates no record or database`() {
        val result = run("add", "--date", "2026-02-30", "--amount", "12", "--category", "food")
        assertEquals(2, result.first)
        assertTrue(result.second.contains("valid ISO date"))
        assertFalse(Files.exists(folder.resolve("expenses.db")))
    }

    @Test fun `missing and malformed ids have exit code two`() {
        add()
        assertEquals(2, run("delete", "999").first)
        assertEquals(2, run("delete", "abc").first)
        assertEquals(2, run("delete", "0").first)
        assertEquals(2, run("update", "0", "--date", "2026-12-01", "--amount", "1", "--category", "food").first)
        assertTrue(run("list").second.contains("1 expense(s)"))
    }

    @Test fun `unusable database paths return a storage error`() {
        val text = StringWriter()
        val code = ExpenseCli.execute(arrayOf("--db", folder.toString(), "list"),
            PrintWriter(text), PrintWriter(text))
        assertEquals(3, code)
        assertTrue(text.toString().contains("Error:"))
    }

    @Test fun `database option works after a subcommand`() {
        val text = StringWriter()
        assertEquals(0, ExpenseCli.execute(arrayOf("list", "--db", folder.resolve("alternate.db").toString()),
            PrintWriter(text), PrintWriter(text)))
        assertTrue(Files.exists(folder.resolve("alternate.db")))
    }

    @Test fun `summary and top use persisted records and filters`() {
        add()
        assertTrue(run("summary", "--month", "2026-12").second.contains("Total: 12.30 CNY across 1 expense(s)."))
        assertTrue(run("summary", "--month", "2026-11").second.contains("Total: 0.00 CNY"))
        assertTrue(run("top", "--category", "FOOD", "--count", "1").second.contains("12.30 | food"))
        assertEquals(2, run("summary", "--month", "bad").first)
        assertEquals(2, run("top", "--count", "0").first)
        assertTrue(run("list", "--category", "travel").second.contains("No expenses found"))
    }
}
