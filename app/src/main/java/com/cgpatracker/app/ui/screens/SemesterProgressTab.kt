package com.cgpatracker.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.cgpatracker.app.domain.logic.CgpaCalculator
import com.cgpatracker.app.domain.model.ProgressCourse
import com.cgpatracker.app.domain.model.ProgressSemester
import com.cgpatracker.app.ui.components.GradeBadge
import com.cgpatracker.app.ui.components.RoundedRectGpaBadge
import com.cgpatracker.app.ui.theme.GoldenAmber

@Composable
fun SemesterProgressTab(
    progressSemesters: List<ProgressSemester>,
    onAddSemester: () -> Unit,
    onEditSemester: (ProgressSemester) -> Unit,
    onDeleteSemester: (semesterId: String) -> Unit,
    onUpdateCourse: (semesterId: String, updatedCourse: ProgressCourse) -> Unit,
    onDeleteCourse: (semesterId: String, courseId: String) -> Unit
) {
    var expandedCourseIds by remember { mutableStateOf(setOf<String>()) }
    var deletingSemester by remember { mutableStateOf<ProgressSemester?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Semester Progress",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Track ongoing course marks out of 100 and live SGPA",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(10.dp))
                Button(
                    onClick = onAddSemester,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Semester")
                }
            }
        }

        if (progressSemesters.isEmpty()) {
            item {
                EmptyProgressCard(onAddSemester = onAddSemester)
            }
        } else {
            // Newly added semesters always appear on TOP of previous ones
            val orderedTopFirst = progressSemesters.sortedByDescending { it.orderIndex }
            items(orderedTopFirst, key = { it.id }) { semester ->
                ProgressSemesterCard(
                    semester = semester,
                    expandedCourseIds = expandedCourseIds,
                    onToggleCourseExpand = { courseId ->
                        expandedCourseIds = if (courseId in expandedCourseIds) {
                            expandedCourseIds - courseId
                        } else {
                            expandedCourseIds + courseId
                        }
                    },
                    onEditSemester = { onEditSemester(semester) },
                    onDeleteSemester = { deletingSemester = semester },
                    onUpdateCourse = { updated -> onUpdateCourse(semester.id, updated) },
                    onDeleteCourse = { courseId -> onDeleteCourse(semester.id, courseId) }
                )
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    deletingSemester?.let { sem ->
        AlertDialog(
            onDismissRequest = { deletingSemester = null },
            title = { Text("Delete Progress Semester?") },
            text = { Text("Remove \"${sem.name}\" and all ${sem.courses.size} course(s)?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSemester(sem.id)
                        deletingSemester = null
                    }
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingSemester = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun EmptyProgressCard(onAddSemester: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.TrendingUp,
                contentDescription = null,
                modifier = Modifier.size(44.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Track Your Current Semester",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Add a semester with its courses, then enter Attendance, Quiz 1–3, Presentation, Assignment, Midterm, and Final marks to watch each course grade and semester SGPA update live.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Button(onClick = onAddSemester) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add First Semester")
            }
        }
    }
}

@Composable
private fun ProgressSemesterCard(
    semester: ProgressSemester,
    expandedCourseIds: Set<String>,
    onToggleCourseExpand: (String) -> Unit,
    onEditSemester: () -> Unit,
    onDeleteSemester: () -> Unit,
    onUpdateCourse: (ProgressCourse) -> Unit,
    onDeleteCourse: (String) -> Unit
) {
    val semSummary = remember(semester) {
        CgpaCalculator.calculateProgressSemesterSummary(semester)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Semester Header with Edit/Delete below info (left) & SGPA progress badge (right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = semester.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${semSummary.courseCount} courses · ${CgpaCalculator.formatCredit(semSummary.totalCredits)} credits",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = onEditSemester,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Edit,
                                contentDescription = "Edit Semester Courses",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onDeleteSemester,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete Semester",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                Spacer(Modifier.width(12.dp))

                RoundedRectGpaBadge(
                    label = "SGPA",
                    gpaValue = semSummary.sgpa,
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    trackColor = MaterialTheme.colorScheme.outlineVariant,
                    progressColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (semester.courses.isEmpty()) {
                Text(
                    text = "No courses in this semester. Tap the edit icon to add courses.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                semester.courses.forEachIndexed { idx, course ->
                    ProgressCourseRow(
                        course = course,
                        expanded = course.id in expandedCourseIds,
                        canDelete = semester.courses.size > 1,
                        onToggleExpand = { onToggleCourseExpand(course.id) },
                        onUpdateCourse = onUpdateCourse,
                        onDeleteCourse = { onDeleteCourse(course.id) }
                    )
                    if (idx < semester.courses.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressCourseRow(
    course: ProgressCourse,
    expanded: Boolean,
    canDelete: Boolean,
    onToggleExpand: () -> Unit,
    onUpdateCourse: (ProgressCourse) -> Unit,
    onDeleteCourse: () -> Unit
) {
    val totalMarks = remember(course) { CgpaCalculator.totalMarks(course) }
    val gradeItem = remember(totalMarks) { CgpaCalculator.progressCourseGrade(course) }
    val marksFraction by animateFloatAsState(
        targetValue = (totalMarks / 100.0).toFloat().coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 350),
        label = "courseMarksProgress"
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Line 1: Course code & title on left + Grade badge & Edit toggle on right
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (course.courseCode.isNotBlank()) {
                    Text(
                        text = course.courseCode,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = course.courseTitle,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.width(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                GradeBadge(grade = gradeItem.grade, gradePoint = gradeItem.point)
                Surface(
                    onClick = onToggleExpand,
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.Edit,
                        contentDescription = if (expanded) "Collapse Marks" else "Edit Marks",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(6.dp)
                            .size(16.dp)
                    )
                }
            }
        }

        // Line 2: Marks __/100 on left & "__ marks needed for A+" on right (under grade)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Marks: ${CgpaCalculator.formatMarks(totalMarks)} / 100 · ${CgpaCalculator.formatCredit(course.credit)} cr",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            val neededText = if (gradeItem.grade == "A+") {
                "A+ Achieved"
            } else {
                val needed = (80.0 - totalMarks).coerceAtLeast(0.0)
                "${CgpaCalculator.formatMarks(needed)} marks needed for A+"
            }
            Text(
                text = neededText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        // Progress bar under course name showing obtained marks out of 100
        LinearProgressIndicator(
            progress = { marksFraction },
            color = if (totalMarks >= 80.0) GoldenAmber else MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(6.dp))
        )

        // Unfolded assessment marks editor (no % anywhere)
        AnimatedVisibility(visible = expanded) {
            CourseMarksUnfoldedPanel(
                course = course,
                canDelete = canDelete,
                onUpdateCourse = onUpdateCourse,
                onDeleteCourse = onDeleteCourse,
                onCollapse = onToggleExpand
            )
        }
    }
}

@Composable
private fun CourseMarksUnfoldedPanel(
    course: ProgressCourse,
    canDelete: Boolean,
    onUpdateCourse: (ProgressCourse) -> Unit,
    onDeleteCourse: () -> Unit,
    onCollapse: () -> Unit
) {
    var attendanceText by remember(course.id) { mutableStateOf(formatEditableMark(course.attendance)) }
    var assignmentText by remember(course.id) { mutableStateOf(formatEditableMark(course.assignment)) }
    var quiz1Text by remember(course.id) { mutableStateOf(formatEditableMark(course.quiz1)) }
    var quiz2Text by remember(course.id) { mutableStateOf(formatEditableMark(course.quiz2)) }
    var quiz3Text by remember(course.id) { mutableStateOf(formatEditableMark(course.quiz3)) }
    var presentationText by remember(course.id) { mutableStateOf(formatEditableMark(course.presentation)) }
    var midtermText by remember(course.id) { mutableStateOf(formatEditableMark(course.midterm)) }
    var finalText by remember(course.id) { mutableStateOf(formatEditableMark(course.finalExam)) }

    val quizAvg = remember(course) { CgpaCalculator.quizAverage(course) }
    val totalMarks = remember(course) { CgpaCalculator.totalMarks(course) }
    val gradeItem = remember(totalMarks) { CgpaCalculator.progressCourseGrade(course) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Assessment Marks",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Quiz Avg: ${CgpaCalculator.formatMarks(quizAvg)} / 15",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Attendance (max 7) & Assignment (max 5)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MarkField(
                    label = "Attendance (max 7)",
                    value = attendanceText,
                    maxMark = 7.0,
                    onValueChange = { raw, parsed ->
                        attendanceText = raw
                        onUpdateCourse(course.copy(attendance = parsed))
                    },
                    modifier = Modifier.weight(1f)
                )
                MarkField(
                    label = "Assignment (max 5)",
                    value = assignmentText,
                    maxMark = 5.0,
                    onValueChange = { raw, parsed ->
                        assignmentText = raw
                        onUpdateCourse(course.copy(assignment = parsed))
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            // Quiz 1, Quiz 2, Quiz 3 (each max 15)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MarkField(
                    label = "Quiz 1 (15)",
                    value = quiz1Text,
                    maxMark = 15.0,
                    onValueChange = { raw, parsed ->
                        quiz1Text = raw
                        onUpdateCourse(course.copy(quiz1 = parsed))
                    },
                    modifier = Modifier.weight(1f)
                )
                MarkField(
                    label = "Quiz 2 (15)",
                    value = quiz2Text,
                    maxMark = 15.0,
                    onValueChange = { raw, parsed ->
                        quiz2Text = raw
                        onUpdateCourse(course.copy(quiz2 = parsed))
                    },
                    modifier = Modifier.weight(1f)
                )
                MarkField(
                    label = "Quiz 3 (15)",
                    value = quiz3Text,
                    maxMark = 15.0,
                    onValueChange = { raw, parsed ->
                        quiz3Text = raw
                        onUpdateCourse(course.copy(quiz3 = parsed))
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            // Presentation (max 8) & Midterm (max 25)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MarkField(
                    label = "Presentation (max 8)",
                    value = presentationText,
                    maxMark = 8.0,
                    onValueChange = { raw, parsed ->
                        presentationText = raw
                        onUpdateCourse(course.copy(presentation = parsed))
                    },
                    modifier = Modifier.weight(1f)
                )
                MarkField(
                    label = "Midterm (max 25)",
                    value = midtermText,
                    maxMark = 25.0,
                    onValueChange = { raw, parsed ->
                        midtermText = raw
                        onUpdateCourse(course.copy(midterm = parsed))
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            // Final Examination (max 40)
            MarkField(
                label = "Final Examination (max 40)",
                value = finalText,
                maxMark = 40.0,
                onValueChange = { raw, parsed ->
                    finalText = raw
                    onUpdateCourse(course.copy(finalExam = parsed))
                },
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (canDelete) {
                    TextButton(onClick = onDeleteCourse) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Remove Course", color = MaterialTheme.colorScheme.error)
                    }
                } else {
                    Text(
                        text = "Total: ${CgpaCalculator.formatMarks(totalMarks)} / 100 (${gradeItem.grade})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                TextButton(onClick = onCollapse) {
                    Text("Done")
                }
            }
        }
    }
}

@Composable
private fun MarkField(
    label: String,
    value: String,
    maxMark: Double,
    onValueChange: (raw: String, clamped: Double?) -> Unit,
    modifier: Modifier = Modifier
) {
    val parsedRaw = value.trim().toDoubleOrNull()
    val overLimit = parsedRaw != null && (parsedRaw < 0.0 || parsedRaw > maxMark)

    OutlinedTextField(
        value = value,
        onValueChange = { next ->
            val trimmed = next.trim()
            val num = trimmed.toDoubleOrNull()
            val clamped = when {
                trimmed.isEmpty() -> null
                num != null -> num.coerceIn(0.0, maxMark)
                else -> return@OutlinedTextField
            }
            onValueChange(next, clamped)
        },
        label = { Text(label, maxLines = 1) },
        isError = overLimit,
        supportingText = if (overLimit) {
            { Text("Max ${CgpaCalculator.formatMarks(maxMark)}") }
        } else {
            null
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier
    )
}

private fun formatEditableMark(value: Double?): String {
    if (value == null) return ""
    return if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
}
