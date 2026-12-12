package com.example.smartspend.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "budgets",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("categoryId", unique = true)
    ]
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val categoryId: Long,
    val limitAmount: Double
)

data class BudgetWithProgress(
    val id: Long,
    val categoryId: Long,
    val categoryName: String,
    val categoryIcon: String,
    val categoryColor: String,
    val limitAmount: Double,
    val currentSpent: Double
) {
    val progress: Float
        get() = if (limitAmount > 0) (currentSpent / limitAmount).toFloat().coerceIn(0f, 1.5f) else 0f

    val percentage: Int
        get() = if (limitAmount > 0) (currentSpent * 100 / limitAmount).toInt() else 0

    val isOverBudget: Boolean
        get() = currentSpent > limitAmount

    val isWarning: Boolean
        get() = progress >= 0.8f && !isOverBudget
}
