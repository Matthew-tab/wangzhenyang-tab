package com.wangzhenyang.expenses

import java.io.IOException
import java.io.PrintWriter
import java.nio.file.Path
import java.sql.SQLException
import java.util.concurrent.Callable
import kotlin.system.exitProcess
import picocli.CommandLine
import picocli.CommandLine.Command
import picocli.CommandLine.Mixin
import picocli.CommandLine.Option
import picocli.CommandLine.Parameters
import picocli.CommandLine.ParentCommand
import picocli.CommandLine.Spec
import picocli.CommandLine.Model.CommandSpec

fun main(args: Array<String>) {
    exitProcess(ExpenseCli.execute(args))
}

object ExpenseCli {
    // picocli exposes execute(String...); one small argument-array copy is required at this boundary.
    @Suppress("SpreadOperator")
    fun execute(args: Array<String>, out: PrintWriter = PrintWriter(System.out, true),
                err: PrintWriter = PrintWriter(System.err, true)): Int {
        val command = CommandLine(LedgerCommand())
        command.out = out
        command.err = err
        command.setExecutionExceptionHandler { error, _, _ ->
            val code = when (error) {
                is IllegalArgumentException -> 2
                is SQLException, is IOException -> 3
                else -> 1
            }
            err.println("Error: ${error.message ?: "Operation failed."}")
            err.flush()
            code
        }
        return command.execute(*args)
    }
}

@Command(name = "wangzhenyang-tab", mixinStandardHelpOptions = true, version = ["1.0.0"],
    description = ["Record and review expenses in CNY."],
    subcommands = [AddCommand::class, ListCommand::class, UpdateCommand::class, DeleteCommand::class,
        SummaryCommand::class, TopCommand::class])
class LedgerCommand : Runnable {
    @Option(names = ["--db"], description = ["SQLite file (default: \${DEFAULT-VALUE})."],
        scope = CommandLine.ScopeType.INHERIT)
    var database: Path = Path.of("data", "expenses.db")

    @Spec lateinit var spec: CommandSpec

    override fun run() = spec.commandLine().usage(spec.commandLine().out)

    fun withLedger(action: (SqliteLedger, PrintWriter) -> Unit): Int {
        SqliteLedger.open(database).use { action(it, spec.commandLine().out) }
        spec.commandLine().out.flush()
        return 0
    }
}

class ExpenseOptions {
    @Option(names = ["--date"], required = true, description = ["Expense date as YYYY-MM-DD."])
    lateinit var date: String

    @Option(names = ["--amount"], required = true, description = ["Positive CNY amount, at most 2 decimal places."])
    lateinit var amount: String

    @Option(names = ["--category"], required = true, description = ["Category, for example food or transport."])
    lateinit var category: String

    @Option(names = ["--note"], description = ["Optional description, at most 200 characters."])
    var note: String = ""

    fun draft(): ExpenseDraft = ExpenseDraft.parse(date, amount, category, note)
}

@Command(name = "add", mixinStandardHelpOptions = true, description = ["Add an expense."])
class AddCommand : Callable<Int> {
    @ParentCommand lateinit var parent: LedgerCommand
    @Mixin lateinit var options: ExpenseOptions
    override fun call(): Int {
        val draft = options.draft()
        return parent.withLedger { ledger, out ->
            val expense = ledger.add(draft)
            out.println("Added expense ${expense.id}: ${formatMoney(draft.cents)} CNY (${draft.category}).")
        }
    }
}

@Command(name = "list", mixinStandardHelpOptions = true, description = ["List expenses in date and ID order."])
class ListCommand : Callable<Int> {
    @ParentCommand lateinit var parent: LedgerCommand
    @Mixin lateinit var filters: FilterOptions
    override fun call(): Int {
        val filter = filters.filter()
        return parent.withLedger { ledger, out -> printExpenses(ExpenseIndex(ledger.all()).find(filter), out) }
    }
}

@Command(name = "update", mixinStandardHelpOptions = true, description = ["Replace an expense, preserving its ID."])
class UpdateCommand : Callable<Int> {
    @ParentCommand lateinit var parent: LedgerCommand
    @Parameters(index = "0", description = ["ID of the expense to replace."]) var id: Long = 0
    @Mixin lateinit var options: ExpenseOptions
    override fun call(): Int {
        val draft = options.draft()
        require(id > 0) { "ID must be a positive integer." }
        return parent.withLedger { ledger, out ->
            ledger.update(id, draft)
            out.println("Updated expense $id.")
        }
    }
}

@Command(name = "delete", mixinStandardHelpOptions = true, description = ["Delete an expense by ID."])
class DeleteCommand : Callable<Int> {
    @ParentCommand lateinit var parent: LedgerCommand
    @Parameters(index = "0", description = ["ID of the expense to delete."]) var id: Long = 0
    override fun call(): Int {
        require(id > 0) { "ID must be a positive integer." }
        return parent.withLedger { ledger, out ->
            ledger.delete(id)
            out.println("Deleted expense $id.")
        }
    }
}

fun printExpenses(expenses: List<Expense>, out: PrintWriter) {
    if (expenses.isEmpty()) {
        out.println("No expenses found.")
        return
    }
    out.println("ID | DATE | AMOUNT (CNY) | CATEGORY | NOTE")
    expenses.forEach {
        out.println("${it.id} | ${it.data.date} | ${formatMoney(it.data.cents)} | " +
            "${it.data.category} | ${it.data.note}")
    }
    out.println("${expenses.size} expense(s).")
}
