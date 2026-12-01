package com.wangzhenyang.expenses

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeParseException
import java.util.Locale
import java.util.PriorityQueue
import java.util.TreeMap
import java.util.concurrent.Callable
import picocli.CommandLine.Command
import picocli.CommandLine.Mixin
import picocli.CommandLine.Option
import picocli.CommandLine.ParentCommand

data class ExpenseFilter(val month: YearMonth? = null, val category: String? = null)
data class ExpenseSummary(val count: Int, val total: Long, val categories: Map<String, Long>)

/** A sorted date index supports inclusive month ranges and deterministic date order. */
class ExpenseIndex(expenses: List<Expense>) {
    private val dates = TreeMap<LocalDate, MutableList<Expense>>()

    init {
        expenses.sortedBy { it.id }.forEach { dates.getOrPut(it.data.date) { mutableListOf() }.add(it) }
    }

    fun find(filter: ExpenseFilter): List<Expense> {
        val month = filter.month
        val entries = if (month == null) dates else dates.subMap(month.atDay(1), true, month.atEndOfMonth(), true)
        return entries.values.flatten().filter { filter.category == null || it.data.category == filter.category }
    }
}

fun summarize(expenses: List<Expense>): ExpenseSummary {
    val categories = sortedMapOf<String, Long>()
    expenses.forEach { categories[it.data.category] = Math.addExact(categories[it.data.category] ?: 0, it.data.cents) }
    return ExpenseSummary(expenses.size, categories.values.fold(0L, Math::addExact), categories)
}

/** Keep only k candidates in a min-heap, then sort those candidates for display. */
fun largestExpenses(expenses: List<Expense>, count: Int): List<Expense> {
    require(count in 1..100) { "Count must be between 1 and 100." }
    val order = compareBy<Expense> { it.data.cents }.thenByDescending { it.id }
    val candidates = PriorityQueue(order)
    expenses.forEach {
        candidates.add(it)
        if (candidates.size > count) candidates.poll()
    }
    return candidates.sortedWith(order.reversed())
}

class FilterOptions {
    @Option(names = ["--month"], description = ["Filter by YYYY-MM."])
    var month: String? = null
    @Option(names = ["--category"], description = ["Filter by category, case insensitive."])
    var category: String? = null

    fun filter(): ExpenseFilter {
        val parsedMonth = month?.let {
            try {
                YearMonth.parse(it)
            } catch (error: DateTimeParseException) {
                throw IllegalArgumentException("Month must be a valid YYYY-MM value.", error)
            }
        }
        val parsedCategory = category?.trim()?.lowercase(Locale.ROOT)
        require(parsedCategory == null || parsedCategory.isNotBlank()) { "Category filter must not be blank." }
        return ExpenseFilter(parsedMonth, parsedCategory)
    }
}

@Command(name = "summary", mixinStandardHelpOptions = true, description = ["Show count and category totals in CNY."])
class SummaryCommand : Callable<Int> {
    @ParentCommand lateinit var parent: LedgerCommand
    @Mixin lateinit var filters: FilterOptions
    override fun call(): Int {
        val filter = filters.filter()
        return parent.withLedger { ledger, out ->
            val summary = summarize(ExpenseIndex(ledger.all()).find(filter))
            out.println("Period: ${filter.month ?: "all dates"}")
            out.println("CATEGORY | TOTAL (CNY)")
            summary.categories.forEach { (category, cents) -> out.println("$category | ${formatMoney(cents)}") }
            out.println("Total: ${formatMoney(summary.total)} CNY across ${summary.count} expense(s).")
        }
    }
}

@Command(name = "top", mixinStandardHelpOptions = true,
    description = ["Show largest expenses; ties use the lower ID first."])
class TopCommand : Callable<Int> {
    @ParentCommand lateinit var parent: LedgerCommand
    @Mixin lateinit var filters: FilterOptions
    @Option(names = ["--count"], description = ["Number of results, 1-100 (default: \${DEFAULT-VALUE})."])
    var count: Int = 3
    override fun call(): Int {
        val filter = filters.filter()
        require(count in 1..100) { "Count must be between 1 and 100." }
        return parent.withLedger { ledger, out ->
            printExpenses(largestExpenses(ExpenseIndex(ledger.all()).find(filter), count), out)
        }
    }
}
