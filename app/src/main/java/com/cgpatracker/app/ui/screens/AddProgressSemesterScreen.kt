package com.cgpatracker.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.cgpatracker.app.domain.logic.CgpaCalculator
import com.cgpatracker.app.domain.model.ProgressCourse
import com.cgpatracker.app.domain.model.ProgressSemester
import java.util.UUID

private data class ProgressCourseDraft(
    val id: String = UUID.randomUUID().toString(),
    val courseCode: String = "",
    val courseTitle: String = "",
    val creditText: String = "3.00",
    val original: ProgressCourse? = null
) {
    fun toProgressCourseOrNull(): ProgressCourse? {
        val credit = creditText.trim().toDoubleOrNull() ?: return null
        if (credit <= 0.0) return null
        val title = courseTitle.trim().ifBlank { courseCode.trim() }
        if (title.isBlank()) return null
        return (original ?: ProgressCourse(id = id, courseTitle = title)).copy(
            id = id,
            courseCode = courseCode.trim().uppercase(),
            courseTitle = title,
            credit = credit
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddProgressSemesterScreen(
    existingSemesterCount: Int,
    editingSemester: ProgressSemester? = null,
    onSave: (name: String, courses: List<ProgressCourse>) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var semesterName by remember(editingSemester?.id) {
        mutableStateOf(editingSemester?.name ?: "Semester ${existingSemesterCount + 1}")
    }
    var courseDrafts by remember(editingSemester?.id) {
        mutableStateOf(
            if (editingSemester != null && editingSemester.courses.isNotEmpty()) {
                editingSemester.courses.map { c ->
                    ProgressCourseDraft(
                        id = c.id,
                        courseCode = c.courseCode,
                        courseTitle = c.courseTitle,
                        creditText = CgpaCalculator.formatCredit(c.credit),
                        original = c
                    )
                }
            } else {
                listOf(ProgressCourseDraft())
            }
        )
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    val validCourses = remember(courseDrafts) {
        courseDrafts.mapNotNull { it.toProgressCourseOrNull() }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (editingSemester == null) "Add Progress Semester" else "Edit Progress Semester",
                        fontWeight = FontWeight.Bold
                    )
                },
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
                    Text(
                        text = "${validCourses.size} course(s) ready",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            val cleanName = semesterName.trim()
                            if (cleanName.isBlank()) {
                                validationError = "Please enter a semester name."
                                return@Button
                            }
                            val parsed = courseDrafts.map { it.toProgressCourseOrNull() }
                            val invalidIdx = parsed.indexOfFirst { it == null }
                            if (invalidIdx != -1) {
                                validationError = "Course ${invalidIdx + 1} needs a course name (or code) and credit greater than 0."
                                return@Button
                            }
                            onSave(cleanName, parsed.filterNotNull())
                            onBack()
                        }
                    ) {
                        Text("Save Semester")
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedTextField(
                    value = semesterName,
                    onValueChange = {
                        semesterName = it
                        validationError = null
                    },
                    label = { Text("Semester Name") },
                    placeholder = { Text("e.g. Fall 2026, 263") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            itemsIndexed(courseDrafts, key = { _, row -> row.id }) { index, row ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Course ${index + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (courseDrafts.size > 1) {
                                Surface(
                                    onClick = {
                                        courseDrafts = courseDrafts.toMutableList().also { it.removeAt(index) }
                                        validationError = null
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove Course",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier
                                            .padding(6.dp)
                                            .size(16.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = row.courseCode,
                                onValueChange = { code ->
                                    courseDrafts = courseDrafts.toMutableList().also {
                                        it[index] = row.copy(courseCode = code)
                                    }
                                    validationError = null
                                },
                                label = { Text("Code") },
                                placeholder = { Text("CSE411") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                modifier = Modifier.weight(0.35f)
                            )
                            OutlinedTextField(
                                value = row.courseTitle,
                                onValueChange = { title ->
                                    courseDrafts = courseDrafts.toMutableList().also {
                                        it[index] = row.copy(courseTitle = title)
                                    }
                                    validationError = null
                                },
                                label = { Text("Course Name") },
                                placeholder = { Text("e.g. Machine Learning") },
                                maxLines = 2,
                                modifier = Modifier.weight(0.65f)
                            )
                        }

                        OutlinedTextField(
                            value = row.creditText,
                            onValueChange = { cr ->
                                courseDrafts = courseDrafts.toMutableList().also {
                                    it[index] = row.copy(creditText = cr)
                                }
                                validationError = null
                            },
                            label = { Text("Credit") },
                            placeholder = { Text("3.00") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            if (validationError != null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = validationError!!,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            item {
                FilledTonalButton(
                    onClick = {
                        courseDrafts = courseDrafts + ProgressCourseDraft()
                        validationError = null
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Course")
                }
            }
        }
    }
}
