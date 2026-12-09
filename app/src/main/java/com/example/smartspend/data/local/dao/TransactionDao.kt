package com.example.smartspend.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.smartspend.data.local.entity.TransactionEntity
import com.example.smartspend.data.local.entity.TransactionWithDetails
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("""
        SELECT 
            t.id, t.amount, t.type, t.categoryId, 
            c.name AS categoryName, c.iconName AS categoryIcon, c.colorHex AS categoryColor,
            t.walletId, w.name AS walletName,
            t.timestamp, t.note, t.receiptImagePath, t.isTransfer
        FROM transactions t
        INNER JOIN categories c ON t.categoryId = c.id
        INNER JOIN wallets w ON t.walletId = w.id
        ORDER BY t.timestamp DESC
    """)
    fun getAllTransactionsWithDetails(): Flow<List<TransactionWithDetails>>

    @Query("""
        SELECT 
            t.id, t.amount, t.type, t.categoryId, 
            c.name AS categoryName, c.iconName AS categoryIcon, c.colorHex AS categoryColor,
            t.walletId, w.name AS walletName,
            t.timestamp, t.note, t.receiptImagePath, t.isTransfer
        FROM transactions t
        INNER JOIN categories c ON t.categoryId = c.id
        INNER JOIN wallets w ON t.walletId = w.id
        WHERE t.timestamp >= :startTime AND t.timestamp <= :endTime
        ORDER BY t.timestamp DESC
    """)
    fun getTransactionsByTimeRange(startTime: Long, endTime: Long): Flow<List<TransactionWithDetails>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionEntity): Long

    @Update
    suspend fun updateTransaction(transaction: TransactionEntity)

    @Delete
    suspend fun deleteTransaction(transaction: TransactionEntity)

    @Query("""
        SELECT SUM(amount) FROM transactions 
        WHERE type = 'INCOME' AND isTransfer = 0 
          AND timestamp >= :startTime AND timestamp < :endTime
    """)
    fun getTotalIncome(startTime: Long, endTime: Long): Flow<Double?>

    @Query("""
        SELECT SUM(amount) FROM transactions 
        WHERE type = 'EXPENSE' AND isTransfer = 0 
          AND timestamp >= :startTime AND timestamp < :endTime
    """)
    fun getTotalExpense(startTime: Long, endTime: Long): Flow<Double?>

    @Query("""
        SELECT SUM(amount) FROM transactions 
        WHERE type = 'INCOME' AND isTransfer = 0 AND timestamp >= :startTime AND timestamp < :endTime
    """)
    suspend fun getTotalIncomeOnce(startTime: Long, endTime: Long): Double?

    @Query("""
        SELECT SUM(amount) FROM transactions 
        WHERE type = 'EXPENSE' AND isTransfer = 0 AND timestamp >= :startTime AND timestamp < :endTime
    """)
    suspend fun getTotalExpenseOnce(startTime: Long, endTime: Long): Double?

    @Query("SELECT COUNT(*) FROM transactions")
    suspend fun getTransactionCount(): Int

    @Query("DELETE FROM transactions")
    suspend fun deleteAllTransactions()
}
