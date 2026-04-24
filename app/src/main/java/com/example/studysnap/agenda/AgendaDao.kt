package com.example.studysnap.agenda

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query

@Dao
interface AgendaDao {
    @Query("SELECT * FROM agenda WHERE date = :date ORDER BY startTime ASC")
    fun getByDate(date: Long): List<Agenda>

    @Query("SELECT * FROM agenda WHERE date = :date AND ((startTime < :newEnd AND endTime > :newStart)) LIMIT 1")
    fun getOverlapping(date: Long, newStart: Long, newEnd: Long): Agenda?

    @Insert
    fun insert(agenda: Agenda)

    @Delete
    fun delete(agenda: Agenda)
}
