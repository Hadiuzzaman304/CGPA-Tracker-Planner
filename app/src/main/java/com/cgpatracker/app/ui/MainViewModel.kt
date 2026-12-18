package com.cgpatracker.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cgpatracker.app.BuildConfig
import com.cgpatracker.app.CgpaTrackerApp
import com.cgpatracker.app.data.AppUpdateChecker
import com.cgpatracker.app.data.AppUpdateInfo
import com.cgpatracker.app.data.AuthOutcome
import com.cgpatracker.app.data.CgpaRepository
import com.cgpatracker.app.data.ResetPasswordOutcome
import com.cgpatracker.app.data.UpdateCheckResult
import com.cgpatracker.app.domain.logic.CgpaCalculator
import com.cgpatracker.app.domain.logic.GoalPlanResult
import com.cgpatracker.app.domain.logic.GoalPlannerEngine
import com.cgpatracker.app.domain.model.AcademicData
import com.cgpatracker.app.domain.model.AcademicSummary
import com.cgpatracker.app.domain.model.Course
import com.cgpatracker.app.domain.model.DefaultSnapshot
import com.cgpatracker.app.domain.model.GoalPlannerState
import com.cgpatracker.app.domain.model.ProgressCourse
import com.cgpatracker.app.domain.model.ProgressSemester
import com.cgpatracker.app.domain.model.Semester
import com.cgpatracker.app.domain.model.ThemeMode
import com.cgpatracker.app.domain.model.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class MainUiState(
    val isInitializing: Boolean = true,
    val currentUser: UserProfile? = null,
    val isFirebaseConfigured: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val authLoading: Boolean = false,
    val authError: String? = null,
    val resetLoading: Boolean = false,
    val resetError: String? = null,
    val resetSuccessMessage: String? = null,
    val semesters: List<Semester> = emptyList(),
    val defaultSnapshot: DefaultSnapshot? = null,
    val progressSemesters: List<ProgressSemester> = emptyList(),
    val summary: AcademicSummary = AcademicSummary(0.0, 0, 0, 0.0, 0.0),
    val statusMessage: String? = null,
    val targetCgpaInput: String = "3.70",
    val remainingSemestersInput: String = "2",
    val remainingCreditsInput: String = "27",
    val customSelectedRetakeIds: Set<String>? = null,
    val goalPlanResult: GoalPlanResult? = null,
    val goalInputError: String? = null,
    val appVersion: String = BuildConfig.VERSION_NAME,
    val isCheckingForUpdate: Boolean = false,
    val updateCheckFeedback: String? = null,
    val updateCheckFeedbackIsError: Boolean = false,
    val availableUpdate: AppUpdateInfo? = null,
    val isDownloadingUpdate: Boolean = false,
    val updateDownloadProgress: Int? = null,
    val downloadedUpdateApkPath: String? = null,
    val updateDownloadError: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: CgpaRepository = (application as CgpaTrackerApp).repository

    private val _uiState = MutableStateFlow(
        MainUiState(isFirebaseConfigured = repository.isFirebaseConfigured)
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        observeThemeMode()
        restoreUserSession()
        viewModelScope.launch(Dispatchers.IO) {
            AppUpdateChecker.cleanupCachedUpdates(getApplication())
        }
    }

    private fun observeThemeMode() {
        viewModelScope.launch {
            repository.themeModeFlow.collect { mode ->
                _uiState.update { it.copy(themeMode = mode) }
            }
        }
    }

    private fun restoreUserSession() {
        viewModelScope.launch {
            val cachedUser = repository.restoreSessionFast()
            if (cachedUser != null) {
                val localData = repository.loadLocalAcademicData(cachedUser.uid)
                applyAcademicData(user = cachedUser, data = localData, initializing = false)

                // Sync remote profile & academic data silently in background without blocking startup
                viewModelScope.launch {
                    val refreshed = repository.refreshSessionFromRemote(cachedUser)
                    if (refreshed != null && (refreshed.first != cachedUser || refreshed.second != localData)) {
                        applyAcademicData(user = refreshed.first, data = refreshed.second, initializing = false)
                    }
                }
            } else if (repository.hasRemoteAuthSession()) {
                val user = repository.restoreSession()
                if (user != null) {
                    val academicData = repository.loadAcademicData(user.uid)
                    applyAcademicData(user = user, data = academicData, initializing = false)
                } else {
                    _uiState.update { it.copy(isInitializing = false, currentUser = null) }
                }
            } else {
                _uiState.update { it.copy(isInitializing = false, currentUser = null) }
            }
            checkForUpdatesIfDailyDue()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    private fun checkForUpdatesIfDailyDue() {
        viewModelScope.launch {
            val lastChecked = repository.getLastUpdateCheckMillis()
            val now = System.currentTimeMillis()
            if (!AppUpdateChecker.isDailyUpdateCheckDue(lastChecked, now)) {
                return@launch
            }
            repository.setLastUpdateCheckMillis(now)
            val result = AppUpdateChecker.checkLatestRelease()
            if (result is UpdateCheckResult.UpdateAvailable) {
                _uiState.update { it.copy(availableUpdate = result.info) }
            }
        }
    }

    fun checkForUpdates(silent: Boolean = false) {
        if (_uiState.value.isCheckingForUpdate) return
        viewModelScope.launch {
            if (!silent) {
                _uiState.update {
                    it.copy(
                        isCheckingForUpdate = true,
                        updateCheckFeedback = null,
                        updateCheckFeedbackIsError = false
                    )
                }
            }
            repository.setLastUpdateCheckMillis(System.currentTimeMillis())
            when (val result = AppUpdateChecker.checkLatestRelease()) {
                is UpdateCheckResult.UpdateAvailable -> {
                    _uiState.update {
                        it.copy(
                            isCheckingForUpdate = false,
                            availableUpdate = result.info,
                            updateCheckFeedback = if (silent) {
                                it.updateCheckFeedback
                            } else {
                                "Update v${result.info.latestVersion} is available."
                            },
                            updateCheckFeedbackIsError = false
                        )
                    }
                }
                is UpdateCheckResult.UpToDate -> {
                    _uiState.update {
                        it.copy(
                            isCheckingForUpdate = false,
                            updateCheckFeedback = if (silent) {
                                it.updateCheckFeedback
                            } else {
                                "You are on the latest version (v${result.currentVersion})."
                            },
                            updateCheckFeedbackIsError = false
                        )
                    }
                }
                is UpdateCheckResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isCheckingForUpdate = false,
                            updateCheckFeedback = if (silent) it.updateCheckFeedback else result.message,
                            updateCheckFeedbackIsError = !silent
                        )
                    }
                }
            }
        }
    }

    fun clearUpdateFeedback() {
        _uiState.update {
            it.copy(updateCheckFeedback = null, updateCheckFeedbackIsError = false)
        }
    }

    fun dismissAvailableUpdate() {
        if (_uiState.value.isDownloadingUpdate) return
        _uiState.update {
            it.copy(
                availableUpdate = null,
                updateDownloadProgress = null,
                downloadedUpdateApkPath = null,
                updateDownloadError = null
            )
        }
    }

    fun startInAppUpdateDownload() {
        val state = _uiState.value
        val update = state.availableUpdate ?: return
        val url = update.apkDownloadUrl ?: return
        if (state.isDownloadingUpdate) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isDownloadingUpdate = true,
                    updateDownloadProgress = null,
                    downloadedUpdateApkPath = null,
                    updateDownloadError = null
                )
            }
            val result = AppUpdateChecker.downloadUpdateApk(
                context = getApplication(),
                downloadUrl = url,
                tagName = update.tagName
            ) { progressPct ->
                _uiState.update { it.copy(updateDownloadProgress = progressPct) }
            }
            result.onSuccess { file ->
                _uiState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        updateDownloadProgress = 100,
                        downloadedUpdateApkPath = file.absolutePath,
                        updateDownloadError = null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        updateDownloadProgress = null,
                        updateDownloadError = err.localizedMessage ?: "Download failed. Please try again."
                    )
                }
            }
        }
    }

    fun clearAuthError() {
        _uiState.update { it.copy(authError = null) }
    }

    fun clearResetState() {
        _uiState.update {
            it.copy(resetLoading = false, resetError = null, resetSuccessMessage = null)
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun signUp(
        universityName: String,
        userName: String,
        email: String,
        studentId: String,
        password: String
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(authLoading = true, authError = null) }
            when (val outcome = repository.signUp(universityName, userName, email, studentId, password)) {
                is AuthOutcome.Success -> {
                    val data = repository.loadAcademicData(outcome.profile.uid)
                    applyAcademicData(user = outcome.profile, data = data, initializing = false)
                }
                is AuthOutcome.Error -> {
                    _uiState.update { it.copy(authLoading = false, authError = outcome.message) }
                }
            }
        }
    }

    fun login(identifier: String, password: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(authLoading = true, authError = null) }
            when (val outcome = repository.login(identifier, password)) {
                is AuthOutcome.Success -> {
                    val data = repository.loadAcademicData(outcome.profile.uid)
                    applyAcademicData(user = outcome.profile, data = data, initializing = false)
                }
                is AuthOutcome.Error -> {
                    _uiState.update { it.copy(authLoading = false, authError = outcome.message) }
                }
            }
        }
    }

    fun sendPasswordReset(identifier: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(resetLoading = true, resetError = null, resetSuccessMessage = null)
            }
            when (val outcome = repository.sendPasswordReset(identifier)) {
                is ResetPasswordOutcome.Success -> {
                    _uiState.update {
                        it.copy(
                            resetLoading = false,
                            resetSuccessMessage = outcome.message
                        )
                    }
                }
                is ResetPasswordOutcome.Error -> {
                    _uiState.update {
                        it.copy(resetLoading = false, resetError = outcome.message)
                    }
                }
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            repository.logout()
            _uiState.update {
                MainUiState(
                    isInitializing = false,
                    currentUser = null,
                    isFirebaseConfigured = repository.isFirebaseConfigured,
                    themeMode = it.themeMode
                )
            }
        }
    }

    fun addManualSemester(name: String, courses: List<Course>) {
        val cleanName = name.trim().ifBlank { "Semester ${_uiState.value.semesters.size + 1}" }
        val nextOrder = (_uiState.value.semesters.maxOfOrNull { it.orderIndex } ?: -1) + 1
        val newSemester = Semester(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            orderIndex = nextOrder,
            courses = courses
        )
        updateSemesters(_uiState.value.semesters + newSemester, "Added \"$cleanName\"")
    }

    fun importSemesters(imported: List<Semester>, replaceExisting: Boolean) {
        if (imported.isEmpty()) return
        val updated = if (replaceExisting) {
            imported.mapIndexed { idx, sem -> sem.copy(orderIndex = idx) }
        } else {
            val baseOrder = (_uiState.value.semesters.maxOfOrNull { it.orderIndex } ?: -1) + 1
            val reindexed = imported.mapIndexed { idx, sem -> sem.copy(orderIndex = baseOrder + idx) }
            _uiState.value.semesters + reindexed
        }
        val msg = if (replaceExisting) {
            "Imported ${imported.size} semester(s) (replaced previous list)"
        } else {
            "Imported ${imported.size} semester(s)"
        }
        updateSemesters(updated, msg)
    }

    fun updateSemesterName(semesterId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return
        val updated = _uiState.value.semesters.map { sem ->
            if (sem.id == semesterId) sem.copy(name = trimmed) else sem
        }
        updateSemesters(updated, "Updated semester name")
    }

    fun saveEditedSemester(updatedSemester: Semester) {
        val updated = _uiState.value.semesters.map { sem ->
            if (sem.id == updatedSemester.id) updatedSemester else sem
        }
        updateSemesters(updated, "Saved \"${updatedSemester.name}\"")
    }

    fun deleteSemester(semesterId: String) {
        val target = _uiState.value.semesters.firstOrNull { it.id == semesterId }
        val updated = _uiState.value.semesters.filterNot { it.id == semesterId }
        updateSemesters(updated, "Deleted \"${target?.name ?: "semester"}\"")
    }

    fun addCourseToSemester(semesterId: String, course: Course) {
        val updated = _uiState.value.semesters.map { sem ->
            if (sem.id == semesterId) sem.copy(courses = sem.courses + course) else sem
        }
        updateSemesters(updated, "Added ${course.courseTitle}")
    }

    fun updateCourseInSemester(semesterId: String, updatedCourse: Course) {
        val updated = _uiState.value.semesters.map { sem ->
            if (sem.id == semesterId) {
                sem.copy(
                    courses = sem.courses.map { c ->
                        if (c.id == updatedCourse.id) updatedCourse else c
                    }
                )
            } else {
                sem
            }
        }
        updateSemesters(updated, "Updated ${updatedCourse.courseTitle}")
    }

    fun deleteCourseFromSemester(semesterId: String, courseId: String) {
        val updated = _uiState.value.semesters.map { sem ->
            if (sem.id == semesterId) {
                sem.copy(courses = sem.courses.filterNot { it.id == courseId })
            } else {
                sem
            }
        }
        updateSemesters(updated, "Removed course")
    }

    fun saveAsDefault() {
        val state = _uiState.value
        val uid = state.currentUser?.uid ?: return
        val snapshot = DefaultSnapshot(
            semesters = state.semesters,
            savedAtMillis = System.currentTimeMillis()
        )
        var nextData = AcademicData()
        _uiState.update { current ->
            val next = recomputeGoalState(
                current.copy(
                    defaultSnapshot = snapshot,
                    statusMessage = "Saved current results as default baseline"
                )
            )
            nextData = currentAcademicData(next)
            next
        }
        viewModelScope.launch {
            repository.saveAcademicData(uid, nextData)
        }
    }

    fun restoreToDefault() {
        val state = _uiState.value
        val uid = state.currentUser?.uid ?: return
        val snapshot = state.defaultSnapshot ?: return
        val restored = snapshot.semesters.sortedBy { it.orderIndex }
        var nextData = AcademicData()
        _uiState.update { current ->
            val next = recomputeGoalState(
                current.copy(
                    semesters = restored,
                    summary = CgpaCalculator.calculateAcademicSummary(restored),
                    statusMessage = "Restored semesters to saved default"
                )
            )
            nextData = currentAcademicData(next)
            next
        }
        viewModelScope.launch {
            repository.saveAcademicData(uid, nextData)
        }
    }

    fun updateGoalInputs(
        targetCgpa: String = _uiState.value.targetCgpaInput,
        remainingSemesters: String = _uiState.value.remainingSemestersInput,
        remainingCredits: String = _uiState.value.remainingCreditsInput
    ) {
        val uid = _uiState.value.currentUser?.uid
        var nextData = AcademicData()
        _uiState.update { current ->
            val updated = current.copy(
                targetCgpaInput = targetCgpa,
                remainingSemestersInput = remainingSemesters,
                remainingCreditsInput = remainingCredits,
                goalInputError = null
            )
            val next = recomputeGoalState(updated)
            nextData = currentAcademicData(next)
            next
        }
        if (uid != null) {
            viewModelScope.launch {
                repository.saveAcademicDataLocalOnly(uid, nextData)
            }
        }
    }

    fun calculateGoalPlan() {
        val state = _uiState.value
        val target = state.targetCgpaInput.trim().toDoubleOrNull()
        val remSemesters = state.remainingSemestersInput.trim().toIntOrNull()
        val remCredits = state.remainingCreditsInput.trim().toDoubleOrNull()

        val error = when {
            target == null || target < 0.0 || target > 4.0 ->
                "Target CGPA must be between 0.00 and 4.00."
            remSemesters == null || remSemesters < 0 ->
                "Remaining semesters must be 0 or more."
            remCredits == null || remCredits < 0.0 ->
                "Total credits left must be 0 or more."
            remSemesters > 0 && remCredits <= 0.0 ->
                "Enter remaining credits greater than 0 for remaining semesters."
            else -> null
        }

        if (error != null) {
            _uiState.update { it.copy(goalInputError = error) }
            return
        }

        val uid = state.currentUser?.uid
        var nextData = AcademicData()
        _uiState.update { current ->
            val next = recomputeGoalState(current.copy(goalInputError = null))
            nextData = currentAcademicData(next)
            next
        }
        if (uid != null) {
            viewModelScope.launch {
                repository.saveAcademicData(uid, nextData)
            }
        }
    }

    fun toggleRetakeCourse(courseId: String) {
        val state = _uiState.value
        val plan = state.goalPlanResult ?: return
        val baseSet = (state.customSelectedRetakeIds ?: plan.recommendedRetakeIds).toMutableSet()
        if (courseId in baseSet) {
            baseSet.remove(courseId)
        } else {
            baseSet.add(courseId)
        }
        val uid = state.currentUser?.uid
        var nextData = AcademicData()
        _uiState.update { current ->
            val next = recomputeGoalState(current.copy(customSelectedRetakeIds = baseSet))
            nextData = currentAcademicData(next)
            next
        }
        if (uid != null) {
            viewModelScope.launch {
                repository.saveAcademicData(uid, nextData)
            }
        }
    }

    fun resetRetakesToRecommended() {
        val uid = _uiState.value.currentUser?.uid
        var nextData = AcademicData()
        _uiState.update { current ->
            val next = recomputeGoalState(current.copy(customSelectedRetakeIds = null))
            nextData = currentAcademicData(next)
            next
        }
        if (uid != null) {
            viewModelScope.launch {
                repository.saveAcademicData(uid, nextData)
            }
        }
    }

    fun addProgressSemester(name: String, courses: List<ProgressCourse>) {
        val cleanName = name.trim().ifBlank { "Semester ${_uiState.value.progressSemesters.size + 1}" }
        val nextOrder = (_uiState.value.progressSemesters.maxOfOrNull { it.orderIndex } ?: -1) + 1
        val newSemester = ProgressSemester(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            orderIndex = nextOrder,
            courses = courses
        )
        updateProgressSemesters(
            listOf(newSemester) + _uiState.value.progressSemesters,
            "Added \"$cleanName\" to Semester Progress"
        )
    }

    fun updateProgressSemester(updatedSemester: ProgressSemester) {
        val updated = _uiState.value.progressSemesters.map { sem ->
            if (sem.id == updatedSemester.id) updatedSemester else sem
        }
        updateProgressSemesters(updated, "Updated \"${updatedSemester.name}\"")
    }

    fun deleteProgressSemester(semesterId: String) {
        val target = _uiState.value.progressSemesters.firstOrNull { it.id == semesterId }
        val updated = _uiState.value.progressSemesters.filterNot { it.id == semesterId }
        updateProgressSemesters(updated, "Deleted \"${target?.name ?: "semester"}\"")
    }

    fun updateProgressCourse(semesterId: String, updatedCourse: ProgressCourse) {
        val updated = _uiState.value.progressSemesters.map { sem ->
            if (sem.id == semesterId) {
                sem.copy(
                    courses = sem.courses.map { c ->
                        if (c.id == updatedCourse.id) updatedCourse else c
                    }
                )
            } else {
                sem
            }
        }
        updateProgressSemesters(updated, message = null)
    }

    fun deleteProgressCourse(semesterId: String, courseId: String) {
        val updated = _uiState.value.progressSemesters.map { sem ->
            if (sem.id == semesterId) {
                sem.copy(courses = sem.courses.filterNot { it.id == courseId })
            } else {
                sem
            }
        }
        updateProgressSemesters(updated, "Removed course")
    }

    private fun updateProgressSemesters(newList: List<ProgressSemester>, message: String?) {
        val orderedTopFirst = newList.sortedByDescending { it.orderIndex }
        val state = _uiState.value
        val uid = state.currentUser?.uid ?: return
        var nextData = AcademicData()
        _uiState.update {
            val next = it.copy(
                progressSemesters = orderedTopFirst,
                statusMessage = message ?: it.statusMessage
            )
            nextData = currentAcademicData(next)
            next
        }
        viewModelScope.launch {
            repository.saveAcademicData(uid, nextData)
        }
    }

    private fun updateSemesters(newSemesters: List<Semester>, message: String) {
        val ordered = newSemesters.sortedBy { it.orderIndex }
        val state = _uiState.value
        val uid = state.currentUser?.uid ?: return
        var nextData = AcademicData()
        _uiState.update { current ->
            val next = recomputeGoalState(
                current.copy(
                    semesters = ordered,
                    summary = CgpaCalculator.calculateAcademicSummary(ordered),
                    statusMessage = message
                )
            )
            nextData = currentAcademicData(next)
            next
        }
        viewModelScope.launch {
            val synced = repository.saveAcademicData(uid, nextData)
            if (!synced && repository.isFirebaseConfigured) {
                _uiState.update {
                    it.copy(statusMessage = "$message (saved locally; cloud sync pending)")
                }
            }
        }
    }

    private fun currentAcademicData(state: MainUiState): AcademicData = AcademicData(
        semesters = state.semesters,
        defaultSnapshot = state.defaultSnapshot,
        progressSemesters = state.progressSemesters,
        goalPlannerState = GoalPlannerState(
            targetCgpaInput = state.targetCgpaInput,
            remainingSemestersInput = state.remainingSemestersInput,
            remainingCreditsInput = state.remainingCreditsInput,
            customSelectedRetakeIds = state.customSelectedRetakeIds?.toList()
        )
    )

    private fun applyAcademicData(
        user: UserProfile,
        data: AcademicData,
        initializing: Boolean
    ) {
        val ordered = data.semesters.sortedBy { it.orderIndex }
        val orderedProgress = data.progressSemesters.sortedByDescending { it.orderIndex }
        val savedGoal = data.goalPlannerState
        _uiState.update { current ->
            val next = current.copy(
                isInitializing = initializing,
                authLoading = false,
                authError = null,
                currentUser = user,
                semesters = ordered,
                defaultSnapshot = data.defaultSnapshot,
                progressSemesters = orderedProgress,
                summary = CgpaCalculator.calculateAcademicSummary(ordered),
                targetCgpaInput = savedGoal?.targetCgpaInput ?: current.targetCgpaInput,
                remainingSemestersInput = savedGoal?.remainingSemestersInput ?: current.remainingSemestersInput,
                remainingCreditsInput = savedGoal?.remainingCreditsInput ?: current.remainingCreditsInput,
                customSelectedRetakeIds = savedGoal?.customSelectedRetakeIds?.toSet(),
                goalInputError = null
            )
            recomputeGoalState(next)
        }
    }

    private fun recomputeGoalState(state: MainUiState): MainUiState {
        val target = state.targetCgpaInput.trim().toDoubleOrNull() ?: return state
        val remSemesters = state.remainingSemestersInput.trim().toIntOrNull() ?: return state
        val remCredits = state.remainingCreditsInput.trim().toDoubleOrNull() ?: return state
        if (target < 0.0 || target > 4.0 || remSemesters < 0 || remCredits < 0.0) return state

        val hasSavedDefault = state.defaultSnapshot != null
        val baselineSemesters = state.defaultSnapshot?.semesters ?: state.semesters
        if (baselineSemesters.isEmpty()) {
            return state.copy(goalPlanResult = null)
        }

        val result = GoalPlannerEngine.evaluate(
            baselineSemesters = baselineSemesters,
            isUsingDefaultBaseline = hasSavedDefault,
            targetCgpa = target,
            remainingSemesters = remSemesters,
            remainingCredits = remCredits,
            customSelectedRetakeIds = state.customSelectedRetakeIds
        )
        return state.copy(goalPlanResult = result)
    }
}
