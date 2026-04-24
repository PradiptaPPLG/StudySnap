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
import com.google.firebase.firestore.ListenerRegistration

class ScheduleActivity : ComponentActivity() {
    private lateinit var firebaseManager: FirebaseManager
    private var scheduleListener: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        firebaseManager = FirebaseManager()

        if (firebaseManager.currentUser == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        setContent {
            var schedules by remember { mutableStateOf<List<Schedule>>(emptyList()) }
            var showAddDialog by remember { mutableStateOf(false) }
            var scheduleToDelete by remember { mutableStateOf<Schedule?>(null) }
            
            val context = LocalContext.current

            DisposableEffect(Unit) {
                scheduleListener = firebaseManager.observeSchedules { data ->
                    schedules = data
                }
                onDispose {
                    scheduleListener?.remove()
                }
            }

            ScheduleScreen(
                schedules = schedules,
                onBackClick = { onBackPressedDispatcher.onBackPressed() },
                onAddClick = { showAddDialog = true },
                onDeleteClick = { schedule -> scheduleToDelete = schedule }
            )

            if (showAddDialog) {
                AddScheduleDialog(
                    existingSchedules = schedules,
                    onDismiss = { showAddDialog = false },
                    onSave = { subject, day, time ->
                        firebaseManager.addSchedule(subject, day, time) { success, error ->
                            runOnUiThread {
                                if (success) {
                                    showAddDialog = false
                                    Toast.makeText(context, "Schedule added", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Error: $error", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    }
                )
            }

            if (scheduleToDelete != null) {
                AlertDialog(
                    onDismissRequest = { scheduleToDelete = null },
                    title = { Text("Delete Schedule") },
                    text = { Text("Are you sure you want to delete this schedule?") },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                val id = scheduleToDelete!!.id
                                firebaseManager.deleteSchedule(id) { success, error ->
                                    runOnUiThread {
                                        if (success) {
                                            Toast.makeText(context, "Schedule deleted", Toast.LENGTH_SHORT).show()
                                        } else {
                                            Toast.makeText(context, "Error: $error", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                                scheduleToDelete = null
                            }
                        ) {
                            Text("Delete")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { scheduleToDelete = null }) {
                            Text("Cancel")
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    schedules: List<Schedule>,
    onBackClick: () -> Unit,
    onAddClick: () -> Unit,
    onDeleteClick: (Schedule) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("School Schedule", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(safeSystemPainterResource(android.R.drawable.ic_menu_revert), contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.White
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddClick,
                containerColor = Color(0xFF6366F1), // brand_primary
                contentColor = Color.White
            ) {
                Icon(safeSystemPainterResource(android.R.drawable.ic_input_add), contentDescription = "Add Schedule")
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
                items(schedules) { schedule ->
                    ScheduleItemCard(
                        schedule = schedule,
                        onDeleteClick = { onDeleteClick(schedule) }
                    )
                }
                item { 
                    Spacer(modifier = Modifier.height(80.dp))
                }
            }
        }
    }
}

@Composable
fun ScheduleItemCard(
    schedule: Schedule,
    onDeleteClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            // dynamic accent strip
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .background(Color(0xFF6366F1)) // brand_primary
            )
            
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Card(
                            shape = RoundedCornerShape(6.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFE8EAF6))
                        ) {
                            Text(
                                text = schedule.day,
                                color = Color(0xFF3F51B5),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        Text(
                            text = schedule.time,
                            color = Color.Gray,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(start = 10.dp)
                        )
                    }

                    Text(
                        text = schedule.subject,
                        color = Color.Black,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                IconButton(onClick = onDeleteClick) {
                    Icon(
                        painter = safeSystemPainterResource(android.R.drawable.ic_menu_delete),
                        contentDescription = "Delete",
                        tint = Color(0xFFB00020) // md_theme_light_error
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddScheduleDialog(
    existingSchedules: List<Schedule>,
    onDismiss: () -> Unit,
    onSave: (subject: String, day: String, time: String) -> Unit
) {
    var subject by remember { mutableStateOf("") }

    val days = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
    var expanded by remember { mutableStateOf(false) }
    var selectedDay by remember { mutableStateOf(days[0]) }

    var startHour by remember { mutableIntStateOf(8) }
    var startMinute by remember { mutableIntStateOf(0) }
    var endHour by remember { mutableIntStateOf(10) }
    var endMinute by remember { mutableIntStateOf(0) }

    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }

    val context = LocalContext.current

    fun formatTime(h: Int, m: Int): String = String.format("%02d:%02d", h, m)
    fun timeToMinutes(h: Int, m: Int): Int = h * 60 + m
    fun parseTimeRange(time: String): Pair<Int, Int>? {
        val parts = time.split("-").map { it.trim() }
        if (parts.size != 2) return null
        return try {
            val s = parts[0].split(":").let { it[0].toInt() * 60 + it[1].toInt() }
            val e = parts[1].split(":").let { it[0].toInt() * 60 + it[1].toInt() }
            Pair(s, e)
        } catch (_: Exception) { null }
    }

    if (showStartPicker) {
        val tpState = rememberTimePickerState(initialHour = startHour, initialMinute = startMinute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { showStartPicker = false },
            title = { Text("Select Start Time") },
            text = { TimePicker(state = tpState) },
            confirmButton = {
                TextButton(onClick = {
                    startHour = tpState.hour
                    startMinute = tpState.minute
                    showStartPicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showStartPicker = false }) { Text("Cancel") }
            }
        )
    }

    if (showEndPicker) {
        val tpState = rememberTimePickerState(initialHour = endHour, initialMinute = endMinute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { showEndPicker = false },
            title = { Text("Select End Time") },
            text = { TimePicker(state = tpState) },
            confirmButton = {
                TextButton(onClick = {
                    endHour = tpState.hour
                    endMinute = tpState.minute
                    showEndPicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showEndPicker = false }) { Text("Cancel") }
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add New Schedule") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                )

                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                ) {
                    OutlinedTextField(
                        value = selectedDay,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Day") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        days.forEach { day ->
                            DropdownMenuItem(
                                text = { Text(day) },
                                onClick = {
                                    selectedDay = day
                                    expanded = false
                                }
                            )
                        }
                    }
                }

                Text("Time", fontSize = 13.sp, color = Color.Gray, modifier = Modifier.padding(bottom = 6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedCard(
                        onClick = { showStartPicker = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Start", fontSize = 11.sp, color = Color.Gray)
                            Text(
                                text = formatTime(startHour, startMinute),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF6366F1)
                            )
                        }
                    }

                    Text("—", fontSize = 18.sp, color = Color.Gray)

                    OutlinedCard(
                        onClick = { showEndPicker = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("End", fontSize = 11.sp, color = Color.Gray)
                            Text(
                                text = formatTime(endHour, endMinute),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFE11D48)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (subject.trim().isEmpty()) {
                    Toast.makeText(context, "Please enter a subject name", Toast.LENGTH_SHORT).show()
                    return@TextButton
                }

                val newStart = timeToMinutes(startHour, startMinute)
                val newEnd = timeToMinutes(endHour, endMinute)

                if (newEnd <= newStart) {
                    Toast.makeText(context, "End time must be after start time", Toast.LENGTH_SHORT).show()
                    return@TextButton
                }

                // Check for conflicts on the same day
                val conflict = existingSchedules
                    .filter { it.day.equals(selectedDay, ignoreCase = true) }
                    .any { existing ->
                        val range = parseTimeRange(existing.time)
                        if (range != null) {
                            val (eStart, eEnd) = range
                            newStart < eEnd && newEnd > eStart // overlap check
                        } else false
                    }

                if (conflict) {
                    Toast.makeText(context, "⚠️ Schedule conflicts with existing one on $selectedDay!", Toast.LENGTH_LONG).show()
                    return@TextButton
                }

                val timeStr = "${formatTime(startHour, startMinute)} - ${formatTime(endHour, endMinute)}"
                onSave(subject.trim(), selectedDay, timeStr)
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