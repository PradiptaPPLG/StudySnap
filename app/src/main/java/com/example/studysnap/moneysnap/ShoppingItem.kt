package com.example.studysnap.moneysnap

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "shopping_items")
data class ShoppingItem(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val date: Long,              // Normalized to start of day millis
    val category: String? = null,// Optional category
    val name: String,
    val price: Long,             // Long to prevent overflow on large sums
    val isChecked: Boolean = false,
    val isAddedToExpense: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
