package com.cgpatracker.app.domain.logic

import com.cgpatracker.app.domain.model.Course
import com.cgpatracker.app.domain.model.ProgressCourse
import com.cgpatracker.app.domain.model.ProgressSemester
import com.cgpatracker.app.domain.model.Semester
import org.junit.Assert.assertEquals
import org.junit.Test

class CgpaCalculatorTest {

    @Test
    fun calculateSemesterSgpa_weightedAverageMatchesExpected() {
        val fall23 = Semester(
            name = "Fall 2023, 233",
            courses = listOf(
                Course("1", "MAT101", "Mathematics-I", 3.0, "B-", 2.75),
                Course("2", "CSE114", "Programming Lab", 1.5, "A+", 4.00),
                Course("3", "PHY101", "Physics-I", 3.0, "B+", 3.25),
                Course("4", "CSE112", "Computer Fundamentals", 3.0, "A+", 4.00),
                Course("5", "CSE113", "Programming and Problem Solving", 3.0, "A+", 4.00),
                Course("6", "CSE115", "Biology and Chemistry", 3.0, "A+", 4.00),
                Course("7", "ENG101", "Basic Functional English", 3.0, "A", 3.75)
            )
        )

        val summary = CgpaCalculator.calculateSemesterSummary(fall23)
        assertEquals(19.50, summary.totalCredits, 0.001)
        assertEquals(3.65, summary.sgpa, 0.01)
        assertEquals(7, summary.courseCount)
    }

    @Test
    fun calculateAcademicSummary_retakenCourseReplacesEarlierGradeWithoutDoubleCountingCredits() {
        val sem1 = Semester(
            id = "s1",
            name = "Fall 2024",
            orderIndex = 0,
            courses = listOf(
                Course("c1", "MAT211", "Engineering Mathematics", 3.0, "D", 2.00),
                Course("c2", "CSE214", "Algorithms Lab", 1.5, "A+", 4.00)
            )
        )
        val sem2 = Semester(
            id = "s2",
            name = "Spring 2025",
            orderIndex = 1,
            courses = listOf(
                Course("c3", "MAT211", "Engineering Mathematics", 3.0, "A+", 4.00)
            )
        )

        val summary = CgpaCalculator.calculateAcademicSummary(listOf(sem1, sem2))
        assertEquals(4.50, summary.totalCredits, 0.001)
        assertEquals(2, summary.totalCourses)
        assertEquals(4.00, summary.cgpa, 0.001)
    }

    @Test
    fun progressMarks_breakdownAndSemesterSgpa_matchesUgcScale() {
        // Course 1: Attendance 7 + Quiz Avg (12, 15, 12 -> 13) + Presentation 8 + Assignment 5 + Midterm 22 + Final 30 = 85 -> A+ (4.00)
        val c1 = ProgressCourse(
            id = "p1",
            courseCode = "CSE411",
            courseTitle = "Machine Learning",
            credit = 3.0,
            attendance = 7.0,
            quiz1 = 12.0,
            quiz2 = 15.0,
            quiz3 = 12.0,
            presentation = 8.0,
            assignment = 5.0,
            midterm = 22.0,
            finalExam = 30.0
        )
        // Course 2: Attendance 6 + Quiz Avg (10, 12 -> 11) + Presentation 6 + Assignment 4 + Midterm 18 + Final 27 = 72 -> A- (3.50)
        val c2 = ProgressCourse(
            id = "p2",
            courseCode = "CSE412",
            courseTitle = "Machine Learning Lab",
            credit = 1.5,
            attendance = 6.0,
            quiz1 = 10.0,
            quiz2 = 12.0,
            quiz3 = null,
            presentation = 6.0,
            assignment = 4.0,
            midterm = 18.0,
            finalExam = 27.0
        )

        assertEquals(13.0, CgpaCalculator.quizAverage(c1), 0.001)
        assertEquals(85.0, CgpaCalculator.totalMarks(c1), 0.001)
        assertEquals("A+", CgpaCalculator.progressCourseGrade(c1).grade)
        assertEquals(4.00, CgpaCalculator.progressCourseGrade(c1).point, 0.001)

        assertEquals(11.0, CgpaCalculator.quizAverage(c2), 0.001)
        assertEquals(72.0, CgpaCalculator.totalMarks(c2), 0.001)
        assertEquals("A-", CgpaCalculator.progressCourseGrade(c2).grade)
        assertEquals(3.50, CgpaCalculator.progressCourseGrade(c2).point, 0.001)

        val semSummary = CgpaCalculator.calculateProgressSemesterSummary(
            ProgressSemester(name = "Fall 2026", orderIndex = 0, courses = listOf(c1, c2))
        )
        // (3.0 * 4.00 + 1.5 * 3.50) / 4.5 = 17.25 / 4.5 = 3.8333...
        assertEquals(4.50, semSummary.totalCredits, 0.001)
        assertEquals(3.833, semSummary.sgpa, 0.01)
    }
}
