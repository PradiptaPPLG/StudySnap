package com.example.studysnap

import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp
import java.util.Date

data class Subject(
    @DocumentId val id: String = "",
    val uid: String = "",
    val name: String = "",
    val emoji: String = "📖",
    val enablePhotos: Boolean = false,
    val enableNotes: Boolean = false,
    val enableGrades: Boolean = false,
    @ServerTimestamp val createdAt: Date? = Date()
)