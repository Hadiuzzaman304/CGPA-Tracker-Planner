package com.cgpatracker.app.ui.screens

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
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.cgpatracker.app.domain.logic.CgpaCalculator
import com.cgpatracker.app.domain.logic.GoalPlanResult
import com.cgpatracker.app.domain.logic.RetakeSuggestion
import com.cgpatracker.app.domain.model.AcademicSummary
import com.cgpatracker.app.ui.components.GradeBadge
import com.cgpatracker.app.ui.theme.AmberWarningContainerDark
import com.cgpatracker.app.ui.theme.AmberWarningContainerLight
import com.cgpatracker.app.ui.theme.AmberWarningDark
import com.cgpatracker.app.ui.theme.AmberWarningLight
import com.cgpatracker.app.ui.theme.CrimsonErrorContainerDark
import com.cgpatracker.app.ui.theme.CrimsonErrorContainerLight
import com.cgpatracker.app.ui.theme.CrimsonErrorDark
import com.cgpatracker.app.ui.theme.CrimsonErrorLight
import com.cgpatracker.app.ui.theme.EmeraldSuccessContainerDark
import com.cgpatracker.app.ui.theme.EmeraldSuccessContainerLight
import com.cgpatracker.app.ui.theme.EmeraldSuccessDark
import com.cgpatracker.app.ui.theme.EmeraldSuccessLight
import com.cgpatracker.app.ui.theme.LocalIsDarkTheme

@Composable
fun GoalPlannerTab(
    hasSemesters: Boolean,
    currentSummary: AcademicSummary,
    hasSavedDefault: Boolean,
    targetCgpaInput: String,
    remainingSemestersInput: String,
    remainingCreditsInput: String,
    goalInputError: String?,
    planResult: GoalPlanResult?,
    selectedRetakeIds: Set<String>?,
    onInputsChange: (target: String, remSemesters: String, remCredits: String) -> Unit,
    onCalculate: () -> Unit,
    onToggleRetake: (courseId: String) -> Unit,
    onResetRetakes: () -> Unit
) {
    if (!hasSemesters) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                Icons.Rounded.AutoGraph,
                contentDescription = null,
                modifier = Modifier.size(52.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Add Semesters First",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Add or import your completed semesters in the Tracker tab (and save your default result) to plan your target CGPA and get retake suggestions.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val activeSelectedIds = selectedRetakeIds ?: planResult?.recommendedRetakeIds.orEmpty()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Current vs Target Overview Card
        item {
            BaselineVsTargetCard(
                currentCgpa = planResult?.currentCgpa ?: currentSummary.cgpa,
                earnedCredits = planResult?.earnedCredits ?: currentSummary.totalCredits,
                targetCgpa = planResult?.targetCgpa ?: (targetCgpaInput.toDoubleOrNull() ?: 0.0),
                remainingCredits = planResult?.remainingCredits ?: (remainingCreditsInput.toDoubleOrNull() ?: 0.0),
                isUsingDefaultBaseline = hasSavedDefault
            )
        }

        // 2. Inputs Card
        item {
            GoalInputsCard(
                targetCgpa = targetCgpaInput,
                remainingSemesters = remainingSemestersInput,
                remainingCredits = remainingCreditsInput,
                error = goalInputError,
                onInputsChange = onInputsChange,
                onCalculate = onCalculate
            )
        }

        // 3. Result Card
        if (planResult != null) {
            item {
                GoalOutcomeCard(plan = planResult)
            }

            // 4. Retake Suggestions when NOT achievable without retake
            if (!planResult.isAchievableWithoutRetake) {
                item {
                    RetakePlanHeaderCard(
                        plan = planResult,
                        hasCustomSelection = selectedRetakeIds != null,
                        onResetSelection = onResetRetakes
                    )
                }

                if (planResult.allEligibleRetakes.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No eligible courses found for retake. Only courses with grade B (3.00) or lower can be retaken.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(planResult.allEligibleRetakes, key = { it.courseId }) { suggestion ->
                        RetakeCourseRowCard(
                            suggestion = suggestion,
                            checked = suggestion.courseId in activeSelectedIds,
                            onToggle = { onToggleRetake(suggestion.courseId) }
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun BaselineVsTargetCard(
    currentCgpa: Double,
    earnedCredits: Double,
    targetCgpa: Double,
    remainingCredits: Double,
    isUsingDefaultBaseline: Boolean
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Academic Snapshot",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isUsingDefaultBaseline) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Text(
                        text = if (isUsingDefaultBaseline) "Saved Default" else "Current Result",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isUsingDefaultBaseline) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SnapshotTile(
                    title = "Current CGPA",
                    primaryValue = CgpaCalculator.formatGpa(currentCgpa),
                    secondaryValue = "${CgpaCalculator.formatCredit(earnedCredits)} earned cr",
                    modifier = Modifier.weight(1f)
                )
                SnapshotTile(
                    title = "Target CGPA",
                    primaryValue = CgpaCalculator.formatGpa(targetCgpa),
                    secondaryValue = "${CgpaCalculator.formatCredit(remainingCredits)} cr left",
                    modifier = Modifier.weight(1f),
                    highlight = true
                )
            }

            if (!isUsingDefaultBaseline) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.Info,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Tip: Tap \"Save as Default\" on Tracker tab to lock your official baseline.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SnapshotTile(
    title: String,
    primaryValue: String,
    secondaryValue: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (highlight) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
        }
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = primaryValue,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = secondaryValue,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun GoalInputsCard(
    targetCgpa: String,
    remainingSemesters: String,
    remainingCredits: String,
    error: String?,
    onInputsChange: (String, String, String) -> Unit,
    onCalculate: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Plan Your Goal",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = targetCgpa,
                onValueChange = { onInputsChange(it, remainingSemesters, remainingCredits) },
                label = { Text("Target CGPA (0.00 – 4.00)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = remainingSemesters,
                    onValueChange = { onInputsChange(targetCgpa, it, remainingCredits) },
                    label = { Text("Semesters Left") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = remainingCredits,
                    onValueChange = { onInputsChange(targetCgpa, remainingSemesters, it) },
                    label = { Text("Total Credits Left") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            if (error != null) {
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = onCalculate,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Rounded.Calculate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Check Feasibility")
            }
        }
    }
}

@Composable
private fun GoalOutcomeCard(plan: GoalPlanResult) {
    val isDark = LocalIsDarkTheme.current
    val (bannerBg, bannerFg, icon) = when {
        plan.isAchievableWithoutRetake -> Triple(
            if (isDark) EmeraldSuccessContainerDark else EmeraldSuccessContainerLight,
            if (isDark) EmeraldSuccessDark else EmeraldSuccessLight,
            Icons.Rounded.CheckCircle
        )
        else -> Triple(
            if (isDark) CrimsonErrorContainerDark else CrimsonErrorContainerLight,
            if (isDark) CrimsonErrorDark else CrimsonErrorLight,
            Icons.Rounded.WarningAmber
        )
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = bannerBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(icon, contentDescription = null, tint = bannerFg)
                    Column {
                        Text(
                            text = when {
                                plan.isAlreadyAchieved -> "Target Already Met!"
                                plan.isAchievableWithoutRetake -> "Goal is Achievable!"
                                else -> "Not Achievable Without Retakes"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = bannerFg
                        )
                        Text(
                            text = when {
                                plan.isAlreadyAchieved ->
                                    "Your current standing already meets ${CgpaCalculator.formatGpa(plan.targetCgpa)}."
                                plan.isAchievableWithoutRetake ->
                                    "Maintain an average SGPA of ${CgpaCalculator.formatGpa(plan.requiredRemainingGpa)} across your remaining ${CgpaCalculator.formatCredit(plan.remainingCredits)} credits."
                                else ->
                                    "Required SGPA (${CgpaCalculator.formatGpa(plan.requiredRemainingGpa)}) exceeds 4.00. Max CGPA without retakes is ${CgpaCalculator.formatGpa(plan.maxPossibleCgpaWithoutRetake)}."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = bannerFg
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                DetailMetric("Req. Remaining GPA", CgpaCalculator.formatGpa(plan.requiredRemainingGpa))
                DetailMetric(
                    "Credits / Semester",
                    if (plan.remainingSemesters > 0) CgpaCalculator.formatCredit(plan.creditsPerSemester) else "—"
                )
                DetailMetric("Max Possible", CgpaCalculator.formatGpa(plan.maxPossibleCgpaWithoutRetake))
            }
        }
    }
}

@Composable
private fun DetailMetric(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun RetakePlanHeaderCard(
    plan: GoalPlanResult,
    hasCustomSelection: Boolean,
    onResetSelection: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val statusColor = if (plan.isSimulatedAchievable) {
        if (isDark) EmeraldSuccessDark else EmeraldSuccessLight
    } else {
        if (isDark) AmberWarningDark else AmberWarningLight
    }
    val statusContainer = if (plan.isSimulatedAchievable) {
        if (isDark) EmeraldSuccessContainerDark else EmeraldSuccessContainerLight
    } else {
        if (isDark) AmberWarningContainerDark else AmberWarningContainerLight
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Retake Course Suggestions",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (hasCustomSelection) {
                    TextButton(onClick = onResetSelection) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Recommended")
                    }
                }
            }

            Text(
                text = "Based on your ${if (plan.isUsingDefaultBaseline) "default" else "current"} result. Only courses with grade B (3.00) or lower are eligible.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = statusContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = when {
                            plan.isSimulatedAchievable ->
                                "Achievable with Selected Retakes!"
                            plan.achievableWithRetakes ->
                                "Select more retakes below to reach ${CgpaCalculator.formatGpa(plan.targetCgpa)}"
                            else ->
                                "Target exceeds maximum even with all ≤ 3.00 retakes (Max: ${CgpaCalculator.formatGpa(plan.maxPossibleCgpaWithAllRetakes)})"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                    Text(
                        text = if (plan.recommendedRetakeIds.isNotEmpty() && plan.achievableWithRetakes) {
                            "Recommended minimum: ${plan.recommendedRetakeIds.size} course(s) checked below. Toggle checkboxes to simulate."
                        } else {
                            "Toggle courses below to preview projected CGPA."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = statusColor
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                DetailMetric("New Current CGPA", CgpaCalculator.formatGpa(plan.simulatedCurrentCgpa))
                DetailMetric("Req. Remaining GPA", CgpaCalculator.formatGpa(plan.simulatedRequiredRemainingGpa))
                DetailMetric("Projected Max", CgpaCalculator.formatGpa(plan.simulatedMaxPossibleCgpa))
            }
        }
    }
}

@Composable
private fun RetakeCourseRowCard(
    suggestion: RetakeSuggestion,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (checked) 1.5.dp else 1.dp,
            color = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = { onToggle() }
            )
            Spacer(Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (suggestion.courseCode.isNotBlank()) {
                        Text(
                            text = suggestion.courseCode,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (suggestion.isRecommendedInMinPlan) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "Recommended",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = suggestion.courseTitle,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "${suggestion.semesterName} · ${CgpaCalculator.formatCredit(suggestion.credit)} cr",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GradeBadge(grade = suggestion.currentGrade, gradePoint = suggestion.currentPoint)
                    Text(
                        text = "→",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    GradeBadge(grade = suggestion.suggestedGrade, gradePoint = suggestion.suggestedPoint)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "+${CgpaCalculator.formatGpa(suggestion.qualityPointsGain)} pts",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
