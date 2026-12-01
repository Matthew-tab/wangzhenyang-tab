package com.wangzhenyang.expenses

import java.nio.file.Path
import java.sql.DriverManager
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class SqliteLedgerTest {
    @TempDir lateinit var folder: Path
    private fun draft(amount: String = "12.30") = ExpenseDraft.parse("2026-12-01", amount, "food", "O'Brien's lunch")

    @Test fun `records survive reopening and notes are parameterized`() {
        val path = folder.resolve("nested/expenses.db")
        val expense = SqliteLedger.open(path).use { it.add(draft()) }
        SqliteLedger.open(path).use { assertEquals(listOf(expense), it.all()) }
    }

    @Test fun `update preserves id and delete does not reuse it`() {
        SqliteLedger.open(folder.resolve("expenses.db")).use { ledger ->
            val first = ledger.add(draft())
            assertEquals(Expense(first.id, draft("20")), ledger.update(first.id, draft("20")))
            ledger.delete(first.id)
            assertEquals(emptyList<Expense>(), ledger.all())
            assertEquals(first.id + 1, ledger.add(draft()).id)
        }
    }

    @Test fun `missing updates and deletes leave other data intact`() {
        SqliteLedger.open(folder.resolve("expenses.db")).use { ledger ->
            val expense = ledger.add(draft())
            assertThrows(IllegalArgumentException::class.java) { ledger.update(999, draft()) }
            assertThrows(IllegalArgumentException::class.java) { ledger.delete(999) }
            assertThrows(IllegalArgumentException::class.java) { ledger.delete(0) }
            assertEquals(listOf(expense), ledger.all())
        }
    }

    @Test fun `two connections do not overwrite each other's records`() {
        val path = folder.resolve("expenses.db")
        SqliteLedger.open(path).use { first ->
            SqliteLedger.open(path).use { second ->
                first.add(draft())
                second.add(draft("5"))
                assertEquals(2, first.all().size)
            }
        }
    }

    @Test fun `future schema versions are rejected`() {
        val path = folder.resolve("future.db")
        DriverManager.getConnection("jdbc:sqlite:$path").use { connection ->
            connection.createStatement().use { it.execute("PRAGMA user_version=99") }
        }
        assertThrows(IllegalArgumentException::class.java) { SqliteLedger.open(path) }
    }

    @Test fun `concurrent writers preserve every committed expense`() {
        val path = folder.resolve("concurrent.db")
        SqliteLedger.open(path).use { first ->
            SqliteLedger.open(path).use { second ->
                insertConcurrently(listOf(first, second))
                val expenses = first.all()
                assertEquals(40, expenses.size)
                assertEquals(40, expenses.map { it.id }.toSet().size)
                assertEquals(4000L, summarize(expenses).total)
            }
        }
    }

    private fun insertConcurrently(ledgers: List<SqliteLedger>) {
        val executor = Executors.newFixedThreadPool(2)
        try {
            val start = CountDownLatch(1)
            val writers = ledgers.map { ledger ->
                executor.submit { start.await(); repeat(20) { ledger.add(draft("1")) } }
            }
            start.countDown()
            writers.forEach { it.get(15, TimeUnit.SECONDS) }
        } finally {
            executor.shutdownNow()
        }
    }

    @Test fun `SQL-like text remains ordinary note data`() {
        val input = ExpenseDraft.parse("2026-12-01", "1", "food", "'); DROP TABLE expenses; --")
        SqliteLedger.open(folder.resolve("injection.db")).use { ledger ->
            ledger.add(input)
            assertEquals(input, ledger.all().single().data)
            assertEquals(2L, ledger.add(draft()).id)
        }
    }
}
