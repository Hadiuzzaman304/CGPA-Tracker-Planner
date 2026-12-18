package com.cgpatracker.app.data

import com.cgpatracker.app.domain.logic.CgpaCalculator
import com.cgpatracker.app.domain.model.AcademicData
import com.cgpatracker.app.domain.model.Course
import com.cgpatracker.app.domain.model.DefaultSnapshot
import com.cgpatracker.app.domain.model.Semester
import com.cgpatracker.app.domain.model.ThemeMode
import com.cgpatracker.app.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class InMemoryPreferencesStorage : PreferencesStorage {
    private val themeFlow = MutableStateFlow(ThemeMode.SYSTEM)
    private var activeUser: UserProfile? = null
    private val accounts = mutableMapOf<String, LocalAccountRecord>()
    private val academicByUid = mutableMapOf<String, AcademicData>()
    private var lastUpdateCheckMillis: Long = 0L

    override val themeModeFlow: Flow<ThemeMode> = themeFlow

    override suspend fun setThemeMode(mode: ThemeMode) {
        themeFlow.value = mode
    }

    override suspend fun getActiveUser(): UserProfile? = activeUser

    override suspend fun setActiveUser(profile: UserProfile?) {
        activeUser = profile
    }

    override suspend fun getLocalAccounts(): Map<String, LocalAccountRecord> = accounts.toMap()

    override suspend fun saveLocalAccount(studentIdKey: String, record: LocalAccountRecord) {
        accounts[studentIdKey] = record
    }

    override suspend fun getAcademicData(uid: String): AcademicData =
        academicByUid[uid] ?: AcademicData()

    override suspend fun saveAcademicData(uid: String, data: AcademicData) {
        academicByUid[uid] = data
    }

    override suspend fun getLastUpdateCheckMillis(): Long = lastUpdateCheckMillis

    override suspend fun setLastUpdateCheckMillis(timestampMillis: Long) {
        lastUpdateCheckMillis = timestampMillis
    }
}

private class FakeRemoteBackend(override var isAvailable: Boolean = true) : RemoteAcademicBackend {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    val students = mutableMapOf<String, RemoteStudentRecord>()
    val studentLookup = mutableMapOf<String, String>()
    val emailIndex = mutableMapOf<String, String>()
    private val authPasswords = mutableMapOf<String, String>()
    private var signedInEmail: String? = null
    val resetEmailsSent = mutableListOf<String>()

    override fun currentAuthUid(): String? =
        signedInEmail?.let { "auth_${FirebaseAvailability.emailToKey(it)}" }

    override suspend fun lookupEmailByStudentKey(studentKey: String): String? {
        if (!isAvailable) return null
        return studentLookup[studentKey]
    }

    override suspend fun lookupStudentKeyByEmailKey(emailKey: String): String? {
        if (!isAvailable) return null
        return emailIndex[emailKey]
    }

    override suspend fun signUpAuth(
        email: String,
        password: String,
        displayName: String
    ): RemoteAuthResult {
        if (!isAvailable) return RemoteAuthResult.Error("Offline", isNetworkError = true)
        if (authPasswords.containsKey(email)) {
            return RemoteAuthResult.Error("This email is already registered.")
        }
        authPasswords[email] = password
        signedInEmail = email
        return RemoteAuthResult.Success("auth_${FirebaseAvailability.emailToKey(email)}")
    }

    override suspend fun signInAuth(email: String, password: String): RemoteAuthResult {
        if (!isAvailable) return RemoteAuthResult.Error("Offline", isNetworkError = true)
        val stored = authPasswords[email]
            ?: return RemoteAuthResult.Error("No account found.")
        if (stored != password) {
            return RemoteAuthResult.Error("Wrong password.")
        }
        signedInEmail = email
        return RemoteAuthResult.Success("auth_${FirebaseAvailability.emailToKey(email)}")
    }

    override suspend fun sendPasswordResetEmail(email: String): ResetPasswordOutcome {
        if (!isAvailable) return ResetPasswordOutcome.Error("Offline")
        if (!authPasswords.containsKey(email)) {
            return ResetPasswordOutcome.Error("No registered account found for this email.")
        }
        resetEmailsSent.add(email)
        return ResetPasswordOutcome.Success("Password reset email sent to $email")
    }

    override suspend fun deleteCurrentAuthUser() {
        signedInEmail?.let { authPasswords.remove(it) }
        signedInEmail = null
    }

    override fun signOutAuth() {
        signedInEmail = null
    }

    override suspend fun getStudent(studentKey: String): RemoteStudentRecord? {
        if (!isAvailable) return null
        return students[studentKey]
    }

    override suspend fun createStudentRecord(
        studentKey: String,
        authUid: String,
        profile: UserProfile,
        createdAt: Long,
        academicData: AcademicData
    ): Boolean {
        if (!isAvailable) return false
        students[studentKey] = RemoteStudentRecord(
            profile = profile,
            authUid = authUid,
            academicJson = json.encodeToString(academicData)
        )
        studentLookup[studentKey] = profile.email
        if (profile.email.isNotBlank()) {
            emailIndex[FirebaseAvailability.emailToKey(profile.email)] = studentKey
        }
        return true
    }

    override suspend fun saveAcademicData(
        studentKey: String,
        authUid: String,
        fallbackAccount: LocalAccountRecord?,
        data: AcademicData
    ): Boolean {
        if (!isAvailable) return false
        val existing = students[studentKey]
        if (existing == null && fallbackAccount == null) return false
        val profile = existing?.profile ?: fallbackAccount!!.profile
        val resolvedAuthUid = existing?.authUid ?: authUid
        students[studentKey] = RemoteStudentRecord(
            profile = profile,
            authUid = resolvedAuthUid,
            academicJson = json.encodeToString(data)
        )
        return true
    }
}

class CgpaRepositoryTest {

    @Test
    fun signUp_blocksDuplicateStudentIdAndEmail_andSupportsDualLoginAndReset() = runBlocking {
        val local = InMemoryPreferencesStorage()
        val remote = FakeRemoteBackend(isAvailable = true)
        val repo = CgpaRepository(local, remote)

        // Validation errors
        assertTrue(repo.signUp("", "Ome", "student@example.edu", "232-15-901", "secret123") is AuthOutcome.Error)
        assertTrue(repo.signUp("DIU", "Ome", "bad-email", "232-15-901", "secret123") is AuthOutcome.Error)
        assertTrue(repo.signUp("DIU", "Ome", "student@example.edu", "232-15-901", "12345") is AuthOutcome.Error)

        // Valid sign up
        val signUpOutcome = repo.signUp(
            universityName = "Daffodil International University",
            userName = "Alex Rahman",
            email = "alex@example.edu",
            studentId = "232-15-901",
            password = "secret123"
        )
        assertTrue(signUpOutcome is AuthOutcome.Success)
        val profile = (signUpOutcome as AuthOutcome.Success).profile
        assertEquals("232-15-901", profile.studentId)
        assertEquals("alex@example.edu", profile.email)

        // Duplicate Student ID rejected even with different email
        val dupId = repo.signUp("DIU", "Other", "other@example.edu", "232-15-901", "pass123")
        assertTrue(dupId is AuthOutcome.Error)

        // Duplicate Email rejected even with different Student ID
        val dupEmail = repo.signUp("DIU", "Other", "ALEX@EXAMPLE.EDU", "999-99-999", "pass123")
        assertTrue(dupEmail is AuthOutcome.Error)

        // Logout clears active session
        repo.logout()
        assertNull(repo.restoreSession())

        // Wrong password rejected
        assertTrue(repo.login("232-15-901", "wrongpass") is AuthOutcome.Error)
        assertTrue(repo.login("alex@example.edu", "wrongpass") is AuthOutcome.Error)

        // Login with Student ID + Password succeeds
        val loginById = repo.login("232-15-901", "secret123")
        assertTrue(loginById is AuthOutcome.Success)
        assertEquals("Alex Rahman", (loginById as AuthOutcome.Success).profile.userName)

        // Logout and Login with Email + Password succeeds
        repo.logout()
        val loginByEmail = repo.login("alex@example.edu", "secret123")
        assertTrue(loginByEmail is AuthOutcome.Success)
        assertEquals("232-15-901", (loginByEmail as AuthOutcome.Success).profile.studentId)
        assertNotNull(repo.restoreSession())

        // Forgot Password works via both Email and Student ID
        val resetByEmail = repo.sendPasswordReset("alex@example.edu")
        assertTrue(resetByEmail is ResetPasswordOutcome.Success)
        val resetById = repo.sendPasswordReset("232-15-901")
        assertTrue(resetById is ResetPasswordOutcome.Success)
        assertEquals(2, remote.resetEmailsSent.size)

        // Forgot Password rejects unknown Student ID
        val resetUnknown = repo.sendPasswordReset("000-00-000")
        assertTrue(resetUnknown is ResetPasswordOutcome.Error)
    }

    @Test
    fun addRemoveSemesters_andSaveRestoreDefault_syncsCrossDeviceByEmailOrId() = runBlocking {
        val local = InMemoryPreferencesStorage()
        val remote = FakeRemoteBackend(isAvailable = true)
        val repo = CgpaRepository(local, remote)

        val signUp = repo.signUp(
            "DIU",
            "Alex",
            "alex@example.edu",
            "232-15-901",
            "pass123"
        ) as AuthOutcome.Success
        val uid = signUp.profile.uid

        val sem1 = Semester(
            id = "s1",
            name = "Fall 2023",
            orderIndex = 0,
            courses = listOf(
                Course("c1", "CSE112", "Computer Fundamentals", 3.0, "A+", 4.00),
                Course("c2", "MAT101", "Mathematics I", 3.0, "B", 3.00)
            )
        )
        val sem2 = Semester(
            id = "s2",
            name = "Spring 2024",
            orderIndex = 1,
            courses = listOf(
                Course("c3", "CSE123", "Data Structure", 3.0, "A", 3.75)
            )
        )

        val defaultSnap = DefaultSnapshot(listOf(sem1, sem2), savedAtMillis = 1000L)
        assertTrue(repo.saveAcademicData(uid, AcademicData(listOf(sem1, sem2), defaultSnap)))

        // Remove semester 2
        assertTrue(repo.saveAcademicData(uid, AcademicData(listOf(sem1), defaultSnap)))
        assertEquals(1, repo.loadAcademicData(uid).semesters.size)
        assertEquals(2, repo.loadAcademicData(uid).defaultSnapshot?.semesters?.size)

        // Fresh second device logs in with Email + Password
        val device2Repo = CgpaRepository(InMemoryPreferencesStorage(), remote)
        val device2Login = device2Repo.login("alex@example.edu", "pass123")
        assertTrue(device2Login is AuthOutcome.Success)
        val loadedOnDevice2 = device2Repo.loadAcademicData(uid)
        assertEquals(1, loadedOnDevice2.semesters.size)
        assertEquals("Fall 2023", loadedOnDevice2.semesters.first().name)
        assertEquals(2, loadedOnDevice2.defaultSnapshot?.semesters?.size)
        assertEquals(3.50, CgpaCalculator.calculateAcademicSummary(loadedOnDevice2.semesters).cgpa, 0.001)
    }

    @Test
    fun noLocalSignInOrDbAccessWithoutAuth_andSessionPersistsUntilLogout() = runBlocking {
        val local = InMemoryPreferencesStorage()
        val remote = FakeRemoteBackend(isAvailable = false)
        val offlineRepo = CgpaRepository(local, remote)

        // Cannot sign up or log in without Firebase authentication
        assertTrue(offlineRepo.signUp("DIU", "Ome", "ome@diu.edu.bd", "024232", "pass123") is AuthOutcome.Error)
        assertTrue(offlineRepo.login("ome@diu.edu.bd", "pass123") is AuthOutcome.Error)
        assertTrue(offlineRepo.login("024232", "pass123") is AuthOutcome.Error)
        assertFalse(offlineRepo.saveAcademicData("024232", AcademicData()))

        // Sign up when authenticated & online
        remote.isAvailable = true
        val signUp = offlineRepo.signUp("DIU", "Ome", "ome@diu.edu.bd", "024232", "pass123")
        assertTrue(signUp is AuthOutcome.Success)
        val uid = (signUp as AuthOutcome.Success).profile.uid

        // Remains logged in while authenticated (even if network temporarily drops)
        remote.isAvailable = false
        assertNotNull(offlineRepo.restoreSessionFast())
        assertNotNull(offlineRepo.restoreSession())

        // Fresh uncached device cannot log in with Student ID without authenticating via Email first
        remote.isAvailable = true
        val device2Repo = CgpaRepository(InMemoryPreferencesStorage(), remote)
        assertTrue(device2Repo.login("024232", "pass123") is AuthOutcome.Error)
        assertTrue(device2Repo.login("ome@diu.edu.bd", "pass123") is AuthOutcome.Success)

        // Logout clears session completely
        device2Repo.logout()
        assertNull(device2Repo.restoreSession())
        assertFalse(device2Repo.saveAcademicData(uid, AcademicData()))
    }
}
