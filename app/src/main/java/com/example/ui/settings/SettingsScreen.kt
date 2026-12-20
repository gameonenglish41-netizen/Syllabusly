package com.example.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.db.NotificationPreferenceEntity
import com.example.data.db.UserProfileEntity
import com.example.domain.EpochDayHelper
import com.example.domain.PlanningEngine
import com.example.notifications.ReminderScheduler
import com.example.ui.SyllabuslyUiState
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.DeadlineDatePickerDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.SyllabuslyCard
import com.example.ui.components.TimeOfDayPickerDialog
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: SyllabuslyUiState,
    onBack: () -> Unit,
    onToggleTheme: (Boolean) -> Unit,
    onUpdateProfile: ((UserProfileEntity) -> UserProfileEntity) -> Unit,
    onUpdateNotifPrefs: ((NotificationPreferenceEntity) -> NotificationPreferenceEntity) -> Unit,
    onSendTestNotification: () -> Unit,
    onExportPdf: () -> Unit,
    onExportJsonBackup: () -> Unit,
    onRestoreJsonBackup: () -> Unit,
    onClearAllData: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var permissionGranted by remember { mutableStateOf(ReminderScheduler.hasNotificationPermission(context)) }
    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
        onUpdateNotifPrefs { it.copy(permissionPrompted = true) }
    }

    var showProfileDialog by remember { mutableStateOf(false) }
    var showDeadlinePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showClearDoubleConfirm by remember { mutableStateOf(false) }

    val profile = state.profile
    val np = state.notificationPrefs
    val selectedCountdownDays = remember(np.countdownDaysCsv) {
        np.countdownDaysCsv.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Text("Settings & Profile", style = MaterialTheme.typography.headlineMedium)
                }
            }

            // Profile Card
            item {
                SyllabuslyCard(onClick = { showProfileDialog = true }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.name.ifBlank { "Student" },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Class ${profile.cbseClass} CBSE • ${profile.academicSession}" +
                                    if (profile.schoolName.isNotBlank()) " • ${profile.schoolName}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { showProfileDialog = true }) {
                            Text("Edit")
                        }
                    }
                }
            }

            // Appearance & Study Goals
            item {
                SyllabuslyCard {
                    Text("Appearance & Goals", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Dark Theme", style = MaterialTheme.typography.titleSmall)
                            Text("Default high-focus obsidian mode", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = profile.darkTheme,
                            onCheckedChange = onToggleTheme,
                            modifier = Modifier.testTag("settings_dark_theme_switch")
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Daily Study Target", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = PlanningEngine.formatMinutes(profile.dailyTargetMinutes),
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = profile.dailyTargetMinutes.toFloat(),
                        onValueChange = { v ->
                            val rounded = ((v / 15f).toInt() * 15).coerceIn(30, 480)
                            onUpdateProfile { it.copy(dailyTargetMinutes = rounded) }
                        },
                        valueRange = 30f..480f
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showDeadlinePicker = true }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Syllabus Deadline", style = MaterialTheme.typography.titleSmall)
                            Text(EpochDayHelper.formatDate(profile.syllabusDeadlineEpochDay), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusPill(
                            text = PlanningEngine.formatCountdownBadge(profile.syllabusDeadlineEpochDay - state.todayEpochDay),
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showTimePicker = true }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Preferred Reminder Time", style = MaterialTheme.typography.titleSmall)
                            Text(
                                EpochDayHelper.formatTimeOfDay(profile.reminderHour, profile.reminderMinute),
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Notification & Reminder Center
            item {
                SyllabuslyCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Notifications & Reminders", style = MaterialTheme.typography.titleMedium)
                        }
                        StatusPill(
                            text = if (permissionGranted) "Granted" else "Permission Needed",
                            color = if (permissionGranted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
                        )
                    }

                    if (!permissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Enable Android Notification Permission")
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    ToggleRow("Daily Study Reminder", "At your preferred study time", np.dailyStudyEnabled) { checked ->
                        onUpdateNotifPrefs { it.copy(dailyStudyEnabled = checked) }
                    }
                    ToggleRow("Deadline Countdown Alerts", "Alerts as your target date nears", np.deadlineCountdownEnabled) { checked ->
                        onUpdateNotifPrefs { it.copy(deadlineCountdownEnabled = checked) }
                    }

                    if (np.deadlineCountdownEnabled) {
                        Text(
                            text = "Countdown alert days before deadline",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(7, 5, 3, 2, 1, 0).forEach { day ->
                                val selected = day in selectedCountdownDays
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        val next = if (selected) selectedCountdownDays - day else selectedCountdownDays + day
                                        onUpdateNotifPrefs {
                                            it.copy(countdownDaysCsv = next.sortedDescending().joinToString(","))
                                        }
                                    },
                                    label = { Text(if (day == 0) "Due day" else "${day}d") }
                                )
                            }
                        }
                    }

                    ToggleRow("Missed Daily Target", "Evening check-in if target isn't met", np.missedTargetEnabled) { checked ->
                        onUpdateNotifPrefs { it.copy(missedTargetEnabled = checked) }
                    }
                    ToggleRow("Study Session Reminder", "Prompt to continue planned chapters", np.sessionReminderEnabled) { checked ->
                        onUpdateNotifPrefs { it.copy(sessionReminderEnabled = checked) }
                    }
                    ToggleRow("Study Streak Reminder", "Protect your active study streak", np.streakReminderEnabled) { checked ->
                        onUpdateNotifPrefs { it.copy(streakReminderEnabled = checked) }
                    }
                    ToggleRow("Chapter Completion", "Celebrate finishing a chapter", np.completionEnabled) { checked ->
                        onUpdateNotifPrefs { it.copy(completionEnabled = checked) }
                    }
                    ToggleRow("Weekly Progress Summary", "Sunday summary of hours & chapters", np.weeklySummaryEnabled) { checked ->
                        onUpdateNotifPrefs { it.copy(weeklySummaryEnabled = checked) }
                    }

                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onSendTestNotification,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_test_notification_button")
                    ) {
                        Text("Send Test Notification")
                    }
                }
            }

            // Data Export, PDF Summary, Backup & Restore
            item {
                SyllabuslyCard {
                    Text("Export, Backup & Restore", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))

                    Button(
                        onClick = onExportPdf,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_export_pdf_button")
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export Study Summary (PDF)")
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Generates a formatted A4 PDF with completion stats, color-coded subject progress, upcoming deadlines, smart study plan, and scheduled tasks.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = onExportJsonBackup,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_export_json_button")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Backup JSON")
                        }
                        OutlinedButton(
                            onClick = onRestoreJsonBackup,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_restore_json_button")
                        ) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Restore JSON")
                        }
                    }
                }
            }

            // Honest V1 Platform Notes
            item {
                SyllabuslyCard {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("About Syllabusly V1.1", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "• 100% local Room database storage — no accounts, ads, or API keys.\n• PDF/image OCR chapter extraction is separated for a future module; manual bulk entry is fully supported.\n• Local reminders use battery-friendly Android AlarmManager channels (exact-to-the-second alarms may shift slightly under OS Doze mode).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Danger Zone
            item {
                OutlinedButton(
                    onClick = { showClearConfirm = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_clear_data_button")
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Clear All Application Data")
                }
            }

            item { Spacer(Modifier.height(20.dp)) }
        }
    }

    if (showProfileDialog) {
        EditProfileDialog(
            profile = profile,
            onSave = { name, cls, session, school ->
                onUpdateProfile {
                    it.copy(
                        name = name.trim(),
                        cbseClass = cls,
                        academicSession = session.trim(),
                        schoolName = school.trim()
                    )
                }
                showProfileDialog = false
            },
            onDismiss = { showProfileDialog = false }
        )
    }

    if (showDeadlinePicker) {
        DeadlineDatePickerDialog(
            initialEpochDay = profile.syllabusDeadlineEpochDay,
            onDateSelected = { newDay ->
                onUpdateProfile { it.copy(syllabusDeadlineEpochDay = newDay) }
                showDeadlinePicker = false
            },
            onDismiss = { showDeadlinePicker = false }
        )
    }

    if (showTimePicker) {
        TimeOfDayPickerDialog(
            initialHour = profile.reminderHour,
            initialMinute = profile.reminderMinute,
            onTimeSelected = { h, m ->
                onUpdateProfile { it.copy(reminderHour = h, reminderMinute = m) }
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false }
        )
    }

    if (showClearConfirm) {
        ConfirmDialog(
            title = "Clear all Syllabusly data?",
            message = "This will remove your profile, subjects, chapters, topics, tasks, and study history. Consider saving a JSON backup first.",
            confirmLabel = "Continue",
            onConfirm = {
                showClearConfirm = false
                showClearDoubleConfirm = true
            },
            onDismiss = { showClearConfirm = false }
        )
    }

    if (showClearDoubleConfirm) {
        ConfirmDialog(
            title = "Are you absolutely sure?",
            message = "All local data will be permanently wiped and the app will return to onboarding.",
            confirmLabel = "Clear Everything",
            onConfirm = {
                showClearDoubleConfirm = false
                onClearAllData()
            },
            onDismiss = { showClearDoubleConfirm = false }
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditProfileDialog(
    profile: UserProfileEntity,
    onSave: (name: String, cbseClass: Int, session: String, school: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(profile.name) }
    var cbseClass by remember { mutableIntStateOf(profile.cbseClass) }
    var session by remember { mutableStateOf(profile.academicSession) }
    var school by remember { mutableStateOf(profile.schoolName) }
    var error by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (error && it.isNotBlank()) error = false
                    },
                    label = { Text("Name *") },
                    isError = error,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Column {
                    Text("CBSE Class", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (6..12).forEach { cls ->
                            FilterChip(selected = cbseClass == cls, onClick = { cbseClass = cls }, label = { Text("$cls") })
                        }
                    }
                }
                OutlinedTextField(
                    value = session,
                    onValueChange = { session = it },
                    label = { Text("Academic Session") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = school,
                    onValueChange = { school = it },
                    label = { Text("School Name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.trim().isEmpty()) error = true
                else onSave(name, cbseClass, session, school)
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
