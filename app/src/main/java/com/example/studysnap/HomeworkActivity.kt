package com.example.studysnap

import com.example.studysnap.safeSystemPainterResource

import android.Manifest
import android.app.DatePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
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
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class HomeworkActivity : ComponentActivity() {
    private lateinit var firebaseManager: FirebaseManager
    private var subjectName: String = ""
    private var homeworkListener: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        firebaseManager = FirebaseManager()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }

        if (firebaseManager.currentUser == null) {
            val intent = Intent(this, LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
            return
        }

        subjectName = intent.getStringExtra("SUBJECT_NAME") ?: "General"

        setContent {
            var homeworks by remember { mutableStateOf<List<Homework>>(emptyList()) }
            var showAddDialog by remember { mutableStateOf(false) }
            val context = LocalContext.current

            DisposableEffect(Unit) {
                homeworkListener = firebaseManager.observeHomeworks(subjectName) { data ->
                    homeworks = data
                }
                onDispose {
                    homeworkListener?.remove()
                }
            }

            HomeworkScreen(
                subjectName = subjectName,
                homeworks = homeworks,
                onBackClick = { onBackPressedDispatcher.onBackPressed() },
                onAddClick = { showAddDialog = true },
                onStatusChange = { homework, newStatus ->
                    firebaseManager.updateHomeworkStatus(homework.id, newStatus) { success, error ->
                        if (!success) Toast.makeText(context, "Error: $error", Toast.LENGTH_SHORT).show()
                    }
                },
                onDelete = { homework ->
                    firebaseManager.deleteHomework(homework.id) { success, error ->
                        if (!success) Toast.makeText(context, "Error deleting: $error", Toast.LENGTH_SHORT).show()
                    }
                }
            )

            if (showAddDialog) {
                AddHomeworkDialog(
                    onDismiss = { showAddDialog = false },
                    onSave = { title, desc, startDate, dueDate ->
                        if (title.isNotEmpty()) {
                            val finalStartDate = startDate ?: Date()
                            firebaseManager.addHomework(subjectName, title, desc, finalStartDate, dueDate, "Belum Dikerjakan") { success, error ->
                                if (success) {
                                    lifecycleScope.launch(Dispatchers.IO) {
                                        com.example.studysnap.activity.ActivityRepository(this@HomeworkActivity).recordActivity()
                                    }
                                    dueDate?.let { scheduleReminder(title, it) }
                                    showAddDialog = false
                                } else {
                                    Toast.makeText(context, "Error: $error", Toast.LENGTH_LONG).show()
                                }
                            }
                        } else {
                            Toast.makeText(context, "Title cannot be empty", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        }
    }

    private fun scheduleReminder(title: String, dueDate: Date) {
        val currentTime = System.currentTimeMillis()
        val reminderTime = dueDate.time - (24 * 60 * 60 * 1000)
        var delay = reminderTime - currentTime

        if (delay <= 0) {
            Log.d("HomeworkActivity", "Deadline is too close or passed (< 1 day). Fallback to 1 hour delay if still in future.")
            if (dueDate.time > currentTime) {
                delay = 60 * 60 * 1000 // 1 hour
            } else {
                Log.d("HomeworkActivity", "Deadline already passed, no reminder scheduled.")
                return
            }
        }

        Log.d("HomeworkActivity", "Scheduling reminder for $title in ${delay}ms")

        val data = workDataOf("title" to "Deadline Tugas", "message" to "$title deadline besok!")

        val workRequest = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(data)
            .build()

        WorkManager.getInstance(this).enqueue(workRequest)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeworkScreen(
    subjectName: String,
    homeworks: List<Homework>,
    onBackClick: () -> Unit,
    onAddClick: () -> Unit,
    onStatusChange: (Homework, String) -> Unit,
    onDelete: (Homework) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("$subjectName Homework", fontWeight = FontWeight.Bold) },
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
                Icon(safeSystemPainterResource(android.R.drawable.ic_input_add), contentDescription = "Add Homework")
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
                items(homeworks) { hw ->
                    HomeworkItemCard(
                        homework = hw,
                        onStatusChange = { newStatus -> onStatusChange(hw, newStatus) },
                        onDeleteClick = { onDelete(hw) }
                    )
                }
                item { Spacer(modifier = Modifier.height(80.dp)) }
            }
        }
    }
}

@Composable
fun HomeworkItemCard(
    homework: Homework,
    onStatusChange: (String) -> Unit,
    onDeleteClick: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val sdf = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Homework") },
            text = { Text("Are you sure you want to delete this homework?") },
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
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = homework.title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                    Text(
                        text = homework.description,
                        fontSize = 14.sp,
                        color = Color.DarkGray,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                Box {
                    IconButton(onClick = { showMenu = true }, modifier = Modifier.size(24.dp)) {
                        Icon(safeSystemPainterResource(android.R.drawable.ic_menu_more), contentDescription = "Menu")
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Not done") },
                            onClick = {
                                onStatusChange("Belum Dikerjakan")
                                showMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Process") },
                            onClick = {
                                onStatusChange("Proses")
                                showMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Finished") },
                            onClick = {
                                onStatusChange("Selesai")
                                showMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete", color = Color.Red) },
                            onClick = {
                                showMenu = false
                                showDeleteConfirm = true
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                val statusText: String
                val bgColor: Color
                val textColor: Color

                when (homework.status) {
                    "Belum Dikerjakan" -> {
                        statusText = "Not done"
                        bgColor = Color(0xFFFFCDD2) // Red 100
                        textColor = Color(0xFFB71C1C) // Red 900
                    }
                    "Proses" -> {
                        statusText = "Process"
                        bgColor = Color(0xFFFFF9C4) // Yellow 100
                        textColor = Color(0xFFFBC02D) // Yellow 700
                    }
                    "Selesai" -> {
                        statusText = "Finished"
                        bgColor = Color(0xFFC8E6C9) // Green 100
                        textColor = Color(0xFF2E7D32) // Green 800
                    }
                    else -> {
                        statusText = homework.status
                        bgColor = Color(0xFFF5F5F5)
                        textColor = Color(0xFF757575)
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = bgColor,
                    modifier = Modifier.padding(end = 12.dp)
                ) {
                    Text(
                        text = statusText,
                        color = textColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Column {
                    Text(
                        text = "Start: ${homework.startDate?.let { sdf.format(it) } ?: "No Date"}",
                        fontSize = 11.sp,
                        color = Color.Gray
                    )
                    Text(
                        text = "Due: ${homework.dueDate?.let { sdf.format(it) } ?: "No Date"}",
                        fontSize = 11.sp,
                        color = Color.Gray
                    )
                }
            }
        }
    }
}

@Composable
fun AddHomeworkDialog(
    onDismiss: () -> Unit,
    onSave: (title: String, desc: String, startDate: Date?, dueDate: Date?) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    
    var startDate by remember { mutableStateOf<Date?>(null) }
    var dueDate by remember { mutableStateOf<Date?>(null) }
    
    val sdf = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    val showDatePicker = { onDateSelected: (Date) -> Unit ->
        val cal = Calendar.getInstance()
        DatePickerDialog(context, { _, year, month, dayOfMonth ->
            cal.set(year, month, dayOfMonth)
            onDateSelected(cal.time)
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add New Homework") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Description") },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                )
                OutlinedTextField(
                    value = startDate?.let { sdf.format(it) } ?: "",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Start Date") },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    trailingIcon = {
                        IconButton(onClick = { showDatePicker { d -> startDate = d } }) {
                            Icon(safeSystemPainterResource(android.R.drawable.ic_menu_my_calendar), contentDescription = "Pick start date")
                        }
                    }
                )
                OutlinedTextField(
                    value = dueDate?.let { sdf.format(it) } ?: "",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Due Date") },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    trailingIcon = {
                        IconButton(onClick = { showDatePicker { d -> dueDate = d } }) {
                            Icon(safeSystemPainterResource(android.R.drawable.ic_menu_my_calendar), contentDescription = "Pick due date")
                        }
                    }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(title.trim(), desc.trim(), startDate, dueDate) }) {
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