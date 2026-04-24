package com.example.studysnap

import com.example.studysnap.safeSystemPainterResource

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.launch

// Shared color schemes for SubjectCards
val subjectColorSchemes = listOf(
    // Indigo: bgStart, bgEnd, iconBg, iconTint, titleColor, captionColor
    listOf(Color(0xFFEEF2FF), Color(0xFFC7D2FE), Color(0xFFE0E7FF), Color(0xFF4338CA), Color(0xFF312E81), Color(0xFF4338CA)),
    // Emerald
    listOf(Color(0xFFECFDF5), Color(0xFFA7F3D0), Color(0xFFD1FAE5), Color(0xFF059669), Color(0xFF065F46), Color(0xFF047857)),
    // Rose
    listOf(Color(0xFFFFF1F2), Color(0xFFFECDD3), Color(0xFFFFE4E6), Color(0xFFE11D48), Color(0xFF9F1239), Color(0xFFBE123C)),
    // Amber
    listOf(Color(0xFFFFF7ED), Color(0xFFFED7AA), Color(0xFFFFEDD5), Color(0xFFD97706), Color(0xFF92400E), Color(0xFFB45309)),
    // Violet
    listOf(Color(0xFFF5F3FF), Color(0xFFDDD6FE), Color(0xFFEDE9FE), Color(0xFF7C3AED), Color(0xFF4C1D95), Color(0xFF6D28D9)),
    // Teal
    listOf(Color(0xFFF0FDFA), Color(0xFF99F6E4), Color(0xFFCCFBF1), Color(0xFF0D9488), Color(0xFF134E4A), Color(0xFF0F766E)),
    // Sky
    listOf(Color(0xFFF0F9FF), Color(0xFFBAE6FD), Color(0xFFE0F2FE), Color(0xFF0284C7), Color(0xFF0C4A6E), Color(0xFF0369A1)),
    // Fuchsia
    listOf(Color(0xFFFDF4FF), Color(0xFFF5D0FE), Color(0xFFFAE8FF), Color(0xFFC026D3), Color(0xFF701A75), Color(0xFFA21CAF))
)

val subjectEmojis = listOf("🔬", "📐", "🌍", "📖", "🎨", "💻", "🧮", "🎵")

class SubjectsActivity : ComponentActivity() {
    private val firebaseManager = FirebaseManager()
    private var subjectsListener: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        
        setContent {
            var subjects by remember { mutableStateOf<List<Subject>>(emptyList()) }
            var showAddEditDialog by remember { mutableStateOf(false) }
            var showDeleteDialog by remember { mutableStateOf(false) }
            var showLongPressMenu by remember { mutableStateOf(false) }
            var selectedSubject by remember { mutableStateOf<Subject?>(null) }
            
            val context = LocalContext.current
            val coroutineScope = rememberCoroutineScope()

            DisposableEffect(Unit) {
                subjectsListener = firebaseManager.observeSubjects { data ->
                    subjects = data
                }
                onDispose {
                    subjectsListener?.remove()
                }
            }

            SubjectsScreen(
                subjects = subjects,
                onBackClick = { onBackPressedDispatcher.onBackPressed() },
                onAddClick = {
                    selectedSubject = null
                    showAddEditDialog = true
                },
                onSubjectClick = { subject ->
                    val intent = Intent(context, SubjectDetailActivity::class.java).apply {
                        putExtra("SUBJECT_NAME", subject.name)
                        putExtra("ENABLE_PHOTOS", subject.enablePhotos)
                        putExtra("ENABLE_NOTES", subject.enableNotes)
                        putExtra("ENABLE_GRADES", subject.enableGrades)
                    }
                    startActivity(intent)
                },
                onSubjectLongClick = { subject ->
                    selectedSubject = subject
                    showLongPressMenu = true
                }
            )

            if (showLongPressMenu && selectedSubject != null) {
                AlertDialog(
                    onDismissRequest = { showLongPressMenu = false },
                    title = { Text(selectedSubject!!.name) },
                    text = {
                        Column {
                            TextButton(
                                onClick = {
                                    showLongPressMenu = false
                                    showAddEditDialog = true
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("✏️ Edit", fontSize = 16.sp, modifier = Modifier.fillMaxWidth())
                            }
                            TextButton(
                                onClick = {
                                    showLongPressMenu = false
                                    showDeleteDialog = true
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("🗑️ Delete", fontSize = 16.sp, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    },
                    confirmButton = {}
                )
            }

            if (showDeleteDialog && selectedSubject != null) {
                AlertDialog(
                    onDismissRequest = { showDeleteDialog = false },
                    title = { Text("Delete Subject") },
                    text = { Text("Are you sure you want to delete \"${selectedSubject!!.name}\"? This cannot be undone.") },
                    confirmButton = {
                        TextButton(onClick = {
                            val sub = selectedSubject!!
                            firebaseManager.deleteSubject(sub.id) { success, error ->
                                runOnUiThread {
                                    if (success) {
                                        Toast.makeText(context, "Subject deleted", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "Error: $error", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                            showDeleteDialog = false
                        }) {
                            Text("Delete")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDeleteDialog = false }) {
                            Text("Cancel")
                        }
                    }
                )
            }

            if (showAddEditDialog) {
                AddEditSubjectDialog(
                    subject = selectedSubject,
                    onDismiss = { showAddEditDialog = false },
                    onSave = { name, emoji, photos, notes, grades ->
                        if (name.isEmpty()) {
                            Toast.makeText(context, "Subject name cannot be empty", Toast.LENGTH_SHORT).show()
                            return@AddEditSubjectDialog
                        }
                        
                        showAddEditDialog = false
                        if (selectedSubject != null) {
                            firebaseManager.updateSubject(selectedSubject!!.id, name, emoji, photos, notes, grades) { success, error ->
                                runOnUiThread {
                                    if (success) Toast.makeText(context, "Subject updated", Toast.LENGTH_SHORT).show()
                                    else Toast.makeText(context, "Error: $error", Toast.LENGTH_SHORT).show()
                                }
                            }
                        } else {
                            firebaseManager.addSubject(name, emoji, photos, notes, grades) { success, error ->
                                runOnUiThread {
                                    if (success) Toast.makeText(context, "Subject added", Toast.LENGTH_SHORT).show()
                                    else Toast.makeText(context, "Error: $error", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun SubjectsScreen(
    subjects: List<Subject>,
    onBackClick: () -> Unit,
    onAddClick: () -> Unit,
    onSubjectClick: (Subject) -> Unit,
    onSubjectLongClick: (Subject) -> Unit
) {
    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddClick,
                containerColor = Color(0xFF6366F1),
                contentColor = Color.White
            ) {
                Icon(painter = safeSystemPainterResource(android.R.drawable.ic_input_add), contentDescription = "Add Subject")
            }
        },
        containerColor = Color(0xFFF8FAFC)
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize().padding(bottom = paddingValues.calculateBottomPadding())) {
            Image(
                painter = painterResource(id = R.drawable.wallpaper_studysnap),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().alpha(0.06f)
            )

            Column(modifier = Modifier.fillMaxSize()) {
                // --- Premium Header ---
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF4F46E5), Color(0xFF6366F1), Color(0xFF7C3AED))
                            )
                        )
                ) {
                    // Decorative circles
                    Box(
                        modifier = Modifier
                            .size(200.dp)
                            .align(Alignment.TopEnd)
                            .offset(x = 60.dp, y = (-40).dp)
                            .alpha(0.08f)
                            .clip(CircleShape)
                            .background(Color.White)
                    )
                    Box(
                        modifier = Modifier
                            .size(100.dp)
                            .align(Alignment.BottomStart)
                            .offset(x = (-30).dp, y = 30.dp)
                            .alpha(0.06f)
                            .clip(CircleShape)
                            .background(Color.White)
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(top = 16.dp, bottom = 24.dp)
                    ) {
                        // Top bar row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = onBackClick) {
                                Icon(
                                    painter = safeSystemPainterResource(android.R.drawable.ic_menu_revert),
                                    contentDescription = "Back",
                                    tint = Color.White
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                        }

                        // Title & count
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp)
                                .padding(top = 4.dp)
                        ) {
                            Text(
                                text = "All Subjects",
                                color = Color.White,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${subjects.size} subjects registered",
                                color = Color.White.copy(alpha = 0.75f),
                                fontSize = 14.sp,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }

                // --- Grid ---
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 16.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    itemsIndexed(subjects) { index, subject ->
                        SubjectCardItem(
                            subject = subject,
                            index = index,
                            onClick = { onSubjectClick(subject) },
                            onLongClick = { onSubjectLongClick(subject) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SubjectCardItem(
    subject: Subject,
    index: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val colors = subjectColorSchemes[index % subjectColorSchemes.size]
    val emoji = subject.emoji

    val features = buildString {
        append("📝")
        if (subject.enablePhotos) append("  📸")
        if (subject.enableNotes) append("  📒")
        if (subject.enableGrades) append("  📊")
    }

    Card(
        modifier = Modifier
            .padding(6.dp)
            .fillMaxWidth()
            .height(160.dp)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, colors[2].copy(alpha = 0.5f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(listOf(colors[0], colors[1])))
        ) {
            // Decor Circle 1
            Box(
                modifier = Modifier
                    .size(70.dp)
                    .align(Alignment.TopEnd)
                    .offset(x = 18.dp, y = (-18).dp)
                    .alpha(0.18f)
                    .clip(CircleShape)
                    .background(colors[2])
            )
            // Decor Circle 2
            Box(
                modifier = Modifier
                    .size(45.dp)
                    .align(Alignment.BottomStart)
                    .offset(x = (-12).dp, y = 12.dp)
                    .alpha(0.12f)
                    .clip(CircleShape)
                    .background(colors[2])
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 18.dp)
                    .padding(top = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .background(colors[2], CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = emoji,
                        fontSize = 24.sp
                    )
                }

                Text(
                    text = subject.name,
                    color = colors[4],
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 10.dp)
                )

                Text(
                    text = features,
                    color = colors[5].copy(alpha = 0.7f),
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
fun AddEditSubjectDialog(
    subject: Subject?,
    onDismiss: () -> Unit,
    onSave: (name: String, emoji: String, photos: Boolean, notes: Boolean, grades: Boolean) -> Unit
) {
    var name by remember { mutableStateOf(subject?.name ?: "") }
    var selectedEmoji by remember { mutableStateOf(subject?.emoji ?: "📖") }
    var enablePhotos by remember { mutableStateOf(subject?.enablePhotos ?: false) }
    var enableNotes by remember { mutableStateOf(subject?.enableNotes ?: false) }
    var enableGrades by remember { mutableStateOf(subject?.enableGrades ?: false) }

    val emojiList = listOf("📖", "📐", "🔬", "🌍", "🎨", "💻", "🧮", "🎵", "💡", "⚽", "💬", "⚖️")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (subject != null) "Edit Subject" else "Add Subject") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text("Select Icon", fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(bottom = 8.dp))
                LazyRow(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(emojiList) { e ->
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(if (selectedEmoji == e) Color(0xFFE0E7FF) else Color.Transparent)
                                .clickable { selectedEmoji = e },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = e, fontSize = 22.sp)
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Subject Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 20.dp),
                    shape = RoundedCornerShape(16.dp)
                )

                Text("📋 Enable Features", fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(bottom = 12.dp))

                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("📝 Homework", modifier = Modifier.weight(1f), fontSize = 15.sp)
                    Text("Always On", color = Color(0xFF6366F1), fontSize = 12.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
                }

                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("📸 Photos", modifier = Modifier.weight(1f), fontSize = 15.sp)
                    Switch(checked = enablePhotos, onCheckedChange = { enablePhotos = it })
                }
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("📒 Notes", modifier = Modifier.weight(1f), fontSize = 15.sp)
                    Switch(checked = enableNotes, onCheckedChange = { enableNotes = it })
                }
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("📊 Grades", modifier = Modifier.weight(1f), fontSize = 15.sp)
                    Switch(checked = enableGrades, onCheckedChange = { enableGrades = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name.trim(), selectedEmoji, enablePhotos, enableNotes, enableGrades) }) {
                Text(if (subject != null) "Save" else "Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}