package com.example.smartspend.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "transactions",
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
        Index("walletId"),
        Index("timestamp"),
        Index("isTransfer"),
        Index("transferGroupId")
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val amount: Double,
    val type: TransactionType,
    val categoryId: Long,
    val walletId: Long,
    val timestamp: Long,
    val note: String = "",
    val receiptImagePath: String? = null,
    /**
     * Giao dịch chuyển tiền nội bộ giữa hai ví.
     * Không được tính vào tổng thu/chi và hạn mức ngân sách.
     */
    @ColumnInfo(defaultValue = "0")
    val isTransfer: Boolean = false,
    /** Hai chiều của một lần chuyển ví dùng chung mã này, nhờ đó luôn được xóa cùng nhau. */
    val transferGroupId: String? = null
)

data class TransactionWithDetails(
    val id: Long,
    val amount: Double,
    val type: TransactionType,
    val categoryId: Long,
    val categoryName: String,
    val categoryIcon: String,
    val categoryColor: String,
    val walletId: Long,
    val walletName: String,
    val timestamp: Long,
    val note: String,
    val receiptImagePath: String?,
    val isTransfer: Boolean = false,
    val transferGroupId: String? = null
)
