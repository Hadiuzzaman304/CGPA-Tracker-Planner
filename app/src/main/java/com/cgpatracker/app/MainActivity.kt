package com.cgpatracker.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cgpatracker.app.ui.MainViewModel
import com.cgpatracker.app.ui.components.ThemeSelectorDialog
import com.cgpatracker.app.ui.components.UpdateAvailableDialog
import com.cgpatracker.app.ui.screens.MainDashboardScreen
import com.cgpatracker.app.ui.screens.WelcomeAuthScreen
import com.cgpatracker.app.ui.theme.CgpaTrackerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val viewModel: MainViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            var showThemeDialog by remember { mutableStateOf(false) }

            CgpaTrackerTheme(themeMode = uiState.themeMode) {
                when {
                    uiState.isInitializing -> {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = MaterialTheme.colorScheme.background
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                    uiState.currentUser == null -> {
                        WelcomeAuthScreen(
                            themeMode = uiState.themeMode,
                            isFirebaseConfigured = uiState.isFirebaseConfigured,
                            isLoading = uiState.authLoading,
                            errorMessage = uiState.authError,
                            resetLoading = uiState.resetLoading,
                            resetError = uiState.resetError,
                            resetSuccessMessage = uiState.resetSuccessMessage,
                            onOpenThemeDialog = { showThemeDialog = true },
                            onLogin = viewModel::login,
                            onSignUp = viewModel::signUp,
                            onSendPasswordReset = viewModel::sendPasswordReset,
                            onClearResetState = viewModel::clearResetState,
                            onClearError = viewModel::clearAuthError,
                            appVersion = uiState.appVersion,
                            isCheckingUpdate = uiState.isCheckingForUpdate,
                            updateFeedback = uiState.updateCheckFeedback,
                            updateFeedbackIsError = uiState.updateCheckFeedbackIsError,
                            onCheckForUpdates = { viewModel.checkForUpdates(silent = false) },
                            onClearUpdateFeedback = viewModel::clearUpdateFeedback
                        )
                    }
                    else -> {
                        MainDashboardScreen(
                            uiState = uiState,
                            onOpenThemeDialog = { showThemeDialog = true },
                            onLogout = viewModel::logout,
                            onClearStatusMessage = viewModel::clearStatusMessage,
                            onAddManualSemester = viewModel::addManualSemester,
                            onImportJsonSemesters = viewModel::importSemesters,
                            onSaveAsDefault = viewModel::saveAsDefault,
                            onRestoreToDefault = viewModel::restoreToDefault,
                            onSaveEditedSemester = viewModel::saveEditedSemester,
                            onDeleteSemester = viewModel::deleteSemester,
                            onUpdateCourse = viewModel::updateCourseInSemester,
                            onGoalInputsChange = viewModel::updateGoalInputs,
                            onCalculateGoal = viewModel::calculateGoalPlan,
                            onToggleRetakeCourse = viewModel::toggleRetakeCourse,
                            onResetRetakes = viewModel::resetRetakesToRecommended,
                            onAddProgressSemester = viewModel::addProgressSemester,
                            onUpdateProgressSemester = viewModel::updateProgressSemester,
                            onDeleteProgressSemester = viewModel::deleteProgressSemester,
                            onUpdateProgressCourse = viewModel::updateProgressCourse,
                            onDeleteProgressCourse = viewModel::deleteProgressCourse,
                            onCheckForUpdates = { viewModel.checkForUpdates(silent = false) },
                            onClearUpdateFeedback = viewModel::clearUpdateFeedback
                        )
                    }
                }

                if (showThemeDialog) {
                    ThemeSelectorDialog(
                        currentMode = uiState.themeMode,
                        onSelect = viewModel::setThemeMode,
                        onDismiss = { showThemeDialog = false }
                    )
                }

                uiState.availableUpdate?.let { updateInfo ->
                    UpdateAvailableDialog(
                        updateInfo = updateInfo,
                        isDownloading = uiState.isDownloadingUpdate,
                        downloadProgress = uiState.updateDownloadProgress,
                        downloadedApkPath = uiState.downloadedUpdateApkPath,
                        downloadError = uiState.updateDownloadError,
                        onDownloadUpdate = viewModel::startInAppUpdateDownload,
                        onDismiss = viewModel::dismissAvailableUpdate
                    )
                }
            }
        }
    }
}
