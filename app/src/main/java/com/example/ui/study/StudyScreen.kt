package com.example.ui.study

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.StudySessionEntity
import com.example.domain.EpochDayHelper
import com.example.domain.PlanningEngine
import com.example.domain.parseSubjectColor
import com.example.ui.PendingSessionSave
import com.example.ui.SyllabuslyUiState
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.EmptyStateBlock
import com.example.ui.components.ProgressRing
import com.example.ui.components.StatusPill
import com.example.ui.components.SyllabuslyCard
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyScreen(
    state: SyllabuslyUiState,
    timerDisplaySeconds: Long,
    pendingSave: PendingSessionSave?,
    onSelectTarget: (subjectId: Long?, chapterId: Long?, topicId: Long?) -> Unit,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onStopAndPrepareSave: () -> Unit,
    onConfirmSave: (notes: String) -> Unit,
    onDismissSave: () -> Unit,
    onReset: () -> Unit,
    onDeleteSession: (StudySessionEntity) -> Unit,
) {
    val timer = state.timerState
    val selectedSubject = state.subjects.firstOrNull { it.id == timer.subjectId }
    val chaptersForSubject = remember(state.chapters, timer.subjectId) {
        state.chapters.filter { it.subjectId == timer.subjectId }
    }
    val selectedChapter = chaptersForSubject.firstOrNull { it.id == timer.chapterId }
    val topicsForChapter = remember(state.topics, timer.chapterId) {
        state.topics.filter { it.chapterId == timer.chapterId }
    }
    val selectedTopic = topicsForChapter.firstOrNull { it.id == timer.topicId }

    val accent = selectedSubject?.let { parseSubjectColor(it.colorHex) } ?: MaterialTheme.colorScheme.primary
    val dailyTargetSecs = state.dashboardStats.dailyTargetSeconds.coerceAtLeast(1800L)
    val ringProgress = (timerDisplaySeconds.toFloat() / dailyTargetSecs.toFloat()).coerceIn(0f, 1f)

    var showResetConfirm by remember { mutableStateOf(false) }
    var deletingSession by remember { mutableStateOf<StudySessionEntity?>(null) }

    var subjectMenuExpanded by remember { mutableStateOf(false) }
    var chapterMenuExpanded by remember { mutableStateOf(false) }
    var topicMenuExpanded by remember { mutableStateOf(false) }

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
                    Column {
                        Text("Study Timer", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = "Accurately tracks across backgrounding",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text("TODAY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            Text(
                                text = PlanningEngine.formatDuration(state.dashboardStats.todayStudySeconds),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            // Timer Hero Card
            item {
                SyllabuslyCard(borderColor = accent.copy(alpha = if (timer.isRunning) 0.65f else 0.35f)) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        StatusPill(
                            text = when {
                                !timer.isRunning -> "READY TO FOCUS"
                                timer.isPaused -> "PAUSED"
                                else -> "SESSION IN PROGRESS"
                            },
                            color = if (timer.isRunning && !timer.isPaused) accent else MaterialTheme.colorScheme.tertiary
                        )
                        Spacer(Modifier.height(16.dp))
                        ProgressRing(
                            progress = if (timer.isRunning) ringProgress else 0f,
                            color = accent,
                            strokeWidth = 14.dp,
                            modifier = Modifier.size(204.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = PlanningEngine.formatTimerClock(timerDisplaySeconds),
                                    style = MaterialTheme.typography.displayLarge.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("timer_clock_display")
                                )
                                Text(
                                    text = selectedSubject?.name ?: "General Study",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 24.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(20.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!timer.isRunning || timer.isPaused) {
                                Button(
                                    onClick = onStartOrResume,
                                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("timer_start_resume_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (!timer.isRunning) "Start" else "Resume")
                                }
                            } else {
                                FilledTonalButton(
                                    onClick = onPause,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("timer_pause_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.Pause, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Pause")
                                }
                            }

                            if (timer.isRunning) {
                                Button(
                                    onClick = onStopAndPrepareSave,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("timer_stop_save_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.Stop, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Save")
                                }
                                OutlinedButton(
                                    onClick = { showResetConfirm = true },
                                    modifier = Modifier
                                        .height(50.dp)
                                        .testTag("timer_reset_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp)
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Reset timer")
                                }
                            }
                        }
                    }
                }
            }

            // Target Selection Card
            item {
                SyllabuslyCard {
                    Text("What are you studying?", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))

                    ExposedDropdownMenuBox(
                        expanded = subjectMenuExpanded,
                        onExpandedChange = { subjectMenuExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedSubject?.name ?: "General Study",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Subject") },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(accent)
                                )
                            },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = subjectMenuExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = subjectMenuExpanded,
                            onDismissRequest = { subjectMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("General Study") },
                                onClick = {
                                    onSelectTarget(null, null, null)
                                    subjectMenuExpanded = false
                                }
                            )
                            state.subjects.forEach { subj ->
                                val c = parseSubjectColor(subj.colorHex)
                                DropdownMenuItem(
                                    text = { Text(subj.name) },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(c)
                                        )
                                    },
                                    onClick = {
                                        onSelectTarget(subj.id, null, null)
                                        subjectMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    if (chaptersForSubject.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        ExposedDropdownMenuBox(
                            expanded = chapterMenuExpanded,
                            onExpandedChange = { chapterMenuExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = selectedChapter?.name ?: "Select Chapter (optional)",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Chapter") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = chapterMenuExpanded) },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = chapterMenuExpanded,
                                onDismissRequest = { chapterMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("No specific chapter") },
                                    onClick = {
                                        onSelectTarget(timer.subjectId, null, null)
                                        chapterMenuExpanded = false
                                    }
                                )
                                chaptersForSubject.forEach { ch ->
                                    DropdownMenuItem(
                                        text = { Text(ch.name) },
                                        onClick = {
                                            onSelectTarget(timer.subjectId, ch.id, null)
                                            chapterMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (topicsForChapter.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        ExposedDropdownMenuBox(
                            expanded = topicMenuExpanded,
                            onExpandedChange = { topicMenuExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = selectedTopic?.name ?: "Select Topic (optional)",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Topic") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = topicMenuExpanded) },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = topicMenuExpanded,
                                onDismissRequest = { topicMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("No specific topic") },
                                    onClick = {
                                        onSelectTarget(timer.subjectId, timer.chapterId, null)
                                        topicMenuExpanded = false
                                    }
                                )
                                topicsForChapter.forEach { t ->
                                    DropdownMenuItem(
                                        text = { Text(t.name) },
                                        onClick = {
                                            onSelectTarget(timer.subjectId, timer.chapterId, t.id)
                                            topicMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Recent Session History
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Study History", style = MaterialTheme.typography.titleMedium)
                }
            }

            if (state.sessions.isEmpty()) {
                item {
                    EmptyStateBlock(
                        icon = Icons.Rounded.History,
                        title = "No sessions logged yet",
                        message = "Complete a study timer session to build your streak, daily history, and analytics."
                    )
                }
            } else {
                items(state.sessions.take(25), key = { it.id }) { ss ->
                    val currentSubject = state.subjects.firstOrNull { it.id == ss.subjectId }
                    val c = parseSubjectColor(currentSubject?.colorHex ?: ss.subjectColorSnapshot)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(5.dp)
                                    .height(44.dp)
                                    .clip(CircleShape)
                                    .background(c)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = currentSubject?.name ?: ss.subjectNameSnapshot.ifBlank { "General Study" },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = c
                                )
                                val subtitleParts = listOfNotNull(
                                    ss.chapterNameSnapshot.takeIf { it.isNotBlank() },
                                    ss.topicNameSnapshot.takeIf { it.isNotBlank() }
                                )
                                if (subtitleParts.isNotEmpty()) {
                                    Text(
                                        text = subtitleParts.joinToString(" • "),
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${EpochDayHelper.formatShortDate(ss.dateEpochDay)} • ${EpochDayHelper.formatTimestampTime(ss.startTimeMillis)}–${EpochDayHelper.formatTimestampTime(ss.endTimeMillis)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (ss.notes.isNotBlank()) {
                                    Text(
                                        text = ss.notes,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Text(
                                text = PlanningEngine.formatDuration(ss.durationSeconds),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            IconButton(onClick = { deletingSession = ss }) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = "Delete session",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showResetConfirm) {
        ConfirmDialog(
            title = "Reset active timer?",
            message = "Your current unsaved session (${PlanningEngine.formatTimerClock(timerDisplaySeconds)}) will be discarded.",
            confirmLabel = "Reset",
            onConfirm = {
                showResetConfirm = false
                onReset()
            },
            onDismiss = { showResetConfirm = false }
        )
    }

    pendingSave?.let { pending ->
        var notes by remember { mutableStateOf(pending.notes) }
        AlertDialog(
            onDismissRequest = onDismissSave,
            title = { Text("Save Study Session") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${pending.subjectName} • ${PlanningEngine.formatDuration(pending.durationSeconds)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = parseSubjectColor(pending.subjectColorHex)
                    )
                    if (pending.chapterName.isNotBlank()) {
                        Text(
                            text = pending.chapterName + if (pending.topicName.isNotBlank()) " / ${pending.topicName}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Session Notes (optional)") },
                        placeholder = { Text("What did you revise or solve?") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { onConfirmSave(notes) },
                    modifier = Modifier.testTag("confirm_save_session_button")
                ) { Text("Save Session") }
            },
            dismissButton = {
                TextButton(onClick = onDismissSave) { Text("Keep Timing") }
            }
        )
    }

    deletingSession?.let { ss ->
        ConfirmDialog(
            title = "Delete study session?",
            message = "This removes ${PlanningEngine.formatDuration(ss.durationSeconds)} from your history and statistics.",
            onConfirm = {
                onDeleteSession(ss)
                deletingSession = null
            },
            onDismiss = { deletingSession = null }
        )
    }
}
