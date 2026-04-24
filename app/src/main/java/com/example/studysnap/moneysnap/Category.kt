package com.example.studysnap.moneysnap

enum class Category {
    FOOD,
    TRANSPORT,
    GROCERIES,
    UTILITIES,
    HEALTH,
    ENTERTAINMENT,
    SHOPPING,
    EDUCATION,
    OTHER;

    fun displayName(): String {
        return when (this) {
            FOOD -> "Food"
            TRANSPORT -> "Transport"
            GROCERIES -> "Groceries"
            UTILITIES -> "Utilities"
            HEALTH -> "Health"
            ENTERTAINMENT -> "Entertainment"
            SHOPPING -> "Shopping"
            EDUCATION -> "Education"
            OTHER -> "Other"
        }
    }

    fun emoji(): String {
        return when (this) {
            FOOD -> "🍜"
            TRANSPORT -> "🚗"
            GROCERIES -> "🛒"
            UTILITIES -> "💡"
            HEALTH -> "💊"
            ENTERTAINMENT -> "🎮"
            SHOPPING -> "🛍️"
            EDUCATION -> "📚"
            OTHER -> "📦"
        }
    }
}
