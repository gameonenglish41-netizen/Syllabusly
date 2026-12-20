package com.example.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.EpochDayHelper
import com.example.domain.PlanningEngine
import com.example.ui.components.DeadlineDatePickerDialog
import com.example.ui.components.SyllabuslyCard
import com.example.ui.components.TimeOfDayPickerDialog
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    onComplete: (
        name: String,
        cbseClass: Int,
        academicSession: String,
        schoolName: String,
        dailyTargetMinutes: Int,
        reminderHour: Int,
        reminderMinute: Int,
        deadlineEpochDay: Long,
        addStarterSubjects: Boolean,
    ) -> Unit,
) {
    var step by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var nameError by remember { mutableStateOf(false) }
    var cbseClass by remember { mutableIntStateOf(10) }
    var academicSession by remember { mutableStateOf(EpochDayHelper.defaultAcademicSession()) }
    var schoolName by remember { mutableStateOf("") }
    var dailyTargetMinutes by remember { mutableIntStateOf(120) }
    var reminderHour by remember { mutableIntStateOf(17) }
    var reminderMinute by remember { mutableIntStateOf(0) }
    var deadlineEpochDay by remember { mutableLongStateOf(EpochDayHelper.todayEpochDay() + 60) }
    var addStarterSubjects by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        onComplete(
            name,
            cbseClass,
            academicSession,
            schoolName,
            dailyTargetMinutes,
            reminderHour,
            reminderMinute,
            deadlineEpochDay,
            addStarterSubjects
        )
    }

    if (step == 1) {
        BackHandler { step = 0 }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            // Hero image card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
                    .clip(RoundedCornerShape(24.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_onboarding_hero),
                    contentDescription = "Syllabusly academic dashboard preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.05f),
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.85f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp)
                ) {
                    Text(
                        text = "Syllabusly",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Your syllabus. Your deadlines. Your progress.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Step indicator
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                repeat(2) { idx ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(
                                if (idx <= step) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            AnimatedContent(targetState = step, label = "onboardingStep") { currentStep ->
                if (currentStep == 0) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(
                            text = "Tell us about you",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "Personalize Syllabusly for your CBSE class and academic year. You can edit this anytime in Settings.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = name,
                            onValueChange = {
                                name = it
                                if (nameError && it.isNotBlank()) nameError = false
                            },
                            label = { Text("Student Name *") },
                            placeholder = { Text("e.g., Aarav Sharma") },
                            isError = nameError,
                            supportingText = {
                                if (nameError) Text("Please enter your name to continue.")
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_name_input")
                        )

                        Column {
                            Text(
                                text = "CBSE Class",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Spacer(Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                (6..12).forEach { cls ->
                                    FilterChip(
                                        selected = cbseClass == cls,
                                        onClick = { cbseClass = cls },
                                        label = { Text("Class $cls") },
                                        modifier = Modifier.testTag("class_chip_$cls")
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = academicSession,
                            onValueChange = { academicSession = it },
                            label = { Text("Academic Session") },
                            placeholder = { Text("e.g., 2026–27") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = schoolName,
                            onValueChange = { schoolName = it },
                            label = { Text("School Name (optional)") },
                            leadingIcon = { Icon(Icons.Rounded.School, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(Modifier.height(6.dp))
                        Button(
                            onClick = {
                                if (name.trim().isEmpty()) {
                                    nameError = true
                                } else {
                                    step = 1
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("onboarding_next_button"),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text("Continue")
                            Spacer(Modifier.width(8.dp))
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { step = 0 }) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                            }
                            Text(
                                text = "Set your study goals",
                                style = MaterialTheme.typography.headlineSmall
                            )
                        }

                        SyllabuslyCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Daily Study Target",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = PlanningEngine.formatMinutes(dailyTargetMinutes),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Slider(
                                value = dailyTargetMinutes.toFloat(),
                                onValueChange = { dailyTargetMinutes = ((it / 15f).toInt() * 15).coerceIn(30, 480) },
                                valueRange = 30f..480f
                            )
                            Text(
                                text = "Aim for a sustainable daily rhythm you can keep all week.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        SyllabuslyCard(onClick = { showDatePicker = true }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.CalendarMonth,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Syllabus Completion Deadline", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = EpochDayHelper.formatDate(deadlineEpochDay),
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                                Text(
                                    text = PlanningEngine.formatCountdownBadge(deadlineEpochDay - EpochDayHelper.todayEpochDay()),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        SyllabuslyCard(onClick = { showTimePicker = true }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Preferred Study Reminder Time", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = EpochDayHelper.formatTimeOfDay(reminderHour, reminderMinute),
                                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily)
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { addStarterSubjects = !addStarterSubjects }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = addStarterSubjects,
                                    onCheckedChange = { addStarterSubjects = it }
                                )
                                Column {
                                    Text(
                                        text = "Add blank starter subjects for Class $cbseClass",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "Optional — creates color-coded subjects with zero fake progress.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(18.dp)
                                    .padding(top = 2.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Notifications help you remember daily study goals and upcoming deadline countdowns. You can customize or mute every category anytime.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onComplete(
                                        name, cbseClass, academicSession, schoolName,
                                        dailyTargetMinutes, reminderHour, reminderMinute,
                                        deadlineEpochDay, addStarterSubjects
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("onboarding_finish_button"),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Start Studying")
                        }
                        OutlinedButton(
                            onClick = { step = 0 },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Edit Name or Class")
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showDatePicker) {
        DeadlineDatePickerDialog(
            initialEpochDay = deadlineEpochDay,
            onDateSelected = {
                deadlineEpochDay = it
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }

    if (showTimePicker) {
        TimeOfDayPickerDialog(
            initialHour = reminderHour,
            initialMinute = reminderMinute,
            onTimeSelected = { h, m ->
                reminderHour = h
                reminderMinute = m
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false }
        )
    }
}
