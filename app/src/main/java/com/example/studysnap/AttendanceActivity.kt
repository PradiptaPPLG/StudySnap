package com.example.studysnap

import com.example.studysnap.safeSystemPainterResource

import android.app.DatePickerDialog
import android.content.Intent
import android.os.Bundle
import android.widget.CalendarView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class AttendanceActivity : ComponentActivity() {

    private lateinit var firebaseManager: FirebaseManager
    private var subjectName: String = ""
    private var attendanceListener: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                com.example.studysnap.activity.ActivityRepository(this@AttendanceActivity).recordActivity()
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

        subjectName = intent.getStringExtra("SUBJECT_NAME") ?: "Subject"

        setContent {
            val context = LocalContext.current
            var attendances by remember { mutableStateOf<List<Attendance>>(emptyList()) }
            var showAddDialog by remember { mutableStateOf(false) }
            var editingAttendance by remember { mutableStateOf<Attendance?>(null) }
            var showDeleteConfirm by remember { mutableStateOf<Attendance?>(null) }

            DisposableEffect(Unit) {
                attendanceListener = firebaseManager.observeAttendances(subjectName) { data ->
                    attendances = data
                }
                onDispose {
                    attendanceListener?.remove()
                }
            }

            AttendanceScreen(
                subjectName = subjectName,
                attendances = attendances,
                onBackClick = { onBackPressedDispatcher.onBackPressed() },
                onAddClick = { showAddDialog = true },
                onEditClick = { editingAttendance = it },
                onDeleteClick = { showDeleteConfirm = it }
            )

            if (showAddDialog || editingAttendance != null) {
                val isEdit = editingAttendance != null
                val initialDate = editingAttendance?.date ?: Date()
                val initialStatus = editingAttendance?.status ?: "Present"
                val initialNotes = editingAttendance?.notes ?: ""

                AddAttendanceDialog(
                    initialDate = initialDate,
                    initialStatus = initialStatus,
                    initialNotes = initialNotes,
                    isEdit = isEdit,
                    onDismiss = {
                        showAddDialog = false
                        editingAttendance = null
                    },
                    onSave = { date, status, notes ->
                        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                        val targetDateStr = sdf.format(date)
                        
                        val isDuplicate = attendances.any { existing ->
                            val existingDateStr = existing.date?.let { sdf.format(it) } ?: ""
                            existingDateStr == targetDateStr && existing.id != editingAttendance?.id
                        }

                        if (isDuplicate) {
                            Toast.makeText(context, "Attendance data for this date already exists!", Toast.LENGTH_LONG).show()
                        } else {
                            if (isEdit) {
                                firebaseManager.updateAttendance(editingAttendance!!.id, date, status, notes) { success, error ->
                                    if (success) {
                                        Toast.makeText(context, "Updated successfully", Toast.LENGTH_SHORT).show()
                                        showAddDialog = false
                                        editingAttendance = null
                                    } else {
                                        Toast.makeText(context, "Error: $error", Toast.LENGTH_LONG).show()
                                    }
                                }
                            } else {
                                firebaseManager.addAttendance(subjectName, date, status, notes) { success, error ->
                                    if (success) {
                                        lifecycleScope.launch(Dispatchers.IO) {
                                            com.example.studysnap.activity.ActivityRepository(this@AttendanceActivity).recordActivity()
                                        }
                                        showAddDialog = false
                                        editingAttendance = null
                                    } else {
                                        Toast.makeText(context, "Error: $error", Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        }
                    }
                )
            }

            if (showDeleteConfirm != null) {
                val toDelete = showDeleteConfirm!!
                AlertDialog(
                    onDismissRequest = { showDeleteConfirm = null },
                    title = { Text("Delete Attendance") },
                    text = { Text("Are you sure you want to delete this record?") },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                firebaseManager.deleteAttendance(toDelete.id) { success, error ->
                                    if (success) Toast.makeText(context, "Deleted safely", Toast.LENGTH_SHORT).show()
                                    else Toast.makeText(context, "Error: $error", Toast.LENGTH_SHORT).show()
                                }
                                showDeleteConfirm = null
                            }
                        ) { Text("Delete", color = Color.Red) }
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
fun AttendanceScreen(
    subjectName: String,
    attendances: List<Attendance>,
    onBackClick: () -> Unit,
    onAddClick: () -> Unit,
    onEditClick: (Attendance) -> Unit,
    onDeleteClick: (Attendance) -> Unit
) {
    var selectedDateMillis by remember { mutableStateOf<Long?>(null) }
    
    val sdf = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }
    
    val filteredAttendances = if (selectedDateMillis != null) {
        val targetDateStr = sdf.format(Date(selectedDateMillis!!))
        attendances.filter { it.date?.let { d -> sdf.format(d) } == targetDateStr }
    } else {
        attendances.sortedByDescending { it.date }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("$subjectName Attendance", fontWeight = FontWeight.Bold) },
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
                Icon(safeSystemPainterResource(android.R.drawable.ic_input_add), contentDescription = "Add Attendance")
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
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 80.dp)
            ) {
                item {
                    DashboardStats(attendances)
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Filter by Calendar", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                if (selectedDateMillis != null) {
                                    TextButton(onClick = { selectedDateMillis = null }) {
                                        Text("Show All")
                                    }
                                }
                            }
                            
                            AndroidView(
                                factory = { ctx ->
                                    CalendarView(ctx).apply {
                                        setOnDateChangeListener { _, year, month, dayOfMonth ->
                                            val cal = Calendar.getInstance()
                                            cal.set(year, month, dayOfMonth)
                                            selectedDateMillis = cal.timeInMillis
                                        }
                                    }
                                },
                                update = { view ->
                                    if (selectedDateMillis != null) {
                                        view.date = selectedDateMillis!!
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                            )
                        }
                    }
                }

                item {
                    val headerText = if (selectedDateMillis != null) {
                        val displayFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                        "Records for ${displayFormat.format(Date(selectedDateMillis!!))}"
                    } else "All Records"
                    
                    Text(
                        text = headerText,
                        fontWeight = FontWeight.Bold,
                        color = Color.DarkGray,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }

                if (filteredAttendances.isEmpty()) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            Text("No attendance data found", color = Color.Gray)
                        }
                    }
                } else {
                    items(filteredAttendances) { attendance ->
                        AttendanceItemCard(
                            attendance = attendance,
                            onEditClick = { onEditClick(attendance) },
                            onDeleteClick = { onDeleteClick(attendance) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DashboardStats(attendances: List<Attendance>) {
    var hadir = 0
    var izin = 0
    var sakit = 0
    var alpa = 0
    val total = attendances.size

    attendances.forEach { a ->
        when (a.status.lowercase(Locale.getDefault())) {
            "hadir", "present" -> hadir++
            "izin", "excused" -> izin++
            "sakit", "sick" -> sakit++
            "alpa", "absent" -> alpa++
        }
    }

    val percentage = if (total > 0) (hadir.toDouble() / total.toDouble()) * 100 else 0.0

    Card(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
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
                    Text("Attendance Rate", color = Color.Gray, fontSize = 12.sp)
                    Text("${String.format(Locale.getDefault(), "%.1f", percentage)}%", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF6366F1).copy(alpha = 0.2f) // brand_primary var
                ) {
                    Text(
                        "$total Total",
                        color = Color(0xFF818CF8), // light tint
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Divider(color = Color.White.copy(alpha = 0.1f))
            Spacer(modifier = Modifier.height(16.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StatItem(label = "Present", value = "$hadir", valueColor = Color(0xFF10B981)) // Emerald
                StatItem(label = "Excused", value = "$izin", valueColor = Color(0xFF3B82F6)) // Blue
                StatItem(label = "Sick", value = "$sakit", valueColor = Color(0xFFF59E0B)) // Amber
                StatItem(label = "Absent", value = "$alpa", valueColor = Color(0xFFF43F5E)) // Rose
            }
        }
    }
}

@Composable
fun AttendanceItemCard(
    attendance: Attendance,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    val sdf = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    
    val status = attendance.status
    val statusLower = status.lowercase(Locale.getDefault())

    val (bgColor, textColor) = when (statusLower) {
        "hadir", "present" -> Pair(Color(0xFFD1FAE5), Color(0xFF065F46)) // Emerald
        "izin", "excused" -> Pair(Color(0xFFDBEAFE), Color(0xFF1E40AF)) // Blue
        "sakit", "sick" -> Pair(Color(0xFFFEF3C7), Color(0xFF92400E)) // Amber
        "alpa", "absent" -> Pair(Color(0xFFFFE4E6), Color(0xFF9F1239)) // Rose
        else -> Pair(Color(0xFFF1F5F9), Color(0xFF475569)) // Gray
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = attendance.date?.let { sdf.format(it) } ?: "Unknown Date",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                    
                    if (!attendance.notes.isNullOrBlank()) {
                        Text(
                            text = attendance.notes,
                            fontSize = 14.sp,
                            color = Color.DarkGray,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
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

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = bgColor
            ) {
                Text(
                    text = status,
                    color = textColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddAttendanceDialog(
    initialDate: Date,
    initialStatus: String,
    initialNotes: String,
    isEdit: Boolean,
    onDismiss: () -> Unit,
    onSave: (date: Date, status: String, notes: String) -> Unit
) {
    val context = LocalContext.current
    var date by remember { mutableStateOf(initialDate) }
    var notes by remember { mutableStateOf(initialNotes) }
    
    val statuses = listOf("Present", "Excused", "Sick", "Absent")
    val initialIndex = statuses.indexOf(initialStatus).takeIf { it >= 0 } ?: 0
    var selectedIndex by remember { mutableStateOf(initialIndex) }
    var expanded by remember { mutableStateOf(false) }

    val sdf = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    val showDatePicker = {
        val cal = Calendar.getInstance()
        cal.time = date
        DatePickerDialog(context, { _, year, month, dayOfMonth ->
            val newCal = Calendar.getInstance()
            newCal.set(year, month, dayOfMonth)
            date = newCal.time
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEdit) "Edit Attendance" else "Add Attendance") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = sdf.format(date),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Date") },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    trailingIcon = {
                        IconButton(onClick = showDatePicker) {
                            Icon(safeSystemPainterResource(android.R.drawable.ic_menu_my_calendar), contentDescription = "Pick date")
                        }
                    }
                )

                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                ) {
                    OutlinedTextField(
                        value = statuses[selectedIndex],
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
                        statuses.forEachIndexed { index, displayStatus ->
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

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (Optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(date, statuses[selectedIndex], notes.trim()) }) {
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
