package com.cgpatracker.app.domain.logic

import com.cgpatracker.app.domain.model.Course
import com.cgpatracker.app.domain.model.Semester
import com.cgpatracker.app.domain.model.UgcGradingScale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import java.util.UUID

sealed interface JsonImportResult {
    data class Success(
        val semesters: List<Semester>,
        val warnings: List<String> = emptyList()
    ) : JsonImportResult

    data class Error(val message: String) : JsonImportResult
}

object SemesterJsonImporter {

    private val jsonParser = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    val AI_EXTRACTION_PROMPT: String = """
        Extract all academic semester results from the attached semester result image(s) into valid JSON ONLY (no extra explanation) using this exact structure:

        {
          "semesters": [
            {
              "semesterName": "Fall 2023",
              "courses": [
                {
                  "courseCode": "CSE112",
                  "courseTitle": "Computer Fundamentals",
                  "credit": 3.0,
                  "grade": "A+",
                  "gradePoint": 4.00
                }
              ]
            }
          ]
        }

        Rules:
        1. If multiple semester images are attached, include every semester in chronological order inside the "semesters" array.
        2. Use exact courseCode, courseTitle, credit (number), grade (string), and gradePoint (number) from the transcript.
        3. UGC Grading Scale reference: A+=4.00, A=3.75, A-=3.50, B+=3.25, B=3.00, B-=2.75, C+=2.50, C=2.25, D=2.00, F=0.00.
        4. Output pure JSON only.
    """.trimIndent()

    val SAMPLE_JSON: String = """
        {
          "semesters": [
            {
              "semesterName": "Fall 2024",
              "courses": [
                {
                  "courseCode": "CSE112",
                  "courseTitle": "Computer Fundamentals",
                  "credit": 3.0,
                  "grade": "A+",
                  "gradePoint": 4.00
                },
                {
                  "courseCode": "MAT101",
                  "courseTitle": "Mathematics I",
                  "credit": 3.0,
                  "grade": "B-",
                  "gradePoint": 2.75
                },
                {
                  "courseCode": "CSE114",
                  "courseTitle": "Programming Lab",
                  "credit": 1.5,
                  "grade": "A",
                  "gradePoint": 3.75
                }
              ]
            },
            {
              "semesterName": "Spring 2025",
              "courses": [
                {
                  "courseCode": "CSE123",
                  "courseTitle": "Data Structure",
                  "credit": 3.0,
                  "grade": "A-",
                  "gradePoint": 3.50
                },
                {
                  "courseCode": "ENG102",
                  "courseTitle": "Writing and Comprehension",
                  "credit": 3.0,
                  "grade": "B",
                  "gradePoint": 3.00
                }
              ]
            }
          ]
        }
    """.trimIndent()

    fun parse(rawInput: String, startingOrderIndex: Int = 0): JsonImportResult {
        val cleaned = stripMarkdownCodeFences(rawInput.trim())
        if (cleaned.isBlank()) {
            return JsonImportResult.Error("JSON input is empty. Paste JSON or load a .json file.")
        }

        val root: JsonElement = try {
            jsonParser.parseToJsonElement(cleaned)
        } catch (e: Exception) {
            return JsonImportResult.Error("Invalid JSON syntax: ${e.localizedMessage ?: "unable to parse"}")
        }

        val semesterObjects: List<JsonObject> = when (root) {
            is JsonArray -> root.mapIndexed { idx, el ->
                el as? JsonObject
                    ?: return JsonImportResult.Error("Item #${idx + 1} in the JSON array must be a semester object.")
            }
            is JsonObject -> {
                val semestersProp = root["semesters"] ?: root["data"] ?: root["results"]
                when {
                    semestersProp is JsonArray -> semestersProp.mapIndexed { idx, el ->
                        el as? JsonObject
                            ?: return JsonImportResult.Error("Semester #${idx + 1} must be a JSON object.")
                    }
                    root["courses"] is JsonArray -> listOf(root)
                    else -> return JsonImportResult.Error(
                        "Expected {\"semesters\": [...]} or an array of semester objects."
                    )
                }
            }
            else -> return JsonImportResult.Error("Root JSON value must be an object or an array.")
        }

        if (semesterObjects.isEmpty()) {
            return JsonImportResult.Error("No semesters found in the JSON payload.")
        }

        val parsedSemesters = mutableListOf<Semester>()
        val warnings = mutableListOf<String>()

        semesterObjects.forEachIndexed { semIdx, semObj ->
            val semesterName = semObj.firstString("semesterName", "semester", "name", "title")
                ?.takeIf { it.isNotBlank() }
                ?: "Semester ${startingOrderIndex + semIdx + 1}"

            val coursesArray = semObj["courses"] as? JsonArray
                ?: return JsonImportResult.Error("Semester \"$semesterName\" is missing a \"courses\" array.")

            if (coursesArray.isEmpty()) {
                warnings.add("Semester \"$semesterName\" has 0 courses.")
            }

            val parsedCourses = mutableListOf<Course>()
            coursesArray.forEachIndexed { courseIdx, courseEl ->
                val courseObj = courseEl as? JsonObject
                    ?: return JsonImportResult.Error(
                        "Course #${courseIdx + 1} in \"$semesterName\" must be an object."
                    )

                val code = courseObj.firstString("courseCode", "code", "course_code").orEmpty().trim()
                val title = courseObj.firstString("courseTitle", "title", "name", "courseName", "course_title")
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: code.takeIf { it.isNotBlank() }
                    ?: return JsonImportResult.Error(
                        "Course #${courseIdx + 1} in \"$semesterName\" needs a courseTitle or courseCode."
                    )

                val credit = courseObj.firstDouble("credit", "credits", "creditHours")
                    ?.takeIf { it > 0.0 && it <= 30.0 }
                    ?: return JsonImportResult.Error(
                        "Course \"$title\" in \"$semesterName\" has an invalid credit value."
                    )

                val rawGrade = courseObj.firstString("grade", "letterGrade", "letter_grade")
                val rawPoint = courseObj.firstDouble("gradePoint", "point", "grade_point", "gpa")

                val resolvedScale = when {
                    rawGrade != null -> UgcGradingScale.findByGrade(rawGrade)
                    rawPoint != null -> UgcGradingScale.findNearestByPoint(rawPoint)
                    else -> null
                }

                val finalPoint = rawPoint?.coerceIn(0.0, 4.0) ?: resolvedScale?.point
                    ?: return JsonImportResult.Error(
                        "Course \"$title\" in \"$semesterName\" needs a valid grade or gradePoint."
                    )
                val finalGrade = resolvedScale?.grade ?: UgcGradingScale.findNearestByPoint(finalPoint).grade

                parsedCourses.add(
                    Course(
                        id = UUID.randomUUID().toString(),
                        courseCode = code,
                        courseTitle = title,
                        credit = credit,
                        grade = finalGrade,
                        gradePoint = finalPoint
                    )
                )
            }

            parsedSemesters.add(
                Semester(
                    id = UUID.randomUUID().toString(),
                    name = semesterName,
                    orderIndex = startingOrderIndex + semIdx,
                    courses = parsedCourses
                )
            )
        }

        return JsonImportResult.Success(parsedSemesters, warnings)
    }

    private fun stripMarkdownCodeFences(input: String): String {
        if (!input.startsWith("```")) return input
        val lines = input.lines()
        if (lines.size < 2) return input
        val body = lines.drop(1)
            .let { if (it.lastOrNull()?.trim() == "```") it.dropLast(1) else it }
        return body.joinToString("\n").trim()
    }

    private fun JsonObject.firstString(vararg keys: String): String? {
        for (key in keys) {
            val primitive = this[key] as? JsonPrimitive ?: continue
            if (primitive.isString) return primitive.content
        }
        return null
    }

    private fun JsonObject.firstDouble(vararg keys: String): Double? {
        for (key in keys) {
            val primitive = this[key] as? JsonPrimitive ?: continue
            primitive.doubleOrNull?.let { return it }
            primitive.content.toDoubleOrNull()?.let { return it }
        }
        return null
    }
}
