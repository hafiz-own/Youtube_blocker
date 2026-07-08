package com.own.youtubelimiter.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.own.youtubelimiter.data.SettingsManager
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun StatsScreen(
    settingsManager: SettingsManager,
    onBack: () -> Unit
) {
    var displayMonth by remember { mutableStateOf(Calendar.getInstance()) }
    var dailyStats by remember { mutableStateOf(settingsManager.getAllDailyStats()) }
    
    var liveMs by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        var wasInForeground = settingsManager.foregroundEnteredAt > 0
        while (true) {
            val isForegroundNow = settingsManager.foregroundEnteredAt > 0
            if (isForegroundNow) {
                liveMs = System.currentTimeMillis() - settingsManager.foregroundEnteredAt
            } else {
                liveMs = 0L
            }
            if (wasInForeground && !isForegroundNow) {
                dailyStats = settingsManager.getAllDailyStats()
            }
            wasInForeground = isForegroundNow
            kotlinx.coroutines.delay(1000)
        }
    }

    val monthFormat = remember { SimpleDateFormat("MMMM yyyy", Locale.getDefault()) }
    val dayFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }
    val todayStr = remember { dayFormat.format(java.util.Date()) }
    val todayMonthStr = remember { SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(java.util.Date()) }
    val currentDayOfMonth = remember { Calendar.getInstance().get(Calendar.DAY_OF_MONTH) }

    val displayMonthStr = remember(displayMonth) { SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(displayMonth.time) }
    val displayMonthFormatted = remember(displayMonth) { monthFormat.format(displayMonth.time) }

    val calendarData = remember(displayMonth) {
        val daysInMonth = displayMonth.getActualMaximum(Calendar.DAY_OF_MONTH)
        val firstDayOfMonth = displayMonth.clone() as Calendar
        firstDayOfMonth.set(Calendar.DAY_OF_MONTH, 1)
        val startDayOfWeek = firstDayOfMonth.get(Calendar.DAY_OF_WEEK) - 1
        
        val itemsList = mutableListOf<String?>()
        for (i in 0 until startDayOfWeek) itemsList.add(null)
        for (i in 1..daysInMonth) {
            val cal = displayMonth.clone() as Calendar
            cal.set(Calendar.DAY_OF_MONTH, i)
            itemsList.add(dayFormat.format(cal.time))
        }
        itemsList.chunked(7)
    }

    val baseMetrics = remember(displayMonth, dailyStats) {
        var allTimeMs = 0L
        var currentMonthMs = 0L
        var maxDayMs = 0L
        var maxDayStr = "-"
        
        dailyStats.forEach { (date, ms) ->
            allTimeMs += ms
            if (date.startsWith(displayMonthStr)) {
                currentMonthMs += ms
                if (ms > maxDayMs) {
                    maxDayMs = ms
                    maxDayStr = date.substring(8)
                }
            }
        }

        var maxStreak = 0
        var currentStreak = 0
        val sortedDates = dailyStats.keys.sorted()
        var lastDateStr: String? = null
        for (dateStr in sortedDates) {
            val ms = dailyStats[dateStr] ?: 0L
            if (ms > 0) {
                if (lastDateStr == null) {
                    currentStreak = 1
                } else {
                    val lastCal = Calendar.getInstance()
                    lastCal.time = dayFormat.parse(lastDateStr)!!
                    lastCal.add(Calendar.DAY_OF_YEAR, 1)
                    if (dateStr == dayFormat.format(lastCal.time)) {
                        currentStreak++
                    } else {
                        currentStreak = 1
                    }
                }
                lastDateStr = dateStr
                if (currentStreak > maxStreak) maxStreak = currentStreak
            } else {
                currentStreak = 0
            }
        }

        var last7DaysMs = 0L
        val sevenDaysAgo = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -7)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        dailyStats.forEach { (date, ms) ->
            val cal = Calendar.getInstance()
            cal.time = dayFormat.parse(date)!!
            if (cal.after(sevenDaysAgo)) {
                last7DaysMs += ms
            }
        }

        class BaseMetricsData(
            val allTimeMs: Long, val currentMonthMs: Long, val maxDayMs: Long, 
            val maxDayStr: String, val maxStreak: Int, val currentStreak: Int, 
            val lastDateStr: String?, val last7DaysMs: Long
        )
        BaseMetricsData(allTimeMs, currentMonthMs, maxDayMs, maxDayStr, maxStreak, currentStreak, lastDateStr, last7DaysMs)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "Back", color = Color(0xFFAAAAAA), fontSize = 16.sp, modifier = Modifier.clickable { onBack() })
            Spacer(modifier = Modifier.weight(1f))
            Text(text = "Statistics", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.width(32.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "< Prev", color = Color(0xFF007AFF), fontSize = 16.sp,
                modifier = Modifier.clickable {
                    val prev = displayMonth.clone() as Calendar
                    prev.add(Calendar.MONTH, -1)
                    displayMonth = prev
                }.padding(8.dp)
            )
            Text(text = displayMonthFormatted, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(
                text = "Next >", color = Color(0xFF007AFF), fontSize = 16.sp,
                modifier = Modifier.clickable {
                    val next = displayMonth.clone() as Calendar
                    next.add(Calendar.MONTH, 1)
                    displayMonth = next
                }.padding(8.dp)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF252525))
                .padding(8.dp)
        ) {
            Column {
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach {
                        Text(text = it, color = Color(0xFFAAAAAA), fontSize = 12.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                
                Column(modifier = Modifier.fillMaxWidth()) {
                    for (rowItems in calendarData) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            for (dateStr in rowItems) {
                                if (dateStr == null) {
                                    Spacer(modifier = Modifier.weight(1f).aspectRatio(0.8f))
                                } else {
                                    var msUsed = dailyStats[dateStr] ?: 0L
                                    if (dateStr == todayStr) {
                                        msUsed += liveMs
                                    }

                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(0.8f)
                                            .padding(2.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (msUsed > 0) Color(0xFF3A3A3C) else Color(0xFF1E1E1E)),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        val dayStr = dateStr.substring(8).toInt().toString()
                                        Text(text = dayStr, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                        
                                        val isFuture = dateStr > todayStr
                                        if (!isFuture || msUsed > 0) {
                                            val mins = msUsed / (60 * 1000)
                                            val hours = mins / 60
                                            val remMins = mins % 60
                                            val timeStr = if (hours > 0) "${hours}h ${remMins}m" else "${remMins}m"
                                            Text(text = timeStr, color = if (msUsed > 0) Color(0xFFFF453A) else Color(0xFFAAAAAA), fontSize = 10.sp)
                                        }
                                    }
                                }
                            }
                            val missing = 7 - rowItems.size
                            for (i in 0 until missing) {
                                Spacer(modifier = Modifier.weight(1f).aspectRatio(0.8f))
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        fun formatTime(ms: Long): String {
            val totalMins = ms / (1000 * 60)
            val h = totalMins / 60
            val m = totalMins % 60
            return if (h > 0) "${h}h ${m}m" else "${m}m"
        }

        val finalAllTimeMs = baseMetrics.allTimeMs + liveMs
        var finalMonthMs = baseMetrics.currentMonthMs
        if (todayStr.startsWith(displayMonthStr)) finalMonthMs += liveMs
        
        var finalMaxDayMs = baseMetrics.maxDayMs
        var finalMaxDayStr = baseMetrics.maxDayStr
        if (todayStr.startsWith(displayMonthStr)) {
            val todayTotal = (dailyStats[todayStr] ?: 0L) + liveMs
            if (todayTotal > finalMaxDayMs) {
                finalMaxDayMs = todayTotal
                finalMaxDayStr = todayStr.substring(8)
            }
        }
        val mostUsedDayStr = if (finalMaxDayMs > 0) "Day $finalMaxDayStr\n(${formatTime(finalMaxDayMs)})" else "None"

        var finalMaxStreak = baseMetrics.maxStreak
        if (liveMs > 0 && !dailyStats.containsKey(todayStr)) {
            val lastDateStr = baseMetrics.lastDateStr
            if (lastDateStr != null) {
                val lastCal = Calendar.getInstance()
                lastCal.time = dayFormat.parse(lastDateStr)!!
                lastCal.add(Calendar.DAY_OF_YEAR, 1)
                if (todayStr == dayFormat.format(lastCal.time)) {
                    val newStreak = baseMetrics.currentStreak + 1
                    if (newStreak > finalMaxStreak) finalMaxStreak = newStreak
                } else {
                    if (1 > finalMaxStreak) finalMaxStreak = 1
                }
            } else {
                if (1 > finalMaxStreak) finalMaxStreak = 1
            }
        }

        val finalLast7DaysMs = baseMetrics.last7DaysMs + liveMs

        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricCard(modifier = Modifier.weight(1f).fillMaxHeight(), title = "Total All Time", value = formatTime(finalAllTimeMs))
            MetricCard(modifier = Modifier.weight(1f).fillMaxHeight(), title = "Total This Month", value = formatTime(finalMonthMs))
        }
        
        Spacer(modifier = Modifier.height(12.dp))
        
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val daysToDivideBy = if (displayMonthStr == todayMonthStr) currentDayOfMonth else displayMonth.getActualMaximum(Calendar.DAY_OF_MONTH)
            val avgMs = if (daysToDivideBy > 0) finalMonthMs / daysToDivideBy else 0L
            MetricCard(modifier = Modifier.weight(1f).fillMaxHeight(), title = "Avg Daily\n(Month)", value = formatTime(avgMs))
            MetricCard(modifier = Modifier.weight(1f).fillMaxHeight(), title = "Most Used Day\n(Month)", value = mostUsedDayStr)
        }
        
        Spacer(modifier = Modifier.height(12.dp))
        
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricCard(modifier = Modifier.weight(1f).fillMaxHeight(), title = "Max Consecutive\nDays Used", value = "$finalMaxStreak days")
            MetricCard(modifier = Modifier.weight(1f).fillMaxHeight(), title = "Last 7 Days", value = formatTime(finalLast7DaysMs))
        }
    }
}

@Composable
fun MetricCard(modifier: Modifier = Modifier, title: String, value: String) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF252525))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(text = title, color = Color(0xFFAAAAAA), fontSize = 12.sp, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = value, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}
