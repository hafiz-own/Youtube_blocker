package com.own.youtubelimiter.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsManagerTest {

    private lateinit var settingsManager: SettingsManager

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        settingsManager = SettingsManager(context)
        settingsManager.resetState()
    }

    @After
    fun tearDown() {
        settingsManager.resetState()
    }

    @Test
    fun `test initial state is clean`() {
        assertEquals(0, settingsManager.limitMinutes)
        assertEquals("{}", settingsManager.dailyUsageJson)
    }

    @Test
    fun `test addDailyUsage correctly accumulates time`() {
        settingsManager.addDailyUsage("2026-07-08", 1000L)
        assertEquals(1000L, settingsManager.getDailyUsage("2026-07-08"))

        settingsManager.addDailyUsage("2026-07-08", 500L)
        assertEquals(1500L, settingsManager.getDailyUsage("2026-07-08"))
    }

    @Test
    fun `test addDailyUsage with corrupted JSON self heals`() {
        // Intentionally write unparseable JSON
        settingsManager.dailyUsageJson = "{ bad_json: [ } {"
        
        // Ensure it doesn't crash, and heals by creating a new valid object
        settingsManager.addDailyUsage("2026-07-08", 5000L)
        
        assertEquals(5000L, settingsManager.getDailyUsage("2026-07-08"))
        
        // Verify JSON is valid again
        val jsonString = settingsManager.dailyUsageJson
        val jsonObject = org.json.JSONObject(jsonString)
        assertEquals(5000L, jsonObject.getLong("2026-07-08"))
    }

    @Test
    fun `test getMonthlyUsage sums correctly across days in same month`() {
        settingsManager.addDailyUsage("2026-07-01", 1000L)
        settingsManager.addDailyUsage("2026-07-15", 2000L)
        settingsManager.addDailyUsage("2026-07-31", 3000L)
        
        // This is a different month, should not be included
        settingsManager.addDailyUsage("2026-08-01", 5000L)

        val totalJuly = settingsManager.getMonthlyUsage("2026-07")
        assertEquals(6000L, totalJuly)

        val totalAugust = settingsManager.getMonthlyUsage("2026-08")
        assertEquals(5000L, totalAugust)
    }



    @Test
    fun `test clearUsageData zeros out today`() {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val todayStr = dateFormat.format(Date())

        settingsManager.addDailyUsage(todayStr, 50000L)
        settingsManager.addDailyUsage("2026-01-01", 10000L) // historical data

        settingsManager.clearUsageData()

        // Today should be 0
        assertEquals(0L, settingsManager.getDailyUsage(todayStr))
        
        // Historical data should remain untouched
        assertEquals(10000L, settingsManager.getDailyUsage("2026-01-01"))
    }
}
