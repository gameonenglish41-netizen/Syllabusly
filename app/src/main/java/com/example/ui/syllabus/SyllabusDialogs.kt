package com.example.ui.syllabus

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.db.ChapterEntity
import com.example.data.db.SubjectEntity
import com.example.data.db.TopicEntity
import com.example.domain.Difficulty
import com.example.domain.EpochDayHelper
import com.example.domain.Priority
import com.example.domain.SubjectColorPalette
import com.example.domain.TopicStatus
import com.example.domain.isValidHexColor
import com.example.ui.components.DeadlineDatePickerDialog
import com.example.ui.components.SubjectColorPicker

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubjectEditorDialog(
    initial: SubjectEntity?,
    existingSubjectCount: Int,
    onSave: (name: String, code: String, colorHex: String, priority: Priority, deadlineEpochDay: Long?, notes: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var code by remember { mutableStateOf(initial?.code ?: "") }
    var colorHex by remember {
        mutableStateOf(initial?.colorHex ?: SubjectColorPalette.pickNextHex(existingSubjectCount))
    }
    var priority by remember { mutableStateOf(Priority.fromName(initial?.priority ?: Priority.MEDIUM.name)) }
    var deadlineEpochDay by remember { mutableStateOf(initial?.deadlineEpochDay) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var nameError by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Subject" else "Edit Subject") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (nameError && it.isNotBlank()) nameError = false
                    },
                    label = { Text("Subject Name *") },
                    placeholder = { Text("e.g., Mathematics") },
                    isError = nameError,
                    supportingText = { if (nameError) Text("Enter a subject name.") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("subject_name_input")
                )

                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.take(8) },
                    label = { Text("Short Code (optional)") },
                    placeholder = { Text("MATH") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                SubjectColorPicker(
                    selectedHex = colorHex,
                    onColorSelected = { colorHex = it },
                    subjectPreviewName = name
                )

                Column {
                    Text("Priority", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(4.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Priority.entries.forEach { p ->
                            FilterChip(
                                selected = priority == p,
                                onClick = { priority = p },
                                label = { Text(p.label) }
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Subject Deadline (optional)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = deadlineEpochDay?.let { EpochDayHelper.formatDate(it, "dd MMM yyyy") } ?: "Tap to set target date",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        if (deadlineEpochDay != null) {
                            IconButton(onClick = { deadlineEpochDay = null }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear deadline")
                            }
                        }
                    }
                }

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
            Button(
                onClick = {
                    if (name.trim().isEmpty()) {
                        nameError = true
                    } else if (!isValidHexColor(colorHex)) {
                        return@Button
                    } else {
                        onSave(name, code, colorHex, priority, deadlineEpochDay, notes)
                    }
                },
                modifier = Modifier.testTag("save_subject_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    if (showDatePicker) {
        DeadlineDatePickerDialog(
            initialEpochDay = deadlineEpochDay ?: (EpochDayHelper.todayEpochDay() + 45),
            onDateSelected = {
                deadlineEpochDay = it
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChapterEditorDialog(
    initial: ChapterEntity?,
    onSave: (name: String, difficulty: Difficulty, priority: Priority, estimatedMinutes: Int, deadlineEpochDay: Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var difficulty by remember { mutableStateOf(Difficulty.fromName(initial?.difficulty ?: Difficulty.MEDIUM.name)) }
    var priority by remember { mutableStateOf(Priority.fromName(initial?.priority ?: Priority.MEDIUM.name)) }
    var estimatedMinutes by remember { mutableIntStateOf(initial?.estimatedMinutes ?: 90) }
    var estText by remember { mutableStateOf(estimatedMinutes.toString()) }
    var deadlineEpochDay by remember { mutableStateOf(initial?.deadlineEpochDay) }
    var nameError by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Chapter" else "Edit Chapter") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (nameError && it.isNotBlank()) nameError = false
                    },
                    label = { Text("Chapter Name *") },
                    placeholder = { Text("e.g., Quadratic Equations") },
                    isError = nameError,
                    supportingText = { if (nameError) Text("Enter a chapter name.") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chapter_name_input")
                )

                Column {
                    Text("Difficulty", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Difficulty.entries.forEach { d ->
                            FilterChip(
                                selected = difficulty == d,
                                onClick = { difficulty = d },
                                label = { Text(d.label) }
                            )
                        }
                    }
                }

                Column {
                    Text("Priority", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Priority.entries.forEach { p ->
                            FilterChip(
                                selected = priority == p,
                                onClick = { priority = p },
                                label = { Text(p.label) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = estText,
                    onValueChange = { v ->
                        estText = v.filter { it.isDigit() }.take(4)
                        estText.toIntOrNull()?.let { estimatedMinutes = it }
                    },
                    label = { Text("Estimated Study Minutes") },
                    placeholder = { Text("90") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Chapter Deadline (optional)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = deadlineEpochDay?.let { EpochDayHelper.formatDate(it, "dd MMM yyyy") } ?: "Tap to set target date",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        if (deadlineEpochDay != null) {
                            IconButton(onClick = { deadlineEpochDay = null }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear deadline")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().isEmpty()) {
                        nameError = true
                    } else {
                        onSave(name, difficulty, priority, estimatedMinutes.coerceIn(15, 1200), deadlineEpochDay)
                    }
                },
                modifier = Modifier.testTag("save_chapter_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    if (showDatePicker) {
        DeadlineDatePickerDialog(
            initialEpochDay = deadlineEpochDay ?: (EpochDayHelper.todayEpochDay() + 21),
            onDateSelected = {
                deadlineEpochDay = it
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TopicEditorDialog(
    initial: TopicEntity?,
    onSave: (name: String, status: TopicStatus, difficulty: Difficulty, priority: Priority, estimatedMinutes: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var status by remember { mutableStateOf(TopicStatus.fromName(initial?.status ?: TopicStatus.NOT_STARTED.name)) }
    var difficulty by remember { mutableStateOf(Difficulty.fromName(initial?.difficulty ?: Difficulty.MEDIUM.name)) }
    var priority by remember { mutableStateOf(Priority.fromName(initial?.priority ?: Priority.MEDIUM.name)) }
    var estText by remember { mutableStateOf((initial?.estimatedMinutes ?: 30).toString()) }
    var nameError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Topic" else "Edit Topic") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (nameError && it.isNotBlank()) nameError = false
                    },
                    label = { Text("Topic Name *") },
                    placeholder = { Text("e.g., Completing the square") },
                    isError = nameError,
                    supportingText = { if (nameError) Text("Enter a topic name.") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("topic_name_input")
                )

                Column {
                    Text("Status", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TopicStatus.entries.forEach { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = { status = st },
                                label = { Text(st.label) }
                            )
                        }
                    }
                }

                Column {
                    Text("Difficulty", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Difficulty.entries.forEach { d ->
                            FilterChip(
                                selected = difficulty == d,
                                onClick = { difficulty = d },
                                label = { Text(d.label) }
                            )
                        }
                    }
                }

                Column {
                    Text("Priority", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Priority.entries.forEach { p ->
                            FilterChip(
                                selected = priority == p,
                                onClick = { priority = p },
                                label = { Text(p.label) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = estText,
                    onValueChange = { estText = it.filter { ch -> ch.isDigit() }.take(3) },
                    label = { Text("Estimated Minutes") },
                    placeholder = { Text("30") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().isEmpty()) {
                        nameError = true
                    } else {
                        onSave(name, status, difficulty, priority, (estText.toIntOrNull() ?: 30).coerceIn(5, 600))
                    }
                },
                modifier = Modifier.testTag("save_topic_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SyllabusImportDialog(
    subjectName: String,
    onBulkImport: (rawLines: String, difficulty: Difficulty, priority: Priority) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var lines by remember { mutableStateOf("") }
    var difficulty by remember { mutableStateOf(Difficulty.MEDIUM) }
    var priority by remember { mutableStateOf(Priority.MEDIUM) }
    var selectedFileName by remember { mutableStateOf<String?>(null) }
    var selectedFileType by remember { mutableStateOf<String?>(null) }

    fun queryDisplayName(uri: Uri): String {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            } ?: uri.lastPathSegment ?: "Selected file"
        } catch (_: Exception) {
            "Selected file"
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedFileName = queryDisplayName(uri)
            selectedFileType = "PDF Syllabus"
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedFileName = queryDisplayName(uri)
            selectedFileType = "Syllabus Image"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import Chapters • $subjectName") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pick PDF")
                    }
                    OutlinedButton(
                        onClick = {
                            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pick Image")
                    }
                }

                if (selectedFileName != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "$selectedFileType selected: $selectedFileName",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    text = "Automatic PDF/image text extraction is separated for a future module and is not active in V1. Enter chapter names below to import them reliably.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Enter one chapter per line for instant bulk import. PDF and image selection are ready as inputs, while automatic OCR extraction is intentionally not faked in V1.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = lines,
                    onValueChange = { lines = it },
                    label = { Text("Chapter Names (one per line)") },
                    placeholder = { Text("Real Numbers\nPolynomials\nLinear Equations") },
                    minLines = 4,
                    maxLines = 7,
                    modifier = Modifier.fillMaxWidth()
                )

                Column {
                    Text("Default Difficulty", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Difficulty.entries.forEach { d ->
                            FilterChip(selected = difficulty == d, onClick = { difficulty = d }, label = { Text(d.label) })
                        }
                    }
                }
                Column {
                    Text("Default Priority", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Priority.entries.forEach { p ->
                            FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.label) })
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onBulkImport(lines, difficulty, priority)
                    onDismiss()
                },
                enabled = lines.isNotBlank()
            ) { Text("Import Chapters") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
