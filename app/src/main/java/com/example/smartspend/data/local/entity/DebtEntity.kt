package com.example.smartspend.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class DebtType {
    /** Mình cho người khác vay - người khác nợ mình. */
    LENT,

    /** Mình đi vay - mình nợ người khác. */
    BORROWED
}

/**
 * Sổ nợ và cho vay (FR19).
 */
@Entity(tableName = "debts")
data class DebtEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val personName: String,
    val amount: Double,
    val type: DebtType,
    val dueDate: Long? = null,
    val note: String = "",
    val isSettled: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    /** Ví được dùng để giao/nhận tiền; null nếu chỉ ghi sổ, không ảnh hưởng số dư. */
    val walletId: Long? = null
)
