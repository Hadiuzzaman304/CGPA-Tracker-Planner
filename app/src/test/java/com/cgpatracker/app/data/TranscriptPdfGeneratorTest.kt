package com.cgpatracker.app.data

import com.cgpatracker.app.domain.model.Course
import com.cgpatracker.app.domain.model.DefaultSnapshot
import com.cgpatracker.app.domain.model.Semester
import com.cgpatracker.app.domain.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Test

class TranscriptPdfGeneratorTest {

    @Test
    fun `buildPdfFileName sanitizes student id and fallback cleanly`() {
        val withId = UserProfile(studentId = "232-15-901", userName = "Test User")
        assertEquals("CGPA_Transcript_232-15-901.pdf", TranscriptPdfGenerator.buildPdfFileName(withId))

        val withSpaces = UserProfile(studentId = "ID / 2025 #1", userName = "Test User")
        assertEquals("CGPA_Transcript_ID_2025_1.pdf", TranscriptPdfGenerator.buildPdfFileName(withSpaces))

        val blankUser = UserProfile()
        assertEquals("CGPA_Transcript_Student.pdf", TranscriptPdfGenerator.buildPdfFileName(blankUser))
    }

    @Test
    fun `buildTranscriptReportData orders semesters and calculates summary`() {
        val user = UserProfile(
            uid = "u1",
            universityName = "Daffodil International University",
            userName = "Test Student",
            studentId = "232-15-901",
            email = "student@example.edu"
        )
        val sem2 = Semester(
            id = "s2",
            name = "Spring 2024",
            orderIndex = 1,
            courses = listOf(
                Course(courseCode = "CSE122", courseTitle = "Data Structures", credit = 3.0, grade = "A", gradePoint = 3.75)
            )
        )
        val sem1 = Semester(
            id = "s1",
            name = "Fall 2023",
            orderIndex = 0,
            courses = listOf(
                Course(courseCode = "CSE111", courseTitle = "Intro to Computing", credit = 3.0, grade = "A+", gradePoint = 4.00)
            )
        )
        val snapshot = DefaultSnapshot(
            semesters = listOf(sem2, sem1),
            savedAtMillis = 1_700_000_000_000L
        )

        val report = TranscriptPdfGenerator.buildTranscriptReportData(
            user = user,
            snapshot = snapshot,
            nowMillis = 1_700_000_000_000L
        )

        assertEquals("Daffodil International University", report.universityName)
        assertEquals(2, report.semesters.size)
        assertEquals("Fall 2023", report.semesters[0].name)
        assertEquals("Spring 2024", report.semesters[1].name)
        assertEquals(6.0, report.overallSummary.totalCredits, 0.001)
        assertEquals(3.875, report.overallSummary.cgpa, 0.001)
    }
}
