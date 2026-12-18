package com.cgpatracker.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.cgpatracker.app.domain.model.Course
import com.cgpatracker.app.domain.model.GradeScaleItem
import com.cgpatracker.app.domain.model.UgcGradingScale
import java.util.UUID

data class EditableCourseRow(
    val id: String = UUID.randomUUID().toString(),
    val courseCode: String = "",
    val courseTitle: String = "",
    val creditText: String = "3.00",
    val gradeItem: GradeScaleItem = UgcGradingScale.entries.first()
) {
    fun toCourseOrNull(): Course? {
        val credit = creditText.trim().toDoubleOrNull() ?: return null
        if (credit <= 0.0) return null
        val title = courseTitle.trim().ifBlank { courseCode.trim() }
        if (title.isBlank()) return null
        return Course(
            id = id,
            courseCode = courseCode.trim().uppercase(),
            courseTitle = title,
            credit = credit,
            grade = gradeItem.grade,
            gradePoint = gradeItem.point
        )
    }

    companion object {
        fun fromCourse(course: Course): EditableCourseRow {
            val matchedGrade = UgcGradingScale.findByGrade(course.grade)
                ?: UgcGradingScale.findNearestByPoint(course.gradePoint)
            return EditableCourseRow(
                id = course.id,
                courseCode = course.courseCode,
                courseTitle = course.courseTitle,
                creditText = CgpaCalculator.formatCredit(course.credit),
                gradeItem = matchedGrade
            )
        }
    }
}

@Composable
fun InlineSemesterEditorList(
    contentPadding: PaddingValues,
    semesterName: String,
    onSemesterNameChange: (String) -> Unit,
    rows: List<EditableCourseRow>,
    onRowChange: (index: Int, updated: EditableCourseRow) -> Unit,
    onRemoveRow: (index: Int) -> Unit,
    onAddRow: () -> Unit,
    validationError: String?
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = semesterName,
                onValueChange = onSemesterNameChange,
                label = { Text("Semester Name") },
                placeholder = { Text("e.g. Spring 2025, 251") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        itemsIndexed(rows, key = { _, row -> row.id }) { index, row ->
            EditableCourseRowCard(
                index = index,
                row = row,
                canDelete = rows.size > 1,
                onChange = { updated -> onRowChange(index, updated) },
                onDelete = { onRemoveRow(index) }
            )
        }

        if (validationError != null) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = validationError,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        item {
            FilledTonalButton(
                onClick = onAddRow,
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

        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun EditableCourseRowCard(
    index: Int,
    row: EditableCourseRow,
    canDelete: Boolean,
    onChange: (EditableCourseRow) -> Unit,
    onDelete: () -> Unit
) {
    var gradeMenuExpanded by remember { mutableStateOf(false) }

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
                if (canDelete) {
                    Surface(
                        onClick = onDelete,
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
                    onValueChange = { onChange(row.copy(courseCode = it)) },
                    label = { Text("Code") },
                    placeholder = { Text("CSE112") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.weight(0.36f)
                )
                OutlinedTextField(
                    value = row.courseTitle,
                    onValueChange = { onChange(row.copy(courseTitle = it)) },
                    label = { Text("Course Name") },
                    placeholder = { Text("e.g. Algorithms") },
                    singleLine = false,
                    maxLines = 2,
                    modifier = Modifier.weight(0.64f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = row.creditText,
                    onValueChange = { onChange(row.copy(creditText = it)) },
                    label = { Text("Cr") },
                    placeholder = { Text("3.0") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(0.34f)
                )

                Box(modifier = Modifier.weight(0.66f)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { gradeMenuExpanded = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 15.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "Grade & Point",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${row.gradeItem.grade}  (${CgpaCalculator.formatGpa(row.gradeItem.point)})",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ArrowDropDown,
                                contentDescription = "Select Grade"
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = gradeMenuExpanded,
                        onDismissRequest = { gradeMenuExpanded = false }
                    ) {
                        UgcGradingScale.entries.forEach { item ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "${item.grade} (${CgpaCalculator.formatGpa(item.point)}) · ${item.marksRange} — ${item.remarks}",
                                        fontWeight = if (item == row.gradeItem) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    onChange(row.copy(gradeItem = item))
                                    gradeMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
