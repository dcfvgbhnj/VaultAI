package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ActivityEntity
import com.example.data.TaskEntity
import com.example.data.VaultEntity
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: TakeANoteViewModel,
    onNavigateToVault: () -> Unit,
    onNavigateToCalendar: () -> Unit,
    onQuickAddFile: () -> Unit,
    onQuickCreateFolder: () -> Unit,
    onQuickScanDoc: () -> Unit
) {
    val stats by viewModel.dashboardStats.collectAsState()
    val upcomingTasks by viewModel.upcomingTasks.collectAsState()
    val recentActivities by viewModel.recentActivities.collectAsState()
    val recentUploads by viewModel.recentUploads.collectAsState()

    val dateStr = remember {
        SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date()).uppercase()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Black)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 72.dp)
    ) {
        // --- 1. Header Greeting (Upcoming Very Important Tasks) ---
        item {
            val highPriorityTasks = upcomingTasks.filter { it.priority == "High" && !it.isCompleted }
            
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp, bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = dateStr,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = TextGrey,
                                letterSpacing = 2.sp
                            )
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "CRITICAL ACTION ITEMS",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.ExtraBold,
                                color = TextWhite,
                                letterSpacing = (-0.5).sp
                            ),
                            modifier = Modifier.testTag("dashboard_greeting")
                        )
                    }

                    // Decorative tag
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "VAULT AI",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (highPriorityTasks.isEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CardGrey),
                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderGrey),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Clear",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Column {
                                Text(
                                    text = "All Very Important Tasks Complete!",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold, color = TextWhite)
                                )
                                Text(
                                    text = "You have no outstanding high-priority events or upcoming tasks today.",
                                    style = MaterialTheme.typography.bodySmall.copy(color = TextGrey)
                                )
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        highPriorityTasks.forEach { task ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onNavigateToCalendar() }
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(androidx.compose.foundation.shape.CircleShape)
                                                .background(MaterialTheme.colorScheme.primary)
                                        )
                                        Column {
                                            Text(
                                                text = task.title,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold, color = TextWhite),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            task.description?.let {
                                                Text(
                                                    text = it,
                                                    style = MaterialTheme.typography.bodySmall.copy(color = TextLightGrey),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.primary)
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "VERY IMPORTANT",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold,
                                                color = Black
                                            ),
                                            fontSize = 9.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- 2. Quick Actions Row ---
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "VAULT QUICK ACTIONS",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        color = TextGrey,
                        letterSpacing = 1.sp
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    QuickActionCard(
                        title = "Add File",
                        icon = Icons.Default.Add,
                        onClick = onQuickAddFile,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("action_add_file")
                    )
                    QuickActionCard(
                        title = "Create Folder",
                        icon = Icons.Default.CreateNewFolder,
                        onClick = onQuickCreateFolder,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("action_create_folder")
                    )
                    QuickActionCard(
                        title = "Scan Doc",
                        icon = Icons.Default.DocumentScanner,
                        onClick = onQuickScanDoc,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("action_scan_doc")
                    )
                }
            }
        }

        // --- 3. Storage Overview ---
        item {
            val storageLimitMB by viewModel.storageLimitMB.collectAsState()
            val usedBytes = stats.totalStorageBytes
            val usedMB = usedBytes.toDouble() / (1024.0 * 1024.0)
            val fraction = (usedMB / storageLimitMB.toDouble()).coerceIn(0.0, 1.0).toFloat()
            val usedPercentStr = String.format(java.util.Locale.US, "%.1f%% Used", fraction * 100f)

            val formattedUsed = if (usedBytes < 1024 * 1024) {
                String.format(java.util.Locale.US, "%.1f KB", usedBytes.toDouble() / 1024.0)
            } else {
                String.format(java.util.Locale.US, "%.1f MB", usedMB)
            }
            val limitLabel = if (storageLimitMB >= 1024) "1.0 GB" else "$storageLimitMB.0 MB"

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(28.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            text = "SECURE SANDBOX STORAGE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.SansSerif,
                                color = MaterialTheme.colorScheme.secondary,
                                letterSpacing = 1.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "$formattedUsed ",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = FontFamily.SansSerif,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            )
                            Text(
                                text = "/ $limitLabel",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.SansSerif,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            )
                        }
                    }
                    Text(
                        text = usedPercentStr,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            color = if (fraction >= 1.0f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                // Progress Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.outline)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction = fraction)
                            .fillMaxHeight()
                            .background(if (fraction >= 1.0f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                    )
                }

                // Full Storage Notification Banner
                if (fraction >= 1.0f) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Alert",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "SECURE CAPACITY FULL! Clean vault or raise limit in Settings.",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
        }

        // --- 4. Stats Grid ---
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatCard(
                        label = "Total Files",
                        value = stats.totalFiles.toString(),
                        onClick = onNavigateToVault,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        label = "Folders",
                        value = stats.totalFolders.toString(),
                        onClick = onNavigateToVault,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatCard(
                        label = "PDF Documents",
                        value = stats.totalPdfs.toString(),
                        onClick = onNavigateToVault,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        label = "Images",
                        value = stats.totalImages.toString(),
                        onClick = onNavigateToVault,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // --- 4. Upcoming Tasks / Events ---
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "UPCOMING",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            color = TextGrey,
                            letterSpacing = 1.sp
                        )
                    )
                    Text(
                        text = "See All",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Bold,
                            color = TextWhite
                        ),
                        modifier = Modifier.clickable { onNavigateToCalendar() }
                    )
                }

                if (upcomingTasks.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, BorderGrey, RoundedCornerShape(8.dp))
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No upcoming tasks. Create one below.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextGrey
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        upcomingTasks.forEach { task ->
                            UpcomingTaskRow(task = task, onClick = onNavigateToCalendar)
                        }
                    }
                }
            }
        }

        // --- 5. Recent Activity Timeline ---
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "RECENT ACTIVITY",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        color = TextGrey,
                        letterSpacing = 1.sp
                    )
                )

                if (recentActivities.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, BorderGrey, RoundedCornerShape(8.dp))
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No recent activity.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextGrey
                        )
                    }
                } else {
                    Column {
                        recentActivities.forEachIndexed { index, activity ->
                            ActivityTimelineRow(
                                activity = activity,
                                isLast = index == recentActivities.lastIndex
                            )
                        }
                    }
                }
            }
        }
    }
}

// --- Companion Widgets ---

@Composable
fun QuickActionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(DarkGrey)
            .border(1.dp, BorderGrey, RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = TextWhite,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                color = TextLightGrey
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun StatCard(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(DarkGrey)
            .border(1.dp, BorderGrey, RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(12.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Light,
                color = TextWhite
            )
        )
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.SansSerif,
                color = TextGrey,
                letterSpacing = 1.sp
            )
        )
    }
}

@Composable
fun UpcomingTaskRow(
    task: TaskEntity,
    onClick: () -> Unit
) {
    val sdf = SimpleDateFormat("MMM d", Locale.getDefault())
    val dateStr = sdf.format(Date(task.dateMillis))

    val timeStr = task.timeMillis?.let {
        val hrs = it / (60 * 60 * 1000)
        val mins = (it % (60 * 60 * 1000)) / (60 * 1000)
        val ampm = if (hrs >= 12) "PM" else "AM"
        val displayHrs = if (hrs % 12 == 0L) 12 else hrs % 12
        String.format("%d:%02d %s", displayHrs, mins, ampm)
    }

    val displayDate = when {
        isToday(task.dateMillis) -> "Today"
        isTomorrow(task.dateMillis) -> "Tomorrow"
        else -> dateStr
    }

    val subtitle = if (timeStr != null) "$displayDate • $timeStr" else displayDate

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardGrey.copy(alpha = 0.4f))
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Vertical indicator line
        Box(
            modifier = Modifier
                .width(2.dp)
                .height(36.dp)
                .background(if (task.priority == "High") Color.White else Color(0xFF52525B))
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Medium,
                    color = TextWhite
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$subtitle • ${task.category}",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.SansSerif,
                    color = TextGrey
                )
            )
        }

        // Dot on the right
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(if (task.priority == "High") Color.White else Color(0xFF52525B))
        )
    }
}

@Composable
fun ActivityTimelineRow(
    activity: ActivityEntity,
    isLast: Boolean
) {
    val sdf = SimpleDateFormat("h:mm a", Locale.getDefault())
    val timeStr = sdf.format(Date(activity.timestamp))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Vertical Timeline line
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(20.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(TextWhite)
            )
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(48.dp)
                        .background(BorderGrey)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.padding(bottom = 16.dp)) {
            Text(
                text = activity.action,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.SemiBold,
                    color = TextWhite
                )
            )
            if (activity.details != null) {
                Text(
                    text = activity.details,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.SansSerif,
                        color = TextGrey
                    ),
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            Text(
                text = timeStr,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    color = TextGrey,
                    fontSize = 10.sp
                ),
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

private fun isToday(timeMillis: Long): Boolean {
    val cal1 = Calendar.getInstance()
    cal1.timeInMillis = timeMillis
    val cal2 = Calendar.getInstance()
    return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
            cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR)
}

private fun isTomorrow(timeMillis: Long): Boolean {
    val cal1 = Calendar.getInstance()
    cal1.timeInMillis = timeMillis
    val cal2 = Calendar.getInstance()
    cal2.add(Calendar.DAY_OF_YEAR, 1)
    return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
            cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR)
}
