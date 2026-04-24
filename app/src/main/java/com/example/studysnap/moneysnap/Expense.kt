package com.example.studysnap.moneysnap

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "expenses")
data class Expense(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val amount: Int,
    val itemName: String,
    val category: String,       // Category enum name stored as String
    val paymentMethod: String,  // "Cash", "Dana", "QRIS"
    val paidFrom: String,       // "Me", "Together", or custom
    val type: String = "expense", // "expense" or "income"
    val date: Long,             // timestamp in millis
    val createdAt: Long = System.currentTimeMillis()
)
