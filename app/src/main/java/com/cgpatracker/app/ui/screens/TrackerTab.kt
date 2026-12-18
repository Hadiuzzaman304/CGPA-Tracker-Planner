package com.cgpatracker.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cgpatracker.app.domain.logic.CgpaCalculator
import com.cgpatracker.app.domain.model.AcademicSummary
import com.cgpatracker.app.domain.model.Course
import com.cgpatracker.app.domain.model.DefaultSnapshot
import com.cgpatracker.app.domain.model.Semester
import com.cgpatracker.app.domain.model.UgcGradingScale
import com.cgpatracker.app.domain.model.UserProfile
import com.cgpatracker.app.ui.components.GradeBadge
import com.cgpatracker.app.ui.components.RoundedRectGpaBadge
import com.cgpatracker.app.ui.theme.FlameRed
import com.cgpatracker.app.ui.theme.GoldenAmber
import com.cgpatracker.app.ui.theme.WarmOrange
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

@Composable
fun TrackerTab(
    user: UserProfile,
    summary: AcademicSummary,
    semesters: List<Semester>,
    defaultSnapshot: DefaultSnapshot?,
    onOpenAddImport: () -> Unit,
    onSaveAsDefault: () -> Unit,
    onRestoreToDefault: () -> Unit,
    onOpenEditSemester: (Semester) -> Unit,
    onDeleteSemester: (semesterId: String) -> Unit,
    onUpdateCourse: (semesterId: String, course: Course) -> Unit
) {
    var expandedSemesterIds by remember { mutableStateOf(setOf<String>()) }
    var showSaveConfirm by remember { mutableStateOf(false) }
    var showRestoreConfirm by remember { mutableStateOf(false) }
    var deletingSemester by remember { mutableStateOf<Semester?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Greeting + Overall CGPA Card with Rounded-Rect Progress Bar
        item {
            GreetingCgpaCard(user = user, summary = summary)
        }

        // 2. Three Action Options: Add/Import, Save as Default, Restore to Default
        item {
            ActionOptionsSection(
                hasSemesters = semesters.isNotEmpty(),
                defaultSnapshot = defaultSnapshot,
                onAddImport = onOpenAddImport,
                onSaveDefaultClick = { showSaveConfirm = true },
                onRestoreDefaultClick = { showRestoreConfirm = true }
            )
        }

        // 3. Semesters Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Semesters (${semesters.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (semesters.isNotEmpty()) {
                    val allExpanded = semesters.all { it.id in expandedSemesterIds }
                    TextButton(
                        onClick = {
                            expandedSemesterIds = if (allExpanded) {
                                emptySet()
                            } else {
                                semesters.map { it.id }.toSet()
                            }
                        }
                    ) {
                        Text(if (allExpanded) "Collapse All" else "Expand All")
                    }
                }
            }
        }

        // 4. Empty State or Semester List
        if (semesters.isEmpty()) {
            item {
                EmptySemestersCard(onAddImport = onOpenAddImport)
            }
        } else {
            val orderedSemesters = semesters.sortedBy { it.orderIndex }
            items(orderedSemesters, key = { it.id }) { semester ->
                val isExpanded = semester.id in expandedSemesterIds
                SemesterCard(
                    semester = semester,
                    expanded = isExpanded,
                    onToggleExpand = {
                        expandedSemesterIds = if (isExpanded) {
                            expandedSemesterIds - semester.id
                        } else {
                            expandedSemesterIds + semester.id
                        }
                    },
                    onOpenEditSemester = { onOpenEditSemester(semester) },
                    onDeleteSemester = { deletingSemester = semester },
                    onUpdateCourse = { updated -> onUpdateCourse(semester.id, updated) }
                )
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showSaveConfirm) {
        AlertDialog(
            onDismissRequest = { showSaveConfirm = false },
            title = { Text("Save as Default Result?") },
            text = {
                Text(
                    "This saves your current ${semesters.size} semester(s) (CGPA ${CgpaCalculator.formatGpa(summary.cgpa)}) as your default baseline. Goal Planner retake suggestions also use your saved default result."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSaveConfirm = false
                        onSaveAsDefault()
                    }
                ) {
                    Text("Save Default")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showRestoreConfirm && defaultSnapshot != null) {
        val snapSummary = remember(defaultSnapshot) {
            CgpaCalculator.calculateAcademicSummary(defaultSnapshot.semesters)
        }
        AlertDialog(
            onDismissRequest = { showRestoreConfirm = false },
            title = { Text("Restore to Default?") },
            text = {
                Text(
                    "Replace current semesters with your saved default (${defaultSnapshot.semesters.size} semesters · CGPA ${CgpaCalculator.formatGpa(snapSummary.cgpa)})?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRestoreConfirm = false
                        onRestoreToDefault()
                    }
                ) {
                    Text("Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    deletingSemester?.let { sem ->
        AlertDialog(
            onDismissRequest = { deletingSemester = null },
            title = { Text("Delete Semester?") },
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
private fun GreetingCgpaCard(
    user: UserProfile,
    summary: AcademicSummary
) {
    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(FlameRed, WarmOrange)
                    )
                )
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$greeting,",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                        Text(
                            text = user.userName.ifBlank { user.studentId },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitle = listOfNotNull(
                            user.universityName.takeIf { it.isNotBlank() },
                            "ID: ${user.studentId}".takeIf { user.studentId.isNotBlank() }
                        ).joinToString(" · ")
                        if (subtitle.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.85f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(Modifier.width(12.dp))

                    // Current rounded-rectangle CGPA box with progress bar traced around its perimeter
                    RoundedRectGpaBadge(
                        label = "CGPA",
                        gpaValue = summary.cgpa,
                        containerColor = Color.White.copy(alpha = 0.16f),
                        trackColor = Color.White.copy(alpha = 0.25f),
                        progressColor = GoldenAmber,
                        contentColor = Color.White,
                        labelColor = Color.White.copy(alpha = 0.9f),
                        horizontalPadding = 18.dp,
                        verticalPadding = 12.dp
                    )
                }

                // 3 Stat Tiles: Completed Semesters, Total Courses, Total Credits
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HeroStatTile(
                        label = "Semesters",
                        value = summary.completedSemesters.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    HeroStatTile(
                        label = "Courses",
                        value = summary.totalCourses.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    HeroStatTile(
                        label = "Total Credits",
                        value = CgpaCalculator.formatCredit(summary.totalCredits),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.16f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ActionOptionsSection(
    hasSemesters: Boolean,
    defaultSnapshot: DefaultSnapshot?,
    onAddImport: () -> Unit,
    onSaveDefaultClick: () -> Unit,
    onRestoreDefaultClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = onAddImport,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Add / Import Semester (Manual or JSON)")
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FilledTonalButton(
                onClick = onSaveDefaultClick,
                enabled = hasSemesters,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save as Default", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            OutlinedButton(
                onClick = onRestoreDefaultClick,
                enabled = defaultSnapshot != null,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
            ) {
                Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Restore Default", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        if (defaultSnapshot != null) {
            val snapSummary = remember(defaultSnapshot) {
                CgpaCalculator.calculateAcademicSummary(defaultSnapshot.semesters)
            }
            val formattedTime = remember(defaultSnapshot.savedAtMillis) {
                DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                    .format(Date(defaultSnapshot.savedAtMillis))
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 4.dp)
            ) {
                Icon(
                    Icons.Rounded.BookmarkAdded,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Default saved ($formattedTime · CGPA ${CgpaCalculator.formatGpa(snapSummary.cgpa)})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EmptySemestersCard(onAddImport: () -> Unit) {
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
                Icons.Rounded.School,
                contentDescription = null,
                modifier = Modifier.size(44.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "No Semesters Added Yet",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Add your semesters manually or copy our AI prompt to convert your result screenshots into JSON for instant multi-semester import.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Button(onClick = onAddImport) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add / Import First Semester")
            }
        }
    }
}

@Composable
private fun SemesterCard(
    semester: Semester,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpenEditSemester: () -> Unit,
    onDeleteSemester: () -> Unit,
    onUpdateCourse: (Course) -> Unit
) {
    val semSummary = remember(semester) {
        CgpaCalculator.calculateSemesterSummary(semester)
    }
    val sgpaProgress by animateFloatAsState(
        targetValue = (semSummary.sgpa / 4.0).toFloat().coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 400),
        label = "sgpaProgress"
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column {
            // Card Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = semester.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${semSummary.courseCount} courses · ${CgpaCalculator.formatCredit(semSummary.totalCredits)} credits",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = CgpaCalculator.formatGpa(semSummary.sgpa),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "SGPA",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.width(8.dp))

                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Semester SGPA Progress Bar
            LinearProgressIndicator(
                progress = { sgpaProgress },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp))
            )

            Spacer(Modifier.height(if (expanded) 8.dp else 14.dp))

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    semester.courses.forEach { course ->
                        var gradeMenuExpanded by remember(course.id) { mutableStateOf(false) }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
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
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Credit: ${CgpaCalculator.formatCredit(course.credit)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(Modifier.width(10.dp))

                            // Tappable Grade & Point Dropdown for instant real-time CGPA updates
                            Box {
                                GradeBadge(
                                    grade = course.grade,
                                    gradePoint = course.gradePoint,
                                    showDropdownArrow = true,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { gradeMenuExpanded = true }
                                )

                                DropdownMenu(
                                    expanded = gradeMenuExpanded,
                                    onDismissRequest = { gradeMenuExpanded = false }
                                ) {
                                    UgcGradingScale.entries.forEach { item ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "${item.grade} (${CgpaCalculator.formatGpa(item.point)}) · ${item.marksRange} — ${item.remarks}",
                                                    fontWeight = if (item.grade == course.grade) FontWeight.Bold else FontWeight.Normal
                                                )
                                            },
                                            onClick = {
                                                gradeMenuExpanded = false
                                                onUpdateCourse(
                                                    course.copy(
                                                        grade = item.grade,
                                                        gradePoint = item.point
                                                    )
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }

                    // Show less toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onToggleExpand)
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ExpandLess,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Show less",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Bottom Edit Whole Semester + Delete buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = onOpenEditSemester,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Edit")
                        }

                        Surface(
                            onClick = onDeleteSemester,
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.3f)),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete Semester",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
