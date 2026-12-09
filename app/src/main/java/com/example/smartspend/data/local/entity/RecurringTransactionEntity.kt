package com.example.smartspend.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Giao dịch định kỳ hàng tháng (FR18).
 * Ứng dụng tự động ghi nhận khi mở app và đã tới ngày hẹn trong tháng.
 */
@Entity(
    tableName = "recurring_transactions",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["walletId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("categoryId"),
        Index("walletId")
    ]
)
data class RecurringTransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val amount: Double,
    val type: TransactionType,
    val categoryId: Long,
    val walletId: Long,
    val note: String = "",
    /** Ngày trong tháng (1 - 31) để tự động ghi nhận. */
    val dayOfMonth: Int = 1,
    val isEnabled: Boolean = true,
    /** Lần gần nhất đã tự động ghi nhận (millis). */
    val lastAppliedAt: Long? = null
)
