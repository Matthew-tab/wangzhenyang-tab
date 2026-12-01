package com.wangzhenyang.expenses

import java.nio.file.Files
import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager
import java.sql.PreparedStatement
import java.sql.ResultSet
import java.time.LocalDate

/** Each mutation is one SQLite transaction. busy_timeout handles short writer contention. */
class SqliteLedger private constructor(private val connection: Connection) : AutoCloseable {
    fun add(draft: ExpenseDraft): Expense {
        connection.prepareStatement("INSERT INTO expenses(date,cents,category,note) VALUES(?,?,?,?)").use {
            it.bind(draft)
            it.executeUpdate()
        }
        val id = connection.createStatement().use { statement ->
            statement.executeQuery("SELECT last_insert_rowid()").use { it.next(); it.getLong(1) }
        }
        return Expense(id, draft)
    }

    fun all(): List<Expense> = connection.createStatement().use { statement ->
        statement.executeQuery("SELECT id,date,cents,category,note FROM expenses ORDER BY date,id").use { rows ->
            buildList { while (rows.next()) add(rows.toExpense()) }
        }
    }

    fun update(id: Long, draft: ExpenseDraft): Expense {
        require(id > 0) { "ID must be a positive integer." }
        connection.prepareStatement("UPDATE expenses SET date=?,cents=?,category=?,note=? WHERE id=?").use {
            it.bind(draft)
            it.setLong(5, id)
            require(it.executeUpdate() == 1) { "Expense $id was not found." }
        }
        return Expense(id, draft)
    }

    fun delete(id: Long) {
        require(id > 0) { "ID must be a positive integer." }
        connection.prepareStatement("DELETE FROM expenses WHERE id=?").use {
            it.setLong(1, id)
            require(it.executeUpdate() == 1) { "Expense $id was not found." }
        }
    }

    override fun close() = connection.close()

    companion object {
        fun open(path: Path): SqliteLedger {
            Files.createDirectories(path.toAbsolutePath().parent)
            val connection = DriverManager.getConnection("jdbc:sqlite:${path.toAbsolutePath()}")
            try {
                initialize(connection)
            } catch (error: java.sql.SQLException) {
                connection.close()
                throw error
            } catch (error: IllegalArgumentException) {
                connection.close()
                throw error
            }
            return SqliteLedger(connection)
        }

        private fun initialize(connection: Connection) {
            connection.createStatement().use { statement ->
                statement.execute("PRAGMA busy_timeout=5000")
                val version = statement.executeQuery("PRAGMA user_version").use { it.next(); it.getInt(1) }
                require(version in 0..1) { "Unsupported database schema version $version." }
                statement.execute("""
                    CREATE TABLE IF NOT EXISTS expenses(
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        date TEXT NOT NULL,
                        cents INTEGER NOT NULL CHECK(cents BETWEEN 1 AND 99999999999),
                        category TEXT NOT NULL,
                        note TEXT NOT NULL
                    )
                """.trimIndent())
                statement.execute("PRAGMA user_version=1")
            }
        }
    }
}

private fun PreparedStatement.bind(draft: ExpenseDraft) {
    setString(1, draft.date.toString())
    setLong(2, draft.cents)
    setString(3, draft.category)
    setString(4, draft.note)
}

private fun ResultSet.toExpense() = Expense(getLong("id"),
    ExpenseDraft(LocalDate.parse(getString("date")), getLong("cents"), getString("category"), getString("note")))
