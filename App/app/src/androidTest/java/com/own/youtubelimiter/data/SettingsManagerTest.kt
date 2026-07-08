package com.own.youtubelimiter.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsManagerTest {

    private lateinit var settingsManager: SettingsManager

    @Before
    fun setup() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        settingsManager = SettingsManager(context)
        settingsManager.resetState()
    }

    @After
    fun teardown() {
        settingsManager.resetState()
    }

    @Test
    fun testDefaultValues() {
        assertEquals(0, settingsManager.limitMinutes)
        assertEquals(0L, settingsManager.cumulativeActiveMs)
        assertEquals(0L, settingsManager.foregroundEnteredAt)
        assertEquals(0L, settingsManager.lastExitAt)
    }

    @Test
    fun testSaveAndRetrieveValues() {
        settingsManager.limitMinutes = 15
        settingsManager.cumulativeActiveMs = 120000L
        settingsManager.foregroundEnteredAt = 1600000000L
        settingsManager.lastExitAt = 1600000500L

        assertEquals(15, settingsManager.limitMinutes)
        assertEquals(120000L, settingsManager.cumulativeActiveMs)
        assertEquals(1600000000L, settingsManager.foregroundEnteredAt)
        assertEquals(1600000500L, settingsManager.lastExitAt)
    }
}
