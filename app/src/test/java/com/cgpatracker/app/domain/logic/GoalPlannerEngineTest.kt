package com.cgpatracker.app.domain.logic

import com.cgpatracker.app.domain.model.Course
import com.cgpatracker.app.domain.model.Semester
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoalPlannerEngineTest {

    private val sampleSemesters = listOf(
        Semester(
            id = "s1",
            name = "Fall 2024",
            orderIndex = 0,
            courses = listOf(
                Course("c1", "MAT211", "Engineering Mathematics", 3.0, "D", 2.00),
                Course("c2", "CSE215", "Electronic Devices", 3.0, "C+", 2.50),
                Course("c3", "CSE213", "Algorithms", 3.0, "B", 3.00),
                Course("c4", "CSE212", "Discrete Mathematics", 3.0, "B+", 3.25),
                Course("c5", "AOL101", "Art of Living", 3.0, "A+", 4.00)
            )
        )
    )

    @Test
    fun evaluate_achievableGoal_returnsRequiredGpaAndNoRetakeNeeded() {
        // Current: 15 cr, 44.25 pts -> CGPA 2.95
        // Target: 3.30 with 15 remaining credits -> Total 30 cr -> need 99.0 pts -> need 54.75 / 15 = 3.65
        val result = GoalPlannerEngine.evaluate(
            baselineSemesters = sampleSemesters,
            isUsingDefaultBaseline = true,
            targetCgpa = 3.30,
            remainingSemesters = 1,
            remainingCredits = 15.0
        )

        assertTrue(result.isAchievableWithoutRetake)
        assertEquals(3.65, result.requiredRemainingGpa, 0.01)
    }

    @Test
    fun evaluate_unachievableGoal_suggestsOnlyGradeBOrLowerRetakesSortedByImpact() {
        // Current: 15 cr, 44.25 pts (CGPA 2.95).
        // With 15 remaining credits @ 4.00 max -> max = (44.25 + 60) / 30 = 3.475.
        // Target 3.60 -> needs 108 pts -> deficit = 108 - 104.25 = 3.75 pts!
        val result = GoalPlannerEngine.evaluate(
            baselineSemesters = sampleSemesters,
            isUsingDefaultBaseline = true,
            targetCgpa = 3.60,
            remainingSemesters = 1,
            remainingCredits = 15.0
        )

        assertFalse(result.isAchievableWithoutRetake)
        assertTrue(result.achievableWithRetakes)

        // Only B (3.00) or lower should be eligible -> c1 (2.00), c2 (2.50), c3 (3.00).
        // c4 (B+ = 3.25) and c5 (A+ = 4.00) MUST NOT appear!
        val eligibleIds = result.allEligibleRetakes.map { it.courseId }
        assertEquals(listOf("c1", "c2", "c3"), eligibleIds)
        assertTrue(result.allEligibleRetakes.all { it.currentPoint <= 3.00 })

        // First suggestion must be c1 (D = 2.00, 3 cr -> up to +6.00 gain), enough alone to cover 3.75 deficit!
        assertEquals(setOf("c1"), result.recommendedRetakeIds)
        assertTrue(result.isSimulatedAchievable)
    }
}
