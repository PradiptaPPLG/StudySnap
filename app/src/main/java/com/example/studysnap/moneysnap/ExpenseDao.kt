package com.example.studysnap.moneysnap

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface ExpenseDao {

    @Query("SELECT * FROM expenses ORDER BY date DESC, createdAt DESC")
    fun getAllDesc(): List<Expense>

    @Query("SELECT * FROM expenses WHERE date >= :startTs AND date < :endTs ORDER BY date DESC")
    fun getByDateRange(startTs: Long, endTs: Long): List<Expense>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM expenses WHERE type = 'expense' AND date >= :startTs AND date < :endTs")
    fun getTotalInRange(startTs: Long, endTs: Long): Int

    @Query("SELECT category FROM expenses WHERE type = 'expense' AND date >= :startTs AND date < :endTs GROUP BY category ORDER BY SUM(amount) DESC LIMIT 1")
    fun getTopCategoryInRange(startTs: Long, endTs: Long): String?

    @Insert
    fun insert(expense: Expense): Long

    @Query("DELETE FROM expenses WHERE id = :id")
    fun deleteById(id: Long)

    @Query("DELETE FROM expenses")
    fun deleteAll()
}
