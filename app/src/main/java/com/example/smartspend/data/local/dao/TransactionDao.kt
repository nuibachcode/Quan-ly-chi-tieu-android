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
            t.timestamp, t.note, t.receiptImagePath, t.isTransfer, t.transferGroupId
        FROM transactions t
        INNER JOIN categories c ON t.categoryId = c.id
        INNER JOIN wallets w ON t.walletId = w.id
        ORDER BY t.timestamp DESC
    """)
    fun getAllTransactionsWithDetails(): Flow<List<TransactionWithDetails>>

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
        WHERE type = 'EXPENSE' AND isTransfer = 0 AND timestamp >= :startTime AND timestamp < :endTime
    """)
    suspend fun getTotalExpenseOnce(startTime: Long, endTime: Long): Double?

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Long): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE transferGroupId = :groupId")
    suspend fun getByTransferGroup(groupId: String): List<TransactionEntity>

    @Query("SELECT COUNT(*) FROM transactions WHERE walletId = :walletId")
    suspend fun countByWallet(walletId: Long): Int

    @Query("SELECT COUNT(*) FROM transactions WHERE categoryId = :categoryId")
    suspend fun countByCategory(categoryId: Long): Int

    @Query("DELETE FROM transactions")
    suspend fun deleteAllTransactions()
}
