package com.own.youtubelimiter.ui.main

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.own.youtubelimiter.data.SettingsManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TimerScreen(
    initialMinutes: Int,
    onSave: (Int) -> Unit,
    onCancel: () -> Unit,
    onTestOverlay: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenStats: () -> Unit,
    settingsManager: SettingsManager
) {
    var selectedHours by remember { mutableStateOf(initialMinutes / 60) }
    var selectedMinutes by remember { mutableStateOf(initialMinutes % 60) }
    
    var msLeftTillReset by remember { mutableStateOf(-1L) }
    var liveUsedMinutes by remember { mutableStateOf(0) }
    var liveLeftMinutes by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        val dateFormat = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
        while (true) {
            val todayStr = dateFormat.format(java.util.Date())
            // Update live used/left minutes
            val usedMs = settingsManager.getDailyUsage(todayStr)
            liveUsedMinutes = (usedMs / (60 * 1000)).toInt()
            liveLeftMinutes = if (settingsManager.limitMinutes == 0) 0 else maxOf(0, settingsManager.limitMinutes - liveUsedMinutes)

            if (settingsManager.limitMinutes > 0 && settingsManager.lastExitAt > 0 && settingsManager.foregroundEnteredAt == 0L) {
                val idleTimeoutMs = settingsManager.idleTimeoutMinutes * 60 * 1000L
                val elapsedMs = System.currentTimeMillis() - settingsManager.lastExitAt
                val remainingMs = idleTimeoutMs - elapsedMs
                if (remainingMs > 0) {
                    msLeftTillReset = remainingMs
                } else {
                    // Time has expired! Force reset if worker delayed
                    settingsManager.limitMinutes = 0
                    msLeftTillReset = 0L
                }
            } else {
                msLeftTillReset = -1L
            }
            delay(1000)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .systemBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable { onOpenStats() }.padding(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.BarChart,
                    contentDescription = "Stats",
                    tint = Color(0xFFAAAAAA),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = "Stats", color = Color(0xFFAAAAAA), fontSize = 16.sp)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable { onOpenSettings() }.padding(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Settings",
                    tint = Color(0xFFAAAAAA),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = "Settings", color = Color(0xFFAAAAAA), fontSize = 16.sp)
            }
        }
        
        Spacer(modifier = Modifier.weight(1f))
        
        Text(
            text = "You've used YouTube for $liveUsedMinutes minutes today.",
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        )
        
        Text(
            text = "Your current left limit is $liveLeftMinutes minutes.",
            color = Color(0xFFAAAAAA),
            fontSize = 14.sp,
            fontWeight = FontWeight.Normal,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(bottom = if (msLeftTillReset >= 0) 8.dp else 24.dp)
        )

        if (msLeftTillReset >= 0) {
            val minutes = msLeftTillReset / (60 * 1000)
            val seconds = (msLeftTillReset / 1000) % 60
            Text(
                text = "Resets to 0 in: ${minutes}m ${seconds}s",
                color = Color(0xFFFF9800), // Orange color
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)
            )
        }

        // Time Picker Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF252525))
                .padding(vertical = 32.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                // Hours Picker
                NumberPicker(
                    range = 0..23,
                    selectedValue = selectedHours,
                    onValueChange = { selectedHours = it }
                )
                
                Text(
                    text = ":",
                    color = Color.White,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp)
                )

                // Minutes Picker
                NumberPicker(
                    range = 0..59,
                    selectedValue = selectedMinutes,
                    onValueChange = { selectedMinutes = it }
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Bottom buttons (Cancel / Save)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF252525))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onCancel() }
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Cancel",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .padding(vertical = 12.dp)
                        .background(Color(0xFF444444))
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onSave(selectedHours * 60 + selectedMinutes) }
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Save",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NumberPicker(
    range: IntRange,
    selectedValue: Int,
    onValueChange: (Int) -> Unit
) {
    val list = range.toList()
    val virtualCount = Int.MAX_VALUE
    val actualCount = list.size
    
    // Calculate initial index to center the selected value
    val initialIndex = (virtualCount / 2) - ((virtualCount / 2) % actualCount) + selectedValue
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    
    val coroutineScope = rememberCoroutineScope()
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)

    // Update selected value based on scroll exactly snapping to center
    val centerItemIndex by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val visibleItemsInfo = layoutInfo.visibleItemsInfo
            if (visibleItemsInfo.isEmpty()) {
                -1
            } else {
                val viewportCenter = layoutInfo.viewportStartOffset + layoutInfo.viewportSize.height / 2
                val closest = visibleItemsInfo.minByOrNull { kotlin.math.abs(it.offset + it.size / 2 - viewportCenter) }
                closest?.index ?: -1
            }
        }
    }
    
    LaunchedEffect(centerItemIndex) {
        if (centerItemIndex != -1) {
            val index = centerItemIndex % actualCount
            if (list[index] != selectedValue) {
                onValueChange(list[index])
            }
        }
    }
    
    LazyColumn(
        state = listState,
        flingBehavior = flingBehavior,
        contentPadding = PaddingValues(vertical = 50.dp), // Exactly 1 item height offset for 3 items visible in 150dp
        modifier = Modifier
            .height(150.dp)
            .width(80.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        items(virtualCount) { index ->
            val itemValue = list[index % actualCount]
            val isSelected = centerItemIndex == index
            
            Box(
                modifier = Modifier
                    .height(50.dp)
                    .fillMaxWidth()
                    .clickable {
                        coroutineScope.launch {
                            listState.animateScrollToItem(index)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = itemValue.toString().padStart(2, '0'),
                    color = if (isSelected) Color.White else Color(0xFF666666),
                    fontSize = if (isSelected) 32.sp else 24.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.alpha(if (isSelected) 1f else 0.5f)
                )
            }
        }
    }
}
