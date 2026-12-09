package com.example.smartspend.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

enum class TransactionType {
    EXPENSE,
    INCOME
}

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val type: TransactionType,
    val iconName: String,
    val colorHex: String,
    val isDefault: Boolean = false,
    /** Danh mục hệ thống (ví dụ: Chuyển tiền) - không hiện trong danh sách chọn. */
    @ColumnInfo(defaultValue = "0")
    val isSystem: Boolean = false
)
