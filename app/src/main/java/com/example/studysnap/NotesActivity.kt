package com.example.studysnap

import com.example.studysnap.safeSystemPainterResource

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.example.studysnap.activity.ActivityRepository
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

class NotesActivity : ComponentActivity() {
    private lateinit var firebaseManager: FirebaseManager
    private var subjectName: String = ""
    private var notesListener: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                ActivityRepository(this@NotesActivity).recordActivity()
            } catch (e: Exception) { }
        }

        firebaseManager = FirebaseManager()
        
        if (firebaseManager.currentUser == null) {
            val intent = Intent(this, LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
            return
        }

        subjectName = intent.getStringExtra("SUBJECT_NAME") ?: "General"

        setContent {
            val context = LocalContext.current
            var notes by remember { mutableStateOf<List<Note>>(emptyList()) }
            var showAddDialog by remember { mutableStateOf(false) }
            var editingNote by remember { mutableStateOf<Note?>(null) }
            var showDeleteConfirm by remember { mutableStateOf<Note?>(null) }

            DisposableEffect(Unit) {
                notesListener = firebaseManager.observeNotes(subjectName) { data ->
                    notes = data
                }
                onDispose {
                    notesListener?.remove()
                }
            }

            NotesScreen(
                subjectName = subjectName,
                notes = notes,
                onBackClick = { onBackPressedDispatcher.onBackPressed() },
                onAddClick = { showAddDialog = true },
                onEditClick = { note -> editingNote = note },
                onDeleteClick = { note -> showDeleteConfirm = note }
            )

            // Add new note
            if (showAddDialog) {
                AddEditNoteDialog(
                    initialContent = "",
                    initialStatus = "Hanya Catatan",
                    isEdit = false,
                    onDismiss = { showAddDialog = false },
                    onSave = { content, status ->
                        if (content.isNotEmpty()) {
                            firebaseManager.addNote(subjectName, content, status) { success, error ->
                                if (success) {
                                    lifecycleScope.launch(Dispatchers.IO) {
                                        ActivityRepository(this@NotesActivity).recordActivity()
                                    }
                                    showAddDialog = false
                                } else {
                                    Toast.makeText(context, "Error: $error", Toast.LENGTH_LONG).show()
                                }
                            }
                        } else {
                            Toast.makeText(context, "Note content cannot be empty", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }

            // Edit existing note
            if (editingNote != null) {
                val noteToEdit = editingNote!!
                AddEditNoteDialog(
                    initialContent = noteToEdit.content,
                    initialStatus = noteToEdit.status,
                    isEdit = true,
                    onDismiss = { editingNote = null },
                    onSave = { content, status ->
                        if (content.isNotEmpty()) {
                            firebaseManager.updateNote(noteToEdit.id, content, status) { success, error ->
                                if (success) {
                                    Toast.makeText(context, "Note updated", Toast.LENGTH_SHORT).show()
                                    editingNote = null
                                } else {
                                    Toast.makeText(context, "Error: $error", Toast.LENGTH_LONG).show()
                                }
                            }
                        } else {
                            Toast.makeText(context, "Note content cannot be empty", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }

            // Delete confirmation
            if (showDeleteConfirm != null) {
                val noteToDelete = showDeleteConfirm!!
                AlertDialog(
                    onDismissRequest = { showDeleteConfirm = null },
                    title = { Text("Delete Note") },
                    text = { Text("Are you sure you want to delete this note?") },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                firebaseManager.deleteNote(noteToDelete.id) { success, error ->
                                    if (success) {
                                        Toast.makeText(context, "Note deleted", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "Error deleting: $error", Toast.LENGTH_SHORT).show()
                                    }
                                }
                                showDeleteConfirm = null
                            }
                        ) { Text("Delete") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDeleteConfirm = null }) { Text("Cancel") }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    subjectName: String,
    notes: List<Note>,
    onBackClick: () -> Unit,
    onAddClick: () -> Unit,
    onEditClick: (Note) -> Unit,
    onDeleteClick: (Note) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("$subjectName Notes", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(safeSystemPainterResource(android.R.drawable.ic_menu_revert), contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddClick,
                containerColor = Color(0xFF6366F1), // brand_primary
                contentColor = Color.White
            ) {
                Icon(safeSystemPainterResource(android.R.drawable.ic_input_add), contentDescription = "Add Note")
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF1F5F9))
                .padding(paddingValues)
        ) {
            Image(
                painter = painterResource(id = R.drawable.wallpaper_studysnap),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().alpha(0.1f)
            )

            LazyColumn(
                contentPadding = PaddingValues(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(notes) { note ->
                    NoteItemCard(
                        note = note,
                        onEditClick = { onEditClick(note) },
                        onDeleteClick = { onDeleteClick(note) }
                    )
                }
                item { Spacer(modifier = Modifier.height(80.dp)) }
            }
        }
    }
}

@Composable
fun NoteItemCard(
    note: Note,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    val sdf = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }

    val dbStatus = note.status
    val (uiStatus, bgColor, textColor) = when (dbStatus) {
        "Hanya Catatan" -> Triple("Just Note", Color(0xFFF5F5F5), Color(0xFF757575))
        "Belum Dikerjakan" -> Triple("Not done", Color(0xFFFFCDD2), Color(0xFFB71C1C)) // Red
        "Proses" -> Triple("Process", Color(0xFFFFF9C4), Color(0xFFFBC02D)) // Yellow
        "Selesai" -> Triple("Finished", Color(0xFFC8E6C9), Color(0xFF2E7D32)) // Green
        else -> Triple(dbStatus, Color(0xFFF5F5F5), Color(0xFF757575))
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Text(
                    text = note.content,
                    fontSize = 16.sp,
                    color = Color.Black,
                    modifier = Modifier.weight(1f)
                )

                Box {
                    IconButton(onClick = { showMenu = true }, modifier = Modifier.size(24.dp)) {
                        Icon(safeSystemPainterResource(android.R.drawable.ic_menu_more), contentDescription = "Menu")
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit") },
                            onClick = {
                                showMenu = false
                                onEditClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete", color = Color.Red) },
                            onClick = {
                                showMenu = false
                                onDeleteClick()
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = bgColor
                ) {
                    Text(
                        text = uiStatus,
                        color = textColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Text(
                    text = note.createdAt?.let { sdf.format(it) } ?: "",
                    fontSize = 12.sp,
                    color = Color.Gray
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditNoteDialog(
    initialContent: String,
    initialStatus: String,
    isEdit: Boolean,
    onDismiss: () -> Unit,
    onSave: (content: String, status: String) -> Unit
) {
    var content by remember { mutableStateOf(initialContent) }

    val dbStatuses = listOf("Hanya Catatan", "Belum Dikerjakan", "Proses", "Selesai")
    val uiStatuses = listOf("Just Note", "Not done", "Process", "Finished")

    val initialIndex = dbStatuses.indexOf(initialStatus).takeIf { it >= 0 } ?: 0
    var selectedIndex by remember { mutableStateOf(initialIndex) }
    var expanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEdit) "Edit Note" else "Add New Note") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Note content") },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    minLines = 3,
                    maxLines = 6
                )

                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = uiStatuses[selectedIndex],
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Status") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        uiStatuses.forEachIndexed { index, displayStatus ->
                            DropdownMenuItem(
                                text = { Text(displayStatus) },
                                onClick = {
                                    selectedIndex = index
                                    expanded = false
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(content.trim(), dbStatuses[selectedIndex]) }) {
                Text(if (isEdit) "Update" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}