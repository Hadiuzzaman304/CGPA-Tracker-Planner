package com.cgpatracker.app.domain.model

import kotlinx.serialization.Serializable
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

data class GradeScaleItem(
    val grade: String,
    val point: Double,
    val marksRange: String,
    val remarks: String
)

object UgcGradingScale {
    val entries: List<GradeScaleItem> = listOf(
        GradeScaleItem("A+", 4.00, "80–100%", "Outstanding"),
        GradeScaleItem("A", 3.75, "75–79%", "Excellent"),
        GradeScaleItem("A-", 3.50, "70–74%", "Very Good"),
        GradeScaleItem("B+", 3.25, "65–69%", "Good"),
        GradeScaleItem("B", 3.00, "60–64%", "Satisfactory"),
        GradeScaleItem("B-", 2.75, "55–59%", "Above Average"),
        GradeScaleItem("C+", 2.50, "50–54%", "Average"),
        GradeScaleItem("C", 2.25, "45–49%", "Below Average"),
        GradeScaleItem("D", 2.00, "40–44%", "Pass"),
        GradeScaleItem("F", 0.00, "00–39%", "Fail")
    )

    const val RETAKE_ELIGIBLE_MAX_POINT = 3.00

    fun findByGrade(rawGrade: String): GradeScaleItem? {
        val normalized = rawGrade.trim()
            .replace("−", "-")
            .replace("–", "-")
            .replace(" ", "")
            .uppercase()
        return entries.firstOrNull { it.grade.uppercase() == normalized }
    }

    fun findNearestByPoint(point: Double): GradeScaleItem {
        return entries.minBy { abs(it.point - point) }
    }

    fun minimumGradeForGain(currentPoint: Double, requiredNewPoint: Double): GradeScaleItem {
        val clamped = requiredNewPoint.coerceIn(0.0, 4.0)
        return entries
            .filter { it.point + 1e-6 >= clamped && it.point > currentPoint }
            .minByOrNull { it.point }
            ?: entries.first()
    }

    fun gradeForMarks(totalMarks: Double): GradeScaleItem {
        val rounded = totalMarks.roundToInt().coerceIn(0, 100)
        return when {
            rounded >= 80 -> entries[0] // A+ 4.00
            rounded >= 75 -> entries[1] // A  3.75
            rounded >= 70 -> entries[2] // A- 3.50
            rounded >= 65 -> entries[3] // B+ 3.25
            rounded >= 60 -> entries[4] // B  3.00
            rounded >= 55 -> entries[5] // B- 2.75
            rounded >= 50 -> entries[6] // C+ 2.50
            rounded >= 45 -> entries[7] // C  2.25
            rounded >= 40 -> entries[8] // D  2.00
            else -> entries[9]          // F  0.00
        }
    }
}

@Serializable
data class Course(
    val id: String = UUID.randomUUID().toString(),
    val courseCode: String = "",
    val courseTitle: String,
    val credit: Double,
    val grade: String,
    val gradePoint: Double
) {
    val isRetakeEligible: Boolean
        get() = gradePoint <= UgcGradingScale.RETAKE_ELIGIBLE_MAX_POINT + 1e-6
}

@Serializable
data class Semester(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val orderIndex: Int = 0,
    val courses: List<Course> = emptyList()
)

@Serializable
data class DefaultSnapshot(
    val semesters: List<Semester> = emptyList(),
    val savedAtMillis: Long = 0L
)

@Serializable
data class ProgressCourse(
    val id: String = UUID.randomUUID().toString(),
    val courseCode: String = "",
    val courseTitle: String,
    val credit: Double = 3.0,
    val attendance: Double? = null,
    val quiz1: Double? = null,
    val quiz2: Double? = null,
    val quiz3: Double? = null,
    val presentation: Double? = null,
    val assignment: Double? = null,
    val midterm: Double? = null,
    val finalExam: Double? = null
)

@Serializable
data class ProgressSemester(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val orderIndex: Int = 0,
    val courses: List<ProgressCourse> = emptyList()
)

@Serializable
data class GoalPlannerState(
    val targetCgpaInput: String = "3.70",
    val remainingSemestersInput: String = "2",
    val remainingCreditsInput: String = "27",
    val customSelectedRetakeIds: List<String>? = null
)

@Serializable
data class AcademicData(
    val semesters: List<Semester> = emptyList(),
    val defaultSnapshot: DefaultSnapshot? = null,
    val progressSemesters: List<ProgressSemester> = emptyList(),
    val goalPlannerState: GoalPlannerState? = null
)

@Serializable
data class UserProfile(
    val uid: String = "",
    val universityName: String = "",
    val userName: String = "",
    val studentId: String = "",
    val email: String = ""
)

data class SemesterSummary(
    val totalCredits: Double,
    val totalQualityPoints: Double,
    val sgpa: Double,
    val courseCount: Int
)

data class AcademicSummary(
    val cgpa: Double,
    val completedSemesters: Int,
    val totalCourses: Int,
    val totalCredits: Double,
    val totalQualityPoints: Double
)
