package com.wangzhenyang.expenses

import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.Locale

/** Monetary values are stored as integer cents in a single currency, CNY. */
data class ExpenseDraft(val date: LocalDate, val cents: Long, val category: String, val note: String) {
    init {
        require(cents in 1..MAX_CENTS) { "Amount must be between 0.01 and 999999999.99 CNY." }
        require(CATEGORY.matches(category)) { "Category must contain 1-40 letters, digits, spaces, _ or -." }
        require(category == category.trim().lowercase(Locale.ROOT)) { "Category must be normalized." }
        require(note.length <= 200 && note.none { it.isISOControl() }) {
            "Note must have at most 200 characters and no control characters."
        }
    }

    companion object {
        const val MAX_CENTS = 99_999_999_999L
        private val CATEGORY = Regex("[\\p{L}\\p{N}][\\p{L}\\p{N} _-]{0,39}")
        private val AMOUNT = Regex("[0-9]{1,9}(\\.[0-9]{1,2})?")

        fun parse(date: String, amount: String, category: String, note: String = ""): ExpenseDraft {
            require(AMOUNT.matches(amount)) { "Amount must be a positive decimal with at most two decimal places." }
            val day = try {
                LocalDate.parse(date)
            } catch (error: DateTimeParseException) {
                throw IllegalArgumentException("Date must be a valid ISO date (YYYY-MM-DD).", error)
            }
            return ExpenseDraft(day, BigDecimal(amount).movePointRight(2).longValueExact(),
                category.trim().lowercase(Locale.ROOT), note.trim())
        }
    }
}

data class Expense(val id: Long, val data: ExpenseDraft)

fun formatMoney(cents: Long): String = BigDecimal.valueOf(cents, 2).toPlainString()
