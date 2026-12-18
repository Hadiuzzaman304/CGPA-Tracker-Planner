package com.cgpatracker.app.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.cgpatracker.app.R
import com.cgpatracker.app.data.TranscriptPdfGenerator
import com.cgpatracker.app.domain.model.Course
import com.cgpatracker.app.domain.model.ProgressCourse
import com.cgpatracker.app.domain.model.ProgressSemester
import com.cgpatracker.app.domain.model.Semester
import com.cgpatracker.app.domain.model.ThemeMode
import com.cgpatracker.app.ui.MainUiState
import com.cgpatracker.app.ui.components.AccountProfileDialog
import com.cgpatracker.app.ui.components.DeveloperInfoDialog
import com.cgpatracker.app.ui.components.ExportTranscriptPdfDialog
import com.cgpatracker.app.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainDashboardScreen(
    uiState: MainUiState,
    onOpenThemeDialog: () -> Unit,
    onLogout: () -> Unit,
    onClearStatusMessage: () -> Unit,
    onAddManualSemester: (name: String, courses: List<Course>) -> Unit,
    onImportJsonSemesters: (semesters: List<Semester>, replaceExisting: Boolean) -> Unit,
    onSaveAsDefault: () -> Unit,
    onRestoreToDefault: () -> Unit,
    onSaveEditedSemester: (Semester) -> Unit,
    onDeleteSemester: (semesterId: String) -> Unit,
    onUpdateCourse: (semesterId: String, course: Course) -> Unit,
    onGoalInputsChange: (String, String, String) -> Unit,
    onCalculateGoal: () -> Unit,
    onToggleRetakeCourse: (String) -> Unit,
    onResetRetakes: () -> Unit,
    onAddProgressSemester: (name: String, courses: List<ProgressCourse>) -> Unit,
    onUpdateProgressSemester: (ProgressSemester) -> Unit,
    onDeleteProgressSemester: (semesterId: String) -> Unit,
    onUpdateProgressCourse: (semesterId: String, course: ProgressCourse) -> Unit,
    onDeleteProgressCourse: (semesterId: String, courseId: String) -> Unit,
    onCheckForUpdates: () -> Unit,
    onClearUpdateFeedback: () -> Unit
) {
    val user = uiState.currentUser ?: return
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddImportScreen by remember { mutableStateOf(false) }
    var editingSemesterId by remember { mutableStateOf<String?>(null) }
    var showAddProgressScreen by remember { mutableStateOf(false) }
    var editingProgressSemesterId by remember { mutableStateOf<String?>(null) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var showDeveloperDialog by remember { mutableStateOf(false) }
    var showExportPdfDialog by remember { mutableStateOf(false) }
    var isExportingPdf by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val pdfDownloadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val snapshot = uiState.defaultSnapshot
        if (uri == null || snapshot == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            isExportingPdf = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        TranscriptPdfGenerator.writeTranscriptPdf(
                            context = context,
                            user = user,
                            snapshot = snapshot,
                            outputStream = out
                        )
                    } ?: error("Could not open output destination.")
                }
            }
            isExportingPdf = false
            showExportPdfDialog = false
            snackbarHostState.showSnackbar(
                if (result.isSuccess) {
                    "Default transcript PDF saved."
                } else {
                    "Failed to save PDF: ${result.exceptionOrNull()?.localizedMessage ?: "Unknown error"}"
                }
            )
        }
    }
    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onClearStatusMessage()
        }
    }

    val editingSemester = remember(editingSemesterId, uiState.semesters) {
        editingSemesterId?.let { id -> uiState.semesters.firstOrNull { it.id == id } }
    }
    val editingProgressSemester = remember(editingProgressSemesterId, uiState.progressSemesters) {
        editingProgressSemesterId?.let { id -> uiState.progressSemesters.firstOrNull { it.id == id } }
    }

    if (showAddImportScreen) {
        AddImportSemesterScreen(
            existingSemesterCount = uiState.semesters.size,
            onAddManualSemester = onAddManualSemester,
            onImportJsonSemesters = onImportJsonSemesters,
            onBack = { showAddImportScreen = false }
        )
    } else if (editingSemester != null) {
        EditSemesterScreen(
            semester = editingSemester,
            allSemesters = uiState.semesters,
            onSaveSemester = onSaveEditedSemester,
            onBack = { editingSemesterId = null }
        )
    } else if (showAddProgressScreen) {
        AddProgressSemesterScreen(
            existingSemesterCount = uiState.progressSemesters.size,
            onSave = onAddProgressSemester,
            onBack = { showAddProgressScreen = false }
        )
    } else if (editingProgressSemester != null) {
        AddProgressSemesterScreen(
            existingSemesterCount = uiState.progressSemesters.size,
            editingSemester = editingProgressSemester,
            onSave = { newName, updatedCourses ->
                onUpdateProgressSemester(
                    editingProgressSemester.copy(
                        name = newName,
                        courses = updatedCourses
                    )
                )
            },
            onBack = { editingProgressSemesterId = null }
        )
    } else {
        Scaffold(
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = 86.dp)
                )
            },
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.app_logo),
                                contentDescription = "App Logo",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = when (selectedTab) {
                                    0 -> "CGPA Tracker"
                                    1 -> "Semester Progress"
                                    else -> "Goal Planner"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { showExportPdfDialog = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = "Download & Share Default Transcript PDF"
                            )
                        }
                        IconButton(onClick = { showDeveloperDialog = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Code,
                                contentDescription = "Developer Info"
                            )
                        }
                        IconButton(onClick = onOpenThemeDialog) {
                            Icon(
                                imageVector = when (uiState.themeMode) {
                                    ThemeMode.SYSTEM -> Icons.Rounded.SettingsBrightness
                                    ThemeMode.LIGHT -> Icons.Rounded.LightMode
                                    ThemeMode.DARK -> Icons.Rounded.DarkMode
                                },
                                contentDescription = "Appearance Settings"
                            )
                        }
                        IconButton(onClick = { showProfileDialog = true }) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = "Profile & Account"
                            )
                        }
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding())
            ) {
                when (selectedTab) {
                    0 -> TrackerTab(
                        user = user,
                        summary = uiState.summary,
                        semesters = uiState.semesters,
                        defaultSnapshot = uiState.defaultSnapshot,
                        onOpenAddImport = { showAddImportScreen = true },
                        onSaveAsDefault = onSaveAsDefault,
                        onRestoreToDefault = onRestoreToDefault,
                        onOpenEditSemester = { sem -> editingSemesterId = sem.id },
                        onDeleteSemester = onDeleteSemester,
                        onUpdateCourse = onUpdateCourse
                    )
                    1 -> SemesterProgressTab(
                        progressSemesters = uiState.progressSemesters,
                        onAddSemester = { showAddProgressScreen = true },
                        onEditSemester = { sem -> editingProgressSemesterId = sem.id },
                        onDeleteSemester = onDeleteProgressSemester,
                        onUpdateCourse = onUpdateProgressCourse,
                        onDeleteCourse = onDeleteProgressCourse
                    )
                    else -> GoalPlannerTab(
                        hasSemesters = uiState.semesters.isNotEmpty() || uiState.defaultSnapshot != null,
                        currentSummary = uiState.summary,
                        hasSavedDefault = uiState.defaultSnapshot != null,
                        targetCgpaInput = uiState.targetCgpaInput,
                        remainingSemestersInput = uiState.remainingSemestersInput,
                        remainingCreditsInput = uiState.remainingCreditsInput,
                        goalInputError = uiState.goalInputError,
                        planResult = uiState.goalPlanResult,
                        selectedRetakeIds = uiState.customSelectedRetakeIds,
                        onInputsChange = onGoalInputsChange,
                        onCalculate = onCalculateGoal,
                        onToggleRetake = onToggleRetakeCourse,
                        onResetRetakes = onResetRetakes
                    )
                }

                TranslucentFloatingBottomBar(
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    }

    if (showProfileDialog) {
        AccountProfileDialog(
            user = user,
            isFirebaseConfigured = uiState.isFirebaseConfigured,
            onOpenDeveloperInfo = { showDeveloperDialog = true },
            onLogout = onLogout,
            onDismiss = { showProfileDialog = false }
        )
    }

    if (showDeveloperDialog) {
        DeveloperInfoDialog(
            currentVersion = uiState.appVersion,
            isCheckingUpdate = uiState.isCheckingForUpdate,
            updateFeedback = uiState.updateCheckFeedback,
            updateFeedbackIsError = uiState.updateCheckFeedbackIsError,
            onCheckForUpdates = onCheckForUpdates,
            onDismiss = {
                onClearUpdateFeedback()
                showDeveloperDialog = false
            }
        )
    }

    if (showExportPdfDialog) {
        ExportTranscriptPdfDialog(
            user = user,
            defaultSnapshot = uiState.defaultSnapshot,
            isExporting = isExportingPdf,
            onDownloadPdf = {
                pdfDownloadLauncher.launch(TranscriptPdfGenerator.buildPdfFileName(user))
            },
            onSharePdf = {
                val snapshot = uiState.defaultSnapshot ?: return@ExportTranscriptPdfDialog
                coroutineScope.launch {
                    isExportingPdf = true
                    val fileResult = withContext(Dispatchers.IO) {
                        runCatching {
                            TranscriptPdfGenerator.createCachedTranscriptPdf(
                                context = context,
                                user = user,
                                snapshot = snapshot
                            )
                        }
                    }
                    isExportingPdf = false
                    fileResult.onSuccess { pdfFile ->
                        showExportPdfDialog = false
                        val shareUri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            pdfFile
                        )
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/pdf"
                            putExtra(Intent.EXTRA_STREAM, shareUri)
                            putExtra(
                                Intent.EXTRA_SUBJECT,
                                "${user.userName.ifBlank { "Student" }} - Default CGPA Transcript"
                            )
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching {
                            context.startActivity(
                                Intent.createChooser(shareIntent, "Share Default Transcript PDF")
                            )
                        }.onFailure {
                            snackbarHostState.showSnackbar("No app available to share PDF.")
                        }
                    }.onFailure { err ->
                        snackbarHostState.showSnackbar(
                            "Could not prepare PDF: ${err.localizedMessage ?: "Unknown error"}"
                        )
                    }
                }
            },
            onDismiss = { showExportPdfDialog = false }
        )
    }
}

@Composable
private fun TranslucentFloatingBottomBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val barColor = if (isDark) {
        Color(0xFF18181B)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val borderColor = if (isDark) {
        Color(0xFF2C2C31)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = barColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 10.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FloatingNavItem(
                label = "Tracker",
                icon = Icons.Rounded.School,
                selected = selectedTab == 0,
                onClick = { onSelectTab(0) },
                modifier = Modifier.weight(1f)
            )
            FloatingNavItem(
                label = "Semester Progress",
                icon = Icons.AutoMirrored.Rounded.TrendingUp,
                selected = selectedTab == 1,
                onClick = { onSelectTab(1) },
                modifier = Modifier.weight(1.15f)
            )
            FloatingNavItem(
                label = "Goal Planner",
                icon = Icons.Rounded.Flag,
                selected = selectedTab == 2,
                onClick = { onSelectTab(2) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun FloatingNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val indicatorColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        Color.Transparent
    }
    val iconColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val textColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = indicatorColor,
            modifier = Modifier
                .width(54.dp)
                .height(30.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconColor,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            color = textColor,
            fontSize = 11.sp,
            lineHeight = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
    }
}
