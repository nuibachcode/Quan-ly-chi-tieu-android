package com.example.smartspend.data.local.dao

import androidx.room.*
import com.example.smartspend.data.local.entity.BudgetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets")
    fun getAllBudgets(): Flow<List<BudgetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateBudget(budget: BudgetEntity): Long

    @Delete
    suspend fun deleteBudget(budget: BudgetEntity)

    @Query("DELETE FROM budgets WHERE categoryId = :categoryId")
    suspend fun deleteBudgetByCategoryId(categoryId: Long)

    @Query("DELETE FROM budgets")
    suspend fun deleteAllBudgets()

    @Query("""
        SELECT b.id, b.categoryId, c.name AS categoryName, c.iconName AS categoryIcon, c.colorHex AS categoryColor,
               b.limitAmount,
               COALESCE((
                   SELECT SUM(t.amount) 
                   FROM transactions t 
                   WHERE t.categoryId = b.categoryId 
                     AND t.type = 'EXPENSE' 
                     AND t.isTransfer = 0
                     AND t.timestamp >= :startOfMonth
                     AND t.timestamp < :endOfMonth
               ), 0.0) AS currentSpent
        FROM budgets b
        INNER JOIN categories c ON b.categoryId = c.id
        ORDER BY c.name ASC
    """)
    fun getBudgetsWithProgress(
        startOfMonth: Long,
        endOfMonth: Long
    ): Flow<List<com.example.smartspend.data.local.entity.BudgetWithProgress>>
}
