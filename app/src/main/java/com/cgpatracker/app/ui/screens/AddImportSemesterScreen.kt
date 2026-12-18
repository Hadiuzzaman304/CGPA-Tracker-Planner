package com.cgpatracker.app.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cgpatracker.app.domain.logic.CgpaCalculator
import com.cgpatracker.app.domain.logic.JsonImportResult
import com.cgpatracker.app.domain.logic.SemesterJsonImporter
import com.cgpatracker.app.domain.model.Course
import com.cgpatracker.app.domain.model.Semester
import com.cgpatracker.app.ui.components.EditableCourseRow
import com.cgpatracker.app.ui.components.InlineSemesterEditorList

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddImportSemesterScreen(
    existingSemesterCount: Int,
    onAddManualSemester: (name: String, courses: List<Course>) -> Unit,
    onImportJsonSemesters: (semesters: List<Semester>, replaceExisting: Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) }

    // Manual entry inline state (no per-course popup)
    var semesterName by remember { mutableStateOf("Semester ${existingSemesterCount + 1}") }
    var courseRows by remember { mutableStateOf(listOf(EditableCourseRow())) }
    var manualValidationError by remember { mutableStateOf<String?>(null) }

    val validDraftCourses = remember(courseRows) {
        courseRows.mapNotNull { it.toCourseOrNull() }
    }
    val draftSummary = remember(semesterName, validDraftCourses) {
        CgpaCalculator.calculateSemesterSummary(
            Semester(name = semesterName, courses = validDraftCourses)
        )
    }

    // JSON Import state
    var jsonText by remember { mutableStateOf("") }
    var promptExpanded by remember { mutableStateOf(false) }
    var replaceExisting by remember { mutableStateOf(false) }

    val parsedResult = remember(jsonText, existingSemesterCount) {
        if (jsonText.isBlank()) null
        else SemesterJsonImporter.parse(jsonText, startingOrderIndex = existingSemesterCount)
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = "Add / Import Semester",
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
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Manual Entry") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Import JSON") }
                    )
                }
            }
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
                    if (selectedTab == 0) {
                        Column {
                            Text(
                                text = "Preview SGPA: ${CgpaCalculator.formatGpa(draftSummary.sgpa)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${validDraftCourses.size} valid · ${CgpaCalculator.formatCredit(draftSummary.totalCredits)} cr",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = {
                                val cleanName = semesterName.trim()
                                if (cleanName.isBlank()) {
                                    manualValidationError = "Please enter a semester name."
                                    return@Button
                                }
                                val parsed = courseRows.map { it.toCourseOrNull() }
                                val invalidIdx = parsed.indexOfFirst { it == null }
                                if (invalidIdx != -1) {
                                    manualValidationError = "Course ${invalidIdx + 1} needs a course name (or code) and credit > 0."
                                    return@Button
                                }
                                onAddManualSemester(cleanName, parsed.filterNotNull())
                                onBack()
                            }
                        ) {
                            Text("Save Semester")
                        }
                    } else {
                        TextButton(
                            onClick = { jsonText = "" },
                            enabled = jsonText.isNotEmpty()
                        ) {
                            Text("Clear")
                        }
                        Button(
                            onClick = {
                                if (parsedResult is JsonImportResult.Success) {
                                    onImportJsonSemesters(parsedResult.semesters, replaceExisting)
                                    onBack()
                                }
                            },
                            enabled = parsedResult is JsonImportResult.Success
                        ) {
                            Text("Import Semesters")
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        if (selectedTab == 0) {
            InlineSemesterEditorList(
                contentPadding = innerPadding,
                semesterName = semesterName,
                onSemesterNameChange = {
                    semesterName = it
                    manualValidationError = null
                },
                rows = courseRows,
                onRowChange = { index, updated ->
                    courseRows = courseRows.toMutableList().also { it[index] = updated }
                    manualValidationError = null
                },
                onRemoveRow = { index ->
                    if (courseRows.size > 1) {
                        courseRows = courseRows.toMutableList().also { it.removeAt(index) }
                        manualValidationError = null
                    }
                },
                onAddRow = {
                    courseRows = courseRows + EditableCourseRow()
                    manualValidationError = null
                },
                validationError = manualValidationError
            )
        } else {
            ImportJsonBody(
                contentPadding = innerPadding,
                existingSemesterCount = existingSemesterCount,
                jsonText = jsonText,
                onJsonTextChange = { jsonText = it },
                promptExpanded = promptExpanded,
                onTogglePrompt = { promptExpanded = !promptExpanded },
                replaceExisting = replaceExisting,
                onReplaceExistingChange = { replaceExisting = it },
                parsedResult = parsedResult
            )
        }
    }
}

@Composable
private fun ImportJsonBody(
    contentPadding: PaddingValues,
    existingSemesterCount: Int,
    jsonText: String,
    onJsonTextChange: (String) -> Unit,
    promptExpanded: Boolean,
    onTogglePrompt: () -> Unit,
    replaceExisting: Boolean,
    onReplaceExistingChange: (Boolean) -> Unit,
    parsedResult: JsonImportResult?
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.onSuccess { text ->
                if (!text.isNullOrBlank()) {
                    onJsonTextChange(text)
                } else {
                    Toast.makeText(context, "Selected file is empty.", Toast.LENGTH_SHORT).show()
                }
            }.onFailure {
                Toast.makeText(context, "Could not read selected file.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "AI Result-to-JSON Prompt",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Copy this prompt, send your semester result screenshot(s) to any AI (Gemini, ChatGPT, Claude), and paste the JSON output below. Supports single or multiple semesters at once.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (promptExpanded) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                text = SemesterJsonImporter.AI_EXTRACTION_PROMPT,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = FontFamily.Monospace
                                ),
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onTogglePrompt) {
                            Text(if (promptExpanded) "Hide Prompt" else "View Prompt")
                        }
                        Button(
                            onClick = {
                                clipboard.setText(AnnotatedString(SemesterJsonImporter.AI_EXTRACTION_PROMPT))
                                Toast.makeText(
                                    context,
                                    "AI extraction prompt copied!",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        ) {
                            Icon(
                                Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Copy Prompt")
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        filePickerLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Load File")
                }
                OutlinedButton(
                    onClick = {
                        val pasted = clipboard.getText()?.text
                        if (!pasted.isNullOrBlank()) {
                            onJsonTextChange(pasted)
                        } else {
                            Toast.makeText(context, "Clipboard is empty.", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Paste")
                }
                TextButton(
                    onClick = { onJsonTextChange(SemesterJsonImporter.SAMPLE_JSON) }
                ) {
                    Text("Sample")
                }
            }
        }

        item {
            OutlinedTextField(
                value = jsonText,
                onValueChange = onJsonTextChange,
                label = { Text("Paste Semester(s) JSON") },
                placeholder = { Text("{\"semesters\": [ ... ]}") },
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                minLines = 6,
                maxLines = 12,
                modifier = Modifier.fillMaxWidth()
            )
        }

        when (parsedResult) {
            is JsonImportResult.Error -> {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = parsedResult.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
            is JsonImportResult.Success -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Ready to Import: ${parsedResult.semesters.size} semester(s)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            parsedResult.semesters.forEach { sem ->
                                val semSum = CgpaCalculator.calculateSemesterSummary(sem)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${sem.name} (${semSum.courseCount} courses)",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = "SGPA ${CgpaCalculator.formatGpa(semSum.sgpa)} · ${CgpaCalculator.formatCredit(semSum.totalCredits)} cr",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            if (existingSemesterCount > 0) {
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    RadioButton(
                                        selected = !replaceExisting,
                                        onClick = { onReplaceExistingChange(false) }
                                    )
                                    Text(
                                        text = "Add to existing",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    RadioButton(
                                        selected = replaceExisting,
                                        onClick = { onReplaceExistingChange(true) }
                                    )
                                    Text(
                                        text = "Replace all",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }
            null -> Unit
        }
    }
}
