package com.example.studysnap.activity

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface DailyActivityDao {

    @Query("SELECT * FROM daily_activity ORDER BY date DESC")
    fun getAll(): List<DailyActivity>

    @Query("SELECT * FROM daily_activity WHERE date = :date LIMIT 1")
    fun getByDate(date: String): DailyActivity?

    @Query("SELECT * FROM daily_activity WHERE date >= :startDate ORDER BY date ASC")
    fun getSince(startDate: String): List<DailyActivity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(activity: DailyActivity)
}
