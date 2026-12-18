package com.cgpatracker.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.cgpatracker.app.R
import com.cgpatracker.app.domain.logic.CgpaCalculator
import com.cgpatracker.app.domain.model.AcademicSummary
import com.cgpatracker.app.domain.model.Course
import com.cgpatracker.app.domain.model.DefaultSnapshot
import com.cgpatracker.app.domain.model.SemesterSummary
import com.cgpatracker.app.domain.model.UserProfile
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class TranscriptSemesterSection(
    val name: String,
    val summary: SemesterSummary,
    val courses: List<Course>
)

data class TranscriptReportData(
    val universityName: String,
    val studentName: String,
    val studentId: String,
    val email: String,
    val savedAtText: String,
    val generatedAtText: String,
    val overallSummary: AcademicSummary,
    val semesters: List<TranscriptSemesterSection>
)

object TranscriptPdfGenerator {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_LEFT = 36f
    private const val MARGIN_RIGHT = 36f
    private const val MARGIN_TOP = 36f
    private const val MARGIN_BOTTOM = 44f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN_LEFT - MARGIN_RIGHT

    fun buildPdfFileName(user: UserProfile): String {
        val rawId = user.studentId.ifBlank { user.userName }.ifBlank { "Student" }
        val sanitized = rawId.trim().replace(Regex("[^A-Za-z0-9_-]+"), "_").trim('_')
            .ifBlank { "Student" }
        return "CGPA_Transcript_${sanitized}.pdf"
    }

    fun buildTranscriptReportData(
        user: UserProfile,
        snapshot: DefaultSnapshot,
        nowMillis: Long = System.currentTimeMillis()
    ): TranscriptReportData {
        val ordered = snapshot.semesters.sortedBy { it.orderIndex }
        val summary = CgpaCalculator.calculateAcademicSummary(ordered)
        val sections = ordered.map { sem ->
            TranscriptSemesterSection(
                name = sem.name,
                summary = CgpaCalculator.calculateSemesterSummary(sem),
                courses = sem.courses
            )
        }
        val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.US)
        val savedAtText = if (snapshot.savedAtMillis > 0L) {
            dateFormat.format(Date(snapshot.savedAtMillis))
        } else {
            dateFormat.format(Date(nowMillis))
        }
        return TranscriptReportData(
            universityName = user.universityName.ifBlank { "Academic Institution" },
            studentName = user.userName.ifBlank { "Student" },
            studentId = user.studentId.ifBlank { "N/A" },
            email = user.email,
            savedAtText = savedAtText,
            generatedAtText = dateFormat.format(Date(nowMillis)),
            overallSummary = summary,
            semesters = sections
        )
    }

    fun createCachedTranscriptPdf(
        context: Context,
        user: UserProfile,
        snapshot: DefaultSnapshot
    ): File {
        val dir = File(context.cacheDir, "transcripts").apply { mkdirs() }
        val outFile = File(dir, buildPdfFileName(user))
        FileOutputStream(outFile).use { stream ->
            writeTranscriptPdf(context = context, user = user, snapshot = snapshot, outputStream = stream)
        }
        return outFile
    }

    fun writeTranscriptPdf(
        context: Context,
        user: UserProfile,
        snapshot: DefaultSnapshot,
        outputStream: OutputStream
    ) {
        val report = buildTranscriptReportData(user = user, snapshot = snapshot)
        val document = PdfDocument()
        val appLogo: Bitmap? = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.app_logo)
        }.getOrNull()

        val flameColor = Color.rgb(216, 40, 0)
        val darkText = Color.rgb(24, 24, 27)
        val mutedText = Color.rgb(82, 82, 91)
        val borderColor = Color.rgb(212, 212, 216)
        val cardBg = Color.rgb(248, 250, 252)
        val zebraBg = Color.rgb(250, 250, 252)
        val headerBg = Color.rgb(255, 245, 240)

        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = flameColor }
        val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardBg }
        val zebraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = zebraBg }
        val semHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = headerBg }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkText
            textSize = 17f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = flameColor
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkText
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkText
            textSize = 9.5f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedText
            textSize = 8.5f
        }
        val statValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = flameColor
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val brandTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkText
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        var pageNumber = 0
        var page: PdfDocument.Page? = null
        var canvas = android.graphics.Canvas()
        var y = MARGIN_TOP

        fun startPage(isContinuation: Boolean) {
            page?.let { current ->
                drawFooter(canvas, pageNumber, mutedPaint, strokePaint)
                document.finishPage(current)
            }
            pageNumber += 1
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            page = document.startPage(pageInfo)
            canvas = page!!.canvas
            canvas.drawColor(Color.WHITE)

            // Top flame accent bar
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 8f, accentPaint)
            y = MARGIN_TOP

            if (isContinuation) {
                canvas.drawText(
                    "${report.studentName} (${report.studentId}) — Academic Transcript (cont.)",
                    MARGIN_LEFT,
                    y + 10f,
                    bodyBoldPaint
                )
                y += 24f
            }
        }

        fun ensureSpace(neededHeight: Float): Boolean {
            if (y + neededHeight > PAGE_HEIGHT - MARGIN_BOTTOM) {
                startPage(isContinuation = true)
                return true
            }
            return false
        }

        try {
            startPage(isContinuation = false)

            // Page 1 ONLY top app branding & developer credit
            if (appLogo != null) {
                val logoRect = RectF(MARGIN_LEFT, y, MARGIN_LEFT + 44f, y + 44f)
                canvas.drawBitmap(appLogo, null, logoRect, bitmapPaint)
            }
            val brandTextX = if (appLogo != null) MARGIN_LEFT + 54f else MARGIN_LEFT
            canvas.drawText("CGPA Tracker & Planner", brandTextX, y + 13f, brandTitlePaint)
            canvas.drawText("Made with love by", brandTextX, y + 26f, mutedPaint)
            canvas.drawText("Hadiuzzaman Ome, DIUCSE65", brandTextX, y + 39f, subtitlePaint)

            val generatedLabel = "Generated ${report.generatedAtText}"
            canvas.drawText(
                generatedLabel,
                PAGE_WIDTH - MARGIN_RIGHT - mutedPaint.measureText(generatedLabel),
                y + 13f,
                mutedPaint
            )
            y += 52f
            canvas.drawLine(MARGIN_LEFT, y, MARGIN_LEFT + CONTENT_WIDTH, y, strokePaint)
            y += 16f

            // Header section
            canvas.drawText("ACADEMIC TRANSCRIPT  •  DEFAULT RESULT", MARGIN_LEFT, y, subtitlePaint)
            y += 20f
            canvas.drawText(truncateToWidth(report.universityName, titlePaint, CONTENT_WIDTH), MARGIN_LEFT, y, titlePaint)
            y += 18f

            // Student profile card
            val profileRect = RectF(MARGIN_LEFT, y, MARGIN_LEFT + CONTENT_WIDTH, y + 50f)
            canvas.drawRoundRect(profileRect, 6f, 6f, cardFillPaint)
            canvas.drawRoundRect(profileRect, 6f, 6f, strokePaint)

            canvas.drawText("Student Name:", MARGIN_LEFT + 12f, y + 19f, mutedPaint)
            canvas.drawText(
                truncateToWidth(report.studentName, bodyBoldPaint, 230f),
                MARGIN_LEFT + 82f,
                y + 19f,
                bodyBoldPaint
            )
            canvas.drawText("Student ID:", MARGIN_LEFT + 320f, y + 19f, mutedPaint)
            canvas.drawText(
                truncateToWidth(report.studentId, bodyBoldPaint, 145f),
                MARGIN_LEFT + 375f,
                y + 19f,
                bodyBoldPaint
            )

            canvas.drawText("Default Saved:", MARGIN_LEFT + 12f, y + 37f, mutedPaint)
            canvas.drawText(report.savedAtText, MARGIN_LEFT + 82f, y + 37f, bodyPaint)
            if (report.email.isNotBlank()) {
                canvas.drawText("Email:", MARGIN_LEFT + 320f, y + 37f, mutedPaint)
                canvas.drawText(
                    truncateToWidth(report.email, bodyPaint, 165f),
                    MARGIN_LEFT + 354f,
                    y + 37f,
                    bodyPaint
                )
            }
            y += 62f

            // Overall summary 4-tile row
            val boxWidth = (CONTENT_WIDTH - 24f) / 4f
            val metrics = listOf(
                "Overall CGPA" to CgpaCalculator.formatGpa(report.overallSummary.cgpa),
                "Semesters" to "${report.overallSummary.completedSemesters}",
                "Total Courses" to "${report.overallSummary.totalCourses}",
                "Total Credits" to CgpaCalculator.formatCredit(report.overallSummary.totalCredits)
            )
            metrics.forEachIndexed { idx, (label, value) ->
                val x = MARGIN_LEFT + idx * (boxWidth + 8f)
                val boxRect = RectF(x, y, x + boxWidth, y + 46f)
                canvas.drawRoundRect(boxRect, 6f, 6f, if (idx == 0) semHeaderPaint else cardFillPaint)
                canvas.drawRoundRect(boxRect, 6f, 6f, strokePaint)
                canvas.drawText(label, x + 10f, y + 16f, mutedPaint)
                canvas.drawText(value, x + 10f, y + 36f, if (idx == 0) statValuePaint else bodyBoldPaint.apply { textSize = 13f })
                bodyBoldPaint.textSize = 10f
            }
            y += 62f

            fun drawSemesterTableHeader(sem: TranscriptSemesterSection, isCont: Boolean) {
                val semBar = RectF(MARGIN_LEFT, y, MARGIN_LEFT + CONTENT_WIDTH, y + 24f)
                canvas.drawRoundRect(semBar, 4f, 4f, semHeaderPaint)
                canvas.drawRoundRect(semBar, 4f, 4f, strokePaint)
                val titleText = if (isCont) "${sem.name} (cont.)" else sem.name
                canvas.drawText(truncateToWidth(titleText, bodyBoldPaint, 260f), MARGIN_LEFT + 10f, y + 15.5f, bodyBoldPaint)

                val metaText =
                    "SGPA: ${CgpaCalculator.formatGpa(sem.summary.sgpa)}   •   Credits: ${CgpaCalculator.formatCredit(sem.summary.totalCredits)}   •   Courses: ${sem.summary.courseCount}"
                canvas.drawText(
                    metaText,
                    MARGIN_LEFT + CONTENT_WIDTH - 10f - bodyBoldPaint.measureText(metaText),
                    y + 15.5f,
                    bodyBoldPaint
                )
                y += 28f

                // Table column headers
                canvas.drawText("Code", MARGIN_LEFT + 8f, y + 12f, mutedPaint)
                canvas.drawText("Course Title", MARGIN_LEFT + 82f, y + 12f, mutedPaint)
                canvas.drawText("Credits", MARGIN_LEFT + 372f, y + 12f, mutedPaint)
                canvas.drawText("Grade", MARGIN_LEFT + 436f, y + 12f, mutedPaint)
                canvas.drawText("Point", MARGIN_LEFT + 492f, y + 12f, mutedPaint)
                y += 16f
                canvas.drawLine(MARGIN_LEFT, y, MARGIN_LEFT + CONTENT_WIDTH, y, strokePaint)
                y += 2f
            }

            report.semesters.forEach { sem ->
                ensureSpace(74f)
                drawSemesterTableHeader(sem, isCont = false)

                sem.courses.forEachIndexed { idx, course ->
                    val titleLines = wrapText(course.courseTitle.ifBlank { "Untitled Course" }, bodyPaint, 275f, maxLines = 2)
                    val rowHeight = if (titleLines.size > 1) 28f else 19f
                    if (ensureSpace(rowHeight + 8f)) {
                        drawSemesterTableHeader(sem, isCont = true)
                    }

                    if (idx % 2 == 1) {
                        canvas.drawRect(MARGIN_LEFT, y, MARGIN_LEFT + CONTENT_WIDTH, y + rowHeight, zebraPaint)
                    }

                    val codeText = course.courseCode.ifBlank { "-" }
                    canvas.drawText(truncateToWidth(codeText, bodyPaint, 66f), MARGIN_LEFT + 8f, y + 13f, bodyPaint)
                    titleLines.forEachIndexed { lineIdx, line ->
                        canvas.drawText(line, MARGIN_LEFT + 82f, y + 13f + lineIdx * 11.5f, bodyPaint)
                    }
                    canvas.drawText(CgpaCalculator.formatCredit(course.credit), MARGIN_LEFT + 382f, y + 13f, bodyPaint)
                    canvas.drawText(course.grade, MARGIN_LEFT + 444f, y + 13f, bodyBoldPaint)
                    canvas.drawText(CgpaCalculator.formatGpa(course.gradePoint), MARGIN_LEFT + 494f, y + 13f, bodyPaint)

                    y += rowHeight
                    canvas.drawLine(MARGIN_LEFT, y, MARGIN_LEFT + CONTENT_WIDTH, y, strokePaint.apply { alpha = 110 })
                    strokePaint.alpha = 255
                }
                y += 14f
            }

            page?.let { current ->
                drawFooter(canvas, pageNumber, mutedPaint, strokePaint)
                document.finishPage(current)
                page = null
            }
            document.writeTo(outputStream)
        } finally {
            appLogo?.recycle()
            page?.let { runCatching { document.finishPage(it) } }
            document.close()
        }
    }

    private fun drawFooter(
        canvas: android.graphics.Canvas,
        pageNumber: Int,
        mutedPaint: Paint,
        strokePaint: Paint
    ) {
        val footerY = PAGE_HEIGHT - 22f
        canvas.drawLine(MARGIN_LEFT, footerY - 10f, MARGIN_LEFT + CONTENT_WIDTH, footerY - 10f, strokePaint)
        canvas.drawText("CGPA Tracker & Planner", MARGIN_LEFT, footerY + 2f, mutedPaint)
        val pageLabel = "Page $pageNumber"
        canvas.drawText(
            pageLabel,
            MARGIN_LEFT + CONTENT_WIDTH - mutedPaint.measureText(pageLabel),
            footerY + 2f,
            mutedPaint
        )
    }

    private fun truncateToWidth(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "..."
        var end = text.length
        while (end > 0 && paint.measureText(text.substring(0, end) + ellipsis) > maxWidth) {
            end--
        }
        return if (end <= 0) ellipsis else text.substring(0, end) + ellipsis
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float, maxLines: Int): List<String> {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return listOf("")
        val lines = mutableListOf<String>()
        var current = StringBuilder()

        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = StringBuilder(candidate)
            } else {
                if (lines.size + 1 == maxLines) {
                    val remaining = if (current.isEmpty()) word else "$current $word"
                    lines.add(truncateToWidth(remaining, paint, maxWidth))
                    return lines
                }
                if (current.isNotEmpty()) {
                    lines.add(current.toString())
                    current = StringBuilder(truncateToWidth(word, paint, maxWidth))
                } else {
                    lines.add(truncateToWidth(word, paint, maxWidth))
                    current = StringBuilder()
                }
            }
        }
        if (current.isNotEmpty() && lines.size < maxLines) {
            lines.add(truncateToWidth(current.toString(), paint, maxWidth))
        }
        return lines
    }
}
