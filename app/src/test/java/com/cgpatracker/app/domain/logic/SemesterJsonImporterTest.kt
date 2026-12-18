package com.cgpatracker.app.domain.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SemesterJsonImporterTest {

    @Test
    fun parse_multiSemesterWrappedJsonWithMarkdownFences_succeeds() {
        val raw = """
            ```json
            {
              "semesters": [
                {
                  "semesterName": "Fall 2023",
                  "courses": [
                    {
                      "courseCode": "MAT101",
                      "courseTitle": "Mathematics-I",
                      "credit": 3.0,
                      "grade": "B-",
                      "gradePoint": 2.75
                    }
                  ]
                },
                {
                  "semesterName": "Spring 2024",
                  "courses": [
                    {
                      "courseCode": "CSE124",
                      "courseTitle": "Data Structure Lab",
                      "credit": 1.5,
                      "grade": "A+",
                      "gradePoint": 4.00
                    }
                  ]
                }
              ]
            }
            ```
        """.trimIndent()

        val result = SemesterJsonImporter.parse(raw)
        assertTrue(result is JsonImportResult.Success)
        val success = result as JsonImportResult.Success
        assertEquals(2, success.semesters.size)
        assertEquals("Fall 2023", success.semesters[0].name)
        assertEquals(2.75, success.semesters[0].courses[0].gradePoint, 0.001)
        assertEquals("Spring 2024", success.semesters[1].name)
        assertEquals(1.5, success.semesters[1].courses[0].credit, 0.001)
    }

    @Test
    fun parse_topLevelArrayWithAliases_succeeds() {
        val raw = """
            [
              {
                "semester": "Summer 2025",
                "courses": [
                  {
                    "code": "CSE311",
                    "title": "Database Management System",
                    "credits": 3.0,
                    "grade": "A"
                  }
                ]
              }
            ]
        """.trimIndent()

        val result = SemesterJsonImporter.parse(raw)
        assertTrue(result is JsonImportResult.Success)
        val course = (result as JsonImportResult.Success).semesters.first().courses.first()
        assertEquals("A", course.grade)
        assertEquals(3.75, course.gradePoint, 0.001)
    }

    @Test
    fun parse_invalidJson_returnsError() {
        val result = SemesterJsonImporter.parse("{ broken json ")
        assertTrue(result is JsonImportResult.Error)
    }
}
