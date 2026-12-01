package com.wangzhenyang.expenses

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class ExpenseTest {
    @Test fun `decimal arithmetic preserves cents and normalizes category`() {
        val draft = ExpenseDraft.parse("2024-02-29", "12.30", " Food ", " lunch ")
        assertEquals(1230, draft.cents)
        assertEquals("food", draft.category)
        assertEquals("lunch", draft.note)
        assertEquals("12.30", formatMoney(draft.cents))
    }

    @ParameterizedTest
    @ValueSource(strings = ["0", "-1", "1.001", "1e2", "NaN", "", "1000000000", " 12 "])
    fun `invalid amounts are rejected`(amount: String) {
        assertThrows(IllegalArgumentException::class.java) { ExpenseDraft.parse("2026-12-01", amount, "food") }
    }

    @ParameterizedTest
    @ValueSource(strings = ["2025-02-29", "01/12/2026", "2026-13-01", ""])
    fun `invalid dates are rejected`(date: String) {
        assertThrows(IllegalArgumentException::class.java) { ExpenseDraft.parse(date, "1", "food") }
    }

    @ParameterizedTest
    @ValueSource(strings = ["", " ", "food\ntransport", "<food>"])
    fun `invalid categories are rejected`(category: String) {
        assertThrows(IllegalArgumentException::class.java) { ExpenseDraft.parse("2026-12-01", "1", category) }
    }

    @Test fun `upper monetary boundary and unicode category are supported`() {
        assertEquals(ExpenseDraft.MAX_CENTS, ExpenseDraft.parse("2026-12-01", "999999999.99", "餐饮").cents)
    }

    @Test fun `overlong and multiline notes are rejected`() {
        for (note in listOf("a".repeat(201), "one\ntwo")) {
            assertThrows(IllegalArgumentException::class.java) { ExpenseDraft.parse("2026-12-01", "1", "food", note) }
        }
    }
}
