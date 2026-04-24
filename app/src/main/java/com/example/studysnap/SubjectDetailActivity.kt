package com.example.studysnap

import com.example.studysnap.safeSystemPainterResource

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext

class SubjectDetailActivity : ComponentActivity() {

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val subjectName = intent.getStringExtra("SUBJECT_NAME") ?: "Subject"
        val enablePhotos = intent.getBooleanExtra("ENABLE_PHOTOS", false)
        val enableNotes = intent.getBooleanExtra("ENABLE_NOTES", false)
        val enableGrades = intent.getBooleanExtra("ENABLE_GRADES", false)

        setContent {
            val context = LocalContext.current

            SubjectDetailScreen(
                subjectName = subjectName,
                enablePhotos = enablePhotos,
                enableNotes = enableNotes,
                enableGrades = enableGrades,
                onBackClick = { onBackPressedDispatcher.onBackPressed() },
                onNavigateToPhotos = {
                    startActivity(Intent(context, PhotosActivity::class.java).apply { putExtra("SUBJECT_NAME", subjectName) })
                },
                onNavigateToNotes = {
                    startActivity(Intent(context, NotesActivity::class.java).apply { putExtra("SUBJECT_NAME", subjectName) })
                },
                onNavigateToHomework = {
                    startActivity(Intent(context, HomeworkActivity::class.java).apply { putExtra("SUBJECT_NAME", subjectName) })
                },
                onNavigateToGrades = {
                    startActivity(Intent(context, GradesActivity::class.java).apply { putExtra("SUBJECT_NAME", subjectName) })
                },
                onNavigateToAttendance = {
                    startActivity(Intent(context, AttendanceActivity::class.java).apply { putExtra("SUBJECT_NAME", subjectName) })
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubjectDetailScreen(
    subjectName: String,
    enablePhotos: Boolean,
    enableNotes: Boolean,
    enableGrades: Boolean,
    onBackClick: () -> Unit,
    onNavigateToPhotos: () -> Unit,
    onNavigateToNotes: () -> Unit,
    onNavigateToHomework: () -> Unit,
    onNavigateToGrades: () -> Unit,
    onNavigateToAttendance: () -> Unit
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    
    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = R.drawable.wallpaper_studysnap),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().alpha(0.15f)
        )

        Scaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            containerColor = Color.Transparent,
            topBar = {
                LargeTopAppBar(
                    title = {
                        Text(subjectName, color = Color.White, fontWeight = FontWeight.Bold)
                    },
                    navigationIcon = {
                        IconButton(onClick = onBackClick) {
                            Icon(
                                painter = safeSystemPainterResource(android.R.drawable.ic_menu_revert), 
                                contentDescription = "Back", 
                                tint = Color.White
                            )
                        }
                    },
                    colors = TopAppBarDefaults.largeTopAppBarColors(
                        containerColor = Color(0xFF4F46E5),
                        scrolledContainerColor = Color(0xFF6366F1),
                        titleContentColor = Color.White
                    ),
                    scrollBehavior = scrollBehavior
                )
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(Color(0xFFF1F5F9))
                    .padding(top = 28.dp)
            ) {
                Text(
                    text = "Features",
                    color = Color.Black,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 24.dp, bottom = 4.dp)
                )
                Text(
                    text = "Explore everything for this subject",
                    color = Color.Gray,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(start = 24.dp, bottom = 20.dp)
                )

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    modifier = Modifier.fillMaxWidth().weight(1f)
                ) {
                    if (enablePhotos) {
                        item {
                            FeatureGridCard(
                                title = "Photos",
                                subtitle = "Board captures",
                                iconRes = R.drawable.ic_camera_overlay,
                                gradientColors = listOf(Color(0xFFFFF1F2), Color(0xFFFFE4E6)),
                                circleColor = Color(0xFFFFE4E6), // circle_bg_rose
                                iconTint = Color(0xFFE11D48),
                                titleColor = Color(0xFF9F1239),
                                subtitleColor = Color(0xFFBE123C),
                                onClick = onNavigateToPhotos,
                                circleAlignment = Alignment.BottomEnd
                            )
                        }
                    }

                    if (enableNotes) {
                        item {
                            FeatureGridCard(
                                title = "Notes",
                                subtitle = "Write & organize",
                                iconRes = R.drawable.ic_edit_pen,
                                gradientColors = listOf(Color(0xFFECFDF5), Color(0xFFD1FAE5)),
                                circleColor = Color(0xFFD1FAE5), // circle_bg_green
                                iconTint = Color(0xFF059669),
                                titleColor = Color(0xFF065F46),
                                subtitleColor = Color(0xFF047857),
                                onClick = onNavigateToNotes,
                                circleAlignment = Alignment.TopStart
                            )
                        }
                    }

                    // Homework always visible
                    item {
                        FeatureGridCard(
                            title = "Homework",
                            subtitle = "Track tasks",
                            iconRes = R.drawable.ic_check_circle,
                            gradientColors = listOf(Color(0xFFEEF2FF), Color(0xFFE0E7FF)),
                            circleColor = Color(0xFFE0E7FF), // circle_bg_indigo
                            iconTint = Color(0xFF4338CA),
                            titleColor = Color(0xFF312E81),
                            subtitleColor = Color(0xFF3730A3),
                            onClick = onNavigateToHomework,
                            circleAlignment = Alignment.TopEnd
                        )
                    }

                    if (enableGrades) {
                        item {
                            FeatureGridCard(
                                title = "Grades",
                                subtitle = "View scores",
                                iconRes = R.drawable.badge_1,
                                gradientColors = listOf(Color(0xFFFFFBEB), Color(0xFFFEF3C7)),
                                circleColor = Color(0xFFFFEDD5), // circle_bg_amber
                                iconTint = Color(0xFFD97706),
                                titleColor = Color(0xFF92400E),
                                subtitleColor = Color(0xFFB45309),
                                onClick = onNavigateToGrades,
                                circleAlignment = Alignment.BottomStart
                            )
                        }
                    }

                    // Attendance always visible
                    item {
                        FeatureGridCard(
                            title = "Kehadiran",
                            subtitle = "Track attendance",
                            iconRes = R.drawable.ic_attendance_check,
                            gradientColors = listOf(Color(0xFFE0F2FE), Color(0xFFCFFAFE)),
                            circleColor = Color(0xFFCFFAFE), // circle_bg_cyan
                            iconTint = Color(0xFF0891B2),
                            titleColor = Color(0xFF164E63),
                            subtitleColor = Color(0xFF155E75),
                            onClick = onNavigateToAttendance,
                            circleAlignment = Alignment.BottomEnd
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FeatureGridCard(
    title: String,
    subtitle: String,
    iconRes: Int,
    gradientColors: List<Color>,
    circleColor: Color,
    iconTint: Color,
    titleColor: Color,
    subtitleColor: Color,
    onClick: () -> Unit,
    circleAlignment: Alignment
) {
    Card(
        modifier = Modifier
            .padding(8.dp)
            .fillMaxWidth()
            .height(180.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(androidx.compose.ui.graphics.Brush.linearGradient(gradientColors))
            )

            val offsetModifier = when (circleAlignment) {
                Alignment.TopStart -> Modifier.offset(x = (-25).dp, y = (-25).dp)
                Alignment.TopEnd -> Modifier.offset(x = 20.dp, y = (-20).dp)
                Alignment.BottomStart -> Modifier.offset(x = (-15).dp, y = 15.dp)
                else -> Modifier.offset(x = 30.dp, y = 30.dp) // BottomEnd
            }
            
            Box(
                modifier = Modifier
                    .size(90.dp)
                    .align(circleAlignment)
                    .then(offsetModifier)
                    .alpha(0.2f)
                    .clip(CircleShape)
                    .background(circleColor)
            )

            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier.size(60.dp).background(circleColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Text(
                    text = title,
                    color = titleColor,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 14.dp)
                )

                Text(
                    text = subtitle,
                    color = subtitleColor.copy(alpha = 0.7f),
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}