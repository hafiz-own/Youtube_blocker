package com.own.youtubelimiter

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.TextUtils
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.own.youtubelimiter.data.SettingsManager
import com.own.youtubelimiter.service.YTMonitorService
import com.own.youtubelimiter.theme.YouTubeLimiterTheme
import com.own.youtubelimiter.ui.main.PermissionScreen
import com.own.youtubelimiter.ui.main.AppSettingsScreen
import com.own.youtubelimiter.ui.main.TimerScreen

class MainActivity : ComponentActivity() {

    private lateinit var settingsManager: SettingsManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        settingsManager = SettingsManager(this)
        enableEdgeToEdge()

        setContent {
            YouTubeLimiterTheme { 
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { 
                    
                    var hasOverlay by remember { mutableStateOf(Settings.canDrawOverlays(this)) }
                    var hasAccessibility by remember { mutableStateOf(isAccessibilityServiceEnabled(this, YTMonitorService::class.java)) }
                    var hasBatteryExemption by remember { mutableStateOf(isBatteryOptimizationsIgnored(this)) }
                    var hasNotification by remember { 
                        mutableStateOf(
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                                androidx.core.content.ContextCompat.checkSelfPermission(this@MainActivity, android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
                            } else true
                        )
                    }
                    
                    // Re-check permissions when activity resumes
                    val lifecycleOwner = LocalLifecycleOwner.current
                    DisposableEffect(lifecycleOwner) {
                        val observer = LifecycleEventObserver { _, event ->
                            if (event == Lifecycle.Event.ON_RESUME) {
                                hasOverlay = Settings.canDrawOverlays(this@MainActivity)
                                hasAccessibility = isAccessibilityServiceEnabled(this@MainActivity, YTMonitorService::class.java)
                                hasBatteryExemption = isBatteryOptimizationsIgnored(this@MainActivity)
                                hasNotification = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                                    androidx.core.content.ContextCompat.checkSelfPermission(this@MainActivity, android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                } else true
                            }
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose {
                            lifecycleOwner.lifecycle.removeObserver(observer)
                        }
                    }

                    if (hasOverlay && hasAccessibility && hasBatteryExemption && hasNotification) {
                        val dateFormat = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                        val todayStr = dateFormat.format(java.util.Date())
                        val usedMs = settingsManager.getDailyUsage(todayStr)
                        val usedMinutes = (usedMs / (60 * 1000)).toInt()
                        val leftMinutes = if (settingsManager.limitMinutes == 0) 0 else maxOf(0, settingsManager.limitMinutes - usedMinutes)
                        
                        val startMinutes = if (settingsManager.limitMinutes == 0) usedMinutes else settingsManager.limitMinutes

                        var showSettings by remember { mutableStateOf(false) }
                        var showStats by remember { mutableStateOf(false) }
                        
                        if (showSettings) {
                            AppSettingsScreen(
                                settingsManager = settingsManager,
                                onBack = { showSettings = false }
                            )
                        } else if (showStats) {
                            com.own.youtubelimiter.ui.main.StatsScreen(
                                settingsManager = settingsManager,
                                onBack = { showStats = false }
                            )
                        } else {
                            TimerScreen(
                                initialMinutes = startMinutes,
                                onSave = { newLimit ->
                                    settingsManager.limitMinutes = newLimit
                                    settingsManager.lastExitAt = System.currentTimeMillis()
                                    val resetWork = androidx.work.OneTimeWorkRequestBuilder<com.own.youtubelimiter.worker.RevertWorker>()
                                        .setInitialDelay(settingsManager.idleTimeoutMinutes.toLong(), java.util.concurrent.TimeUnit.MINUTES)
                                        .addTag("RevertLimitWork")
                                        .build()
                                    androidx.work.WorkManager.getInstance(this@MainActivity).enqueueUniqueWork(
                                        "RevertLimitWork",
                                        androidx.work.ExistingWorkPolicy.REPLACE,
                                        resetWork
                                    )
                                    finish()
                                },
                                onCancel = { finish() },
                                onTestOverlay = { },
                                onOpenSettings = { showSettings = true },
                                onOpenStats = { showStats = true },
                                settingsManager = settingsManager
                            )
                        }
                    } else {
                        PermissionScreen(
                            hasOverlayPermission = hasOverlay,
                            hasAccessibilityPermission = hasAccessibility,
                            hasBatteryOptimizationExemption = hasBatteryExemption,
                            hasNotificationPermission = hasNotification,
                            onRequestOverlay = {
                                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                            },
                            onRequestAccessibility = {
                                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                            },
                            onRequestBattery = {
                                startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
                            },
                            onRequestNotification = {
                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    intent.putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                                    startActivity(intent)
                                }
                            }
                        )
                    }
                } 
            }
        }
    }

    private fun isAccessibilityServiceEnabled(context: Context, service: Class<*>): Boolean {
        var accessibilityEnabled = 0
        val serviceString = context.packageName + "/" + service.canonicalName
        try {
            accessibilityEnabled = Settings.Secure.getInt(
                context.applicationContext.contentResolver,
                Settings.Secure.ACCESSIBILITY_ENABLED
            )
        } catch (e: Settings.SettingNotFoundException) {
            // Error finding setting
        }
        val colonSplitter = TextUtils.SimpleStringSplitter(':')
        if (accessibilityEnabled == 1) {
            val settingValue = Settings.Secure.getString(
                context.applicationContext.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            )
            if (settingValue != null) {
                colonSplitter.setString(settingValue)
                while (colonSplitter.hasNext()) {
                    val accessibilityService = colonSplitter.next()
                    if (accessibilityService.equals(serviceString, ignoreCase = true)) {
                        return true
                    }
                }
            }
        }
        return false
    }

    private fun isBatteryOptimizationsIgnored(context: Context): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }
}
