package com.own.youtubelimiter.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PermissionScreen(
    hasOverlayPermission: Boolean,
    hasAccessibilityPermission: Boolean,
    hasBatteryOptimizationExemption: Boolean,
    onRequestOverlay: () -> Unit,
    onRequestAccessibility: () -> Unit,
    onRequestBattery: () -> Unit,
    hasNotificationPermission: Boolean,
    onRequestNotification: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Permissions Required",
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 32.dp)
        )

        PermissionItem(
            title = "1. Display over other apps",
            description = "Needed to block YouTube with an overlay.",
            isGranted = hasOverlayPermission,
            onClick = onRequestOverlay
        )

        Spacer(modifier = Modifier.height(16.dp))

        PermissionItem(
            title = "2. Accessibility Service",
            description = "Needed to detect when you open YouTube.\n(On Android 13+, if grayed out, go to App Info -> 3 dots -> Allow Restricted Settings)",
            isGranted = hasAccessibilityPermission,
            onClick = onRequestAccessibility
        )

        Spacer(modifier = Modifier.height(16.dp))

        PermissionItem(
            title = "3. Ignore Battery Optimization",
            description = "Prevents Samsung from killing the background tracker.",
            isGranted = hasBatteryOptimizationExemption,
            onClick = onRequestBattery
        )

        Spacer(modifier = Modifier.height(16.dp))

        PermissionItem(
            title = "4. Notifications",
            description = "Needed to show the live usage timer while YouTube is open.",
            isGranted = hasNotificationPermission,
            onClick = onRequestNotification
        )
    }
}

@Composable
fun PermissionItem(
    title: String,
    description: String,
    isGranted: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF252525), RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = description,
            color = Color.LightGray,
            fontSize = 14.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
        )
        if (isGranted) {
            Text(
                text = "✓ Granted",
                color = Color.Green,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.End)
            )
        } else {
            Button(
                onClick = onClick,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF007AFF)),
                modifier = Modifier.align(Alignment.End)
            ) {
                Text("Grant")
            }
        }
    }
}
