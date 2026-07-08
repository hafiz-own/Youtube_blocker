package com.own.youtubelimiter.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import androidx.core.app.NotificationCompat
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.own.youtubelimiter.data.SettingsManager

import kotlinx.coroutines.*

class YTMonitorService : AccessibilityService() {

    private lateinit var settingsManager: SettingsManager
    private var isYouTubeInForeground = false
    private var ignoreYouTubeUntil = 0L
    private var isBlocked = false
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var monitoringJob: Job? = null
    private var lastShortsCheckTime = 0L

    private val notificationManager: NotificationManager by lazy { getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager }
    private lateinit var notificationBuilder: NotificationCompat.Builder
    private var baseMonthlyUsageCache = 0L
    private var baseDailyUsageCache = 0L

    companion object {
        private const val YOUTUBE_PACKAGE = "com.google.android.youtube"
        private const val CHANNEL_ID = "yt_live_usage"
        private const val NOTIFICATION_ID = 1001
    }

    private var composeView: ComposeView? = null
    private var overlayLifecycleOwner: CustomLifecycleOwner? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        settingsManager = SettingsManager(this)
        createNotificationChannel()
        Log.d("YTMonitorService", "Service Connected")
    }

    private fun createNotificationChannel() {
        val name = "Live Usage"
        val descriptionText = "Shows live YouTube usage stats while the app is open"
        val importance = NotificationManager.IMPORTANCE_LOW
        val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
            description = descriptionText
        }
        notificationManager.createNotificationChannel(channel)

        val intent = Intent(this, com.own.youtubelimiter.MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent: PendingIntent = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)

        notificationBuilder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("CLOSE IT!")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setSilent(true)
    }

    private fun formatTime(ms: Long): String {
        val totalMins = ms / (60 * 1000)
        val hours = totalMins / 60
        val mins = totalMins % 60
        return if (hours > 0) "${hours}h ${mins}m" else "${mins}m"
    }

    private fun updateNotification(sessionMs: Long) {
        val limitMs = settingsManager.limitMinutes * 60 * 1000L
        val totalActiveMs = baseDailyUsageCache + sessionMs
        val leftMs = maxOf(0L, limitMs - totalActiveMs)
        
        val monthlyUsage = baseMonthlyUsageCache + sessionMs

        val template = settingsManager.notificationTemplate
        val content = template
            .replace("{used_today}", formatTime(totalActiveMs))
            .replace("{left_today}", formatTime(leftMs))
            .replace("{used_month}", formatTime(monthlyUsage))
            .replace("{limit_today}", formatTime(limitMs))

        notificationBuilder.setContentText(content)
        notificationBuilder.setStyle(NotificationCompat.BigTextStyle().bigText(content))
        notificationManager.notify(NOTIFICATION_ID, notificationBuilder.build())
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && 
            event.eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) return
        val packageName = event.packageName?.toString() ?: return
        val className = event.className?.toString() ?: ""

        // Ignore events from our own app's overlay, but process events from MainActivity
        if (packageName == "com.own.youtubelimiter" && !className.contains("MainActivity")) {
            return
        }
        
        // Ignore system ui (like keyboard or notification shade) to avoid hiding the overlay randomly
        if (packageName == "com.android.systemui") {
            return
        }

        Log.d("YTMonitorService", "Window State Changed: $packageName, Class: $className")

        val isYouTubeAppActive = isYouTubeActive(packageName)

        if (isYouTubeAppActive) {
            if (settingsManager.blockShorts && !isBlocked) {
                val now = System.currentTimeMillis()
                if (now - lastShortsCheckTime > 1000) {
                    lastShortsCheckTime = now
                    val rootNode = rootInActiveWindow
                    if (rootNode != null) {
                        if (isViewingShorts(rootNode)) {
                            Log.d("YTMonitorService", "Shorts detected! Pressing home.")
                            android.widget.Toast.makeText(this, "Shorts are blocked!", android.widget.Toast.LENGTH_SHORT).show()
                            performGlobalAction(GLOBAL_ACTION_HOME)
                            rootNode.recycle()
                            return
                        }
                        rootNode.recycle()
                    }
                }
            }

            if (!isYouTubeInForeground) {
                isYouTubeInForeground = true
                settingsManager.foregroundEnteredAt = System.currentTimeMillis()
                
                // INSTANT CHECK: Block immediately if they are already out of time
                val limitMs = settingsManager.limitMinutes * 60 * 1000L
                val dateFormat = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                val todayStr = dateFormat.format(java.util.Date())
                val usedTodayMs = settingsManager.getDailyUsage(todayStr)
                if (settingsManager.limitMinutes == 0 || usedTodayMs >= limitMs) {
                    if (System.currentTimeMillis() < ignoreYouTubeUntil) {
                        // Skip instant block due to debounce, but let startMonitoring catch it in 1 second
                    } else {
                        if (usedTodayMs >= limitMs && settingsManager.limitMinutes > 0) {
                            settingsManager.limitMinutes = 0
                        }
                        triggerBlock()
                        return
                    }
                }

                startMonitoring()
            }
        } else {
            // Some other app came to foreground or home screen
            if (isYouTubeInForeground) {
                isYouTubeInForeground = false
                settingsManager.lastExitAt = System.currentTimeMillis()
                stopMonitoring()
            }
            if (!isBlocked) {
                hideOverlay() // Hide overlay only if we aren't actively blocking
            }
        }
    }

    private fun startMonitoring() {
        Log.d("YTMonitorService", "Started monitoring YouTube")
        
        val dateFormat = java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.getDefault())
        val monthStr = dateFormat.format(java.util.Date())
        baseMonthlyUsageCache = settingsManager.getMonthlyUsage(monthStr)

        val dayFormat = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
        val todayStr = dayFormat.format(java.util.Date())
        baseDailyUsageCache = settingsManager.getDailyUsage(todayStr)

        // Cancel the 10-minute reset timer since the user is back in YouTube
        androidx.work.WorkManager.getInstance(applicationContext).cancelAllWorkByTag("RevertLimitWork")

        monitoringJob?.cancel()
        monitoringJob = scope.launch {
            while (isActive) {
                delay(1000)
                if (System.currentTimeMillis() < ignoreYouTubeUntil) {
                    // Skip block during grace period, but still update notification if limit > 0
                    if (settingsManager.limitMinutes > 0) {
                        val sessionMs = System.currentTimeMillis() - settingsManager.foregroundEnteredAt
                        updateNotification(sessionMs)
                    }
                } else if (settingsManager.limitMinutes == 0) {
                    triggerBlock()
                } else {
                    // check cumulative time
                    val limitMs = settingsManager.limitMinutes * 60 * 1000L
                    val sessionMs = System.currentTimeMillis() - settingsManager.foregroundEnteredAt
                    val totalActiveMs = baseDailyUsageCache + sessionMs
                    
                    updateNotification(sessionMs)

                    if (totalActiveMs >= limitMs) {
                        settingsManager.limitMinutes = 0
                        triggerBlock()
                    }
                }
            }
        }
    }

    private fun stopMonitoring() {
        Log.d("YTMonitorService", "Stopped monitoring YouTube")
        monitoringJob?.cancel()
        
        if (settingsManager.foregroundEnteredAt > 0) {
            val sessionMs = System.currentTimeMillis() - settingsManager.foregroundEnteredAt
            val dateFormat = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
            val todayStr = dateFormat.format(java.util.Date())
            settingsManager.addDailyUsage(todayStr, sessionMs)
            settingsManager.foregroundEnteredAt = 0 // reset
        }

        // Start a countdown to reset the limit to 0
        val resetWork = androidx.work.OneTimeWorkRequestBuilder<com.own.youtubelimiter.worker.RevertWorker>()
            .setInitialDelay(settingsManager.idleTimeoutMinutes.toLong(), java.util.concurrent.TimeUnit.MINUTES)
            .addTag("RevertLimitWork")
            .build()
        androidx.work.WorkManager.getInstance(applicationContext).enqueueUniqueWork(
            "RevertLimitWork",
            androidx.work.ExistingWorkPolicy.REPLACE,
            resetWork
        )
        
        notificationManager.cancel(NOTIFICATION_ID)
    }

    private fun triggerBlock() {
        isBlocked = true
        
        // Force YouTube to the background immediately
        performGlobalAction(GLOBAL_ACTION_HOME)

        if (composeView != null) return

        if (!android.provider.Settings.canDrawOverlays(this)) {
            Log.e("YTMonitorService", "Cannot draw overlays! Permission denied.")
            return
        }

        try {
            val windowManager = getSystemService(android.content.Context.WINDOW_SERVICE) as android.view.WindowManager
            val params = android.view.WindowManager.LayoutParams(
                android.view.WindowManager.LayoutParams.MATCH_PARENT,
                android.view.WindowManager.LayoutParams.MATCH_PARENT,
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O)
                    android.view.WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                else
                    @Suppress("DEPRECATION")
                    android.view.WindowManager.LayoutParams.TYPE_PHONE,
                android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                        android.view.WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                android.graphics.PixelFormat.TRANSLUCENT
            )
            params.gravity = android.view.Gravity.CENTER

            composeView = androidx.compose.ui.platform.ComposeView(this).apply {
                setViewCompositionStrategy(androidx.compose.ui.platform.ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            }

            overlayLifecycleOwner = CustomLifecycleOwner()
            overlayLifecycleOwner!!.performRestore(null)
            overlayLifecycleOwner!!.handleLifecycleEvent(androidx.lifecycle.Lifecycle.Event.ON_CREATE)
            
            composeView!!.setViewTreeLifecycleOwner(overlayLifecycleOwner)
            composeView!!.setViewTreeSavedStateRegistryOwner(overlayLifecycleOwner)
            composeView!!.setViewTreeViewModelStoreOwner(overlayLifecycleOwner)

            composeView!!.setContent {
                com.own.youtubelimiter.ui.overlay.BlockOverlayScreen(
                    onChangeTimerClicked = {
                        ignoreYouTubeUntil = System.currentTimeMillis() + (settingsManager.overlayDebounceSeconds * 1000L)
                        isYouTubeInForeground = false
                        isBlocked = false
                        stopMonitoring()
                        val intent = Intent(this@YTMonitorService, com.own.youtubelimiter.MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        }
                        startActivity(intent)
                        hideOverlay()
                    },
                    onOkClicked = {
                        ignoreYouTubeUntil = System.currentTimeMillis() + (settingsManager.overlayDebounceSeconds * 1000L)
                        isYouTubeInForeground = false
                        isBlocked = false
                        stopMonitoring()
                        hideOverlay()
                    }
                )
            }

            windowManager.addView(composeView, params)
            overlayLifecycleOwner!!.handleLifecycleEvent(androidx.lifecycle.Lifecycle.Event.ON_START)
            overlayLifecycleOwner!!.handleLifecycleEvent(androidx.lifecycle.Lifecycle.Event.ON_RESUME)
        } catch (e: Exception) {
            Log.e("YTMonitorService", "Failed to add overlay view", e)
        }
    }

    private fun hideOverlay() {
        composeView?.let {
            val windowManager = getSystemService(Context.WINDOW_SERVICE) as android.view.WindowManager
            try {
                windowManager.removeView(it)
                overlayLifecycleOwner?.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
                overlayLifecycleOwner?.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
                overlayLifecycleOwner?.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
                overlayLifecycleOwner = null
            } catch (e: Exception) {
                Log.e("YTMonitorService", "Error hiding overlay", e)
            }
            composeView = null
        }
    }

    private fun isViewingShorts(node: android.view.accessibility.AccessibilityNodeInfo?): Boolean {
        if (node == null) return false
        
        val desc = node.contentDescription
        if (desc != null) {
            if (desc.contains("shorts", ignoreCase = true) && node.isSelected) {
                return true
            }
            if (desc.contains("this short", ignoreCase = true)) {
                return true
            }
        }
        
        for (i in 0 until node.childCount) {
            val child = node.getChild(i)
            if (isViewingShorts(child)) {
                child?.recycle()
                return true
            }
            child?.recycle()
        }
        return false
    }

    override fun onInterrupt() {
        stopMonitoring()
        hideOverlay()
    }

    override fun onDestroy() {
        super.onDestroy()
        stopMonitoring()
        hideOverlay()
        scope.cancel()
    }

    private class CustomLifecycleOwner : LifecycleOwner, androidx.savedstate.SavedStateRegistryOwner, ViewModelStoreOwner {
        private val lifecycleRegistry = LifecycleRegistry(this)
        private val savedStateRegistryController = androidx.savedstate.SavedStateRegistryController.create(this)
        private val store = ViewModelStore()

        override val lifecycle: Lifecycle get() = lifecycleRegistry
        override val savedStateRegistry: androidx.savedstate.SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry
        override val viewModelStore: ViewModelStore get() = store

        fun handleLifecycleEvent(event: Lifecycle.Event) {
            lifecycleRegistry.handleLifecycleEvent(event)
        }

        fun performRestore(savedState: android.os.Bundle?) {
            savedStateRegistryController.performRestore(savedState)
        }
    }

    private var lastWindowCheckTime = 0L

    private fun isYouTubeActive(eventPackageName: String): Boolean {
        if (eventPackageName == YOUTUBE_PACKAGE) return true
        
        val now = System.currentTimeMillis()
        if (now - lastWindowCheckTime < 1000) {
            return isYouTubeInForeground
        }
        lastWindowCheckTime = now
        
        try {
            val windowsList = windows ?: return false
            for (window in windowsList) {
                if (window.root?.packageName?.toString() == YOUTUBE_PACKAGE) {
                    return true
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return false
    }
}
