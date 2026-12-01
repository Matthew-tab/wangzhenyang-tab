package com.wangzhenyang.expenses

import java.time.YearMonth
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class ReportsTest {
    private fun expense(id: Long, date: String, amount: String, category: String = "food") =
        Expense(id, ExpenseDraft.parse(date, amount, category))

    @Test fun `month range includes leap day and excludes adjacent months`() {
        val expenses = listOf(expense(1, "2024-01-31", "1"), expense(2, "2024-02-01", "2"),
            expense(3, "2024-02-29", "3"), expense(4, "2024-03-01", "4"))
        assertEquals(listOf(2L, 3L), ExpenseIndex(expenses).find(ExpenseFilter(YearMonth.of(2024, 2))).map { it.id })
    }

    @Test fun `date index orders dates and uses id as a tie breaker`() {
        val expenses = listOf(expense(3, "2026-12-02", "1"),
            expense(2, "2026-12-01", "1"), expense(1, "2026-12-01", "1"))
        assertEquals(listOf(1L, 2L, 3L), ExpenseIndex(expenses).find(ExpenseFilter()).map { it.id })
    }

    @Test fun `category and month filters combine`() {
        val expenses = listOf(expense(1, "2026-12-01", "1"), expense(2, "2026-12-01", "2", "travel"))
        assertEquals(listOf(expenses[1]), ExpenseIndex(expenses).find(ExpenseFilter(YearMonth.of(2026, 12), "travel")))
    }

    @Test fun `summary groups exact cents in alphabetical category order`() {
        val result = summarize(listOf(expense(1, "2026-12-01", "0.10", "travel"),
            expense(2, "2026-12-01", "0.20"), expense(3, "2026-12-02", "0.30")))
        assertEquals(3, result.count)
        assertEquals(60L, result.total)
        assertEquals(listOf("food", "travel"), result.categories.keys.toList())
        assertEquals(50L, result.categories["food"])
    }

    @Test fun `empty results have zero totals`() {
        assertEquals(ExpenseSummary(0, 0, emptyMap()), summarize(emptyList()))
        assertEquals(emptyList<Expense>(), largestExpenses(emptyList(), 3))
    }

    @Test fun `top k is descending and tied amounts retain lower id`() {
        val expenses = listOf(expense(4, "2026-12-01", "30"), expense(3, "2026-12-01", "20"),
            expense(2, "2026-12-01", "20"), expense(1, "2026-12-01", "10"))
        assertEquals(listOf(4L, 2L), largestExpenses(expenses, 2).map { it.id })
        assertEquals(4, largestExpenses(expenses, 100).size)
    }

    @Test fun `invalid top counts are rejected`() {
        assertThrows(IllegalArgumentException::class.java) { largestExpenses(emptyList(), 0) }
        assertThrows(IllegalArgumentException::class.java) { largestExpenses(emptyList(), 101) }
    }

    @Test fun `bounded heap matches a full sort for many amounts and ties`() {
        val expenses = (1L..200L).map { expense(it, "2026-12-01", ((it * 37) % 23 + 1).toString()) }
        val expected = expenses.sortedWith(compareByDescending<Expense> { it.data.cents }.thenBy { it.id })
        for (count in listOf(1, 3, 20, 100)) {
            assertEquals(expected.take(count), largestExpenses(expenses, count))
        }
    }

    @Test fun `filter options normalize category and reject malformed months`() {
        val options = FilterOptions()
        options.category = " FOOD "
        options.month = "2026-12"
        assertEquals(ExpenseFilter(YearMonth.of(2026, 12), "food"), options.filter())
        options.month = "2026-13"
        assertThrows(IllegalArgumentException::class.java) { options.filter() }
        options.month = null
        options.category = " "
        assertThrows(IllegalArgumentException::class.java) { options.filter() }
    }
}
