package com.example.studysnap

import android.net.Uri
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.storage.FirebaseStorage
import java.text.SimpleDateFormat
import java.util.*

class FirebaseManager {
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }
    private val storage by lazy { FirebaseStorage.getInstance() }

    private val TAG = "FirebaseManager"

    val currentUser get() = auth.currentUser

    init {
        verifyConnection()
    }

    private fun verifyConnection() {
        val user = currentUser
        if (user != null) {
            Log.d(TAG, "Firebase Auth: Connected. User UID: ${user.uid}")
        } else {
            Log.e(TAG, "Firebase Auth: No user logged in!")
        }
    }

    fun logout() {
        auth.signOut()
    }

    // --- Subject Functions ---
    fun addSubject(name: String, emoji: String, enablePhotos: Boolean, enableNotes: Boolean, enableGrades: Boolean, onComplete: (Boolean, String?) -> Unit) {
        val uid = currentUser?.uid ?: return onComplete(false, "User not logged in")
        val subject = Subject(uid = uid, name = name, emoji = emoji, enablePhotos = enablePhotos, enableNotes = enableNotes, enableGrades = enableGrades)
        db.collection("subjects").add(subject)
            .addOnSuccessListener { onComplete(true, null) }
            .addOnFailureListener { e -> onComplete(false, e.message) }
    }

    fun updateSubject(subjectId: String, name: String, emoji: String, enablePhotos: Boolean, enableNotes: Boolean, enableGrades: Boolean, onComplete: (Boolean, String?) -> Unit) {
        val updates = hashMapOf<String, Any>(
            "name" to name,
            "emoji" to emoji,
            "enablePhotos" to enablePhotos,
            "enableNotes" to enableNotes,
            "enableGrades" to enableGrades
        )
        db.collection("subjects").document(subjectId).update(updates)
            .addOnSuccessListener { onComplete(true, null) }
            .addOnFailureListener { e -> onComplete(false, e.message) }
    }

    fun deleteSubject(subjectId: String, onComplete: (Boolean, String?) -> Unit) {
        db.collection("subjects").document(subjectId).delete()
            .addOnSuccessListener { onComplete(true, null) }
            .addOnFailureListener { e -> onComplete(false, e.message) }
    }

    fun observeSubjects(onResult: (List<Subject>) -> Unit): ListenerRegistration? {
        val uid = currentUser?.uid ?: return null
        return db.collection("subjects")
            .whereEqualTo("uid", uid)
            .addSnapshotListener { snapshot, e ->
                if (e != null) return@addSnapshotListener
                if (snapshot != null) {
                    val subjects = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(Subject::class.java)
                    }.sortedBy { it.createdAt ?: Date() }
                    onResult(subjects)
                }
            }
    }

    // --- Ongoing Class / Schedule Functions ---
    fun updateOngoingClass(subject: String, timeRange: String, onComplete: (Boolean) -> Unit) {
        val uid = currentUser?.uid ?: return
        val data = hashMapOf(
            "subject" to subject,
            "timeRange" to timeRange,
            "updatedAt" to Date()
        )
        db.collection("settings").document(uid).set(data)
            .addOnSuccessListener { onComplete(true) }
            .addOnFailureListener { onComplete(false) }
    }

    fun observeOngoingClass(onResult: (String, String) -> Unit): ListenerRegistration? {
        val uid = currentUser?.uid ?: return null
        return db.collection("settings").document(uid)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null && snapshot.exists()) {
                    val subject = snapshot.getString("subject") ?: "No Class"
                    val time = snapshot.getString("timeRange") ?: "--:--"
                    onResult(subject, time)
                }
            }
    }

    // --- Schedule Functions ---
    fun addSchedule(subject: String, day: String, time: String, onComplete: (Boolean, String?) -> Unit) {
        val uid = currentUser?.uid ?: return onComplete(false, "User not logged in")
        val schedule = Schedule(uid = uid, subject = subject, day = day, time = time)
        db.collection("schedules").add(schedule)
            .addOnSuccessListener { onComplete(true, null) }
            .addOnFailureListener { e -> onComplete(false, e.message) }
    }

    fun deleteSchedule(scheduleId: String, onComplete: (Boolean, String?) -> Unit) {
        db.collection("schedules").document(scheduleId).delete()
            .addOnSuccessListener { onComplete(true, null) }
            .addOnFailureListener { e -> onComplete(false, e.message) }
    }

    fun observeSchedules(onResult: (List<Schedule>) -> Unit): ListenerRegistration? {
        val uid = currentUser?.uid ?: return null
        return db.collection("schedules")
            .whereEqualTo("uid", uid)
            .addSnapshotListener { snapshot, e ->
                if (e != null) return@addSnapshotListener
                if (snapshot != null) {
                    val schedules = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(Schedule::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }.sortedWith(compareBy({ getDayOrder(it.day) }, { it.time }))
                    onResult(schedules)
                }
            }
    }

    private fun getDayOrder(day: String): Int {
        return when (day) {
            "Monday" -> 1
            "Tuesday" -> 2
            "Wednesday" -> 3
            "Thursday" -> 4
            "Friday" -> 5
            "Saturday" -> 6
            "Sunday" -> 7
            else -> 8
        }
    }

    // --- Notes Functions ---
    fun addNote(subject: String, content: String, status: String, onComplete: (Boolean, String?) -> Unit) {
        val uid = currentUser?.uid ?: return onComplete(false, "User not logged in")
        val note = Note(uid = uid, subject = subject, content = content, status = status)
        db.collection("notes").add(note)
            .addOnSuccessListener { onComplete(true, null) }
            .addOnFailureListener { e -> onComplete(false, e.message) }
    }

    fun updateNote(noteId: String, content: String, status: String, onComplete: (Boolean, String?) -> Unit) {
        val updates = hashMapOf<String, Any>(
            "content" to content,
            "status" to status
        )
        db.collection("notes").document(noteId).update(updates)
            .addOnSuccessListener { onComplete(true, null) }
            .addOnFailureListener { e -> onComplete(false, e.message) }
    }

    fun deleteNote(noteId: String, onComplete: (Boolean, String?) -> Unit) {
        db.collection("notes").document(noteId).delete()
            .addOnSuccessListener { onComplete(true, null) }
            .addOnFailureListener { e -> onComplete(false, e.message) }
    }

    fun observeNotes(subject: String, onResult: (List<Note>) -> Unit): ListenerRegistration? {
        val uid = currentUser?.uid ?: return null
        return db.collection("notes")
            .whereEqualTo("uid", uid)
            .whereEqualTo("subject", subject)
            .addSnapshotListener { snapshot, e ->
                if (e != null) return@addSnapshotListener
                if (snapshot != null) {
                    val notes = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(Note::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }.sortedByDescending { it.createdAt ?: Date() }
                    onResult(notes)
                }
            }
    }

    // --- Grades Functions ---
    fun addGrade(subject: String, score: Int, type: String, onComplete: (Boolean, String?) -> Unit) {
        val uid = currentUser?.uid ?: return onComplete(false, "User not logged in")
        val grade = Grade(uid = uid, subject = subject, score = score, type = type)
        db.collection("grades").add(grade)
            .addOnSuccessListener { onComplete(true, null) }
            .addOnFailureListener { e -> onComplete(false, e.message) }
    }

    fun deleteGrade(gradeId: String, onComplete: (Boolean, String?) -> Unit) {
        db.collection("grades").document(gradeId).delete()
            .addOnSuccessListener { onComplete(true, null) }
            .addOnFailureListener { e -> onComplete(false, e.message) }
    }

    fun observeGrades(subject: String, onResult: (List<Grade>) -> Unit): ListenerRegistration? {
        val uid = currentUser?.uid ?: return null
        return db.collection("grades")
            .whereEqualTo("uid", uid)
            .whereEqualTo("subject", subject)
            .addSnapshotListener { snapshot, e ->
                if (e != null) return@addSnapshotListener
                if (snapshot != null) {
                    val grades = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(Grade::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }.sortedByDescending { it.createdAt ?: Date() }
                    onResult(grades)
                }
            }
    }

    // --- Homework Functions ---
    fun addHomework(subject: String, title: String, description: String, startDate: Date?, dueDate: Date?, status: String, onComplete: (Boolean, String?) -> Unit) {
        val uid = currentUser?.uid ?: return onComplete(false, "User not logged in")
        val homework = Homework(uid = uid, subject = subject, title = title, description = description, startDate = startDate, dueDate = dueDate, status = status)
        db.collection("homeworks").add(homework)
            .addOnSuccessListener { onComplete(true, null) }
            .addOnFailureListener { e -> onComplete(false, e.message) }
    }

    fun updateHomeworkStatus(homeworkId: String, status: String, onComplete: (Boolean, String?) -> Unit) {
        db.collection("homeworks").document(homeworkId).update("status", status)
            .addOnSuccessListener { onComplete(true, null) }
            .addOnFailureListener { e -> onComplete(false, e.message) }
    }

    fun deleteHomework(homeworkId: String, onComplete: (Boolean, String?) -> Unit) {
        db.collection("homeworks").document(homeworkId).delete()
            .addOnSuccessListener { onComplete(true, null) }
            .addOnFailureListener { e -> onComplete(false, e.message) }
    }

    fun observeHomeworks(subject: String, onResult: (List<Homework>) -> Unit): ListenerRegistration? {
        val uid = currentUser?.uid ?: return null
        return db.collection("homeworks")
            .whereEqualTo("uid", uid)
            .whereEqualTo("subject", subject)
            .addSnapshotListener { snapshot, e ->
                if (e != null) return@addSnapshotListener
                if (snapshot != null) {
                    val homeworks = snapshot.documents.mapNotNull { doc ->
                        try {
                            doc.toObject(Homework::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        } catch (ex: Exception) { null }
                    }.sortedByDescending { it.createdAt ?: Date() }
                    onResult(homeworks)
                }
            }
    }

    fun observeUpcomingHomework(onResult: (Homework?) -> Unit): ListenerRegistration? {
        val uid = currentUser?.uid ?: return null
        return db.collection("homeworks")
            .whereEqualTo("uid", uid)
            .whereIn("status", listOf("Belum Dikerjakan", "Proses"))
            .addSnapshotListener { snapshot, e ->
                if (e != null) return@addSnapshotListener
                if (snapshot != null) {
                    val homeworks = snapshot.documents.mapNotNull { doc ->
                        try {
                            doc.toObject(Homework::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        } catch (ex: Exception) { null }
                    }.sortedBy { hw ->
                        hw.dueDate?.time ?: Long.MAX_VALUE
                    } // Sort by nearest parsed deadline
                    onResult(homeworks.firstOrNull())
                }
            }
    }

    // --- Attendance Functions ---
    fun addAttendance(subject: String, date: Date?, status: String, notes: String, onComplete: (Boolean, String?) -> Unit) {
        val uid = currentUser?.uid ?: return onComplete(false, "User not logged in")
        val attendance = Attendance(uid = uid, subject = subject, date = date, status = status, notes = notes)
        db.collection("attendances").add(attendance)
            .addOnSuccessListener { onComplete(true, null) }
            .addOnFailureListener { e -> onComplete(false, e.message) }
    }

    fun updateAttendance(attendanceId: String, date: Date?, status: String, notes: String, onComplete: (Boolean, String?) -> Unit) {
        val updates = hashMapOf<String, Any?>(
            "date" to date,
            "status" to status,
            "notes" to notes
        )
        db.collection("attendances").document(attendanceId).update(updates)
            .addOnSuccessListener { onComplete(true, null) }
            .addOnFailureListener { e -> onComplete(false, e.message) }
    }

    fun deleteAttendance(attendanceId: String, onComplete: (Boolean, String?) -> Unit) {
        db.collection("attendances").document(attendanceId).delete()
            .addOnSuccessListener { onComplete(true, null) }
            .addOnFailureListener { e -> onComplete(false, e.message) }
    }

    fun observeAttendances(subject: String, onResult: (List<Attendance>) -> Unit): ListenerRegistration? {
        val uid = currentUser?.uid ?: return null
        return db.collection("attendances")
            .whereEqualTo("uid", uid)
            .whereEqualTo("subject", subject)
            .addSnapshotListener { snapshot, e ->
                if (e != null) return@addSnapshotListener
                if (snapshot != null) {
                    val attendances = snapshot.documents.mapNotNull { doc ->
                        try {
                            doc.toObject(Attendance::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        } catch (ex: Exception) { null }
                    }.sortedByDescending { it.date ?: Date() }
                    onResult(attendances)
                }
            }
    }

    // --- Photos & Storage Functions ---
    fun uploadPhoto(context: android.content.Context, subject: String, fileNameStr: String, imageUri: Uri, onComplete: (Boolean, String?) -> Unit) {
        val uid = currentUser?.uid ?: return onComplete(false, "User not logged in")
        val fileName = "photos/$uid/$subject/${UUID.randomUUID()}.jpg"
        val storageRef = storage.reference.child(fileName)
        
        try {
            val inputStream = context.contentResolver.openInputStream(imageUri)
            val bitmap = android.graphics.BitmapFactory.decodeStream(inputStream)
            inputStream?.close()

            if (bitmap == null) {
                onComplete(false, "Failed to decode image from source.")
                return
            }

            val baos = java.io.ByteArrayOutputStream()
            bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, baos)
            val data = baos.toByteArray()

            storageRef.putBytes(data)
                .continueWithTask { task ->
                    if (!task.isSuccessful) {
                        throw task.exception ?: java.lang.Exception("Unknown upload error")
                    }
                    storageRef.downloadUrl
                }
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        val downloadUri = task.result
                        savePhotoMetadata(subject, downloadUri.toString(), fileNameStr)
                        onComplete(true, null)
                    } else {
                        onComplete(false, task.exception?.message)
                    }
                }
        } catch (e: Exception) {
            onComplete(false, "File read error: ${e.message}")
        }
    }

    private fun savePhotoMetadata(subject: String, imageUrl: String, fileNameStr: String) {
        val uid = currentUser?.uid ?: return
        val photoMetadata = PhotoMetadata(uid = uid, subject = subject, imageUrl = imageUrl, fileName = fileNameStr)
        db.collection("photos").add(photoMetadata)
    }

    fun observePhotos(subject: String, onResult: (List<PhotoMetadata>) -> Unit): ListenerRegistration? {
        val uid = currentUser?.uid ?: return null
        return db.collection("photos")
            .whereEqualTo("uid", uid)
            .whereEqualTo("subject", subject)
            .addSnapshotListener { snapshot, e ->
                if (e != null) return@addSnapshotListener
                if (snapshot != null) {
                    val photos = snapshot.documents.mapNotNull { doc ->
                        try {
                            doc.toObject(PhotoMetadata::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        } catch (ex: Exception) { null }
                    }.sortedByDescending { it.createdAt ?: Date() }
                    onResult(photos)
                }
            }
    }

    fun observeAllPhotos(onResult: (List<PhotoMetadata>) -> Unit): ListenerRegistration? {
        val uid = currentUser?.uid ?: return null
        return db.collection("photos")
            .whereEqualTo("uid", uid)
            .addSnapshotListener { snapshot, e ->
                if (e != null) return@addSnapshotListener
                if (snapshot != null) {
                    val photos = snapshot.documents.mapNotNull { doc ->
                        try {
                            doc.toObject(PhotoMetadata::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        } catch (ex: Exception) { null }
                    }.sortedByDescending { it.createdAt ?: Date() }
                    onResult(photos)
                }
            }
    }

    fun downloadPhoto(imageUrl: String, destinationFile: java.io.File, onComplete: (Boolean) -> Unit) {
        val storageRef = try {
            storage.getReferenceFromUrl(imageUrl)
        } catch (e: Exception) {
            onComplete(false)
            return
        }
        storageRef.getFile(destinationFile)
            .addOnSuccessListener { onComplete(true) }
            .addOnFailureListener {
                if (destinationFile.exists()) destinationFile.delete()
                onComplete(false)
            }
    }

    fun deletePhoto(documentId: String, imageUrl: String, onComplete: (Boolean, String?) -> Unit) {
        val storageRef = try {
            storage.getReferenceFromUrl(imageUrl)
        } catch (e: Exception) {
            null
        }

        if (storageRef != null) {
            storageRef.delete().addOnCompleteListener {
                db.collection("photos").document(documentId).delete()
                    .addOnSuccessListener { onComplete(true, null) }
                    .addOnFailureListener { e -> onComplete(false, e.message) }
            }
        } else {
            db.collection("photos").document(documentId).delete()
                .addOnSuccessListener { onComplete(true, null) }
                .addOnFailureListener { e -> onComplete(false, e.message) }
        }
    }
}