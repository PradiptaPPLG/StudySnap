package com.example.studysnap

import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp
import java.util.Date

data class Note(
    @DocumentId val id: String = "",
    val uid: String = "",
    val subject: String = "",
    val content: String = "",
    val status: String = "Hanya Catatan",
    @ServerTimestamp val createdAt: Date? = Date()
)

data class Grade(
    @DocumentId val id: String = "",
    val uid: String = "",
    val subject: String = "",
    val score: Int = 0,
    val type: String = "", 
    @ServerTimestamp val createdAt: Date? = Date()
)

data class Homework(
    @DocumentId val id: String = "",
    val uid: String = "",
    val subject: String = "",
    val title: String = "",
    val description: String = "",
    val startDate: Date? = null,
    val dueDate: Date? = null,
    val status: String = "Belum Dikerjakan", // Belum Dikerjakan, Proses, Selesai
    @ServerTimestamp val createdAt: Date? = Date()
)

data class Schedule(
    @DocumentId val id: String = "",
    val uid: String = "",
    val subject: String = "",
    val day: String = "",
    val time: String = "",
    @ServerTimestamp val createdAt: Date? = Date()
)

data class Attendance(
    @DocumentId val id: String = "",
    val uid: String = "",
    val subject: String = "",
    val date: Date? = null,
    val status: String = "Hadir", // Hadir, Izin, Sakit, Alpa
    val notes: String = "",
    @ServerTimestamp val createdAt: Date? = Date()
)

data class PhotoMetadata(
    @DocumentId val id: String = "",
    val uid: String = "",
    val subject: String = "",
    val imageUrl: String = "",
    val fileName: String = "",
    @ServerTimestamp val createdAt: Date? = Date()
)