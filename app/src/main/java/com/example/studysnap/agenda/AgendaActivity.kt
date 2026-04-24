package com.example.studysnap.agenda

import com.example.studysnap.safeSystemPainterResource

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.example.studysnap.R
import com.example.studysnap.moneysnap.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import android.location.Geocoder

class AgendaActivity : ComponentActivity() {

    private val calendar = Calendar.getInstance()
    private var refreshJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                com.example.studysnap.activity.ActivityRepository(this@AgendaActivity).recordActivity()
            } catch (e: Exception) { }
        }

        setContent {
            val context = LocalContext.current
            var agendas by remember { mutableStateOf<List<Agenda>>(emptyList()) }
            var selectedCalendar by remember { mutableStateOf(Calendar.getInstance()) }
            var refreshTrigger by remember { mutableStateOf(0) }

            val loadAgenda = {
                lifecycleScope.launch(Dispatchers.IO) {
                    val startOfDay = getStartOfDay(selectedCalendar.timeInMillis)
                    val db = AppDatabase.getInstance(context)
                    val result = db.agendaDao().getByDate(startOfDay)
                    withContext(Dispatchers.Main) {
                        agendas = result
                    }
                }
                Unit
            }

            LaunchedEffect(selectedCalendar, refreshTrigger) {
                loadAgenda()
            }

            // Auto-refresh every 60 seconds for live timeline updates
            LaunchedEffect(Unit) {
                while (true) {
                    delay(60000)
                    refreshTrigger++
                }
            }

            AgendaScreen(
                selectedCalendar = selectedCalendar,
                agendas = agendas,
                onBackClick = { onBackPressedDispatcher.onBackPressed() },
                onDateChange = { year, month, day ->
                    val newCal = Calendar.getInstance()
                    newCal.set(year, month, day)
                    selectedCalendar = newCal
                },
                onAddClick = {
                    val intent = Intent(this@AgendaActivity, AddAgendaActivity::class.java)
                    intent.putExtra("SELECTED_DATE_MILLIS", getStartOfDay(selectedCalendar.timeInMillis))
                    startActivity(intent)
                },
                onDeleteClick = { agenda ->
                    lifecycleScope.launch(Dispatchers.IO) {
                        AppDatabase.getInstance(context).agendaDao().delete(agenda)
                        withContext(Dispatchers.Main) {
                            refreshTrigger++
                        }
                    }
                }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        // Force recomposition on resume (e.g. coming back from AddAgendaActivity)
        setContent {
            val context = LocalContext.current
            var agendas by remember { mutableStateOf<List<Agenda>>(emptyList()) }
            var selectedCalendar by remember { mutableStateOf(calendar) }
            var refreshTrigger by remember { mutableStateOf(0) }

            val loadAgenda = {
                lifecycleScope.launch(Dispatchers.IO) {
                    val startOfDay = getStartOfDay(selectedCalendar.timeInMillis)
                    val db = AppDatabase.getInstance(context)
                    val result = db.agendaDao().getByDate(startOfDay)
                    withContext(Dispatchers.Main) {
                        agendas = result
                    }
                }
                Unit
            }

            LaunchedEffect(selectedCalendar, refreshTrigger) {
                loadAgenda()
            }

            LaunchedEffect(Unit) {
                while (true) {
                    delay(60000)
                    refreshTrigger++
                }
            }

            AgendaScreen(
                selectedCalendar = selectedCalendar,
                agendas = agendas,
                onBackClick = { onBackPressedDispatcher.onBackPressed() },
                onDateChange = { year, month, day ->
                    val newCal = Calendar.getInstance()
                    newCal.set(year, month, day)
                    selectedCalendar = newCal
                    calendar.set(year, month, day)
                },
                onAddClick = {
                    val intent = Intent(this@AgendaActivity, AddAgendaActivity::class.java)
                    intent.putExtra("SELECTED_DATE_MILLIS", getStartOfDay(selectedCalendar.timeInMillis))
                    startActivity(intent)
                },
                onDeleteClick = { agenda ->
                    lifecycleScope.launch(Dispatchers.IO) {
                        AppDatabase.getInstance(context).agendaDao().delete(agenda)
                        withContext(Dispatchers.Main) {
                            refreshTrigger++
                        }
                    }
                }
            )
        }
    }

    private fun getStartOfDay(millis: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgendaScreen(
    selectedCalendar: Calendar,
    agendas: List<Agenda>,
    onBackClick: () -> Unit,
    onDateChange: (year: Int, month: Int, day: Int) -> Unit,
    onAddClick: () -> Unit,
    onDeleteClick: (Agenda) -> Unit
) {
    val displayFormat = remember { SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.ENGLISH) }
    val todayCal = remember { Calendar.getInstance() }

    val dateLabel = if (selectedCalendar.get(Calendar.YEAR) == todayCal.get(Calendar.YEAR) &&
        selectedCalendar.get(Calendar.DAY_OF_YEAR) == todayCal.get(Calendar.DAY_OF_YEAR)) {
        "Today, ${SimpleDateFormat("dd MMMM yyyy", Locale.ENGLISH).format(selectedCalendar.time)}"
    } else {
        displayFormat.format(selectedCalendar.time)
    }

    var showDatePicker by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Agenda", fontWeight = FontWeight.Bold) },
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
                containerColor = Color(0xFF6366F1),
                contentColor = Color.White
            ) {
                Icon(safeSystemPainterResource(android.R.drawable.ic_input_add), contentDescription = "Add Agenda")
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF8FAFC))
                .padding(paddingValues)
        ) {
            // Date selector card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                onClick = { showDatePicker = true }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Selected Date", color = Color(0xFF94A3B8), fontSize = 12.sp)
                        Text(dateLabel, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                            modifier = Modifier.padding(top = 4.dp))
                    }
                    Icon(
                        safeSystemPainterResource(android.R.drawable.ic_menu_my_calendar),
                        contentDescription = "Pick Date",
                        tint = Color(0xFF818CF8)
                    )
                }
            }

            if (showDatePicker) {
                val datePickerState = rememberDatePickerState(
                    initialSelectedDateMillis = selectedCalendar.timeInMillis
                )
                DatePickerDialog(
                    onDismissRequest = { showDatePicker = false },
                    confirmButton = {
                        TextButton(onClick = {
                            datePickerState.selectedDateMillis?.let { millis ->
                                val cal = Calendar.getInstance()
                                cal.timeInMillis = millis
                                onDateChange(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))
                            }
                            showDatePicker = false
                        }) { Text("OK") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
                    }
                ) {
                    DatePicker(state = datePickerState)
                }
            }

            // Agenda list or empty state
            if (agendas.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            safeSystemPainterResource(android.R.drawable.ic_menu_agenda),
                            contentDescription = null,
                            tint = Color(0xFFCBD5E1),
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("No agenda for this day", color = Color(0xFF94A3B8), fontSize = 16.sp)
                        Text("Tap + to add one", color = Color(0xFFCBD5E1), fontSize = 14.sp)
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(agendas) { index, agenda ->
                        AgendaTimelineItem(
                            agenda = agenda,
                            isLast = index == agendas.size - 1,
                            onDeleteClick = { onDeleteClick(agenda) }
                        )
                    }
                    item { Spacer(modifier = Modifier.height(80.dp)) }
                }
            }
        }
    }
}

@Composable
fun AgendaTimelineItem(
    agenda: Agenda,
    isLast: Boolean,
    onDeleteClick: () -> Unit
) {
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.ENGLISH) }
    val now = System.currentTimeMillis()
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val context = LocalContext.current

    // Timeline status colors
    val (nodeColor, nodeBorderColor, lineColor, titleColor, timeColor, descColor, cardBorderColor, cardBg) = when {
        now > agenda.endTime -> TimelineColors(
            nodeColor = Color(0xFFE2E8F0),
            nodeBorderColor = Color(0xFFE2E8F0),
            lineColor = Color(0xFFF1F5F9),
            titleColor = Color(0xFF94A3B8),
            timeColor = Color(0xFF94A3B8),
            descColor = Color(0xFFCBD5E1),
            cardBorderColor = Color(0xFFF1F5F9),
            cardBg = Color(0xFFF8FAFC)
        )
        now in agenda.startTime..agenda.endTime -> TimelineColors(
            nodeColor = Color(0xFF3B82F6),
            nodeBorderColor = Color(0xFFBFDBFE),
            lineColor = Color(0xFF3B82F6),
            titleColor = Color(0xFF1E293B),
            timeColor = Color(0xFF3B82F6),
            descColor = Color(0xFF64748B),
            cardBorderColor = Color(0xFFBFDBFE),
            cardBg = Color.White
        )
        else -> TimelineColors(
            nodeColor = Color.White,
            nodeBorderColor = Color(0xFFCBD5E1),
            lineColor = Color(0xFFE2E8F0),
            titleColor = Color(0xFF1E293B),
            timeColor = Color(0xFF64748B),
            descColor = Color(0xFF64748B),
            cardBorderColor = Color(0xFFE2E8F0),
            cardBg = Color.White
        )
    }

    // Location resolution
    var locationText by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(agenda.latitude, agenda.longitude) {
        if (agenda.latitude != null && agenda.longitude != null) {
            locationText = String.format(Locale.ENGLISH, "%.4f, %.4f", agenda.latitude, agenda.longitude)
            withContext(Dispatchers.IO) {
                try {
                    @Suppress("DEPRECATION")
                    val results = Geocoder(context, Locale.getDefault())
                        .getFromLocation(agenda.latitude, agenda.longitude, 1)
                    results?.firstOrNull()?.let { addr ->
                        val parts = mutableListOf<String>()
                        addr.featureName?.let { parts.add(it) }
                        addr.locality?.let { parts.add(it) }
                        if (parts.isEmpty()) addr.adminArea?.let { parts.add(it) }
                        if (parts.isNotEmpty()) {
                            withContext(Dispatchers.Main) {
                                locationText = parts.joinToString(", ")
                            }
                        }
                    }
                } catch (_: Exception) { }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Agenda") },
            text = { Text("Are you sure you want to delete \"${agenda.title}\"?") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteClick()
                    showDeleteConfirm = false
                }) { Text("Delete", color = Color.Red) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        // Timeline column (node + line)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(32.dp)
        ) {
            // Node
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(nodeColor)
                    .then(
                        if (nodeBorderColor != nodeColor)
                            Modifier.background(nodeColor)
                        else Modifier
                    )
            )
            // Line
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(80.dp)
                        .background(lineColor)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Content card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = cardBg),
            border = CardDefaults.outlinedCardBorder().copy(
                width = if (now in agenda.startTime..agenda.endTime) 2.dp else 1.dp
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = "${timeFormat.format(Date(agenda.startTime))} - ${timeFormat.format(Date(agenda.endTime))}",
                        color = timeColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    IconButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.size(20.dp)) {
                        Icon(safeSystemPainterResource(android.R.drawable.ic_menu_delete), contentDescription = "Delete", tint = Color(0xFFB00020), modifier = Modifier.size(16.dp))
                    }
                }

                Text(
                    text = agenda.title,
                    color = titleColor,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp)
                )

                if (!agenda.description.isNullOrEmpty()) {
                    Text(
                        text = agenda.description,
                        color = descColor,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                if (locationText != null) {
                    Row(
                        modifier = Modifier.padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            safeSystemPainterResource(android.R.drawable.ic_menu_compass),
                            contentDescription = "Location",
                            tint = Color(0xFF6366F1),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = locationText!!,
                            color = Color(0xFF64748B),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

// Helper data class for timeline styling
data class TimelineColors(
    val nodeColor: Color,
    val nodeBorderColor: Color,
    val lineColor: Color,
    val titleColor: Color,
    val timeColor: Color,
    val descColor: Color,
    val cardBorderColor: Color,
    val cardBg: Color
)
