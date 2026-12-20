package com.example.ui.home

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.CountdownUrgency
import com.example.domain.EpochDayHelper
import com.example.domain.PlanningEngine
import com.example.domain.RecommendedItem
import com.example.ui.SyllabuslyUiState
import com.example.ui.components.EmptyStateBlock
import com.example.ui.components.ProgressRing
import com.example.ui.components.RoundedProgressBar
import com.example.ui.components.StatusPill
import com.example.ui.components.SyllabuslyCard
import com.example.ui.theme.MonoFontFamily

@Composable
fun HomeScreen(
    state: SyllabuslyUiState,
    onOpenSettings: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenSyllabus: () -> Unit,
    onOpenPlanner: () -> Unit,
    onStartStudyFor: (RecommendedItem) -> Unit,
    onAddRecommendedToToday: (RecommendedItem) -> Unit,
    onOpenStudyTimer: () -> Unit,
) {
    val stats = state.dashboardStats
    val countdown = state.countdown
    val greeting = EpochDayHelper.greetingForHour()
    val firstName = state.profile.name.ifBlank { "Student" }.substringBefore(" ")

    val urgencyColor = when (countdown.urgency) {
        CountdownUrgency.OVERDUE -> MaterialTheme.colorScheme.error
        CountdownUrgency.TODAY, CountdownUrgency.URGENT -> MaterialTheme.colorScheme.tertiary
        CountdownUrgency.APPROACHING -> MaterialTheme.colorScheme.secondary
        CountdownUrgency.CALM -> MaterialTheme.colorScheme.primary
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // A. Welcome Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = EpochDayHelper.formatDate(state.todayEpochDay),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$greeting, $firstName",
                            style = MaterialTheme.typography.headlineMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Class ${state.profile.cbseClass} CBSE • ${state.profile.academicSession}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.testTag("home_theme_toggle")
                    ) {
                        Icon(
                            imageVector = if (state.profile.darkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Toggle theme"
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("home_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Open settings and profile"
                        )
                    }
                }
            }

            // B. Smart Deadline Countdown Hero Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, urgencyColor.copy(alpha = 0.5f)),
                    onClick = onOpenPlanner,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("deadline_countdown_card")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        urgencyColor.copy(alpha = 0.16f),
                                        MaterialTheme.colorScheme.surface
                                    )
                                )
                            )
                            .padding(18.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                StatusPill(
                                    text = "TARGET: ${EpochDayHelper.formatShortDate(countdown.deadlineEpochDay).uppercase()}",
                                    color = urgencyColor
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = countdown.headline,
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = countdown.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (countdown.daysRemaining >= 0) "${countdown.daysRemaining}" else "${-countdown.daysRemaining}",
                                    style = MaterialTheme.typography.displayMedium.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = urgencyColor
                                )
                                Text(
                                    text = if (countdown.daysRemaining < 0) "OVERDUE" else if (countdown.daysRemaining == 1L) "DAY" else "DAYS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = urgencyColor
                                )
                            }
                        }
                    }
                }
            }

            // C. Syllabus Overall Progress Card
            item {
                SyllabuslyCard(onClick = onOpenSyllabus, modifier = Modifier.testTag("home_progress_card")) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProgressRing(
                            progress = stats.overallCompletionFraction,
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 10.dp,
                            modifier = Modifier.size(92.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${stats.overallCompletionPercent}%",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Text(
                                    text = "DONE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(18.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Syllabus Progress", style = MaterialTheme.typography.titleMedium)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                MiniMetric("Subjects", "${stats.totalSubjects}")
                                MiniMetric("Chapters", "${stats.completedChapters}/${stats.totalChapters}")
                                MiniMetric("Topics", "${stats.completedTopics}/${stats.totalTopics}")
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${stats.remainingChapters} ch left",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${stats.remainingTopics} topics left",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // D. Today's Study + Streak Card
            item {
                SyllabuslyCard(onClick = onOpenStudyTimer, modifier = Modifier.testTag("home_today_study_card")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Today's Study", style = MaterialTheme.typography.titleMedium)
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.tertiaryContainer)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "${state.streaks.currentStreak}d streak",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = PlanningEngine.formatDuration(stats.todayStudySeconds),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = if (stats.remainingTodaySeconds > 0L)
                                "${PlanningEngine.formatDuration(stats.remainingTodaySeconds)} remaining of ${PlanningEngine.formatDuration(stats.dailyTargetSeconds)}"
                            else "Daily goal reached!",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (stats.remainingTodaySeconds == 0L) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    RoundedProgressBar(
                        progress = stats.todayTargetFraction,
                        color = if (stats.remainingTodaySeconds == 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                        height = 10.dp
                    )
                }
            }

            // E. Dynamic Progress Message Banner
            item {
                val msgColor = if (stats.isAheadOrOnTrack) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = msgColor.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, msgColor.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.TrendingUp,
                            contentDescription = null,
                            tint = msgColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stats.progressMessage,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // F. Color-Coded Subject Strip
            if (state.subjectProgress.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Your Subjects", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = onOpenSyllabus) {
                            Text("Manage")
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(state.subjectProgress, key = { it.subject.id }) { sp ->
                            val c = sp.accentColor
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, c.copy(alpha = 0.45f)),
                                onClick = onOpenSyllabus,
                                modifier = Modifier.width(148.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(c)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = sp.subject.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "${sp.completionPercent}%",
                                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                                        color = c
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    RoundedProgressBar(
                                        progress = sp.completionFraction,
                                        color = c,
                                        height = 6.dp
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "${sp.completedChapters}/${sp.totalChapters} ch",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // G. Today's Focus (Color-coded recommendations)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Today's Focus", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = onOpenPlanner) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Planner")
                    }
                }
            }

            if (state.plannerSummary.recommendedToday.isEmpty()) {
                item {
                    EmptyStateBlock(
                        icon = Icons.Rounded.MenuBook,
                        title = if (state.subjects.isEmpty()) "No syllabus added yet" else "All caught up!",
                        message = if (state.subjects.isEmpty())
                            "Add your CBSE subjects, chapters, and topics to receive smart daily focus recommendations."
                        else "Every pending chapter is complete. Great time to revise or practice mock papers.",
                        actionLabel = if (state.subjects.isEmpty()) "Open Syllabus" else "Start Revision Timer",
                        onAction = if (state.subjects.isEmpty()) onOpenSyllabus else onOpenStudyTimer
                    )
                }
            } else {
                items(state.plannerSummary.recommendedToday) { item ->
                    val accent = item.accentColor
                    Surface(
                        shape = RoundedCornerShape(18.dp),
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
                                    .height(48.dp)
                                    .clip(CircleShape)
                                    .background(accent)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.topicName ?: item.chapterName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.subjectName} • ${item.chapterName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.reason} • ${item.estimatedMinutes}m",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onAddRecommendedToToday(item) },
                                modifier = Modifier.testTag("focus_add_task_${item.chapterId}")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Add to today's planner")
                            }
                            FilledTonalIconButton(
                                onClick = { onStartStudyFor(item) },
                                modifier = Modifier.testTag("focus_start_timer_${item.chapterId}")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Start timer for this topic")
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun MiniMetric(label: String, value: String) {
    Column {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold
            )
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
