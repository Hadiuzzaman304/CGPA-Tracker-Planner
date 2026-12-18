package com.cgpatracker.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cgpatracker.app.domain.logic.CgpaCalculator
import com.cgpatracker.app.domain.model.Semester
import com.cgpatracker.app.ui.components.EditableCourseRow
import com.cgpatracker.app.ui.components.InlineSemesterEditorList

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditSemesterScreen(
    semester: Semester,
    allSemesters: List<Semester>,
    onSaveSemester: (Semester) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var semesterName by remember(semester.id) { mutableStateOf(semester.name) }
    var rows by remember(semester.id) {
        mutableStateOf(
            if (semester.courses.isEmpty()) {
                listOf(EditableCourseRow())
            } else {
                semester.courses.map { EditableCourseRow.fromCourse(it) }
            }
        )
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    val validDraftCourses = remember(rows) {
        rows.mapNotNull { it.toCourseOrNull() }
    }
    val liveSemSummary = remember(semesterName, validDraftCourses) {
        CgpaCalculator.calculateSemesterSummary(
            Semester(id = semester.id, name = semesterName, courses = validDraftCourses)
        )
    }
    val liveOverallCgpa = remember(allSemesters, semester, semesterName, validDraftCourses) {
        val simulatedList = allSemesters.map { item ->
            if (item.id == semester.id) {
                item.copy(name = semesterName, courses = validDraftCourses)
            } else {
                item
            }
        }
        CgpaCalculator.calculateAcademicSummary(simulatedList).cgpa
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Edit Semester", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "SGPA: ${CgpaCalculator.formatGpa(liveSemSummary.sgpa)} · CGPA: ${CgpaCalculator.formatGpa(liveOverallCgpa)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${validDraftCourses.size} courses · ${CgpaCalculator.formatCredit(liveSemSummary.totalCredits)} cr",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = {
                            val cleanName = semesterName.trim()
                            if (cleanName.isBlank()) {
                                validationError = "Please enter a semester name."
                                return@Button
                            }
                            val parsed = rows.map { it.toCourseOrNull() }
                            val firstInvalidIdx = parsed.indexOfFirst { it == null }
                            if (firstInvalidIdx != -1) {
                                validationError = "Course ${firstInvalidIdx + 1} needs a course name (or code) and valid credit > 0."
                                return@Button
                            }
                            onSaveSemester(
                                semester.copy(
                                    name = cleanName,
                                    courses = parsed.filterNotNull()
                                )
                            )
                            onBack()
                        }
                    ) {
                        Text("Save Semester")
                    }
                }
            }
        }
    ) { innerPadding ->
        InlineSemesterEditorList(
            contentPadding = innerPadding,
            semesterName = semesterName,
            onSemesterNameChange = {
                semesterName = it
                validationError = null
            },
            rows = rows,
            onRowChange = { index, updated ->
                rows = rows.toMutableList().also { it[index] = updated }
                validationError = null
            },
            onRemoveRow = { index ->
                if (rows.size > 1) {
                    rows = rows.toMutableList().also { it.removeAt(index) }
                    validationError = null
                }
            },
            onAddRow = {
                rows = rows + EditableCourseRow()
                validationError = null
            },
            validationError = validationError
        )
    }
}
