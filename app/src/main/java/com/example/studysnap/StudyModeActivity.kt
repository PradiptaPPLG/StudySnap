package com.example.studysnap

import com.example.studysnap.safeSystemPainterResource

import android.content.Context
import android.os.Bundle
import android.os.CountDownTimer
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class StudyModeActivity : ComponentActivity() {

    companion object {
        private const val TAG = "StudyModeActivity"
        private const val POMODORO_DURATION_MS = 25 * 60 * 1000L

        private const val PREF_END_TIME = "timer_end_time"
        private const val PREF_TIMER_STATE = "timer_state"
        private const val PREF_TIME_LEFT = "timer_time_left"
        private const val PREF_SESSION_COMPLETED = "timer_session_completed"

        private const val PREF_DAILY_FOCUS = "daily_focus_minutes"
        private const val PREF_DAILY_DATE = "daily_focus_date"
    }

    enum class TimerState { IDLE, RUNNING, PAUSED }

    private var countDownTimer: CountDownTimer? = null
    private var timeLeftInMs = POMODORO_DURATION_MS
    private var endTime = 0L
    private var timerState = TimerState.IDLE
    private var isSessionCompleted = false

    // Compose States
    private val uiTimerText = mutableStateOf("25:00")
    private val uiProgress = mutableIntStateOf(0)
    private val uiTimerState = mutableStateOf(TimerState.IDLE)

    private val uiLevelName = mutableStateOf("Level 1 · Beginner")
    private val uiNextLevelText = mutableStateOf("30 minutes left to next level")
    private val uiTotalMinutes = mutableStateOf("0")
    private val uiTotalSessions = mutableStateOf("0")
    private val uiCurrentLevel = mutableStateOf("1")
    private val uiDailyFocus = mutableStateOf("0")
    private val uiBadgeRes = mutableIntStateOf(R.drawable.badge_1) // Use actual default badge
    private val uiBadgeScale = mutableFloatStateOf(1f)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                com.example.studysnap.activity.ActivityRepository(this@StudyModeActivity).recordActivity()
            } catch (e: Exception) { }
        }

        refreshStats()

        setContent {
            StudyModeScreen(
                timerText = uiTimerText.value,
                progress = uiProgress.intValue,
                timerState = uiTimerState.value,
                levelName = uiLevelName.value,
                nextLevelText = uiNextLevelText.value,
                totalMinutes = uiTotalMinutes.value,
                totalSessions = uiTotalSessions.value,
                currentLevel = uiCurrentLevel.value,
                dailyFocus = uiDailyFocus.value,
                badgeRes = uiBadgeRes.intValue,
                badgeScale = uiBadgeScale.floatValue,
                maxProgress = POMODORO_DURATION_MS.toInt(),
                onBackClick = { onBackPressedDispatcher.onBackPressed() },
                onStartPauseClick = {
                    when (timerState) {
                        TimerState.IDLE, TimerState.PAUSED -> startTimer()
                        TimerState.RUNNING -> pauseTimer()
                    }
                },
                onResetClick = { resetTimer() }
            )
        }

        Log.d(TAG, "onCreate complete")
    }

    override fun onResume() {
        super.onResume()
        restoreTimerState()
    }

    override fun onPause() {
        super.onPause()
        saveTimerState()
        countDownTimer?.cancel()
    }

    // ─── Timer State Persistence ──────────────────────────────────

    private fun saveTimerState() {
        val prefs = getSharedPreferences("StudySnapPrefs", Context.MODE_PRIVATE)
        prefs.edit()
            .putString(PREF_TIMER_STATE, timerState.name)
            .putLong(PREF_END_TIME, endTime)
            .putLong(PREF_TIME_LEFT, timeLeftInMs)
            .putBoolean(PREF_SESSION_COMPLETED, isSessionCompleted)
            .apply()
    }

    private fun restoreTimerState() {
        val prefs = getSharedPreferences("StudySnapPrefs", Context.MODE_PRIVATE)
        val savedState = prefs.getString(PREF_TIMER_STATE, TimerState.IDLE.name) ?: TimerState.IDLE.name
        val savedEndTime = prefs.getLong(PREF_END_TIME, 0L)
        val savedTimeLeft = prefs.getLong(PREF_TIME_LEFT, POMODORO_DURATION_MS)
        isSessionCompleted = prefs.getBoolean(PREF_SESSION_COMPLETED, false)

        timerState = try { TimerState.valueOf(savedState) } catch (_: Exception) { TimerState.IDLE }

        when (timerState) {
            TimerState.RUNNING -> {
                val remaining = maxOf(0L, savedEndTime - System.currentTimeMillis())
                if (remaining > 0) {
                    timeLeftInMs = remaining
                    endTime = savedEndTime
                    isSessionCompleted = false
                    startCountDown()
                } else {
                    timeLeftInMs = 0
                    timerState = TimerState.IDLE
                    if (!isSessionCompleted) {
                        onSessionComplete()
                    } else {
                        updateUIElements()
                        timeLeftInMs = POMODORO_DURATION_MS
                        updateUIElements()
                    }
                }
            }
            TimerState.PAUSED -> {
                timeLeftInMs = savedTimeLeft
                updateUIElements()
            }
            TimerState.IDLE -> {
                timeLeftInMs = if (savedTimeLeft in 1..POMODORO_DURATION_MS) savedTimeLeft else POMODORO_DURATION_MS
                updateUIElements()
            }
        }
    }

    // ─── Timer Controls ──────────────────────────────────────────

    private fun startTimer() {
        vibrateShort(50)
        endTime = System.currentTimeMillis() + timeLeftInMs
        timerState = TimerState.RUNNING
        isSessionCompleted = false
        startCountDown()
        updateUIElements()
    }

    private fun startCountDown() {
        countDownTimer?.cancel()
        countDownTimer = object : CountDownTimer(timeLeftInMs, 500L) {
            override fun onTick(millisUntilFinished: Long) {
                val remaining = maxOf(0L, endTime - System.currentTimeMillis())
                timeLeftInMs = remaining
                updateUIElements()
            }

            override fun onFinish() {
                timeLeftInMs = 0
                updateUIElements()
                timerState = TimerState.IDLE
                updateUIElements()
                clearTimerPrefs()
                if (!isSessionCompleted) {
                    onSessionComplete()
                }
            }
        }.start()
        timerState = TimerState.RUNNING
        updateUIElements()
    }

    private fun pauseTimer() {
        countDownTimer?.cancel()
        timeLeftInMs = maxOf(0L, endTime - System.currentTimeMillis())
        timerState = TimerState.PAUSED
        updateUIElements()
    }

    private fun resetTimer() {
        countDownTimer?.cancel()
        timerState = TimerState.IDLE
        timeLeftInMs = POMODORO_DURATION_MS
        endTime = 0L
        isSessionCompleted = false
        clearTimerPrefs()
        updateUIElements()
    }

    private fun clearTimerPrefs() {
        getSharedPreferences("StudySnapPrefs", Context.MODE_PRIVATE).edit()
            .remove(PREF_END_TIME)
            .remove(PREF_TIMER_STATE)
            .remove(PREF_TIME_LEFT)
            .remove(PREF_SESSION_COMPLETED)
            .apply()
    }

    // ─── UI Updates ──────────────────────────────────────────────

    private fun updateUIElements() {
        val totalSeconds = maxOf(0L, timeLeftInMs / 1000)
        uiTimerText.value = String.format("%02d:%02d", totalSeconds / 60, totalSeconds % 60)
        uiProgress.intValue = maxOf(0, (POMODORO_DURATION_MS - timeLeftInMs).toInt())
        uiTimerState.value = timerState
    }

    // ─── Session Complete ────────────────────────────────────────

    private fun onSessionComplete() {
        if (isSessionCompleted) return
        isSessionCompleted = true

        vibrateShort(500)

        val prefs = getSharedPreferences("StudySnapPrefs", Context.MODE_PRIVATE)
        val oldMinutes = prefs.getInt("total_focus_minutes", 0)
        val oldSessions = prefs.getInt("total_sessions", 0)
        val newMinutes = oldMinutes + 25
        val newSessions = oldSessions + 1

        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val savedDate = prefs.getString(PREF_DAILY_DATE, "") ?: ""
        val dailySoFar = if (savedDate == today) prefs.getInt(PREF_DAILY_FOCUS, 0) else 0
        val newDaily = dailySoFar + 25

        prefs.edit()
            .putInt("total_focus_minutes", newMinutes)
            .putInt("total_sessions", newSessions)
            .putString(PREF_DAILY_DATE, today)
            .putInt(PREF_DAILY_FOCUS, newDaily)
            .apply()

        val oldLevel = AchievementManager.getCurrentLevel(oldMinutes)
        val newLevel = AchievementManager.getCurrentLevel(newMinutes)

        if (newLevel > oldLevel) {
            val levelName = AchievementManager.getLevelName(newLevel)
            Toast.makeText(this, "🎉 Level Up! Level $newLevel: $levelName!", Toast.LENGTH_LONG).show()

            animateBadgeBounce()
        } else {
            Toast.makeText(this, "🎯 Session selesai! Kerja bagus!", Toast.LENGTH_SHORT).show()
        }

        NotificationHelper(this).showNotification(
            "Fokus Selesai!",
            "Kerja bagus! Kamu menyelesaikan sesi belajar \uD83C\uDFAF"
        )

        lifecycleScope.launch(Dispatchers.IO) {
            com.example.studysnap.activity.ActivityRepository(this@StudyModeActivity).recordActivity()
        }

        refreshStats()

        timeLeftInMs = POMODORO_DURATION_MS
        updateUIElements()
    }

    // ─── Stats & Badge ───────────────────────────────────────────

    private fun refreshStats() {
        val prefs = getSharedPreferences("StudySnapPrefs", Context.MODE_PRIVATE)
        val totalMinutes = prefs.getInt("total_focus_minutes", 0)
        val totalSessions = prefs.getInt("total_sessions", 0)

        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val savedDate = prefs.getString(PREF_DAILY_DATE, "") ?: ""
        val dailyMinutes = if (savedDate == today) prefs.getInt(PREF_DAILY_FOCUS, 0) else 0

        uiTotalMinutes.value = totalMinutes.toString()
        uiTotalSessions.value = totalSessions.toString()
        uiDailyFocus.value = dailyMinutes.toString()

        val level = AchievementManager.getCurrentLevel(totalMinutes)
        uiCurrentLevel.value = level.toString()
        uiLevelName.value = "Level $level · ${AchievementManager.getLevelName(level)}"
        uiBadgeRes.intValue = AchievementManager.getBadgeResource(level)

        val nextLevelMinutes = AchievementManager.getNextLevelMinutes(level)
        uiNextLevelText.value = if (nextLevelMinutes != null) {
            "${nextLevelMinutes - totalMinutes} menit lagi ke level berikutnya"
        } else {
            "Level maksimal tercapai! 🏆"
        }
    }

    // ─── Helpers ─────────────────────────────────────────────────

    private fun vibrateShort(durationMs: Long) {
        try {
            val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Vibration error", e)
        }
    }

    private fun animateBadgeBounce() {
        lifecycleScope.launch {
            delay(300)
            uiBadgeScale.floatValue = 1.3f
            delay(300)
            uiBadgeScale.floatValue = 1f
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        countDownTimer?.cancel()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyModeScreen(
    timerText: String,
    progress: Int,
    timerState: StudyModeActivity.TimerState,
    levelName: String,
    nextLevelText: String,
    totalMinutes: String,
    totalSessions: String,
    currentLevel: String,
    dailyFocus: String,
    badgeRes: Int,
    badgeScale: Float,
    maxProgress: Int,
    onBackClick: () -> Unit,
    onStartPauseClick: () -> Unit,
    onResetClick: () -> Unit
) {
    val scrollState = rememberScrollState()

    val animatedScale by animateFloatAsState(
        targetValue = badgeScale,
        animationSpec = tween(durationMillis = 300)
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = R.drawable.wallpaper_studysnap),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().alpha(0.1f)
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        androidx.compose.ui.graphics.Brush.linearGradient(
                            listOf(Color(0xFFF43F5E), Color(0xFFE11D48), Color(0xFFBE123C))
                        )
                    )
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {
            CenterAlignedTopAppBar(
                title = { Text("Smart Study Mode", color = Color.White, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            painter = safeSystemPainterResource(android.R.drawable.ic_menu_revert),
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = Color.Transparent
                )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .padding(bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {

                Card(
                    modifier = Modifier.size(140.dp).scale(animatedScale),
                    shape = CircleShape,
                    elevation = CardDefaults.cardElevation(defaultElevation = 12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Image(
                        painter = painterResource(id = badgeRes),
                        contentDescription = "Badge",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Text(
                    text = levelName,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 12.dp)
                )
                Text(
                    text = nextLevelText,
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )

                Spacer(modifier = Modifier.height(24.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = colorResource(id = R.color.bg_surface)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "⏱️ FOKUS TIMER",
                            color = colorResource(id = R.color.text_caption),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = timerText,
                            color = colorResource(id = R.color.text_title),
                            fontSize = 64.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(top = 12.dp)
                        )

                        LinearProgressIndicator(
                            progress = { if (maxProgress > 0) progress.toFloat() / maxProgress else 0f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp)
                                .height(8.dp),
                            color = colorResource(id = R.color.brand_primary),
                            trackColor = Color.LightGray.copy(alpha = 0.5f),
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 24.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = onResetClick,
                                modifier = Modifier.height(48.dp),
                                shape = RoundedCornerShape(24.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colorResource(id = R.color.bg_surface_variant),
                                    contentColor = colorResource(id = R.color.text_body)
                                )
                            ) {
                                Icon(
                                    painter = safeSystemPainterResource(android.R.drawable.ic_menu_revert),
                                    contentDescription = "Reset"
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Reset", fontSize = 14.sp)
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Button(
                                onClick = onStartPauseClick,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(56.dp),
                                shape = RoundedCornerShape(28.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFE11D48),
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(
                                    painter = painterResource(id = if (timerState == StudyModeActivity.TimerState.RUNNING) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play),
                                    contentDescription = "Start/Pause"
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (timerState == StudyModeActivity.TimerState.RUNNING) "Pause" else "Start",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = colorResource(id = R.color.bg_surface)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        SessionStatItem(value = totalMinutes, label = "Total", color = Color(0xFFE11D48))
                        SessionStatItem(value = dailyFocus, label = "Today", color = Color(0xFFD97706))
                        SessionStatItem(value = totalSessions, label = "Sessions", color = colorResource(id = R.color.brand_primary))
                        SessionStatItem(value = currentLevel, label = "Level", color = Color(0xFF059669))
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionStatItem(value: String, label: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, color = color, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(text = label, color = colorResource(id = R.color.text_caption), fontSize = 10.sp)
    }
}
