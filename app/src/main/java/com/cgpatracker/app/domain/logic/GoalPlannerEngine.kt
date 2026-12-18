package com.cgpatracker.app.domain.logic

import com.cgpatracker.app.domain.model.Semester
import com.cgpatracker.app.domain.model.UgcGradingScale

data class RetakeSuggestion(
    val courseId: String,
    val semesterName: String,
    val courseCode: String,
    val courseTitle: String,
    val credit: Double,
    val currentGrade: String,
    val currentPoint: Double,
    val suggestedGrade: String,
    val suggestedPoint: Double,
    val qualityPointsGain: Double,
    val isRecommendedInMinPlan: Boolean
)

data class GoalPlanResult(
    val currentCgpa: Double,
    val earnedCredits: Double,
    val currentQualityPoints: Double,
    val targetCgpa: Double,
    val remainingSemesters: Int,
    val remainingCredits: Double,
    val creditsPerSemester: Double,
    val totalFinalCredits: Double,
    val requiredRemainingGpa: Double,
    val maxPossibleCgpaWithoutRetake: Double,
    val isAlreadyAchieved: Boolean,
    val isAchievableWithoutRetake: Boolean,
    val isUsingDefaultBaseline: Boolean,
    val allEligibleRetakes: List<RetakeSuggestion>,
    val recommendedRetakeIds: Set<String>,
    val achievableWithRetakes: Boolean,
    val maxPossibleCgpaWithAllRetakes: Double,
    val simulatedCurrentCgpa: Double,
    val simulatedRequiredRemainingGpa: Double,
    val simulatedMaxPossibleCgpa: Double,
    val isSimulatedAchievable: Boolean
)

object GoalPlannerEngine {

    private const val MAX_GRADE_POINT = 4.00
    private const val EPSILON = 1e-6

    fun evaluate(
        baselineSemesters: List<Semester>,
        isUsingDefaultBaseline: Boolean,
        targetCgpa: Double,
        remainingSemesters: Int,
        remainingCredits: Double,
        customSelectedRetakeIds: Set<String>? = null
    ): GoalPlanResult {
        val summary = CgpaCalculator.calculateAcademicSummary(baselineSemesters)
        val earnedCredits = summary.totalCredits
        val currentPoints = summary.totalQualityPoints
        val currentCgpa = summary.cgpa

        val clampedTarget = targetCgpa.coerceIn(0.0, MAX_GRADE_POINT)
        val safeSemesters = remainingSemesters.coerceAtLeast(0)
        val safeRemainingCredits = remainingCredits.coerceAtLeast(0.0)
        val creditsPerSemester = if (safeSemesters > 0) safeRemainingCredits / safeSemesters else 0.0

        val totalFinalCredits = earnedCredits + safeRemainingCredits
        val requiredTotalPoints = clampedTarget * totalFinalCredits
        val neededFromRemaining = requiredTotalPoints - currentPoints

        val requiredRemainingGpa = when {
            safeRemainingCredits > EPSILON -> neededFromRemaining / safeRemainingCredits
            currentCgpa + EPSILON >= clampedTarget -> 0.0
            else -> Double.POSITIVE_INFINITY
        }

        val maxPossibleWithoutRetake = if (totalFinalCredits > EPSILON) {
            (currentPoints + MAX_GRADE_POINT * safeRemainingCredits) / totalFinalCredits
        } else {
            currentCgpa
        }

        val isAlreadyAchieved = (safeRemainingCredits <= EPSILON && currentCgpa + EPSILON >= clampedTarget) ||
            (safeRemainingCredits > EPSILON && requiredRemainingGpa <= EPSILON)

        val isAchievableWithoutRetake = isAlreadyAchieved ||
            (safeRemainingCredits > EPSILON && requiredRemainingGpa <= MAX_GRADE_POINT + EPSILON)

        // Eligible retake courses: strictly grade point <= 3.00 (B or less)
        val eligibleRecords = CgpaCalculator.effectiveCoursesForCgpa(baselineSemesters)
            .filter { it.course.isRetakeEligible && it.course.credit > EPSILON }
            .sortedWith(
                compareByDescending<EffectiveCourseRecord> {
                    it.course.credit * (MAX_GRADE_POINT - it.course.gradePoint)
                }.thenBy { it.course.gradePoint }
                    .thenByDescending { it.course.credit }
            )

        val deficitPoints = (requiredTotalPoints - (currentPoints + MAX_GRADE_POINT * safeRemainingCredits))
            .coerceAtLeast(0.0)

        val recommendedIds = linkedSetOf<String>()
        val minimumTargetPointById = mutableMapOf<String, Double>()

        if (!isAchievableWithoutRetake && deficitPoints > EPSILON) {
            var accumulatedGain = 0.0
            for (record in eligibleRecords) {
                if (accumulatedGain + EPSILON >= deficitPoints) break
                val remainingDeficit = deficitPoints - accumulatedGain
                val maxGain = record.course.credit * (MAX_GRADE_POINT - record.course.gradePoint)
                recommendedIds.add(record.course.id)
                if (maxGain >= remainingDeficit) {
                    val neededNewPoint = record.course.gradePoint + (remainingDeficit / record.course.credit)
                    val minGrade = UgcGradingScale.minimumGradeForGain(
                        currentPoint = record.course.gradePoint,
                        requiredNewPoint = neededNewPoint
                    )
                    minimumTargetPointById[record.course.id] = minGrade.point
                } else {
                    minimumTargetPointById[record.course.id] = MAX_GRADE_POINT
                }
                accumulatedGain += maxGain
            }
        }

        val suggestions = eligibleRecords.map { record ->
            val course = record.course
            val suggestedPoint = minimumTargetPointById[course.id] ?: MAX_GRADE_POINT
            val suggestedGrade = UgcGradingScale.findNearestByPoint(suggestedPoint).grade
            val gain = course.credit * (suggestedPoint - course.gradePoint)
            RetakeSuggestion(
                courseId = course.id,
                semesterName = record.semesterName,
                courseCode = course.courseCode,
                courseTitle = course.courseTitle,
                credit = course.credit,
                currentGrade = course.grade,
                currentPoint = course.gradePoint,
                suggestedGrade = suggestedGrade,
                suggestedPoint = suggestedPoint,
                qualityPointsGain = gain,
                isRecommendedInMinPlan = course.id in recommendedIds
            )
        }

        val totalMaxGainAllEligible = eligibleRecords.sumOf {
            it.course.credit * (MAX_GRADE_POINT - it.course.gradePoint)
        }
        val achievableWithRetakes = isAchievableWithoutRetake ||
            (totalMaxGainAllEligible + EPSILON >= deficitPoints)

        val maxPossibleWithAllRetakes = if (totalFinalCredits > EPSILON) {
            (currentPoints + MAX_GRADE_POINT * safeRemainingCredits + totalMaxGainAllEligible) / totalFinalCredits
        } else {
            currentCgpa
        }

        val activeSelection = customSelectedRetakeIds ?: recommendedIds
        val simulatedGain = suggestions
            .filter { it.courseId in activeSelection }
            .sumOf { it.qualityPointsGain }

        val simulatedCurrentPoints = currentPoints + simulatedGain
        val simulatedCurrentCgpa = if (earnedCredits > EPSILON) {
            simulatedCurrentPoints / earnedCredits
        } else {
            0.0
        }

        val simulatedRequiredRemaining = if (safeRemainingCredits > EPSILON) {
            (requiredTotalPoints - simulatedCurrentPoints) / safeRemainingCredits
        } else if (simulatedCurrentCgpa + EPSILON >= clampedTarget) {
            0.0
        } else {
            Double.POSITIVE_INFINITY
        }

        val simulatedMaxCgpa = if (totalFinalCredits > EPSILON) {
            (simulatedCurrentPoints + MAX_GRADE_POINT * safeRemainingCredits) / totalFinalCredits
        } else {
            simulatedCurrentCgpa
        }

        val isSimulatedAchievable = if (safeRemainingCredits > EPSILON) {
            simulatedRequiredRemaining <= MAX_GRADE_POINT + EPSILON
        } else {
            simulatedCurrentCgpa + EPSILON >= clampedTarget
        }

        return GoalPlanResult(
            currentCgpa = currentCgpa,
            earnedCredits = earnedCredits,
            currentQualityPoints = currentPoints,
            targetCgpa = clampedTarget,
            remainingSemesters = safeSemesters,
            remainingCredits = safeRemainingCredits,
            creditsPerSemester = creditsPerSemester,
            totalFinalCredits = totalFinalCredits,
            requiredRemainingGpa = requiredRemainingGpa,
            maxPossibleCgpaWithoutRetake = maxPossibleWithoutRetake,
            isAlreadyAchieved = isAlreadyAchieved,
            isAchievableWithoutRetake = isAchievableWithoutRetake,
            isUsingDefaultBaseline = isUsingDefaultBaseline,
            allEligibleRetakes = suggestions,
            recommendedRetakeIds = recommendedIds,
            achievableWithRetakes = achievableWithRetakes,
            maxPossibleCgpaWithAllRetakes = maxPossibleWithAllRetakes,
            simulatedCurrentCgpa = simulatedCurrentCgpa,
            simulatedRequiredRemainingGpa = simulatedRequiredRemaining,
            simulatedMaxPossibleCgpa = simulatedMaxCgpa,
            isSimulatedAchievable = isSimulatedAchievable
        )
    }
}
