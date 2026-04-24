package com.example.studysnap.agenda

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "agenda")
data class Agenda(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val title: String,
    val description: String?,
    val date: Long,      // Normalized to start of day (00:00) in millis
    val startTime: Long, // Exact epoch millis
    val endTime: Long,   // Exact epoch millis
    val createdAt: Long, // Exact epoch millis
    val latitude: Double? = null,
    val longitude: Double? = null
)
