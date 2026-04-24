package com.example.studysnap.moneysnap

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface ShoppingItemDao {

    @Query("SELECT * FROM shopping_items WHERE date = :date ORDER BY createdAt ASC")
    fun getByDate(date: Long): List<ShoppingItem>

    @Insert
    fun insert(item: ShoppingItem): Long

    @Query("UPDATE shopping_items SET isChecked = :isChecked WHERE id = :id")
    fun updateChecked(id: Long, isChecked: Boolean)

    @Query("UPDATE shopping_items SET isChecked = :isChecked WHERE date = :date")
    fun updateAllChecked(date: Long, isChecked: Boolean)

    @Query("DELETE FROM shopping_items WHERE id = :id")
    fun deleteById(id: Long)

    @Query("SELECT COALESCE(SUM(price), 0) FROM shopping_items WHERE date = :date AND isChecked = 1")
    fun getCheckedTotal(date: Long): Long

    @Query("SELECT COALESCE(SUM(price), 0) FROM shopping_items WHERE date = :date")
    fun getAllTotal(date: Long): Long

    @Query("UPDATE shopping_items SET isAddedToExpense = :isAdded WHERE id = :id")
    fun updateAddedToExpense(id: Long, isAdded: Boolean)

    @Query("SELECT * FROM shopping_items WHERE date = :date AND isChecked = 1 AND isAddedToExpense = 0")
    fun getCheckedUnadded(date: Long): List<ShoppingItem>
}
