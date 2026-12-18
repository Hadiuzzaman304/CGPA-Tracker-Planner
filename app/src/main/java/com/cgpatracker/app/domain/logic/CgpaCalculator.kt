package com.cgpatracker.app.domain.logic

import com.cgpatracker.app.domain.model.AcademicSummary
import com.cgpatracker.app.domain.model.Course
import com.cgpatracker.app.domain.model.GradeScaleItem
import com.cgpatracker.app.domain.model.ProgressCourse
import com.cgpatracker.app.domain.model.ProgressSemester
import com.cgpatracker.app.domain.model.Semester
import com.cgpatracker.app.domain.model.SemesterSummary
import com.cgpatracker.app.domain.model.UgcGradingScale
import java.util.Locale

data class EffectiveCourseRecord(
    val semesterId: String,
    val semesterName: String,
    val course: Course
)

object CgpaCalculator {

    fun calculateSemesterSummary(semester: Semester): SemesterSummary {
        var totalCredits = 0.0
        var totalPoints = 0.0
        for (course in semester.courses) {
            val credit = course.credit.coerceAtLeast(0.0)
            val point = course.gradePoint.coerceIn(0.0, 4.0)
            totalCredits += credit
            totalPoints += credit * point
        }
        val sgpa = if (totalCredits > 0.0) totalPoints / totalCredits else 0.0
        return SemesterSummary(
            totalCredits = totalCredits,
            totalQualityPoints = totalPoints,
            sgpa = sgpa,
            courseCount = semester.courses.size
        )
    }

    /**
     * Resolves unique courses across semesters in chronological order.
     * If a course code is retaken in a later semester, the highest grade attempt
     * replaces the earlier grade in CGPA and credit totals without double-counting credits.
     */
    fun effectiveCoursesForCgpa(semesters: List<Semester>): List<EffectiveCourseRecord> {
        val sortedSemesters = semesters.sortedBy { it.orderIndex }
        val map = linkedMapOf<String, EffectiveCourseRecord>()
        for (semester in sortedSemesters) {
            for (course in semester.courses) {
                val normalizedCode = course.courseCode.trim().uppercase()
                val key = if (normalizedCode.isNotEmpty()) {
                    "CODE:$normalizedCode"
                } else {
                    "ID:${course.id}"
                }
                val existing = map[key]
                if (existing == null || course.gradePoint >= existing.course.gradePoint) {
                    map[key] = EffectiveCourseRecord(
                        semesterId = semester.id,
                        semesterName = semester.name,
                        course = course
                    )
                }
            }
        }
        return map.values.toList()
    }

    fun calculateAcademicSummary(semesters: List<Semester>): AcademicSummary {
        val effective = effectiveCoursesForCgpa(semesters)
        var totalCredits = 0.0
        var totalQualityPoints = 0.0
        for (record in effective) {
            val credit = record.course.credit.coerceAtLeast(0.0)
            val point = record.course.gradePoint.coerceIn(0.0, 4.0)
            totalCredits += credit
            totalQualityPoints += credit * point
        }
        val cgpa = if (totalCredits > 0.0) totalQualityPoints / totalCredits else 0.0
        return AcademicSummary(
            cgpa = cgpa,
            completedSemesters = semesters.count { it.courses.isNotEmpty() },
            totalCourses = effective.size,
            totalCredits = totalCredits,
            totalQualityPoints = totalQualityPoints
        )
    }

    fun formatGpa(value: Double): String {
        if (!value.isFinite()) return "—"
        return String.format(Locale.US, "%.2f", value)
    }

    fun formatCredit(value: Double): String {
        return String.format(Locale.US, "%.2f", value)
    }

    fun formatMarks(value: Double): String {
        return if (value % 1.0 == 0.0) {
            value.toInt().toString()
        } else {
            String.format(Locale.US, "%.1f", value)
        }
    }

    fun quizAverage(course: ProgressCourse): Double {
        val entered = listOfNotNull(course.quiz1, course.quiz2, course.quiz3)
            .map { it.coerceIn(0.0, 15.0) }
        return if (entered.isEmpty()) 0.0 else entered.average()
    }

    fun totalMarks(course: ProgressCourse): Double {
        val attendance = course.attendance?.coerceIn(0.0, 7.0) ?: 0.0
        val quiz = quizAverage(course)
        val presentation = course.presentation?.coerceIn(0.0, 8.0) ?: 0.0
        val assignment = course.assignment?.coerceIn(0.0, 5.0) ?: 0.0
        val midterm = course.midterm?.coerceIn(0.0, 25.0) ?: 0.0
        val finalExam = course.finalExam?.coerceIn(0.0, 40.0) ?: 0.0
        return (attendance + quiz + presentation + assignment + midterm + finalExam).coerceIn(0.0, 100.0)
    }

    fun progressCourseGrade(course: ProgressCourse): GradeScaleItem {
        return UgcGradingScale.gradeForMarks(totalMarks(course))
    }

    fun calculateProgressSemesterSummary(semester: ProgressSemester): SemesterSummary {
        var totalCredits = 0.0
        var totalPoints = 0.0
        for (course in semester.courses) {
            val credit = course.credit.coerceAtLeast(0.0)
            val point = progressCourseGrade(course).point
            totalCredits += credit
            totalPoints += credit * point
        }
        val sgpa = if (totalCredits > 0.0) totalPoints / totalCredits else 0.0
        return SemesterSummary(
            totalCredits = totalCredits,
            totalQualityPoints = totalPoints,
            sgpa = sgpa,
            courseCount = semester.courses.size
        )
    }
}
