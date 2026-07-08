package com.own.youtubelimiter.data

import android.content.Context
import android.content.SharedPreferences

class SettingsManager(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var limitMinutes: Int
        get() = prefs.getInt(KEY_LIMIT_MINUTES, 0)
        set(value) = prefs.edit().putInt(KEY_LIMIT_MINUTES, value).apply()

    var foregroundEnteredAt: Long
        get() = prefs.getLong(KEY_FOREGROUND_ENTERED_AT, 0L)
        set(value) = prefs.edit().putLong(KEY_FOREGROUND_ENTERED_AT, value).apply()

    var lastExitAt: Long
        get() = prefs.getLong(KEY_LAST_EXIT_AT, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_EXIT_AT, value).apply()

    var idleTimeoutMinutes: Int
        get() = prefs.getInt(KEY_IDLE_TIMEOUT_MINUTES, 10)
        set(value) = prefs.edit().putInt(KEY_IDLE_TIMEOUT_MINUTES, value).apply()

    var overlayDebounceSeconds: Int
        get() = prefs.getInt(KEY_OVERLAY_DEBOUNCE_SECONDS, 2)
        set(value) = prefs.edit().putInt(KEY_OVERLAY_DEBOUNCE_SECONDS, value).apply()

    var blockShorts: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_SHORTS, false)
        set(value) = prefs.edit().putBoolean(KEY_BLOCK_SHORTS, value).apply()

    var dailyUsageJson: String
        get() = prefs.getString(KEY_DAILY_USAGE_JSON, "{}") ?: "{}"
        set(value) = prefs.edit().putString(KEY_DAILY_USAGE_JSON, value).apply()

    var notificationTemplate: String
        get() = prefs.getString(KEY_NOTIFICATION_TEMPLATE, "You've wasted {used_today} today. You have {left_today} left for today.") ?: ""
        set(value) = prefs.edit().putString(KEY_NOTIFICATION_TEMPLATE, value).apply()

    fun addDailyUsage(dateStr: String, timeMs: Long) {
        try {
            val json = org.json.JSONObject(dailyUsageJson)
            val current = json.optLong(dateStr, 0L)
            json.put(dateStr, current + timeMs)
            dailyUsageJson = json.toString()
        } catch (e: Exception) {
            e.printStackTrace()
            try {
                val json = org.json.JSONObject()
                json.put(dateStr, timeMs)
                dailyUsageJson = json.toString()
            } catch (e2: Exception) {
                e2.printStackTrace()
            }
        }
    }

    fun getDailyUsage(dateStr: String): Long {
        return try {
            val json = org.json.JSONObject(dailyUsageJson)
            json.optLong(dateStr, 0L)
        } catch (e: Exception) {
            0L
        }
    }

    fun getMonthlyUsage(yearMonthStr: String): Long {
        var total = 0L
        try {
            val json = org.json.JSONObject(dailyUsageJson)
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (key.startsWith(yearMonthStr)) {
                    total += json.optLong(key, 0L)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return total
    }

    fun getAllDailyStats(): Map<String, Long> {
        val stats = mutableMapOf<String, Long>()
        try {
            val json = org.json.JSONObject(dailyUsageJson)
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                stats[key] = json.optLong(key, 0L)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return stats
    }

    fun clearUsageData() {
        val dateFormat = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
        val todayStr = dateFormat.format(java.util.Date())
        try {
            val json = org.json.JSONObject(dailyUsageJson)
            json.put(todayStr, 0L)
            dailyUsageJson = json.toString()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun resetState() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "ytlimiter_prefs"
        private const val KEY_LIMIT_MINUTES = "limitMinutes"
        private const val KEY_FOREGROUND_ENTERED_AT = "foregroundEnteredAt"
        private const val KEY_LAST_EXIT_AT = "lastExitAt"
        private const val KEY_IDLE_TIMEOUT_MINUTES = "idleTimeoutMinutes"
        private const val KEY_OVERLAY_DEBOUNCE_SECONDS = "overlayDebounceSeconds"
        private const val KEY_BLOCK_SHORTS = "blockShorts"
        private const val KEY_DAILY_USAGE_JSON = "dailyUsageJson"
        private const val KEY_NOTIFICATION_TEMPLATE = "notificationTemplate"
    }
}
