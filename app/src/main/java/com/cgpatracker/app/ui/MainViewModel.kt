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
import com.cgpatracker.app.domain.model.ProgressCourse
import com.cgpatracker.app.domain.model.ProgressSemester
import com.cgpatracker.app.domain.model.Semester
import com.cgpatracker.app.domain.model.ThemeMode
import com.cgpatracker.app.domain.model.UserProfile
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
    val availableUpdate: AppUpdateInfo? = null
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
        checkForUpdates(silent = true)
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
            val user = repository.restoreSession()
            if (user != null) {
                val academicData = repository.loadAcademicData(user.uid)
                applyAcademicData(user = user, data = academicData, initializing = false)
            } else {
                _uiState.update { it.copy(isInitializing = false, currentUser = null) }
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun checkForUpdates(silent: Boolean = false) {
        if (_uiState.value.isCheckingForUpdate) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isCheckingForUpdate = true,
                    updateCheckFeedback = if (silent) it.updateCheckFeedback else null,
                    updateCheckFeedbackIsError = false
                )
            }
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
        _uiState.update { it.copy(availableUpdate = null) }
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
        val newData = AcademicData(
            semesters = state.semesters,
            defaultSnapshot = snapshot,
            progressSemesters = state.progressSemesters
        )
        _uiState.update { current ->
            val next = current.copy(
                defaultSnapshot = snapshot,
                customSelectedRetakeIds = null,
                statusMessage = "Saved current results as default baseline"
            )
            recomputeGoalState(next)
        }
        viewModelScope.launch {
            repository.saveAcademicData(uid, newData)
        }
    }

    fun restoreToDefault() {
        val state = _uiState.value
        val uid = state.currentUser?.uid ?: return
        val snapshot = state.defaultSnapshot ?: return
        val restored = snapshot.semesters.sortedBy { it.orderIndex }
        val newData = AcademicData(
            semesters = restored,
            defaultSnapshot = snapshot,
            progressSemesters = state.progressSemesters
        )
        _uiState.update { current ->
            val next = current.copy(
                semesters = restored,
                summary = CgpaCalculator.calculateAcademicSummary(restored),
                customSelectedRetakeIds = null,
                statusMessage = "Restored semesters to saved default"
            )
            recomputeGoalState(next)
        }
        viewModelScope.launch {
            repository.saveAcademicData(uid, newData)
        }
    }

    fun updateGoalInputs(
        targetCgpa: String = _uiState.value.targetCgpaInput,
        remainingSemesters: String = _uiState.value.remainingSemestersInput,
        remainingCredits: String = _uiState.value.remainingCreditsInput
    ) {
        _uiState.update {
            it.copy(
                targetCgpaInput = targetCgpa,
                remainingSemestersInput = remainingSemesters,
                remainingCreditsInput = remainingCredits,
                goalInputError = null
            )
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

        _uiState.update { current ->
            recomputeGoalState(current.copy(goalInputError = null, customSelectedRetakeIds = null))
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
        _uiState.update { current ->
            recomputeGoalState(current.copy(customSelectedRetakeIds = baseSet))
        }
    }

    fun resetRetakesToRecommended() {
        _uiState.update { current ->
            recomputeGoalState(current.copy(customSelectedRetakeIds = null))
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
        val newData = AcademicData(
            semesters = state.semesters,
            defaultSnapshot = state.defaultSnapshot,
            progressSemesters = orderedTopFirst
        )
        _uiState.update {
            it.copy(
                progressSemesters = orderedTopFirst,
                statusMessage = message ?: it.statusMessage
            )
        }
        viewModelScope.launch {
            repository.saveAcademicData(uid, newData)
        }
    }

    private fun updateSemesters(newSemesters: List<Semester>, message: String) {
        val ordered = newSemesters.sortedBy { it.orderIndex }
        val state = _uiState.value
        val uid = state.currentUser?.uid ?: return
        val newData = AcademicData(
            semesters = ordered,
            defaultSnapshot = state.defaultSnapshot,
            progressSemesters = state.progressSemesters
        )
        _uiState.update { current ->
            val next = current.copy(
                semesters = ordered,
                summary = CgpaCalculator.calculateAcademicSummary(ordered),
                statusMessage = message
            )
            recomputeGoalState(next)
        }
        viewModelScope.launch {
            val synced = repository.saveAcademicData(uid, newData)
            if (!synced && repository.isFirebaseConfigured) {
                _uiState.update {
                    it.copy(statusMessage = "$message (saved locally; cloud sync pending)")
                }
            }
        }
    }

    private fun applyAcademicData(
        user: UserProfile,
        data: AcademicData,
        initializing: Boolean
    ) {
        val ordered = data.semesters.sortedBy { it.orderIndex }
        val orderedProgress = data.progressSemesters.sortedByDescending { it.orderIndex }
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
                customSelectedRetakeIds = null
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
