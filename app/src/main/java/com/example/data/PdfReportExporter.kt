package com.example.data

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.db.DailyTaskEntity
import com.example.data.db.UserProfileEntity
import com.example.domain.CountdownInfo
import com.example.domain.DashboardStats
import com.example.domain.DeadlineItem
import com.example.domain.EpochDayHelper
import com.example.domain.PlannerSummary
import com.example.domain.PlanningEngine
import com.example.domain.StreakStats
import com.example.domain.SubjectProgress
import java.io.OutputStream

data class PdfReportData(
    val profile: UserProfileEntity,
    val stats: DashboardStats,
    val countdown: CountdownInfo,
    val streaks: StreakStats,
    val subjectProgress: List<SubjectProgress>,
    val plannerSummary: PlannerSummary,
    val deadlines: List<DeadlineItem>,
    val upcomingTasks: List<DailyTaskEntity>,
    val generatedEpochDay: Long,
)

/**
 * Generates a cleanly formatted multi-page PDF summary report using Android's native
 * [PdfDocument] API (zero external libraries or storage permissions required).
 */
object PdfReportExporter {
    private const val PAGE_WIDTH = 595 // A4 width in points
    private const val PAGE_HEIGHT = 842 // A4 height in points
    private const val MARGIN = 36f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2

    private val colorBrand = Color.parseColor("#059669")
    private val colorBrandDark = Color.parseColor("#0F172A")
    private val colorTextPrimary = Color.parseColor("#0F172A")
    private val colorTextSecondary = Color.parseColor("#475569")
    private val colorCardBg = Color.parseColor("#F8FAFC")
    private val colorBorder = Color.parseColor("#CBD5E1")
    private val colorTrack = Color.parseColor("#E2E8F0")
    private val colorAmber = Color.parseColor("#D97706")
    private val colorRose = Color.parseColor("#E11D48")

    fun writePdf(data: PdfReportData, outputStream: OutputStream) {
        val document = PdfDocument()

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas
        var y = 0f

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        fun newPage() {
            drawFooter(canvas, paint, pageNumber, data.profile.name)
            document.finishPage(page)
            pageNumber++
            page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page.canvas
            y = MARGIN + 8f
        }

        fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > PAGE_HEIGHT - 56f) {
                newPage()
            }
        }

        // --- Header Banner ---
        paint.color = colorBrandDark
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 118f, paint)
        paint.color = colorBrand
        canvas.drawRect(0f, 114f, PAGE_WIDTH.toFloat(), 118f, paint)

        paint.color = Color.parseColor("#34D399")
        paint.textSize = 11f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("SYLLABUSLY  •  STUDY SUMMARY REPORT", MARGIN, 38f, paint)

        paint.color = Color.WHITE
        paint.textSize = 24f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val displayName = data.profile.name.ifBlank { "CBSE Student" }
        canvas.drawText(displayName, MARGIN, 70f, paint)

        paint.color = Color.parseColor("#CBD5E1")
        paint.textSize = 11f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        val schoolPart = if (data.profile.schoolName.isNotBlank()) "  •  ${data.profile.schoolName}" else ""
        canvas.drawText(
            "Class ${data.profile.cbseClass} CBSE  •  Session ${data.profile.academicSession}$schoolPart",
            MARGIN, 92f, paint
        )

        val dateText = "Generated ${EpochDayHelper.formatDate(data.generatedEpochDay, "dd MMM yyyy")}"
        val dateWidth = paint.measureText(dateText)
        canvas.drawText(dateText, PAGE_WIDTH - MARGIN - dateWidth, 38f, paint)

        y = 140f

        // --- Overall Completion & Stats Cards (2 rows of 3) ---
        drawSectionTitle(canvas, paint, "1. Completion Statistics & Study Consistency", y)
        y += 22f

        val cardGap = 10f
        val cardW = (CONTENT_WIDTH - cardGap * 2) / 3f
        val cardH = 58f
        val kpis = listOf(
            Triple("Overall Progress", "${data.stats.overallCompletionPercent}%", "${data.stats.completedTopics}/${data.stats.totalTopics} topics"),
            Triple("Chapters", "${data.stats.completedChapters}/${data.stats.totalChapters}", "${data.stats.remainingChapters} remaining"),
            Triple("Deadline", PlanningEngine.formatCountdownBadge(data.countdown.daysRemaining), EpochDayHelper.formatShortDate(data.countdown.deadlineEpochDay)),
            Triple("Total Study Time", PlanningEngine.formatDuration(data.stats.totalStudySeconds), "${PlanningEngine.formatDuration(data.stats.weeklyStudySeconds)} this week"),
            Triple("Today vs Target", PlanningEngine.formatDuration(data.stats.todayStudySeconds), "Goal: ${PlanningEngine.formatDuration(data.stats.dailyTargetSeconds)}"),
            Triple("Current Streak", "${data.streaks.currentStreak} day${if (data.streaks.currentStreak == 1) "" else "s"}", "Best: ${data.streaks.longestStreak}d • ${data.streaks.weeklyConsistencyPercent}% wk")
        )

        for (row in 0..1) {
            for (col in 0..2) {
                val idx = row * 3 + col
                val (label, value, sub) = kpis[idx]
                val left = MARGIN + col * (cardW + cardGap)
                val top = y + row * (cardH + cardGap)
                drawStatBox(canvas, paint, RectF(left, top, left + cardW, top + cardH), label, value, sub, if (idx == 0) colorBrand else colorTextPrimary)
            }
        }
        y += cardH * 2 + cardGap + 18f

        // --- Progress Note Banner ---
        ensureSpace(44f)
        paint.color = Color.parseColor("#ECFDF5")
        canvas.drawRoundRect(RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 36f), 8f, 8f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f
        paint.color = Color.parseColor("#A7F3D0")
        canvas.drawRoundRect(RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 36f), 8f, 8f, paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#065F46")
        paint.textSize = 10f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(truncate(data.stats.progressMessage, 82), MARGIN + 12f, y + 22f, paint)
        y += 54f

        // --- Subject-wise Progress ---
        ensureSpace(64f)
        drawSectionTitle(canvas, paint, "2. Color-Coded Subject Progress", y)
        y += 22f

        if (data.subjectProgress.isEmpty()) {
            drawMutedLine(canvas, paint, "No subjects added yet. Add subjects in Syllabus to see detailed breakdowns.", y)
            y += 26f
        } else {
            data.subjectProgress.forEach { sp ->
                ensureSpace(48f)
                val subjectColor = safeColorInt(sp.subject.colorHex)
                val rect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 40f)
                paint.color = colorCardBg
                canvas.drawRoundRect(rect, 7f, 7f, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 0.8f
                paint.color = colorBorder
                canvas.drawRoundRect(rect, 7f, 7f, paint)
                paint.style = Paint.Style.FILL

                // Accent left bar
                paint.color = subjectColor
                canvas.drawRoundRect(RectF(MARGIN, y, MARGIN + 6f, y + 40f), 4f, 4f, paint)

                // Title
                paint.color = colorTextPrimary
                paint.textSize = 11.5f
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                canvas.drawText(truncate(sp.subject.name, 34), MARGIN + 16f, y + 17f, paint)

                // Subtitle stats
                paint.color = colorTextSecondary
                paint.textSize = 9f
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                val dlPart = sp.subject.deadlineEpochDay?.let { " • Due ${EpochDayHelper.formatShortDate(it)}" } ?: ""
                canvas.drawText(
                    "${sp.completedChapters}/${sp.totalChapters} chapters • ${sp.completedTopics}/${sp.totalTopics} topics • ${PlanningEngine.formatDuration(sp.studySecondsTotal)} studied$dlPart",
                    MARGIN + 16f, y + 31f, paint
                )

                // Right percent + progress bar
                val barRight = PAGE_WIDTH - MARGIN - 14f
                val barLeft = barRight - 110f
                val barTop = y + 21f
                paint.color = colorTextPrimary
                paint.textSize = 10.5f
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                val pctStr = "${sp.completionPercent}%"
                canvas.drawText(pctStr, barRight - paint.measureText(pctStr), y + 15f, paint)

                paint.color = colorTrack
                canvas.drawRoundRect(RectF(barLeft, barTop, barRight, barTop + 8f), 4f, 4f, paint)
                paint.color = subjectColor
                val filledW = (barRight - barLeft) * sp.completionFraction.coerceIn(0f, 1f)
                if (filledW > 2f) {
                    canvas.drawRoundRect(RectF(barLeft, barTop, barLeft + filledW, barTop + 8f), 4f, 4f, paint)
                }

                y += 48f
            }
            y += 8f
        }

        // --- Upcoming Deadlines ---
        ensureSpace(64f)
        drawSectionTitle(canvas, paint, "3. Upcoming Deadlines", y)
        y += 22f

        if (data.deadlines.isEmpty()) {
            drawMutedLine(canvas, paint, "No deadlines configured.", y)
            y += 24f
        } else {
            data.deadlines.take(15).forEach { dl ->
                ensureSpace(26f)
                val dotColor = safeColorInt(dl.colorHex)
                paint.color = dotColor
                canvas.drawCircle(MARGIN + 6f, y + 8f, 4f, paint)

                paint.color = colorTextPrimary
                paint.textSize = 10.5f
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                canvas.drawText(truncate(dl.title, 36), MARGIN + 18f, y + 11f, paint)

                paint.color = colorTextSecondary
                paint.textSize = 9.5f
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                canvas.drawText("${dl.type.label} • ${EpochDayHelper.formatDate(dl.deadlineEpochDay, "dd MMM yyyy")}", MARGIN + 220f, y + 11f, paint)

                val badgeColor = when {
                    dl.daysRemaining < 0 -> colorRose
                    dl.daysRemaining <= 3 -> colorAmber
                    else -> colorBrand
                }
                paint.color = badgeColor
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                val badge = PlanningEngine.formatCountdownBadge(dl.daysRemaining)
                canvas.drawText(badge, PAGE_WIDTH - MARGIN - paint.measureText(badge), y + 11f, paint)

                paint.color = colorBorder
                paint.strokeWidth = 0.5f
                canvas.drawLine(MARGIN, y + 19f, PAGE_WIDTH - MARGIN, y + 19f, paint)
                y += 24f
            }
            y += 10f
        }

        // --- Smart Study Plan & Daily Recommendations ---
        ensureSpace(70f)
        drawSectionTitle(canvas, paint, "4. Smart Study Plan & Recommended Focus", y)
        y += 22f

        val paceText = "Required Pace: ${String.format("%.1f", data.plannerSummary.chaptersPerDayRequired)} ch/day  •  Est. Remaining: ${PlanningEngine.formatHoursDecimal(data.plannerSummary.estimatedRemainingHours)}  •  Status: ${data.plannerSummary.headline}"
        paint.color = colorTextPrimary
        paint.textSize = 9.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(truncate(paceText, 95), MARGIN, y + 10f, paint)
        y += 20f

        data.plannerSummary.insights.forEach { insight ->
            ensureSpace(20f)
            paint.color = colorTextSecondary
            paint.textSize = 9.5f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            canvas.drawText("• ${truncate(insight, 92)}", MARGIN + 6f, y + 9f, paint)
            y += 16f
        }

        if (data.plannerSummary.recommendedToday.isNotEmpty()) {
            y += 8f
            paint.color = colorTextPrimary
            paint.textSize = 10f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText("Recommended Today", MARGIN, y + 10f, paint)
            y += 18f

            data.plannerSummary.recommendedToday.forEach { rec ->
                ensureSpace(26f)
                paint.color = safeColorInt(rec.subjectColorHex)
                canvas.drawRect(MARGIN, y + 2f, MARGIN + 4f, y + 18f, paint)

                paint.color = colorTextPrimary
                paint.textSize = 10f
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                val title = rec.topicName?.let { "${rec.subjectName}: $it" } ?: "${rec.subjectName}: ${rec.chapterName}"
                canvas.drawText(truncate(title, 54), MARGIN + 12f, y + 13f, paint)

                paint.color = colorTextSecondary
                paint.textSize = 9f
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                val meta = "${rec.priority.label} • ${rec.difficulty.label} • ${rec.estimatedMinutes}m"
                canvas.drawText(meta, PAGE_WIDTH - MARGIN - paint.measureText(meta), y + 13f, paint)
                y += 22f
            }
        }

        // --- Upcoming Planner Tasks ---
        val pendingTasks = data.upcomingTasks.filter { !it.isCompleted }.take(15)
        if (pendingTasks.isNotEmpty()) {
            y += 12f
            ensureSpace(50f)
            drawSectionTitle(canvas, paint, "5. Upcoming Scheduled Tasks", y)
            y += 22f

            pendingTasks.forEach { task ->
                ensureSpace(22f)
                paint.color = colorBorder
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1f
                canvas.drawRect(MARGIN + 2f, y + 2f, MARGIN + 12f, y + 12f, paint)
                paint.style = Paint.Style.FILL

                paint.color = colorTextPrimary
                paint.textSize = 10f
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                canvas.drawText(truncate(task.title, 58), MARGIN + 20f, y + 11f, paint)

                paint.color = colorTextSecondary
                paint.textSize = 9f
                val d = "${EpochDayHelper.formatShortDate(task.dateEpochDay)} • ${task.estimatedMinutes}m"
                canvas.drawText(d, PAGE_WIDTH - MARGIN - paint.measureText(d), y + 11f, paint)
                y += 19f
            }
        }

        drawFooter(canvas, paint, pageNumber, data.profile.name)
        document.finishPage(page)

        try {
            document.writeTo(outputStream)
        } finally {
            document.close()
        }
    }

    private fun drawSectionTitle(canvas: Canvas, paint: Paint, text: String, y: Float) {
        paint.color = colorBrandDark
        paint.textSize = 13f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(text, MARGIN, y + 12f, paint)
        paint.color = colorBrand
        canvas.drawRect(MARGIN, y + 16f, MARGIN + 48f, y + 18f, paint)
    }

    private fun drawStatBox(
        canvas: Canvas,
        paint: Paint,
        rect: RectF,
        label: String,
        value: String,
        subtitle: String,
        valueColor: Int,
    ) {
        paint.color = colorCardBg
        canvas.drawRoundRect(rect, 8f, 8f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.8f
        paint.color = colorBorder
        canvas.drawRoundRect(rect, 8f, 8f, paint)
        paint.style = Paint.Style.FILL

        paint.color = colorTextSecondary
        paint.textSize = 8.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText(label.uppercase(), rect.left + 10f, rect.top + 16f, paint)

        paint.color = valueColor
        paint.textSize = 15f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(truncate(value, 16), rect.left + 10f, rect.top + 36f, paint)

        paint.color = colorTextSecondary
        paint.textSize = 8.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText(truncate(subtitle, 24), rect.left + 10f, rect.top + 50f, paint)
    }

    private fun drawMutedLine(canvas: Canvas, paint: Paint, text: String, y: Float) {
        paint.color = colorTextSecondary
        paint.textSize = 10f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
        canvas.drawText(text, MARGIN, y + 12f, paint)
    }

    private fun drawFooter(canvas: Canvas, paint: Paint, pageNum: Int, studentName: String) {
        val footerY = PAGE_HEIGHT - 24f
        paint.color = colorBorder
        paint.strokeWidth = 0.6f
        canvas.drawLine(MARGIN, footerY - 12f, PAGE_WIDTH - MARGIN, footerY - 12f, paint)
        paint.color = colorTextSecondary
        paint.textSize = 8.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        val label = if (studentName.isNotBlank()) "Syllabusly • $studentName" else "Syllabusly Study Report"
        canvas.drawText(label, MARGIN, footerY, paint)
        val pageLabel = "Page $pageNum"
        canvas.drawText(pageLabel, PAGE_WIDTH - MARGIN - paint.measureText(pageLabel), footerY, paint)
    }

    private fun safeColorInt(hex: String): Int = try {
        val clean = hex.trim().removePrefix("#")
        Color.parseColor(if (clean.length == 6) "#$clean" else "#10B981")
    } catch (_: Exception) {
        colorBrand
    }

    private fun truncate(text: String, maxChars: Int): String =
        if (text.length <= maxChars) text else text.take(maxChars - 1) + "…"
}
