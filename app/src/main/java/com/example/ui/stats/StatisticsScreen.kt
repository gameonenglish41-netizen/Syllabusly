package com.example.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.EpochDayHelper
import com.example.domain.PlanningEngine
import com.example.ui.SyllabuslyUiState
import com.example.ui.components.EmptyStateBlock
import com.example.ui.components.RoundedProgressBar
import com.example.ui.components.StatusPill
import com.example.ui.components.SyllabuslyCard
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatisticsScreen(
    state: SyllabuslyUiState,
    onExportPdf: () -> Unit,
) {
    val stats = state.dashboardStats
    val streaks = state.streaks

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
                        Text("Statistics", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = "Calculated live from your real study logs",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = onExportPdf,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("stats_export_pdf_button")
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("PDF")
                    }
                }
            }

            // Study Time KPI Grid (2x2)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        KpiTile("Total Study", PlanningEngine.formatDuration(stats.totalStudySeconds), "All logged sessions", Modifier.weight(1f))
                        KpiTile("Today", PlanningEngine.formatDuration(stats.todayStudySeconds), "Target ${PlanningEngine.formatDuration(stats.dailyTargetSeconds)}", Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        KpiTile("This Week", PlanningEngine.formatDuration(stats.weeklyStudySeconds), "Last 7 days", Modifier.weight(1f))
                        KpiTile("This Month", PlanningEngine.formatDuration(stats.monthlyStudySeconds), "Last 30 days", Modifier.weight(1f))
                    }
                }
            }

            // Streaks & Consistency Card
            item {
                SyllabuslyCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        Spacer(Modifier.width(8.dp))
                        Text("Streaks & Consistency", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        StreakCol("Current", "${streaks.currentStreak}d")
                        StreakCol("Longest", "${streaks.longestStreak}d")
                        StreakCol("Active Days", "${streaks.totalActiveDays}")
                        StreakCol("Weekly", "${streaks.weeklyConsistencyPercent}%")
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (streaks.studiedToday) "Great work studying today! You're building steady momentum."
                        else "Every valid session (1+ min) counts as an active day — start anytime with zero guilt.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (streaks.achievements.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            streaks.achievements.forEach { badge ->
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.EmojiEvents,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = badge,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 7-Day Study Hours Bar Chart
            item {
                val weekly = state.weeklyChart
                val maxMinutes = (weekly.maxOfOrNull { it.totalMinutes } ?: 0).coerceAtLeast(60)
                val barPrimary = MaterialTheme.colorScheme.primary
                val barSecondary = MaterialTheme.colorScheme.secondary.copy(alpha = 0.72f)
                val trackColor = MaterialTheme.colorScheme.surfaceVariant

                SyllabuslyCard {
                    Text("Last 7 Days Study Time", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(14.dp))
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(148.dp)
                    ) {
                        val barCount = weekly.size.coerceAtLeast(1)
                        val slotW = size.width / barCount
                        val barW = slotW * 0.48f
                        weekly.forEachIndexed { idx, pt ->
                            val x = idx * slotW + (slotW - barW) / 2f
                            drawRoundRect(
                                color = trackColor,
                                topLeft = Offset(x, 0f),
                                size = Size(barW, size.height),
                                cornerRadius = CornerRadius(12f, 12f)
                            )
                            val h = (pt.totalMinutes.toFloat() / maxMinutes.toFloat()).coerceIn(0f, 1f) * size.height
                            if (h > 4f) {
                                drawRoundRect(
                                    color = if (pt.isToday) barPrimary else barSecondary,
                                    topLeft = Offset(x, size.height - h),
                                    size = Size(barW, h),
                                    cornerRadius = CornerRadius(12f, 12f)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        weekly.forEach { pt ->
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = if (pt.totalMinutes > 0) "${pt.totalMinutes}m" else "—",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = if (pt.isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = pt.label.take(3),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (pt.isToday) FontWeight.Bold else FontWeight.Normal,
                                    color = if (pt.isToday) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Subject-wise Study Time Donut Chart (uses custom subject accent colors!)
            item {
                val timeStats = state.subjectTimeStats
                val totalLogged = timeStats.sumOf { it.totalSeconds }
                if (timeStats.isEmpty() || totalLogged == 0L) {
                    EmptyStateBlock(
                        icon = Icons.Rounded.BarChart,
                        title = "No subject study time yet",
                        message = "Log study sessions tagged to your color-coded subjects to see your study time breakdown chart."
                    )
                } else {
                    val trackColor = MaterialTheme.colorScheme.surfaceVariant
                    SyllabuslyCard {
                        Text("Subject-wise Study Time", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.size(132.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val strokeW = 24.dp.toPx()
                                    val inset = strokeW / 2f
                                    val arcSize = Size(size.width - strokeW, size.height - strokeW)
                                    val tl = Offset(inset, inset)
                                    drawArc(
                                        color = trackColor,
                                        startAngle = 0f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        topLeft = tl,
                                        size = arcSize,
                                        style = Stroke(strokeW)
                                    )
                                    var startAngle = -90f
                                    timeStats.filter { it.totalSeconds > 0L }.forEach { st ->
                                        val sweep = st.shareFraction * 360f
                                        if (sweep > 1f) {
                                            drawArc(
                                                color = st.accentColor,
                                                startAngle = startAngle,
                                                sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                                                useCenter = false,
                                                topLeft = tl,
                                                size = arcSize,
                                                style = Stroke(strokeW, cap = StrokeCap.Butt)
                                            )
                                            startAngle += sweep
                                        }
                                    }
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = PlanningEngine.formatDuration(totalLogged),
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    Text("TOTAL", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Spacer(Modifier.width(18.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                timeStats.filter { it.totalSeconds > 0L }.forEach { st ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(st.accentColor)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = st.subjectName,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = PlanningEngine.formatDuration(st.totalSeconds),
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                            color = st.accentColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Subject-wise Syllabus Completion Bars (color-coded!)
            if (state.subjectProgress.isNotEmpty()) {
                item {
                    SyllabuslyCard {
                        Text("Subject-wise Syllabus Completion", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            state.subjectProgress.forEach { sp ->
                                val c = sp.accentColor
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(c)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(sp.subject.name, style = MaterialTheme.typography.titleSmall)
                                        }
                                        Text(
                                            text = "${sp.completionPercent}% (${sp.completedTopics}/${sp.totalTopics})",
                                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                            color = c
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    RoundedProgressBar(progress = sp.completionFraction, color = c, height = 8.dp)
                                }
                            }
                        }
                    }
                }
            }

            // Chapter & Topic Completion Summary
            item {
                SyllabuslyCard {
                    Text("Chapter & Topic Completion", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        StreakCol("Chapters", "${stats.completedChapters}/${stats.totalChapters}")
                        StreakCol("Topics", "${stats.completedTopics}/${stats.totalTopics}")
                        StreakCol("In Progress", "${stats.inProgressTopics}")
                        StreakCol("Overall", "${stats.overallCompletionPercent}%")
                    }
                }
            }

            // Daily History Summary
            val dailyHistory = state.sessions.groupBy { it.dateEpochDay }
                .entries
                .sortedByDescending { it.key }
                .take(10)
            if (dailyHistory.isNotEmpty()) {
                item {
                    SyllabuslyCard {
                        Text("Daily Study History", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(10.dp))
                        dailyHistory.forEach { (day, sessions) ->
                            val totalSec = sessions.sumOf { it.durationSeconds }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = if (day == state.todayEpochDay) "Today • ${EpochDayHelper.formatShortDate(day)}"
                                        else EpochDayHelper.formatDate(day, "EEE, dd MMM"),
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "${sessions.size} session${if (sessions.size == 1) "" else "s"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(
                                    text = PlanningEngine.formatDuration(totalSec),
                                    color = if (totalSec >= stats.dailyTargetSeconds) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.secondary
                                )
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
private fun KpiTile(label: String, value: String, sub: String, modifier: Modifier = Modifier) {
    SyllabuslyCard(modifier = modifier, contentPadding = 14.dp) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
        )
        Spacer(Modifier.height(2.dp))
        Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun StreakCol(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
