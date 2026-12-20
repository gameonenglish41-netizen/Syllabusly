package com.example.ui.syllabus

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.ChapterEntity
import com.example.data.db.SubjectEntity
import com.example.domain.ChapterStatus
import com.example.domain.Difficulty
import com.example.domain.EpochDayHelper
import com.example.domain.PlanningEngine
import com.example.domain.Priority
import com.example.domain.parseSubjectColor
import com.example.ui.SyllabuslyUiState
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.EmptyStateBlock
import com.example.ui.components.RoundedProgressBar
import com.example.ui.components.StatusPill
import com.example.ui.components.SubjectAccentBadge
import com.example.ui.components.SyllabuslyCard
import com.example.ui.theme.MonoFontFamily

@Composable
fun SyllabusScreen(
    state: SyllabuslyUiState,
    onSaveSubject: (id: Long, name: String, code: String, colorHex: String, priority: Priority, deadlineEpochDay: Long?, notes: String) -> Unit,
    onDeleteSubject: (SubjectEntity) -> Unit,
    onAddStarterSubjects: () -> Unit,
    onSaveChapter: (id: Long, subjectId: Long, name: String, status: ChapterStatus, difficulty: Difficulty, priority: Priority, estimatedMinutes: Int, deadlineEpochDay: Long?) -> Unit,
    onCycleChapterStatus: (ChapterEntity) -> Unit,
    onBulkImportChapters: (subjectId: Long, rawLines: String, difficulty: Difficulty, priority: Priority) -> Unit,
    onDeleteChapter: (ChapterEntity) -> Unit,
) {
    var selectedSubjectId by remember { mutableStateOf<Long?>(null) }

    var showSubjectDialog by remember { mutableStateOf(false) }
    var editingSubject by remember { mutableStateOf<SubjectEntity?>(null) }
    var deletingSubject by remember { mutableStateOf<SubjectEntity?>(null) }

    var showChapterDialog by remember { mutableStateOf(false) }
    var editingChapter by remember { mutableStateOf<ChapterEntity?>(null) }
    var deletingChapter by remember { mutableStateOf<ChapterEntity?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }

    val selectedSubjectProgress = state.subjectProgress.firstOrNull { it.subject.id == selectedSubjectId }

    if (selectedSubjectProgress != null) {
        BackHandler { selectedSubjectId = null }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        if (selectedSubjectProgress != null) {
            val subj = selectedSubjectProgress.subject
            val accent = selectedSubjectProgress.accentColor
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { selectedSubjectId = null }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to subjects")
                        }
                        SubjectAccentBadge(label = subj.code.ifBlank { subj.name }, color = accent)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = subj.name,
                                style = MaterialTheme.typography.headlineSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${selectedSubjectProgress.completedChapters}/${selectedSubjectProgress.totalChapters} chapters • ${subj.colorHex}",
                                style = MaterialTheme.typography.bodySmall,
                                color = accent
                            )
                        }
                        IconButton(
                            onClick = {
                                editingSubject = subj
                                showSubjectDialog = true
                            },
                            modifier = Modifier.testTag("edit_subject_color_button")
                        ) {
                            Icon(Icons.Rounded.Palette, contentDescription = "Edit subject and color")
                        }
                        IconButton(onClick = { showImportDialog = true }) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = "Import chapters")
                        }
                    }
                }

                item {
                    SyllabuslyCard(borderColor = accent.copy(alpha = 0.45f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Subject Completion", style = MaterialTheme.typography.titleMedium)
                                val dl = subj.deadlineEpochDay
                                if (dl != null) {
                                    Text(
                                        text = "Deadline: ${EpochDayHelper.formatShortDate(dl)} (${PlanningEngine.formatCountdownBadge(dl - state.todayEpochDay)})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = "${selectedSubjectProgress.completionPercent}%",
                                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFontFamily),
                                color = accent
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        RoundedProgressBar(progress = selectedSubjectProgress.completionFraction, color = accent, height = 10.dp)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "${selectedSubjectProgress.inProgressChapters} in progress • ${PlanningEngine.formatDuration(selectedSubjectProgress.studySecondsTotal)} logged • Tap circle to update status",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (selectedSubjectProgress.chapters.isEmpty()) {
                    item {
                        EmptyStateBlock(
                            icon = Icons.Rounded.UploadFile,
                            title = "No chapters added yet",
                            message = "Add chapters one by one or use bulk import for your ${subj.name} syllabus.",
                            actionLabel = "Bulk Import Chapters",
                            onAction = { showImportDialog = true }
                        )
                    }
                } else {
                    items(selectedSubjectProgress.chapters, key = { it.chapter.id }) { cp ->
                        val statusColor = when (cp.status) {
                            ChapterStatus.COMPLETED -> accent
                            ChapterStatus.IN_PROGRESS -> MaterialTheme.colorScheme.tertiary
                            ChapterStatus.NOT_STARTED -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (cp.isCompleted) accent.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chapter_card_${cp.chapter.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { onCycleChapterStatus(cp.chapter) },
                                    modifier = Modifier.testTag("toggle_chapter_${cp.chapter.id}")
                                ) {
                                    Icon(
                                        imageVector = when (cp.status) {
                                            ChapterStatus.COMPLETED -> Icons.Rounded.CheckCircle
                                            ChapterStatus.IN_PROGRESS -> Icons.Rounded.Schedule
                                            ChapterStatus.NOT_STARTED -> Icons.Rounded.RadioButtonUnchecked
                                        },
                                        contentDescription = "Cycle chapter status (${cp.status.label})",
                                        tint = statusColor
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = cp.chapter.name,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            textDecoration = if (cp.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                        ),
                                        color = if (cp.isCompleted)
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPill(text = cp.status.label, color = statusColor)
                                        StatusPill(
                                            text = Difficulty.fromName(cp.chapter.difficulty).label,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                        cp.chapter.deadlineEpochDay?.let { dl ->
                                            StatusPill(
                                                text = EpochDayHelper.formatShortDate(dl),
                                                color = MaterialTheme.colorScheme.tertiary
                                            )
                                        }
                                    }
                                }
                                IconButton(onClick = {
                                    editingChapter = cp.chapter
                                    showChapterDialog = true
                                }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit chapter", modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { deletingChapter = cp.chapter }) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "Delete chapter",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            ExtendedFloatingActionButton(
                onClick = {
                    editingChapter = null
                    showChapterDialog = true
                },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("Add Chapter") },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("add_chapter_fab")
            )
        } else {
            // Subjects Overview
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Column {
                        Text("Syllabus", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = "Assign custom accent colors to every subject and track chapters directly.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (state.subjectProgress.isEmpty()) {
                    item {
                        SyllabuslyCard {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_empty_syllabus),
                                    contentDescription = "Blank notebook illustration",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(160.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                                Spacer(Modifier.height(16.dp))
                                Text("Build your Class ${state.profile.cbseClass} syllabus", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Add subjects with custom accent colors, then organize and check off your chapters.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(16.dp))
                                Button(
                                    onClick = {
                                        editingSubject = null
                                        showSubjectDialog = true
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Add Your First Subject")
                                }
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = onAddStarterSubjects,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Load Class ${state.profile.cbseClass} Starter Subjects")
                                }
                            }
                        }
                    }
                } else {
                    items(state.subjectProgress, key = { it.subject.id }) { sp ->
                        val subj = sp.subject
                        val accent = parseSubjectColor(subj.colorHex)
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.42f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { selectedSubjectId = subj.id }
                                .testTag("subject_card_${subj.id}")
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .background(accent)
                                )
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        SubjectAccentBadge(label = subj.code.ifBlank { subj.name }, color = accent)
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = subj.name,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${sp.completedChapters}/${sp.totalChapters} chapters completed",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                editingSubject = subj
                                                showSubjectDialog = true
                                            }
                                        ) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Edit subject & color", tint = accent)
                                        }
                                        IconButton(onClick = { deletingSubject = subj }) {
                                            Icon(
                                                Icons.Rounded.Delete,
                                                contentDescription = "Delete subject",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RoundedProgressBar(
                                            progress = sp.completionFraction,
                                            color = accent,
                                            height = 8.dp,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            text = "${sp.completionPercent}%",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = MonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = accent
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            StatusPill(text = "${Priority.fromName(subj.priority).label} Priority", color = accent)
                                            if (sp.studySecondsTotal > 0L) {
                                                StatusPill(
                                                    text = PlanningEngine.formatDuration(sp.studySecondsTotal),
                                                    color = MaterialTheme.colorScheme.secondary
                                                )
                                            }
                                        }
                                        subj.deadlineEpochDay?.let { dl ->
                                            Text(
                                                text = "Due ${EpochDayHelper.formatShortDate(dl)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.tertiary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            ExtendedFloatingActionButton(
                onClick = {
                    editingSubject = null
                    showSubjectDialog = true
                },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("Add Subject") },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("add_subject_fab")
            )
        }
    }

    if (showSubjectDialog) {
        SubjectEditorDialog(
            initial = editingSubject,
            existingSubjectCount = state.subjects.size,
            onSave = { name, code, colorHex, priority, dl, notes ->
                onSaveSubject(editingSubject?.id ?: 0L, name, code, colorHex, priority, dl, notes)
                showSubjectDialog = false
                editingSubject = null
            },
            onDismiss = {
                showSubjectDialog = false
                editingSubject = null
            }
        )
    }

    if (showChapterDialog && selectedSubjectProgress != null) {
        ChapterEditorDialog(
            initial = editingChapter,
            onSave = { name, status, diff, prio, est, dl ->
                onSaveChapter(editingChapter?.id ?: 0L, selectedSubjectProgress.subject.id, name, status, diff, prio, est, dl)
                showChapterDialog = false
                editingChapter = null
            },
            onDismiss = {
                showChapterDialog = false
                editingChapter = null
            }
        )
    }

    if (showImportDialog && selectedSubjectProgress != null) {
        SyllabusImportDialog(
            subjectName = selectedSubjectProgress.subject.name,
            onBulkImport = { raw, diff, prio ->
                onBulkImportChapters(selectedSubjectProgress.subject.id, raw, diff, prio)
            },
            onDismiss = { showImportDialog = false }
        )
    }

    deletingSubject?.let { s ->
        ConfirmDialog(
            title = "Delete \"${s.name}\"?",
            message = "This will permanently remove this subject along with all its chapters.",
            onConfirm = {
                if (selectedSubjectId == s.id) selectedSubjectId = null
                onDeleteSubject(s)
                deletingSubject = null
            },
            onDismiss = { deletingSubject = null }
        )
    }

    deletingChapter?.let { ch ->
        ConfirmDialog(
            title = "Delete \"${ch.name}\"?",
            message = "This chapter will be removed from progress calculations.",
            onConfirm = {
                onDeleteChapter(ch)
                deletingChapter = null
            },
            onDismiss = { deletingChapter = null }
        )
    }
}
