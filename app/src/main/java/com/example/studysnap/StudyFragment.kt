package com.example.studysnap

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.studysnap.agenda.AgendaActivity
import com.google.firebase.firestore.ListenerRegistration
import androidx.compose.ui.graphics.Brush
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class StudyFragment : Fragment() {

    private lateinit var firebaseManager: FirebaseManager
    private val resumeTrigger = mutableIntStateOf(0)

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        firebaseManager = FirebaseManager()
        return ComposeView(requireContext()).apply {
            setContent {
                StudyScreen(
                    resumeTrigger = resumeTrigger.intValue,
                    firebaseManager = firebaseManager,
                    onNavigateToProfile = { startActivity(Intent(requireContext(), ProfileActivity::class.java)) },
                    onNavigateToNotes = { startActivity(Intent(requireContext(), NotesActivity::class.java)) },
                    onNavigateToPhotos = { startActivity(Intent(requireContext(), PhotosActivity::class.java)) },
                    onNavigateToSchedule = { startActivity(Intent(requireContext(), ScheduleActivity::class.java)) },
                    onNavigateToAttendance = {
                        val intent = Intent(requireContext(), AttendanceActivity::class.java)
                        intent.putExtra("SUBJECT_NAME", "General")
                        startActivity(intent)
                    },
                    onNavigateToStudyMode = { startActivity(Intent(requireContext(), StudyModeActivity::class.java)) },
                    onNavigateToAgenda = { startActivity(Intent(requireContext(), AgendaActivity::class.java)) },
                    onNavigateToHomework = { subject ->
                        val intent = Intent(requireContext(), HomeworkActivity::class.java)
                        intent.putExtra("SUBJECT_NAME", subject)
                        startActivity(intent)
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTrigger.intValue++
    }
}

@Composable
fun StudyScreen(
    resumeTrigger: Int,
    firebaseManager: FirebaseManager,
    onNavigateToProfile: () -> Unit,
    onNavigateToNotes: () -> Unit,
    onNavigateToPhotos: () -> Unit,
    onNavigateToSchedule: () -> Unit,
    onNavigateToAttendance: () -> Unit,
    onNavigateToStudyMode: () -> Unit,
    onNavigateToAgenda: () -> Unit,
    onNavigateToHomework: (String) -> Unit
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    // Preferences & Date
    val tvDate = remember { SimpleDateFormat("EEEE, dd MMM", Locale.getDefault()).format(Date()) }
    var displayName by remember { mutableStateOf("Student") }
    var profileImage by remember { mutableStateOf<android.graphics.Bitmap?>(null) }

    // Heatmap states
    var streak by remember { mutableStateOf("0") }
    var bestDayText by remember { mutableStateOf("-") }
    var consistencyText by remember { mutableStateOf("Active 0/7 days this week") }
    var achievementText by remember { mutableStateOf("Belum ada") }
    
    // Using a list of HeatmapDay models dynamically updated
    val daysList = remember { mutableStateListOf<com.example.studysnap.activity.HeatmapDay>() }
    // Initialize adapter here so AndroidView doesn't recreate it unnecessarily
    val heatmapAdapter = remember { com.example.studysnap.activity.HeatmapAdapter(daysList) }

    // Homework states
    var upcomingHomeworkTitle by remember { mutableStateOf("All tasks completed!") }
    var upcomingHomeworkSubject by remember { mutableStateOf("Enjoy your break ✨") }
    var upcomingHomeworkDue by remember { mutableStateOf("No upcoming deadlines") }
    var hasHomework by remember { mutableStateOf(false) }

    LaunchedEffect(resumeTrigger) {
        val prefs = context.getSharedPreferences("UserProfile", Context.MODE_PRIVATE)
        displayName = prefs.getString("display_name", "Student") ?: "Student"

        val photoFile = java.io.File(context.filesDir, "profile_photo.jpg")
        if (photoFile.exists()) {
            val bitmap = BitmapFactory.decodeFile(photoFile.absolutePath)
            if (bitmap != null) {
                profileImage = bitmap
            }
        }

        // Load Heatmap Data
        withContext(Dispatchers.IO) {
            val format = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            format.timeZone = TimeZone.getDefault()
            val dayOfWeekFormat = SimpleDateFormat("EEEE", Locale.ENGLISH)
            dayOfWeekFormat.timeZone = TimeZone.getDefault()
            
            val calendar = java.util.Calendar.getInstance(TimeZone.getDefault())
            calendar.add(java.util.Calendar.DAY_OF_YEAR, -119)
            val startDateStr = format.format(calendar.time)

            // Optimized: Only fetch the last 120 days from database
            val records = com.example.studysnap.activity.ActivityRepository(context).getActivitiesSince(startDateStr)
            val recordMap = records.associateBy { it.date }

            val initialDaysList = mutableListOf<com.example.studysnap.activity.HeatmapDay>()
            val dayCounts = mutableMapOf<String, Int>()
            
            for (i in 0 until 120) {
                val dateStr = format.format(calendar.time)
                val count = recordMap[dateStr]?.count ?: 0
                initialDaysList.add(com.example.studysnap.activity.HeatmapDay(dateStr, count))
                
                val dayName = dayOfWeekFormat.format(calendar.time)
                dayCounts[dayName] = dayCounts.getOrDefault(dayName, 0) + count
                calendar.add(java.util.Calendar.DAY_OF_YEAR, 1)
            }
            
            var currentStreak = 0
            val calStreak = java.util.Calendar.getInstance(TimeZone.getDefault())
            val todayStrStreak = format.format(calStreak.time)
            
            if ((recordMap[todayStrStreak]?.count ?: 0) > 0) {
                currentStreak++
                calStreak.add(java.util.Calendar.DAY_OF_YEAR, -1)
                while (true) {
                    val prevStr = format.format(calStreak.time)
                    if ((recordMap[prevStr]?.count ?: 0) > 0) {
                        currentStreak++
                        calStreak.add(java.util.Calendar.DAY_OF_YEAR, -1)
                    } else break
                }
            } else {
                calStreak.add(java.util.Calendar.DAY_OF_YEAR, -1)
                while (true) {
                    val prevStr = format.format(calStreak.time)
                    if ((recordMap[prevStr]?.count ?: 0) > 0) {
                        currentStreak++
                        calStreak.add(java.util.Calendar.DAY_OF_YEAR, -1)
                    } else break
                }
            }

            val bestDay = dayCounts.maxByOrNull { it.value }?.key ?: "-"
            val bestDayCount = dayCounts.maxByOrNull { it.value }?.value ?: 0
            val bDayText = if (bestDayCount > 0) "$bestDay ($bestDayCount total)" else "-"
            
            var activeDaysThisWeek = 0
            for (i in initialDaysList.size - 7 until initialDaysList.size) {
                if (initialDaysList[i].count > 0) activeDaysThisWeek++
            }
            
            val sharedPrefs = context.getSharedPreferences("study_stats", android.content.Context.MODE_PRIVATE)
            val totalMinutes = sharedPrefs.getInt("total_minutes", 0)
            val studyLevel = com.example.studysnap.AchievementManager.getCurrentLevel(totalMinutes)
            val levelName = com.example.studysnap.AchievementManager.getLevelName(studyLevel)

            val aText = when {
                currentStreak >= 30 -> "$levelName + Discipline Master 👑"
                currentStreak >= 7 -> "$levelName + Consistent Learner 🌟"
                currentStreak >= 3 -> "$levelName + On Fire 🔥"
                else -> levelName
            }

            withContext(Dispatchers.Main) {
                daysList.clear()
                daysList.addAll(initialDaysList)
                heatmapAdapter.updateData(daysList) // Update RecyclerView Adapter attached to AndroidView
                
                streak = currentStreak.toString()
                bestDayText = bDayText
                consistencyText = "Active $activeDaysThisWeek/7 days this week"
                achievementText = aText
            }
        }
    }

    DisposableEffect(Unit) {
        val listener = firebaseManager.observeUpcomingHomework { homework ->
            if (homework != null) {
                upcomingHomeworkTitle = homework.title
                upcomingHomeworkSubject = homework.subject
                val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                val dueText = homework.dueDate?.let { sdf.format(it) } ?: "Not set"
                upcomingHomeworkDue = "Deadline: $dueText"
                hasHomework = true
            } else {
                upcomingHomeworkTitle = "All tasks completed!"
                upcomingHomeworkSubject = "Enjoy your break ✨"
                upcomingHomeworkDue = "No upcoming deadlines"
                hasHomework = false
            }
        }
        onDispose { 
            try { 
                listener?.remove() 
            } catch (e: Exception) {
                android.util.Log.e("StudyFragment", "Error removing listener: ${e.message}")
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = R.drawable.wallpaper_studysnap),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().alpha(0.1f)
        )

        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = tvDate,
                        color = Color.Gray,
                        fontSize = 13.sp,
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        text = "Hi, $displayName! 👋",
                        color = Color.Black,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                Card(
                    shape = CircleShape,
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .size(48.dp)
                        .clickable { onNavigateToProfile() }
                ) {
                    if (profileImage != null) {
                        Image(
                            bitmap = profileImage!!.asImageBitmap(),
                            contentDescription = "Profile",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Image(
                            painter = painterResource(id = R.drawable.user_profile),
                            contentDescription = "Profile",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // Scrollable Content
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 100.dp)
            ) {
                // Heatmap Section
                Row(
                    modifier = Modifier.padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_attendance_check), // Make sure exists
                        contentDescription = null,
                        tint = Color.Gray,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Learning Activity Heatmap",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 8.dp).weight(1f)
                    )
                    Text(
                        text = "🔥 $streak Hari Beruntun",
                        color = Color(0xFF6366F1), // Replace with your brand_primary if different
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 28.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        AndroidView(
                            factory = { ctx ->
                                RecyclerView(ctx).apply {
                                    layoutManager = GridLayoutManager(ctx, 7, RecyclerView.HORIZONTAL, false)
                                    adapter = heatmapAdapter
                                    // Set a minimum height if needed or let adapter size it
                                    // layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                                }
                            },
                            update = {
                                // Scroll to end when updated
                                if (daysList.isNotEmpty()) {
                                    it.scrollToPosition(daysList.size - 1)
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(150.dp) // Adjust based on your cell size
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Less", color = Color.Gray, fontSize = 12.sp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(modifier = Modifier.size(12.dp).background(Color(0xFFEBEDF0), RoundedCornerShape(3.dp)))
                            Spacer(modifier = Modifier.width(4.dp))
                            Box(modifier = Modifier.size(12.dp).background(Color(0xFF9BE9A8), RoundedCornerShape(3.dp)))
                            Spacer(modifier = Modifier.width(4.dp))
                            Box(modifier = Modifier.size(12.dp).background(Color(0xFF40C463), RoundedCornerShape(3.dp)))
                            Spacer(modifier = Modifier.width(4.dp))
                            Box(modifier = Modifier.size(12.dp).background(Color(0xFF216E39), RoundedCornerShape(3.dp)))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("More", color = Color.Gray, fontSize = 12.sp)
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp)
                                .background(Color(0xFFF8FAFC), RoundedCornerShape(8.dp))
                                .padding(12.dp)
                        ) {
                            Text("💡 Hari paling produktif: $bestDayText", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("📊 Konsistensi: $consistencyText", color = Color.Gray, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                            Text("🏆 Achievement: $achievementText", color = Color.Gray, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }

                // Premium Hero Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 28.dp)
                        .clickable(enabled = hasHomework) {
                            if (hasHomework) onNavigateToHomework(upcomingHomeworkSubject)
                        },
                    shape = RoundedCornerShape(28.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF6366F1)) // brand_primary
                    ) {
                        Box(
                            modifier = Modifier
                                .size(220.dp)
                                .align(Alignment.BottomEnd)
                                .offset(x = 80.dp, y = 100.dp)
                                .alpha(0.1f)
                                .clip(CircleShape)
                                .background(Color.White)
                        )

                        Column(modifier = Modifier.padding(28.dp)) {
                            Text(
                                text = "🕒 UPCOMING HOMEWORK",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 14.dp, vertical = 5.dp)
                            )
                            Text(
                                text = upcomingHomeworkTitle,
                                color = Color.White,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 14.dp)
                            )
                            Text(
                                text = upcomingHomeworkSubject,
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 14.sp,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            Row(
                                modifier = Modifier.padding(top = 16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_event),
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = upcomingHomeworkDue,
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 14.sp,
                                    modifier = Modifier.padding(start = 8.dp)
                                )
                            }
                        }
                    }
                }

                // Quick Launch Title
                Row(
                    modifier = Modifier.padding(bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "⚡ Quick Launch",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(text = "5 features", color = Color.Gray, fontSize = 12.sp)
                }

                // Grid 1: Note and Photo
                Row(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
                    FeatureCard(
                        modifier = Modifier.weight(1f).height(170.dp).padding(end = 8.dp),
                        title = "Smart Note",
                        subtitle = "Write & organize",
                        iconRes = R.drawable.smart_note,
                        gradientColors = listOf(Color(0xFF8B5CF6), Color(0xFF6D28D9)),
                        circleColor = Color(0xFFE0E7FF), // circle_bg_indigo mock
                        iconBgColor = Color(0xFFC7D2FE), // circle_bg_purple mock
                        titleColor = Color(0xFF312E81),
                        subtitleColor = Color(0xFF4338CA),
                        onClick = onNavigateToNotes
                    )
                    FeatureCard(
                        modifier = Modifier.weight(1f).height(170.dp).padding(start = 8.dp),
                        title = "Quick Snap",
                        subtitle = "Board captures",
                        iconRes = R.drawable.quick_snap,
                        gradientColors = listOf(Color(0xFFEC4899), Color(0xFFBE185D)),
                        circleColor = Color(0xFFD1FAE5), // circle_bg_green mock
                        iconBgColor = Color(0xFFD1FAE5),
                        titleColor = Color(0xFF065F46),
                        subtitleColor = Color(0xFF047857),
                        onClick = onNavigateToPhotos,
                        circleAlignment = Alignment.TopStart
                    )
                }

                // Grid 2: Schedule and Attendance
                Row(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
                    FeatureCard(
                        modifier = Modifier.weight(1f).height(170.dp).padding(end = 8.dp),
                        title = "Schedule",
                        subtitle = "Plan your classes",
                        iconRes = R.drawable.schedule, // Assume exists
                        gradientColors = listOf(Color(0xFFF59E0B), Color(0xFFB45309)),
                        circleColor = Color(0xFFFEF3C7), // circle_bg_amber
                        iconBgColor = Color(0xFFFEF3C7),
                        titleColor = Color(0xFF92400E),
                        subtitleColor = Color(0xFFB45309),
                        onClick = onNavigateToSchedule
                    )
                    FeatureCard(
                        modifier = Modifier.weight(1f).height(170.dp).padding(start = 8.dp),
                        title = "Attendance",
                        subtitle = "Track attendance",
                        iconRes = R.drawable.attendance, // Assume exists
                        gradientColors = listOf(Color(0xFF06B6D4), Color(0xFF0891B2)),
                        circleColor = Color(0xFFCFFAFE), // circle_bg_cyan
                        iconBgColor = Color(0xFFCFFAFE),
                        titleColor = Color(0xFF164E63),
                        subtitleColor = Color(0xFF155E75),
                        onClick = onNavigateToAttendance,
                        circleAlignment = Alignment.BottomStart
                    )
                }

                // Study Mode
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .padding(top = 4.dp, bottom = 16.dp)
                        .clickable(onClick = onNavigateToStudyMode),
                    shape = RoundedCornerShape(24.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Brush.linearGradient(listOf(Color(0xFFE11D48), Color(0xFFBE123C))))
                        )
                        Box(
                            modifier = Modifier
                                .size(120.dp)
                                .align(Alignment.CenterEnd)
                                .offset(x = 30.dp)
                                .alpha(0.3f)
                                .clip(CircleShape)
                                .background(Color(0xFFFFE4E6)) // circle_bg_rose
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .background(Color(0xFFFFE4E6), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.smart_study_mode),
                                    contentDescription = null,
                                    modifier = Modifier.size(50.dp)
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 20.dp)
                            ) {
                                Text("Smart Study Mode", color = Color(0xFF881337), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Text("Pomodoro Timer + Achievements", color = Color(0xFF9F1239).copy(alpha = 0.7f), fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
                            }
                            Icon(
                                painter = painterResource(id = R.drawable.ic_play_arrow),
                                contentDescription = null,
                                tint = Color(0xFF881337),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                // Agenda Timeline
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .padding(bottom = 16.dp)
                        .clickable(onClick = onNavigateToAgenda),
                    shape = RoundedCornerShape(24.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF1E293B))) {
                        Box(
                            modifier = Modifier
                                .size(120.dp)
                                .align(Alignment.CenterEnd)
                                .offset(x = 30.dp)
                                .alpha(0.2f)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .background(Color.White.copy(alpha = 0.9f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.agenda_timeline),
                                    contentDescription = null,
                                    modifier = Modifier.size(52.dp)
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 20.dp)
                            ) {
                                Text("Agenda Timeline", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Text("Plan your daily tasks exactly", color = Color(0xFF94A3B8), fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
                            }
                            Icon(
                                painter = painterResource(id = R.drawable.ic_play_arrow),
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FeatureCard(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    iconRes: Int,
    gradientColors: List<Color>,
    circleColor: Color,
    iconBgColor: Color,
    titleColor: Color,
    subtitleColor: Color,
    onClick: () -> Unit,
    circleAlignment: Alignment = Alignment.BottomEnd
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.linearGradient(gradientColors))
            )
            val offsetModifier = when (circleAlignment) {
                Alignment.TopStart -> Modifier.offset(x = (-20).dp, y = (-20).dp)
                Alignment.BottomStart -> Modifier.offset(x = (-25).dp, y = 25.dp)
                else -> Modifier.offset(x = 25.dp, y = 25.dp) // BottomEnd
            }
            Box(
                modifier = Modifier
                    .size(if (circleAlignment == Alignment.TopStart) 80.dp else 90.dp)
                    .align(circleAlignment)
                    .then(offsetModifier)
                    .alpha(0.2f)
                    .clip(CircleShape)
                    .background(circleColor)
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier.size(56.dp).background(iconBgColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = iconRes),
                        contentDescription = null,
                        modifier = Modifier.size(if (circleAlignment == Alignment.TopStart) 36.dp else 44.dp)
                    )
                }
                Text(title, color = titleColor, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
                Text(subtitle, color = subtitleColor.copy(alpha = 0.7f), fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
            }
        }
    }
}
