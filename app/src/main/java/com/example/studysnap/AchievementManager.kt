package com.example.studysnap

import android.util.Log

object AchievementManager {

    private val TAG = "AchievementManager"

    // 17 level thresholds (in total focus minutes)
    private val thresholds = listOf(
        0,      // Level 1
        30,     // Level 2
        60,     // Level 3
        120,    // Level 4
        200,    // Level 5
        300,    // Level 6
        500,    // Level 7
        750,    // Level 8
        1000,   // Level 9
        1300,   // Level 10
        1600,   // Level 11
        2000,   // Level 12
        2400,   // Level 13
        2800,   // Level 14
        3200,   // Level 15
        3600,   // Level 16
        4000    // Level 17
    )

    fun getCurrentLevel(totalMinutes: Int): Int {
        var level = 1
        for (i in thresholds.indices) {
            if (totalMinutes >= thresholds[i]) {
                level = i + 1
            }
        }
        Log.d(TAG, "getCurrentLevel: totalMinutes=$totalMinutes -> level=$level")
        return level
    }

    fun getBadgeResource(level: Int): Int {
        val res = when (level) {
            1 -> R.drawable.badge_1
            2 -> R.drawable.badge_2
            3 -> R.drawable.badge_3
            4 -> R.drawable.badge_4
            5 -> R.drawable.badge_5
            6 -> R.drawable.badge_6
            7 -> R.drawable.badge_7
            8 -> R.drawable.badge_8
            9 -> R.drawable.badge_9
            10 -> R.drawable.badge_10
            11 -> R.drawable.badge_11
            12 -> R.drawable.badge_12
            13 -> R.drawable.badge_13
            14 -> R.drawable.badge_14
            15 -> R.drawable.badge_15
            16 -> R.drawable.badge_16
            17 -> R.drawable.badge_17
            else -> R.drawable.badge_1
        }
        Log.d(TAG, "getBadgeResource: level=$level -> resId=$res")
        return res
    }

    fun getLevelName(level: Int): String {
        return when (level) {
            1 -> "Pemula"
            2 -> "Pelajar Baru"
            3 -> "Rajin"
            4 -> "Tekun"
            5 -> "Disiplin"
            6 -> "Fokus"
            7 -> "Cerdas"
            8 -> "Bintang"
            9 -> "Ahli"
            10 -> "Master"
            11 -> "Profesor"
            12 -> "Genius"
            13 -> "Legend"
            14 -> "Mythic"
            15 -> "Immortal"
            16 -> "Supreme"
            17 -> "Transcendent"
            else -> "Pemula"
        }
    }

    fun getNextLevelMinutes(currentLevel: Int): Int? {
        return if (currentLevel < thresholds.size) thresholds[currentLevel] else null
    }
}
