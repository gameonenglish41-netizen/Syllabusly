package com.example.ui.planner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.DailyTaskEntity
import com.example.domain.EpochDayHelper
import com.example.domain.PlanningEngine
import com.example.domain.RecommendedItem
import com.example.domain.parseSubjectColor
import com.example.ui.SyllabuslyUiState
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.DeadlineDatePickerDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.SyllabuslyCard
import com.example.ui.theme.MonoFontFamily

@Composable
fun PlannerScreen(
    state: SyllabuslyUiState,
    onAddTask: (dateEpochDay: Long, title: String, subjectId: Long?, estimatedMinutes: Int, notes: String) -> Unit,
    onAddRecommendedToToday: (RecommendedItem) -> Unit,
    onToggleTask: (DailyTaskEntity) -> Unit,
    onRescheduleTask: (DailyTaskEntity, Long) -> Unit,
    onDeleteTask: (DailyTaskEntity) -> Unit,
    onUpdateMainDeadline: (Long) -> Unit,
    onExportPdf: () -> Unit,
) {
    val todayTriple = EpochDayHelper.fromEpochDay(state.todayEpochDay)
    var displayYear by remember { mutableIntStateOf(todayTriple.first) }
    var displayMonth by remember { mutableIntStateOf(todayTriple.second) }
    var selectedDate by remember { mutableLongStateOf(state.todayEpochDay) }

    var showAddTaskDialog by remember { mutableStateOf(false) }
    var reschedulingTask by remember { mutableStateOf<DailyTaskEntity?>(null) }
    var deletingTask by remember { mutableStateOf<DailyTaskEntity?>(null) }
    var showMainDeadlinePicker by remember { mutableStateOf(false) }

    val subjectColorMap = remember(state.subjects) {
        state.subjects.associate { it.id to parseSubjectColor(it.colorHex) }
    }
    val tasksByDay = remember(state.tasks) { state.tasks.groupBy { it.dateEpochDay } }
    val deadlinesByDay = remember(state.deadlines) { state.deadlines.groupBy { it.deadlineEpochDay } }
    val tasksForSelectedDay = tasksByDay[selectedDate] ?: emptyList()
    val deadlinesForSelectedDay = deadlinesByDay[selectedDate] ?: emptyList()

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Planner", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = "Color-coded schedule, smart pace & deadlines",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onExportPdf,
                        modifier = Modifier.testTag("planner_export_pdf_button")
                    ) {
                        Icon(
                            Icons.Rounded.PictureAsPdf,
                            contentDescription = "Export study plan PDF",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Monthly Calendar Card with Color-Coded Subject Dots
            item {
                SyllabuslyCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {
                            if (displayMonth == 1) {
                                displayMonth = 12
                                displayYear -= 1
                            } else displayMonth -= 1
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month")
                        }
                        Text(
                            text = EpochDayHelper.formatMonthYear(displayYear, displayMonth),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        IconButton(onClick = {
                            if (displayMonth == 12) {
                                displayMonth = 1
                                displayYear += 1
                            } else displayMonth += 1
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month")
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                Text(
                                    text = d,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))

                    val startOffset = EpochDayHelper.firstDayOfWeekIndexMondayStart(displayYear, displayMonth)
                    val totalDays = EpochDayHelper.daysInMonth(displayYear, displayMonth)
                    val totalCells = startOffset + totalDays
                    val rows = (totalCells + 6) / 7

                    for (r in 0 until rows) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            for (c in 0..6) {
                                val cellIdx = r * 7 + c
                                val dayNum = cellIdx - startOffset + 1
                                if (dayNum in 1..totalDays) {
                                    val epochDay = EpochDayHelper.toEpochDay(displayYear, displayMonth, dayNum)
                                    val isToday = epochDay == state.todayEpochDay
                                    val isSelected = epochDay == selectedDate
                                    val dotColors = buildList<Color> {
                                        deadlinesByDay[epochDay]?.forEach { add(it.accentColor) }
                                        tasksByDay[epochDay]?.forEach { task ->
                                            val tc = task.subjectId?.let { subjectColorMap[it] } ?: MaterialTheme.colorScheme.primary
                                            add(tc)
                                        }
                                    }.distinct().take(3)

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .padding(2.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                when {
                                                    isSelected -> MaterialTheme.colorScheme.primary
                                                    isToday -> MaterialTheme.colorScheme.primaryContainer
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .border(
                                                width = if (isToday && !isSelected) 1.dp else 0.dp,
                                                color = if (isToday && !isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            .clickable { selectedDate = epochDay },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = "$dayNum",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontFamily = MonoFontFamily,
                                                    fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal
                                                ),
                                                color = when {
                                                    isSelected -> MaterialTheme.colorScheme.onPrimary
                                                    isToday -> MaterialTheme.colorScheme.onPrimaryContainer
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                            if (dotColors.isNotEmpty()) {
                                                Spacer(Modifier.height(2.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    dotColors.forEach { dc ->
                                                        Box(
                                                            modifier = Modifier
                                                                .size(5.dp)
                                                                .clip(CircleShape)
                                                                .background(if (isSelected) MaterialTheme.colorScheme.onPrimary else dc)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // Selected Day Tasks & Deadlines
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (selectedDate == state.todayEpochDay) "Today • ${EpochDayHelper.formatShortDate(selectedDate)}"
                        else EpochDayHelper.formatDate(selectedDate, "EEE, dd MMM"),
                        style = MaterialTheme.typography.titleMedium
                    )
                    TextButton(
                        onClick = { showAddTaskDialog = true },
                        modifier = Modifier.testTag("planner_add_task_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Task")
                    }
                }
            }

            if (deadlinesForSelectedDay.isNotEmpty()) {
                items(deadlinesForSelectedDay, key = { it.id }) { dl ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = dl.accentColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, dl.accentColor.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = dl.accentColor)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(dl.title, style = MaterialTheme.typography.titleSmall)
                                Text("${dl.type.label} deadline", style = MaterialTheme.typography.labelSmall, color = dl.accentColor)
                            }
                        }
                    }
                }
            }

            if (tasksForSelectedDay.isEmpty()) {
                item {
                    SyllabuslyCard {
                        Text(
                            text = "No tasks scheduled for this date. Tap \"Add Task\" or accept a smart suggestion below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(tasksForSelectedDay, key = { it.id }) { task ->
                    val tc = task.subjectId?.let { subjectColorMap[it] } ?: MaterialTheme.colorScheme.primary
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (task.isCompleted) tc.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(36.dp)
                                    .clip(CircleShape)
                                    .background(tc)
                            )
                            IconButton(onClick = { onToggleTask(task) }) {
                                Icon(
                                    imageVector = if (task.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = if (task.isCompleted) "Mark pending" else "Mark complete",
                                    tint = if (task.isCompleted) tc else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${task.estimatedMinutes}m" + if (task.notes.isNotBlank()) " • ${task.notes}" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { reschedulingTask = task }) {
                                Icon(Icons.Rounded.EditCalendar, contentDescription = "Reschedule task", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { deletingTask = task }) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = "Delete task",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Smart Study Planner Card
            item {
                val plan = state.plannerSummary
                SyllabuslyCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        Spacer(Modifier.width(8.dp))
                        Text("Smart Study Planner", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.weight(1f))
                        StatusPill(
                            text = plan.headline,
                            color = if (plan.isPaceRealistic) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = String.format("%.1f", plan.chaptersPerDayRequired),
                                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
                            )
                            Text("ch/day needed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = PlanningEngine.formatHoursDecimal(plan.estimatedRemainingHours),
                                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
                            )
                            Text("est. remaining", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${plan.daysRemaining}",
                                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                color = if (plan.daysRemaining <= 3) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                            )
                            Text("days left", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    plan.insights.forEach { insight ->
                        Text(
                            text = "• $insight",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                    if (plan.recommendedToday.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text("Quick Add to Today", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(6.dp))
                        plan.recommendedToday.take(3).forEach { rec ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(rec.accentColor)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = rec.topicName?.let { "${rec.subjectName}: $it" } ?: "${rec.subjectName}: ${rec.chapterName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { onAddRecommendedToToday(rec) }) {
                                    Text("Add")
                                }
                            }
                        }
                    }
                }
            }

            // Deadlines Manager
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("All Deadlines", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { showMainDeadlinePicker = true }) {
                        Text("Edit Main Deadline")
                    }
                }
            }

            items(state.deadlines, key = { it.id }) { dl ->
                val urgencyColor = when {
                    dl.daysRemaining < 0 -> MaterialTheme.colorScheme.error
                    dl.daysRemaining <= 3 -> MaterialTheme.colorScheme.tertiary
                    else -> dl.accentColor
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(dl.accentColor)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(dl.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${dl.type.label} • ${EpochDayHelper.formatDate(dl.deadlineEpochDay, "dd MMM yyyy")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(text = PlanningEngine.formatCountdownBadge(dl.daysRemaining), color = urgencyColor)
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showAddTaskDialog) {
        AddTaskDialog(
            state = state,
            dateEpochDay = selectedDate,
            onSave = { title, subjId, estMin, notes ->
                onAddTask(selectedDate, title, subjId, estMin, notes)
                showAddTaskDialog = false
            },
            onDismiss = { showAddTaskDialog = false }
        )
    }

    reschedulingTask?.let { task ->
        DeadlineDatePickerDialog(
            initialEpochDay = task.dateEpochDay,
            onDateSelected = { newDay ->
                onRescheduleTask(task, newDay)
                reschedulingTask = null
            },
            onDismiss = { reschedulingTask = null }
        )
    }

    deletingTask?.let { task ->
        ConfirmDialog(
            title = "Delete task?",
            message = "Remove \"${task.title}\" from your planner?",
            onConfirm = {
                onDeleteTask(task)
                deletingTask = null
            },
            onDismiss = { deletingTask = null }
        )
    }

    if (showMainDeadlinePicker) {
        DeadlineDatePickerDialog(
            initialEpochDay = state.profile.syllabusDeadlineEpochDay,
            onDateSelected = { newDay ->
                onUpdateMainDeadline(newDay)
                showMainDeadlinePicker = false
            },
            onDismiss = { showMainDeadlinePicker = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddTaskDialog(
    state: SyllabuslyUiState,
    dateEpochDay: Long,
    onSave: (title: String, subjectId: Long?, estimatedMinutes: Int, notes: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var selectedSubjectId by remember { mutableStateOf(state.subjects.firstOrNull()?.id) }
    var estText by remember { mutableStateOf("45") }
    var notes by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }

    val selectedSubject = state.subjects.firstOrNull { it.id == selectedSubjectId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Task • ${EpochDayHelper.formatShortDate(dateEpochDay)}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        if (error && it.isNotBlank()) error = false
                    },
                    label = { Text("Task Title *") },
                    isError = error,
                    supportingText = { if (error) Text("Enter a task title.") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (state.subjects.isNotEmpty()) {
                    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                        OutlinedTextField(
                            value = selectedSubject?.name ?: "No subject",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Subject Color") },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(selectedSubject?.let { parseSubjectColor(it.colorHex) } ?: MaterialTheme.colorScheme.primary)
                                )
                            },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            DropdownMenuItem(
                                text = { Text("General") },
                                onClick = {
                                    selectedSubjectId = null
                                    expanded = false
                                }
                            )
                            state.subjects.forEach { subj ->
                                DropdownMenuItem(
                                    text = { Text(subj.name) },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(parseSubjectColor(subj.colorHex))
                                        )
                                    },
                                    onClick = {
                                        selectedSubjectId = subj.id
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = estText,
                    onValueChange = { estText = it.filter { c -> c.isDigit() }.take(3) },
                    label = { Text("Estimated Minutes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.trim().isEmpty()) {
                    error = true
                } else {
                    onSave(title, selectedSubjectId, (estText.toIntOrNull() ?: 45).coerceIn(5, 480), notes)
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
