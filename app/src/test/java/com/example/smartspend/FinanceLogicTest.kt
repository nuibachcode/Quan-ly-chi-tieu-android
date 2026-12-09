package com.example.smartspend

import com.example.smartspend.data.local.entity.BudgetWithProgress
import com.example.smartspend.data.local.entity.SavingsGoalEntity
import com.example.smartspend.utils.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FinanceLogicTest {

    @Test
    fun `formats money with thousands separator`() {
        assertEquals("1,250,000", Formatters.money(1_250_000.0))
        assertEquals("1,250,000 đ", Formatters.moneyWithUnit(1_250_000.0))
    }

    @Test
    fun `budget progress and warnings follow business rules`() {
        val budget = BudgetWithProgress(
            id = 1,
            categoryId = 1,
            categoryName = "Ăn uống",
            categoryIcon = "Restaurant",
            categoryColor = "#FF7043",
            limitAmount = 1_000_000.0,
            currentSpent = 850_000.0
        )

        assertEquals(85, budget.percentage)
        assertTrue(budget.isWarning)
        assertFalse(budget.isOverBudget)

        val over = budget.copy(currentSpent = 1_200_000.0)
        assertTrue(over.isOverBudget)
        assertFalse(over.isWarning)
    }

    @Test
    fun `savings goal never exceeds one hundred percent`() {
        val goal = SavingsGoalEntity(
            name = "Mua laptop",
            targetAmount = 10_000_000.0,
            savedAmount = 12_000_000.0
        )

        assertEquals(1f, goal.progress)
        assertTrue(goal.isCompleted)
    }
}
