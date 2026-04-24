package com.example.studysnap

import com.example.studysnap.safeSystemPainterResource

import android.content.Context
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
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.ListenerRegistration
import java.text.SimpleDateFormat
import java.util.Locale

class GradesActivity : ComponentActivity() {
    private lateinit var firebaseManager: FirebaseManager
    private var subjectName: String = ""
    private var gradesListener: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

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
            val sharedPrefs = remember { context.getSharedPreferences("StudySnapPrefs", Context.MODE_PRIVATE) }
            val currentKkm = remember { sharedPrefs.getInt("PREF_KKM", 75) }

            var grades by remember { mutableStateOf<List<Grade>>(emptyList()) }
            var showAddDialog by remember { mutableStateOf(false) }

            DisposableEffect(Unit) {
                gradesListener = firebaseManager.observeGrades(subjectName) { data ->
                    grades = data
                }
                onDispose {
                    gradesListener?.remove()
                }
            }

            GradesScreen(
                subjectName = subjectName,
                grades = grades,
                kkm = currentKkm,
                onBackClick = { onBackPressedDispatcher.onBackPressed() },
                onAddClick = { showAddDialog = true },
                onDelete = { grade ->
                    firebaseManager.deleteGrade(grade.id) { success, error ->
                        if (success) Toast.makeText(context, "Grade deleted", Toast.LENGTH_SHORT).show()
                        else Toast.makeText(context, "Error: $error", Toast.LENGTH_SHORT).show()
                    }
                }
            )

            if (showAddDialog) {
                AddGradeDialog(
                    subjectName = subjectName,
                    onDismiss = { showAddDialog = false },
                    onSave = { activityName, score ->
                        firebaseManager.addGrade(subjectName, score, activityName) { success, error ->
                            if (success) {
                                showAddDialog = false
                            } else {
                                Toast.makeText(context, "Error: $error", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GradesScreen(
    subjectName: String,
    grades: List<Grade>,
    kkm: Int,
    onBackClick: () -> Unit,
    onAddClick: () -> Unit,
    onDelete: (Grade) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("$subjectName Grades", fontWeight = FontWeight.Bold) },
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
                Icon(safeSystemPainterResource(android.R.drawable.ic_input_add), contentDescription = "Add Grade")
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

            Column(modifier = Modifier.fillMaxSize()) {
                DashboardCard(grades, kkm)

                LazyColumn(
                    contentPadding = PaddingValues(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(grades) { grade ->
                        GradeItemCard(
                            grade = grade,
                            kkm = kkm,
                            onDeleteClick = { onDelete(grade) }
                        )
                    }
                    item { Spacer(modifier = Modifier.height(80.dp)) }
                }
            }
        }
    }
}

@Composable
fun DashboardCard(grades: List<Grade>, kkm: Int) {
    var highest = 0
    var lowest = 0
    var average = 0.0
    var diatas = 0
    var dibawah = 0
    val total = grades.size

    if (total > 0) {
        var sum = 0
        highest = Int.MIN_VALUE
        lowest = Int.MAX_VALUE
        
        grades.forEach { grade ->
            val s = grade.score
            sum += s
            if (s > highest) highest = s
            if (s < lowest) lowest = s
            if (s >= kkm) diatas++ else dibawah++
        }
        average = sum.toDouble() / total
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)), // brand_secondary
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Total Data", color = Color.Gray, fontSize = 12.sp)
                    Text("$total", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF6366F1).copy(alpha = 0.2f) // brand_primary 20%
                ) {
                    Text(
                        "Target KKM: $kkm",
                        color = Color(0xFF818CF8), // brand_primary variant
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Divider(color = Color.White.copy(alpha = 0.1f))
            Spacer(modifier = Modifier.height(16.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StatItem(label = "Rata-Rata", value = String.format(Locale.getDefault(), "%.1f", average))
                StatItem(label = "Tertinggi", value = "$highest")
                StatItem(label = "Terendah", value = "$lowest")
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StatItem(label = "Di Atas $kkm", value = "$diatas", valueColor = Color(0xFF10B981)) // Emerald
                StatItem(label = "Di Bawah $kkm", value = "$dibawah", valueColor = Color(0xFFF43F5E)) // Rose
            }
        }
    }
}

@Composable
fun StatItem(label: String, value: String, valueColor: Color = Color.White) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, color = Color.Gray, fontSize = 11.sp)
        Text(
            text = value,
            color = valueColor,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

@Composable
fun GradeItemCard(
    grade: Grade,
    kkm: Int,
    onDeleteClick: () -> Unit
) {
    val sdf = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val score = grade.score
    val statusColor = when {
        score >= kkm -> Color(0xFF10B981) // Emerald
        score >= kkm - 15 -> Color(0xFFF59E0B) // Amber
        else -> Color(0xFFF43F5E) // Rose
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Grade") },
            text = { Text("Are you sure you want to delete this grade record?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteClick()
                        showDeleteConfirm = false
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .background(statusColor)
            )
            
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = grade.type,
                        color = Color.Black,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = grade.createdAt?.let { sdf.format(it) } ?: "",
                        color = Color.Gray,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = statusColor,
                    modifier = Modifier.padding(end = 12.dp)
                ) {
                    Text(
                        text = "$score",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }

                IconButton(onClick = { showDeleteConfirm = true }) {
                    Icon(
                        painter = safeSystemPainterResource(android.R.drawable.ic_menu_delete),
                        contentDescription = "Delete",
                        tint = Color(0xFFB00020) // error color
                    )
                }
            }
        }
    }
}

@Composable
fun AddGradeDialog(
    subjectName: String,
    onDismiss: () -> Unit,
    onSave: (activityName: String, score: Int) -> Unit
) {
    var activityName by remember { mutableStateOf("") }
    var scoreStr by remember { mutableStateOf("") }
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add New Grade") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = subjectName,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Subject Name") },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                )
                OutlinedTextField(
                    value = activityName,
                    onValueChange = { activityName = it },
                    label = { Text("Activity Name (e.g. Midterm)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                )
                OutlinedTextField(
                    value = scoreStr,
                    onValueChange = { scoreStr = it },
                    label = { Text("Score (0-100)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val score = scoreStr.toIntOrNull()
                if (activityName.isNotEmpty() && score != null && score in 0..100) {
                    onSave(activityName.trim(), score)
                } else {
                    Toast.makeText(context, "Please enter valid activity and score (0-100)", Toast.LENGTH_SHORT).show()
                }
            }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}