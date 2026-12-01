package com.wangzhenyang.expenses

import java.nio.file.Path
import java.sql.DriverManager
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
}
