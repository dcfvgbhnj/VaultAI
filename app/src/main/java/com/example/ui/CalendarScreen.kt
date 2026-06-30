package com.example.ui

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.TaskEntity
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    viewModel: TakeANoteViewModel,
    onShowAddTask: Boolean = false,
    onCloseAddTask: () -> Unit = {}
) {
    val selectedDate by viewModel.selectedDateMillis.collectAsState()
    val viewMode by viewModel.calendarViewMode.collectAsState()
    val searchQuery by viewModel.taskSearchQuery.collectAsState()
    val tasks by viewModel.allTasks.collectAsState()
    val filteredTasks by viewModel.filteredTasks.collectAsState()

    // Local states for Navigation of months/weeks
    var currentMonthCalendar by remember { mutableStateOf(Calendar.getInstance().apply { timeInMillis = selectedDate }) }
    var showTaskDialog by remember { mutableStateOf(onShowAddTask) }
    var taskToEdit by remember { mutableStateOf<TaskEntity?>(null) }

    LaunchedEffect(onShowAddTask) {
        if (onShowAddTask) {
            showTaskDialog = true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Black)
            .padding(horizontal = 16.dp)
    ) {
        // --- 1. Search & View Mode Switcher ---
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { viewModel.setTaskSearchQuery(it) },
            placeholder = { Text("Search tasks...", color = TextGrey) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = TextGrey) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = TextWhite,
                unfocusedTextColor = TextWhite,
                focusedBorderColor = TextWhite,
                unfocusedBorderColor = BorderGrey,
                focusedContainerColor = CardGrey,
                unfocusedContainerColor = CardGrey
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("calendar_search_input"),
            shape = RoundedCornerShape(8.dp),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(12.dp))

        // View Mode Toggle Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(CardGrey)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CalendarViewMode.values().forEach { mode ->
                val isSelected = mode == viewMode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isSelected) TextWhite else Color.Transparent)
                        .clickable { viewModel.setCalendarViewMode(mode) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when (mode) {
                            CalendarViewMode.MONTHLY -> "Monthly"
                            CalendarViewMode.WEEKLY -> "Weekly"
                            CalendarViewMode.DAILY -> "Daily"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) Black else TextGrey,
                            fontFamily = FontFamily.SansSerif
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // --- 2. Calendar Month Navigation Header ---
        if (viewMode == CalendarViewMode.MONTHLY) {
            MonthNavigationHeader(
                calendar = currentMonthCalendar,
                onPreviousMonth = {
                    val nextCal = Calendar.getInstance().apply {
                        timeInMillis = currentMonthCalendar.timeInMillis
                        add(Calendar.MONTH, -1)
                    }
                    currentMonthCalendar = nextCal
                },
                onNextMonth = {
                    val nextCal = Calendar.getInstance().apply {
                        timeInMillis = currentMonthCalendar.timeInMillis
                        add(Calendar.MONTH, 1)
                    }
                    currentMonthCalendar = nextCal
                },
                onToday = {
                    val today = Calendar.getInstance()
                    currentMonthCalendar = today
                    viewModel.selectDate(today.timeInMillis)
                }
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Monthly grid
            MonthlyCalendarGrid(
                currentMonthCal = currentMonthCalendar,
                selectedDate = selectedDate,
                allTasks = tasks,
                onDateSelected = { date ->
                    viewModel.selectDate(date)
                    // Sync our Month Navigator in case we clicked on next/prev month overflowing day
                    val dayCal = Calendar.getInstance().apply { timeInMillis = date }
                    currentMonthCalendar = dayCal
                }
            )
        } else if (viewMode == CalendarViewMode.WEEKLY) {
            WeeklyCalendarView(
                selectedDate = selectedDate,
                allTasks = tasks,
                onDateSelected = { viewModel.selectDate(it) }
            )
        } else {
            // Daily View Title (displays selected day)
            val sdf = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault())
            Text(
                text = sdf.format(Date(selectedDate)),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                    color = TextWhite
                ),
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // --- 3. Timeline / Agenda Tasks List ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "AGENDA",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    color = TextGrey,
                    letterSpacing = 1.sp
                )
            )

            IconButton(
                onClick = {
                    taskToEdit = null
                    showTaskDialog = true
                },
                modifier = Modifier
                    .size(28.dp)
                    .testTag("add_agenda_task")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Task", tint = TextWhite)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (filteredTasks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .border(1.dp, BorderGrey, RoundedCornerShape(8.dp))
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.EventBusy, contentDescription = "No tasks", tint = TextGrey, modifier = Modifier.size(36.dp))
                    Text(
                        text = if (searchQuery.isNotEmpty()) "No tasks matched your search." else "No tasks scheduled for this day.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextGrey,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 80.dp)
            ) {
                items(filteredTasks, key = { it.id }) { task ->
                    TaskAgendaItem(
                        task = task,
                        onToggle = { viewModel.toggleTaskCompletion(task) },
                        onEdit = {
                            taskToEdit = task
                            showTaskDialog = true
                        },
                        onDelete = { viewModel.deleteTask(task) }
                    )
                }
            }
        }
    }

    // --- Task Dialog for Add/Edit ---
    if (showTaskDialog) {
        TaskAddEditDialog(
            task = taskToEdit,
            initialDateMillis = selectedDate,
            onDismiss = {
                showTaskDialog = false
                taskToEdit = null
                onCloseAddTask()
            },
            onSave = { title, desc, date, time, cat, prio ->
                if (taskToEdit == null) {
                    viewModel.addTask(title, desc, date, time, cat, prio)
                } else {
                    viewModel.updateTask(
                        taskToEdit!!.copy(
                            title = title,
                            description = desc,
                            dateMillis = date,
                            timeMillis = time,
                            category = cat,
                            priority = prio
                        )
                    )
                }
                showTaskDialog = false
                taskToEdit = null
                onCloseAddTask()
            }
        )
    }
}

// --- Companion Components ---

@Composable
fun MonthNavigationHeader(
    calendar: Calendar,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onToday: () -> Unit
) {
    val sdf = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = sdf.format(calendar.time),
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                color = TextWhite
            )
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(onClick = onPreviousMonth, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Previous Month", tint = TextWhite)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(CardGrey)
                    .clickable { onToday() }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "Today",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        color = TextWhite
                    )
                )
            }
            IconButton(onClick = onNextMonth, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.ArrowForward, contentDescription = "Next Month", tint = TextWhite)
            }
        }
    }
}

@Composable
fun MonthlyCalendarGrid(
    currentMonthCal: Calendar,
    selectedDate: Long,
    allTasks: List<TaskEntity>,
    onDateSelected: (Long) -> Unit
) {
    val days = remember(currentMonthCal) { getDaysForMonth(currentMonthCal) }
    val dayNames = arrayOf("S", "M", "T", "W", "T", "F", "S")

    Column(modifier = Modifier.fillMaxWidth()) {
        // Week days header
        Row(modifier = Modifier.fillMaxWidth()) {
            dayNames.forEach { name ->
                Text(
                    text = name,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        color = TextGrey,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Days Grid (6 rows of 7 columns)
        val chunkedDays = days.chunked(7)
        chunkedDays.forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                week.forEach { dayMillis ->
                    val isSelected = isSameDay(dayMillis, selectedDate)
                    val isCurrentMonth = isSameMonth(dayMillis, currentMonthCal.timeInMillis)

                    // Find if there are tasks on this day
                    val hasTasks = allTasks.any { isSameDay(it.dateMillis, dayMillis) }
                    val hasHighPriority = allTasks.any { isSameDay(it.dateMillis, dayMillis) && it.priority == "High" }

                    val cal = Calendar.getInstance().apply { timeInMillis = dayMillis }
                    val dayNum = cal.get(Calendar.DAY_OF_MONTH)

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) TextWhite else Color.Transparent)
                            .clickable { onDateSelected(dayMillis) },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = dayNum.toString(),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) Black else if (isCurrentMonth) TextWhite else TextGrey,
                                    fontFamily = FontFamily.SansSerif
                                )
                            )

                            if (hasTasks) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) Black else if (hasHighPriority) AccentColor else TextGrey)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WeeklyCalendarView(
    selectedDate: Long,
    allTasks: List<TaskEntity>,
    onDateSelected: (Long) -> Unit
) {
    val weekDays = remember(selectedDate) { getDaysForWeekOf(selectedDate) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, BorderGrey, RoundedCornerShape(8.dp))
            .background(CardGrey)
            .padding(8.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        weekDays.forEach { dayMillis ->
            val isSelected = isSameDay(dayMillis, selectedDate)
            val cal = Calendar.getInstance().apply { timeInMillis = dayMillis }
            val dayName = SimpleDateFormat("EEE", Locale.getDefault()).format(cal.time).first().toString()
            val dayNum = cal.get(Calendar.DAY_OF_MONTH)

            val hasTasks = allTasks.any { isSameDay(it.dateMillis, dayMillis) }
            val hasHighPriority = allTasks.any { isSameDay(it.dateMillis, dayMillis) && it.priority == "High" }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isSelected) TextWhite else Color.Transparent)
                    .clickable { onDateSelected(dayMillis) }
                    .padding(vertical = 10.dp)
            ) {
                Text(
                    text = dayName,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        color = if (isSelected) Black else TextGrey
                    )
                )

                Text(
                    text = dayNum.toString(),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) Black else TextWhite
                    )
                )

                if (hasTasks) {
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) Black else if (hasHighPriority) AccentColor else TextGrey)
                    )
                } else {
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }
    }
}

@Composable
fun TaskAgendaItem(
    task: TaskEntity,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val timeStr = task.timeMillis?.let {
        val hrs = it / (60 * 60 * 1000)
        val mins = (it % (60 * 60 * 1000)) / (60 * 1000)
        val ampm = if (hrs >= 12) "PM" else "AM"
        val displayHrs = if (hrs % 12 == 0L) 12 else hrs % 12
        String.format("%d:%02d %s", displayHrs, mins, ampm)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(CardGrey)
            .border(1.dp, BorderGrey, RoundedCornerShape(8.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Left priority color bar
        val barColor = when (task.priority) {
            "High" -> AccentColor
            "Medium" -> TextLightGrey
            else -> TextGrey
        }
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(44.dp)
                .clip(RoundedCornerShape(1.5.dp))
                .background(barColor)
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        color = if (task.isCompleted) TextGrey else TextWhite,
                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (timeStr != null) {
                    Box(
                        modifier = Modifier
                            .border(1.dp, BorderGrey, RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = timeStr,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                color = TextGrey,
                                fontSize = 9.sp
                            )
                        )
                    }
                }
            }

            if (!task.description.isNullOrEmpty()) {
                Text(
                    text = task.description,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.SansSerif,
                        color = TextGrey
                    ),
                    modifier = Modifier.padding(top = 4.dp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = task.category.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        color = TextGrey,
                        fontSize = 9.sp
                    )
                )

                if (task.repeatType != "None") {
                    Icon(
                        Icons.Default.Repeat,
                        contentDescription = "Repeats",
                        tint = TextGrey,
                        modifier = Modifier.size(10.dp)
                    )
                    Text(
                        text = task.repeatType,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            color = TextGrey,
                            fontSize = 9.sp
                        )
                    )
                }
            }
        }

        // Action Buttons: Complete Checkbox, Edit, Delete
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(onClick = onToggle, modifier = Modifier.size(28.dp)) {
                Icon(
                    imageVector = if (task.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                    contentDescription = "Toggle Complete",
                    tint = if (task.isCompleted) TextWhite else TextGrey,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onEdit, modifier = Modifier.size(28.dp)) {
                Icon(
                    Icons.Outlined.Edit,
                    contentDescription = "Edit",
                    tint = TextGrey,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = "Delete",
                    tint = AccentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskAddEditDialog(
    task: TaskEntity?,
    initialDateMillis: Long,
    onDismiss: () -> Unit,
    onSave: (String, String?, Long, Long?, String, String) -> Unit
) {
    var title by remember { mutableStateOf(task?.title ?: "") }
    var description by remember { mutableStateOf(task?.description ?: "") }
    var selectedDate by remember { mutableStateOf(task?.dateMillis ?: initialDateMillis) }
    var selectedCategory by remember { mutableStateOf(task?.category ?: "Academic") }
    var selectedPriority by remember { mutableStateOf(task?.priority ?: "High") }
    var hasTime by remember { mutableStateOf(task?.timeMillis != null) }
    var hour by remember {
        mutableStateOf(
            task?.timeMillis?.let { (it / (60 * 60 * 1000)).toInt() } ?: 12
        )
    }
    var minute by remember {
        mutableStateOf(
            task?.timeMillis?.let { ((it % (60 * 60 * 1000)) / (60 * 1000)).toInt() } ?: 0
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardGrey,
        title = {
            Text(
                text = if (task == null) "ADD TASK" else "EDIT TASK",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = TextWhite,
                    letterSpacing = 1.sp
                )
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title", color = TextGrey) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextWhite,
                        unfocusedTextColor = TextWhite,
                        focusedBorderColor = TextWhite,
                        unfocusedBorderColor = BorderGrey,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_title_input"),
                    singleLine = true
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description", color = TextGrey) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextWhite,
                        unfocusedTextColor = TextWhite,
                        focusedBorderColor = TextWhite,
                        unfocusedBorderColor = BorderGrey,
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                // Category selection
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("CATEGORY", style = MaterialTheme.typography.labelSmall, color = TextGrey)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Academic", "Personal", "Finance", "Work", "Health").take(4).forEach { cat ->
                            val isSel = cat == selectedCategory
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (isSel) TextWhite else Color.Transparent)
                                    .border(1.dp, BorderGrey, RoundedCornerShape(4.dp))
                                    .clickable { selectedCategory = cat }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = cat,
                                    fontSize = 10.sp,
                                    color = if (isSel) Black else TextLightGrey,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Priority Selection
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("PRIORITY", style = MaterialTheme.typography.labelSmall, color = TextGrey)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Low", "Medium", "High").forEach { prio ->
                            val isSel = prio == selectedPriority
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (isSel) (if (prio == "High") AccentColor else TextWhite) else Color.Transparent)
                                    .border(1.dp, BorderGrey, RoundedCornerShape(4.dp))
                                    .clickable { selectedPriority = prio }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = prio,
                                    fontSize = 11.sp,
                                    color = if (isSel) (if (prio == "High") TextWhite else Black) else TextLightGrey,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Time picker flag
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Set Specific Time", style = MaterialTheme.typography.bodyMedium, color = TextLightGrey)
                    Switch(
                        checked = hasTime,
                        onCheckedChange = { hasTime = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Black,
                            checkedTrackColor = TextWhite,
                            uncheckedThumbColor = TextGrey,
                            uncheckedTrackColor = BorderGrey
                        )
                    )
                }

                if (hasTime) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Very simple text hour/min input
                        OutlinedTextField(
                            value = hour.toString(),
                            onValueChange = { hour = it.toIntOrNull()?.coerceIn(0, 23) ?: 12 },
                            label = { Text("Hr", color = TextGrey) },
                            modifier = Modifier.width(60.dp),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextWhite, focusedBorderColor = TextWhite, unfocusedTextColor = TextWhite)
                        )
                        Text(":", color = TextWhite, fontSize = 20.sp)
                        OutlinedTextField(
                            value = minute.toString(),
                            onValueChange = { minute = it.toIntOrNull()?.coerceIn(0, 59) ?: 0 },
                            label = { Text("Min", color = TextGrey) },
                            modifier = Modifier.width(60.dp),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextWhite, focusedBorderColor = TextWhite, unfocusedTextColor = TextWhite)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotEmpty()) {
                        val timeMillis = if (hasTime) {
                            (hour * 60 * 60 * 1000L) + (minute * 60 * 1000L)
                        } else null
                        onSave(title, description.ifEmpty { null }, selectedDate, timeMillis, selectedCategory, selectedPriority)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = TextWhite, contentColor = Black),
                shape = RoundedCornerShape(4.dp)
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextLightGrey)
            }
        }
    )
}

// --- Date helper algorithms ---

private fun getDaysForMonth(currentMonthCal: Calendar): List<Long> {
    val cal = Calendar.getInstance().apply {
        timeInMillis = currentMonthCal.timeInMillis
        set(Calendar.DAY_OF_MONTH, 1)
    }

    // Get the first day of the week (Sunday = 1, Monday = 2, etc.)
    val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK)

    // Roll back to the beginning of that week
    cal.add(Calendar.DAY_OF_MONTH, -(firstDayOfWeek - 1))

    val days = mutableListOf<Long>()
    // Add 42 days (6 weeks) to fully cover any monthly view grid
    for (i in 0 until 42) {
        val clone = cal.clone() as Calendar
        // Reset to midnight of that day
        clone.set(Calendar.HOUR_OF_DAY, 0)
        clone.set(Calendar.MINUTE, 0)
        clone.set(Calendar.SECOND, 0)
        clone.set(Calendar.MILLISECOND, 0)
        days.add(clone.timeInMillis)
        cal.add(Calendar.DAY_OF_MONTH, 1)
    }
    return days
}

private fun getDaysForWeekOf(dateMillis: Long): List<Long> {
    val cal = Calendar.getInstance().apply {
        timeInMillis = dateMillis
    }
    val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
    cal.add(Calendar.DAY_OF_MONTH, -(dayOfWeek - 1)) // Go back to Sunday

    val days = mutableListOf<Long>()
    for (i in 0 until 7) {
        val clone = cal.clone() as Calendar
        clone.set(Calendar.HOUR_OF_DAY, 0)
        clone.set(Calendar.MINUTE, 0)
        clone.set(Calendar.SECOND, 0)
        clone.set(Calendar.MILLISECOND, 0)
        days.add(clone.timeInMillis)
        cal.add(Calendar.DAY_OF_MONTH, 1)
    }
    return days
}

private fun isSameDay(millis1: Long, millis2: Long): Boolean {
    val cal1 = Calendar.getInstance().apply { timeInMillis = millis1 }
    val cal2 = Calendar.getInstance().apply { timeInMillis = millis2 }
    return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
            cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR)
}

private fun isSameMonth(millis1: Long, millis2: Long): Boolean {
    val cal1 = Calendar.getInstance().apply { timeInMillis = millis1 }
    val cal2 = Calendar.getInstance().apply { timeInMillis = millis2 }
    return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
            cal1.get(Calendar.MONTH) == cal2.get(Calendar.MONTH)
}
