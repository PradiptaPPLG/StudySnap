package com.example.studysnap.activity

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class ActivityRepository(context: Context) {
    
    private val dao = ActivityDatabase.getInstance(context).dailyActivityDao()
    
    companion object {
        private var lastActionTime = 0L
    }

    suspend fun recordActivity() {
        val now = System.currentTimeMillis()
        if (now - lastActionTime < 1000) return
        lastActionTime = now
        
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        sdf.timeZone = TimeZone.getDefault()
        val todayDate = sdf.format(Date())

        try {
            val existingActivity = dao.getByDate(todayDate)
            if (existingActivity != null) {
                dao.insert(existingActivity.copy(count = existingActivity.count + 1))
            } else {
                dao.insert(DailyActivity(date = todayDate, count = 1))
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun getAllActivities(): List<DailyActivity> {
        return dao.getAll()
    }
    
    suspend fun getActivitiesSince(startDate: String): List<DailyActivity> {
        return dao.getSince(startDate)
    }
}
