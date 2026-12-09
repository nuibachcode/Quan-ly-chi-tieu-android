package com.example.smartspend.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Mục tiêu tiết kiệm (FR17).
 * Tiến độ được tính bằng savedAmount / targetAmount.
 */
@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val targetAmount: Double,
    val savedAmount: Double = 0.0,
    val deadline: Long? = null,
    val iconName: String = "Savings",
    val colorHex: String = "#0E7C66",
    val createdAt: Long = System.currentTimeMillis()
) {
    val progress: Float
        get() = if (targetAmount > 0) (savedAmount / targetAmount).toFloat().coerceIn(0f, 1f) else 0f

    val isCompleted: Boolean
        get() = targetAmount > 0 && savedAmount >= targetAmount
}
