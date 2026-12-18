package com.cgpatracker.app.data

import android.content.Context
import com.cgpatracker.app.domain.logic.CgpaCalculator
import com.cgpatracker.app.domain.model.AcademicData
import com.cgpatracker.app.domain.model.ThemeMode
import com.cgpatracker.app.domain.model.UserProfile
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.userProfileChangeRequest
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

sealed interface AuthOutcome {
    data class Success(val profile: UserProfile, val usingFirebase: Boolean) : AuthOutcome
    data class Error(val message: String) : AuthOutcome
}

sealed interface ResetPasswordOutcome {
    data class Success(val message: String) : ResetPasswordOutcome
    data class Error(val message: String) : ResetPasswordOutcome
}

sealed interface RemoteAuthResult {
    data class Success(val authUid: String) : RemoteAuthResult
    data class Error(val message: String, val isNetworkError: Boolean = false) : RemoteAuthResult
}

data class RemoteStudentRecord(
    val profile: UserProfile,
    val authUid: String,
    val academicJson: String
)

interface RemoteAcademicBackend {
    val isAvailable: Boolean
    fun currentAuthUid(): String?
    suspend fun lookupEmailByStudentKey(studentKey: String): String?
    suspend fun lookupStudentKeyByEmailKey(emailKey: String): String?
    suspend fun signUpAuth(email: String, password: String, displayName: String): RemoteAuthResult
    suspend fun signInAuth(email: String, password: String): RemoteAuthResult
    suspend fun sendPasswordResetEmail(email: String): ResetPasswordOutcome
    suspend fun deleteCurrentAuthUser()
    fun signOutAuth()
    suspend fun getStudent(studentKey: String): RemoteStudentRecord?
    suspend fun createStudentRecord(
        studentKey: String,
        authUid: String,
        profile: UserProfile,
        createdAt: Long,
        academicData: AcademicData
    ): Boolean
    suspend fun saveAcademicData(
        studentKey: String,
        authUid: String,
        fallbackAccount: LocalAccountRecord?,
        data: AcademicData
    ): Boolean
}

class FirebaseRemoteBackend(context: Context) : RemoteAcademicBackend {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val database: FirebaseDatabase? by lazy {
        FirebaseAvailability.database(context)
    }

    private val auth: FirebaseAuth? by lazy {
        FirebaseAvailability.auth(context)
    }

    override val isAvailable: Boolean
        get() = database != null && auth != null

    override fun currentAuthUid(): String? = auth?.currentUser?.uid

    override suspend fun lookupEmailByStudentKey(studentKey: String): String? {
        val db = database ?: return null
        return try {
            val snap = withTimeoutOrNull(5000L) {
                db.reference.child("studentLookup").child(studentKey).child("email").get().await()
            } ?: return null
            snap.getValue(String::class.java)?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun lookupStudentKeyByEmailKey(emailKey: String): String? {
        val db = database ?: return null
        return try {
            val snap = withTimeoutOrNull(5000L) {
                db.reference.child("emailIndex").child(emailKey).child("studentKey").get().await()
            } ?: return null
            snap.getValue(String::class.java)?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun signUpAuth(
        email: String,
        password: String,
        displayName: String
    ): RemoteAuthResult {
        val firebaseAuth = auth
            ?: return RemoteAuthResult.Error("Authentication service is unavailable.")
        return try {
            val result = withTimeoutOrNull(8000L) {
                firebaseAuth.createUserWithEmailAndPassword(email, password).await()
            } ?: return RemoteAuthResult.Error(
                "Network timeout. Check your internet connection.",
                isNetworkError = true
            )
            val user = result.user
                ?: return RemoteAuthResult.Error("Failed to create account.")
            runCatching {
                user.updateProfile(userProfileChangeRequest { this.displayName = displayName }).await()
            }
            RemoteAuthResult.Success(user.uid)
        } catch (_: FirebaseAuthUserCollisionException) {
            RemoteAuthResult.Error("This email is already registered. Please log in instead.")
        } catch (_: FirebaseAuthWeakPasswordException) {
            RemoteAuthResult.Error("Password must be at least 6 characters.")
        } catch (_: FirebaseNetworkException) {
            RemoteAuthResult.Error(
                "No internet connection. Please connect to sign up.",
                isNetworkError = true
            )
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "Sign up failed."
            if (msg.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true) ||
                msg.contains("OPERATION_NOT_ALLOWED", ignoreCase = true)
            ) {
                RemoteAuthResult.Error(
                    "Registration is currently unavailable. Please try again later."
                )
            } else {
                RemoteAuthResult.Error(msg)
            }
        }
    }

    override suspend fun signInAuth(email: String, password: String): RemoteAuthResult {
        val firebaseAuth = auth
            ?: return RemoteAuthResult.Error("Authentication service is unavailable.", isNetworkError = true)
        return try {
            val result = withTimeoutOrNull(8000L) {
                firebaseAuth.signInWithEmailAndPassword(email, password).await()
            } ?: return RemoteAuthResult.Error(
                "Network timeout. Check your internet connection.",
                isNetworkError = true
            )
            val uid = result.user?.uid
                ?: return RemoteAuthResult.Error("Authentication failed.")
            RemoteAuthResult.Success(uid)
        } catch (_: FirebaseAuthInvalidUserException) {
            RemoteAuthResult.Error("No account found for these credentials.")
        } catch (_: FirebaseAuthInvalidCredentialsException) {
            RemoteAuthResult.Error("Incorrect credentials or password.")
        } catch (_: FirebaseNetworkException) {
            RemoteAuthResult.Error(
                "No internet connection.",
                isNetworkError = true
            )
        } catch (e: Exception) {
            RemoteAuthResult.Error(e.localizedMessage ?: "Login failed.")
        }
    }

    override suspend fun sendPasswordResetEmail(email: String): ResetPasswordOutcome {
        val firebaseAuth = auth
            ?: return ResetPasswordOutcome.Error("Password reset service is unavailable.")
        return try {
            val completed = withTimeoutOrNull(8000L) {
                firebaseAuth.sendPasswordResetEmail(email).await()
                true
            }
            if (completed == true) {
                ResetPasswordOutcome.Success(
                    "Password reset email sent to $email. Please check your inbox and spam folder."
                )
            } else {
                ResetPasswordOutcome.Error("Network timeout while sending reset email.")
            }
        } catch (_: FirebaseAuthInvalidUserException) {
            ResetPasswordOutcome.Error("No account is registered with $email.")
        } catch (_: FirebaseNetworkException) {
            ResetPasswordOutcome.Error("No internet connection. Please try again when online.")
        } catch (e: Exception) {
            ResetPasswordOutcome.Error(e.localizedMessage ?: "Could not send password reset email.")
        }
    }

    override suspend fun deleteCurrentAuthUser() {
        runCatching {
            auth?.currentUser?.delete()?.await()
        }
    }

    override fun signOutAuth() {
        runCatching { auth?.signOut() }
    }

    override suspend fun getStudent(studentKey: String): RemoteStudentRecord? {
        val db = database ?: return null
        return try {
            val snap = withTimeoutOrNull(5000L) {
                db.reference.child("students").child(studentKey).get().await()
            } ?: return null

            if (!snap.exists()) return null

            val profile = UserProfile(
                uid = studentKey,
                universityName = snap.child("universityName").getValue(String::class.java).orEmpty(),
                userName = snap.child("userName").getValue(String::class.java).orEmpty(),
                studentId = snap.child("studentId").getValue(String::class.java).orEmpty(),
                email = snap.child("email").getValue(String::class.java).orEmpty()
            )
            val authUid = snap.child("authUid").getValue(String::class.java).orEmpty()
            val academicJson = snap.child("academicJson").getValue(String::class.java).orEmpty()
            RemoteStudentRecord(profile, authUid, academicJson)
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun createStudentRecord(
        studentKey: String,
        authUid: String,
        profile: UserProfile,
        createdAt: Long,
        academicData: AcademicData
    ): Boolean {
        val db = database ?: return false
        return try {
            val summary = CgpaCalculator.calculateAcademicSummary(academicData.semesters)
            val emailKey = FirebaseAvailability.emailToKey(profile.email)

            val lookupWritten = withTimeoutOrNull(5000L) {
                db.reference.child("studentLookup").child(studentKey)
                    .setValue(mapOf("email" to profile.email, "authUid" to authUid))
                    .await()
                true
            } ?: false
            if (!lookupWritten) return false

            withTimeoutOrNull(5000L) {
                db.reference.child("emailIndex").child(emailKey)
                    .setValue(mapOf("studentKey" to studentKey, "authUid" to authUid))
                    .await()
            }

            val payload = mapOf(
                "uid" to studentKey,
                "authUid" to authUid,
                "universityName" to profile.universityName,
                "userName" to profile.userName,
                "studentId" to profile.studentId,
                "email" to profile.email,
                "createdAt" to createdAt,
                "updatedAt" to createdAt,
                "cgpa" to summary.cgpa,
                "totalCredits" to summary.totalCredits,
                "completedSemesters" to summary.completedSemesters,
                "academicJson" to json.encodeToString(academicData),
                "defaultResultJson" to academicData.defaultSnapshot?.let { json.encodeToString(it) }.orEmpty()
            )
            withTimeoutOrNull(5000L) {
                db.reference.child("students").child(studentKey).setValue(payload).await()
                true
            } ?: false
        } catch (_: Exception) {
            false
        }
    }

    override suspend fun saveAcademicData(
        studentKey: String,
        authUid: String,
        fallbackAccount: LocalAccountRecord?,
        data: AcademicData
    ): Boolean {
        val db = database ?: return false
        return try {
            val summary = CgpaCalculator.calculateAcademicSummary(data.semesters)
            val defaultSummary = data.defaultSnapshot?.let {
                CgpaCalculator.calculateAcademicSummary(it.semesters)
            }
            val now = System.currentTimeMillis()
            val ref = db.reference.child("students").child(studentKey)

            val existing = withTimeoutOrNull(3500L) {
                ref.child("uid").get().await().exists()
            } ?: false

            if (!existing && fallbackAccount != null) {
                return createStudentRecord(
                    studentKey = studentKey,
                    authUid = authUid,
                    profile = fallbackAccount.profile,
                    createdAt = fallbackAccount.createdAt,
                    academicData = data
                )
            }

            val updates = mutableMapOf<String, Any?>(
                "cgpa" to summary.cgpa,
                "totalCredits" to summary.totalCredits,
                "completedSemesters" to summary.completedSemesters,
                "updatedAt" to now,
                "academicJson" to json.encodeToString(data),
                "defaultResultJson" to data.defaultSnapshot?.let { json.encodeToString(it) }.orEmpty()
            )
            if (defaultSummary != null) {
                updates["defaultCgpa"] = defaultSummary.cgpa
                updates["defaultCredits"] = defaultSummary.totalCredits
                updates["defaultSavedAt"] = data.defaultSnapshot.savedAtMillis
            }

            withTimeoutOrNull(5000L) {
                ref.updateChildren(updates).await()
                true
            } ?: false
        } catch (_: Exception) {
            false
        }
    }
}

class CgpaRepository(
    private val localStore: PreferencesStorage,
    private val remoteBackend: RemoteAcademicBackend
) {
    constructor(context: Context) : this(
        localStore = LocalPreferencesStore(context),
        remoteBackend = FirebaseRemoteBackend(context)
    )

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val isFirebaseConfigured: Boolean
        get() = remoteBackend.isAvailable

    val themeModeFlow: Flow<ThemeMode> = localStore.themeModeFlow

    suspend fun setThemeMode(mode: ThemeMode) {
        localStore.setThemeMode(mode)
    }

    suspend fun restoreSessionFast(): UserProfile? {
        val authUid = remoteBackend.currentAuthUid()
        if (authUid == null) {
            localStore.setActiveUser(null)
            return null
        }
        return localStore.getActiveUser()
    }

    suspend fun hasRemoteAuthSession(): Boolean = remoteBackend.currentAuthUid() != null

    suspend fun loadLocalAcademicData(uid: String): AcademicData = localStore.getAcademicData(uid)

    suspend fun refreshSessionFromRemote(cachedUser: UserProfile): Pair<UserProfile, AcademicData>? {
        remoteBackend.currentAuthUid() ?: return null
        val remote = runCatching { remoteBackend.getStudent(cachedUser.uid) }.getOrNull() ?: return null
        val refreshedUser = remote.profile.copy(
            uid = cachedUser.uid,
            universityName = remote.profile.universityName.ifBlank { cachedUser.universityName },
            userName = remote.profile.userName.ifBlank { cachedUser.userName },
            studentId = remote.profile.studentId.ifBlank { cachedUser.studentId },
            email = remote.profile.email.ifBlank { cachedUser.email }
        )
        localStore.setActiveUser(refreshedUser)
        val mergedData = mergeRemoteAcademicWithLocal(cachedUser.uid, remote.academicJson)
        return refreshedUser to mergedData
    }

    suspend fun restoreSession(): UserProfile? {
        val authUid = remoteBackend.currentAuthUid()
        if (authUid == null) {
            localStore.setActiveUser(null)
            return null
        }
        val cachedUser = localStore.getActiveUser()
        if (cachedUser != null) {
            val remote = runCatching { remoteBackend.getStudent(cachedUser.uid) }.getOrNull()
            if (remote != null) {
                val refreshed = remote.profile.copy(
                    uid = cachedUser.uid,
                    universityName = remote.profile.universityName.ifBlank { cachedUser.universityName },
                    userName = remote.profile.userName.ifBlank { cachedUser.userName },
                    studentId = remote.profile.studentId.ifBlank { cachedUser.studentId },
                    email = remote.profile.email.ifBlank { cachedUser.email }
                )
                localStore.setActiveUser(refreshed)
                return refreshed
            }
            return cachedUser
        }
        return null
    }

    suspend fun signUp(
        universityName: String,
        userName: String,
        email: String,
        studentId: String,
        password: String
    ): AuthOutcome {
        val cleanUni = universityName.trim()
        val cleanName = userName.trim()
        val cleanEmail = email.trim().lowercase()
        val cleanId = studentId.trim()

        if (cleanUni.isBlank()) return AuthOutcome.Error("Please enter your university name.")
        if (cleanName.isBlank()) return AuthOutcome.Error("Please enter your name.")
        if (!FirebaseAvailability.isValidEmail(cleanEmail)) {
            return AuthOutcome.Error("Please enter a valid email address.")
        }
        if (cleanId.isBlank()) return AuthOutcome.Error("Please enter your Student ID.")
        if (password.length < 6) {
            return AuthOutcome.Error("Password must be at least 6 characters.")
        }

        val studentKey = FirebaseAvailability.studentIdToKey(cleanId)
        val emailKey = FirebaseAvailability.emailToKey(cleanEmail)
        val passwordHash = FirebaseAvailability.sha256Hex("$studentKey:$password")

        // Check local cache for duplicates
        val localAccounts = localStore.getLocalAccounts()
        if (localAccounts.containsKey(studentKey)) {
            return AuthOutcome.Error("This Student ID is already registered. Please log in instead.")
        }
        if (localAccounts.values.any { it.profile.email.equals(cleanEmail, ignoreCase = true) }) {
            return AuthOutcome.Error("This email is already registered. Please log in instead.")
        }

        val now = System.currentTimeMillis()
        val profile = UserProfile(
            uid = studentKey,
            universityName = cleanUni,
            userName = cleanName,
            studentId = cleanId,
            email = cleanEmail
        )

        if (!remoteBackend.isAvailable) {
            return AuthOutcome.Error("Authentication service is unavailable. Please try again.")
        }

        when (val authResult = remoteBackend.signUpAuth(cleanEmail, password, cleanName)) {
            is RemoteAuthResult.Error -> return AuthOutcome.Error(authResult.message)
            is RemoteAuthResult.Success -> {
                val created = remoteBackend.createStudentRecord(
                    studentKey = studentKey,
                    authUid = authResult.authUid,
                    profile = profile,
                    createdAt = now,
                    academicData = AcademicData()
                )
                if (!created) {
                    remoteBackend.deleteCurrentAuthUser()
                    return AuthOutcome.Error(
                        "This Student ID is already registered or your connection timed out. Please try again."
                    )
                }
            }
        }

        localStore.saveLocalAccount(studentKey, LocalAccountRecord(profile, passwordHash, now))
        localStore.setActiveUser(profile)
        return AuthOutcome.Success(profile, usingFirebase = true)
    }

    suspend fun login(
        identifier: String,
        password: String
    ): AuthOutcome {
        val cleanInput = identifier.trim()
        if (cleanInput.isBlank()) {
            return AuthOutcome.Error("Please enter your Student ID or Email.")
        }
        if (password.isBlank()) {
            return AuthOutcome.Error("Please enter your password.")
        }

        if (!remoteBackend.isAvailable) {
            return AuthOutcome.Error("Authentication service is unavailable. Please connect to the internet.")
        }

        val isEmailInput = FirebaseAvailability.isValidEmail(cleanInput)
        val localAccounts = localStore.getLocalAccounts()

        if (isEmailInput) {
            val cleanEmail = cleanInput.lowercase()
            val emailKey = FirebaseAvailability.emailToKey(cleanEmail)

            return when (val authRes = remoteBackend.signInAuth(cleanEmail, password)) {
                is RemoteAuthResult.Success -> {
                    val studentKey = remoteBackend.lookupStudentKeyByEmailKey(emailKey)
                        ?: localAccounts.values.firstOrNull {
                            it.profile.email.equals(cleanEmail, ignoreCase = true)
                        }?.profile?.uid

                    val remoteRecord = studentKey?.let { remoteBackend.getStudent(it) }
                    val resolvedKey = studentKey ?: FirebaseAvailability.studentIdToKey(cleanEmail)
                    val profile = remoteRecord?.profile?.copy(
                        uid = resolvedKey,
                        email = remoteRecord.profile.email.ifBlank { cleanEmail }
                    ) ?: localAccounts[resolvedKey]?.profile ?: UserProfile(
                        uid = resolvedKey,
                        userName = cleanEmail.substringBefore('@'),
                        studentId = "",
                        email = cleanEmail
                    )

                    val newHash = FirebaseAvailability.sha256Hex("${profile.uid}:$password")
                    localStore.saveLocalAccount(profile.uid, LocalAccountRecord(profile, newHash))
                    localStore.setActiveUser(profile)
                    syncRemoteAcademicToLocal(profile.uid, remoteRecord?.academicJson)
                    AuthOutcome.Success(profile, usingFirebase = true)
                }
                is RemoteAuthResult.Error -> {
                    AuthOutcome.Error(
                        if (authRes.isNetworkError) authRes.message else "Incorrect email or password."
                    )
                }
            }
        } else {
            val studentKey = FirebaseAvailability.studentIdToKey(cleanInput)
            val passwordHash = FirebaseAvailability.sha256Hex("$studentKey:$password")

            val cachedEmail = localAccounts[studentKey]?.profile?.email
                ?: return AuthOutcome.Error(
                    "On a new device, please log in with your Email + Password first. After that, Student ID login works on this device."
                )
            return when (val authRes = remoteBackend.signInAuth(cachedEmail, password)) {
                is RemoteAuthResult.Success -> {
                    val remoteRecord = remoteBackend.getStudent(studentKey)
                    val profile = remoteRecord?.profile?.copy(
                        uid = studentKey,
                        studentId = remoteRecord.profile.studentId.ifBlank { cleanInput },
                        email = remoteRecord.profile.email.ifBlank { cachedEmail }
                    ) ?: localAccounts[studentKey]?.profile ?: UserProfile(
                        uid = studentKey,
                        userName = cleanInput,
                        studentId = cleanInput,
                        email = cachedEmail
                    )
                    localStore.saveLocalAccount(studentKey, LocalAccountRecord(profile, passwordHash))
                    localStore.setActiveUser(profile)
                    syncRemoteAcademicToLocal(studentKey, remoteRecord?.academicJson)
                    AuthOutcome.Success(profile, usingFirebase = true)
                }
                is RemoteAuthResult.Error -> {
                    AuthOutcome.Error(
                        if (authRes.isNetworkError) authRes.message else "Incorrect Student ID or password."
                    )
                }
            }
        }
    }

    suspend fun sendPasswordReset(identifier: String): ResetPasswordOutcome {
        val cleanInput = identifier.trim()
        if (cleanInput.isBlank()) {
            return ResetPasswordOutcome.Error("Enter your registered Student ID or Email.")
        }

        val resolvedEmail: String = if (FirebaseAvailability.isValidEmail(cleanInput)) {
            cleanInput.lowercase()
        } else {
            val studentKey = FirebaseAvailability.studentIdToKey(cleanInput)
            localStore.getLocalAccounts()[studentKey]?.profile?.email
                ?: return ResetPasswordOutcome.Error(
                    "Enter your registered Email address to reset your password."
                )
        }

        return remoteBackend.sendPasswordResetEmail(resolvedEmail)
    }

    suspend fun logout() {
        remoteBackend.signOutAuth()
        localStore.setActiveUser(null)
    }

    suspend fun loadAcademicData(uid: String): AcademicData {
        val local = localStore.getAcademicData(uid)
        val remote = runCatching { remoteBackend.getStudent(uid) }.getOrNull()
            ?: return local

        return mergeRemoteAcademicWithLocal(uid, remote.academicJson, preloadedLocal = local)
    }

    private suspend fun mergeRemoteAcademicWithLocal(
        uid: String,
        remoteAcademicJson: String?,
        preloadedLocal: AcademicData? = null
    ): AcademicData {
        val local = preloadedLocal ?: localStore.getAcademicData(uid)
        if (remoteAcademicJson.isNullOrBlank()) return local

        val remoteData = runCatching {
            json.decodeFromString<AcademicData>(remoteAcademicJson)
        }.getOrNull() ?: return local

        val remoteHasContent = hasAcademicContent(remoteData)
        val localHasContent = hasAcademicContent(local)

        return if (remoteHasContent || !localHasContent) {
            localStore.saveAcademicData(uid, remoteData)
            remoteData
        } else {
            local
        }
    }

    private fun hasAcademicContent(data: AcademicData): Boolean {
        return data.semesters.isNotEmpty() ||
            data.defaultSnapshot != null ||
            data.progressSemesters.isNotEmpty() ||
            data.goalPlannerState != null
    }

    suspend fun saveAcademicDataLocalOnly(uid: String, data: AcademicData) {
        localStore.saveAcademicData(uid, data)
    }

    suspend fun getLastUpdateCheckMillis(): Long = localStore.getLastUpdateCheckMillis()

    suspend fun setLastUpdateCheckMillis(timestampMillis: Long) {
        localStore.setLastUpdateCheckMillis(timestampMillis)
    }

    suspend fun saveAcademicData(uid: String, data: AcademicData): Boolean {
        localStore.saveAcademicData(uid, data)
        val authUid = remoteBackend.currentAuthUid() ?: return false
        val fallback = localStore.getLocalAccounts()[uid]
        return remoteBackend.saveAcademicData(uid, authUid, fallback, data)
    }

    private suspend fun syncRemoteAcademicToLocal(uid: String, remoteAcademicJson: String?) {
        mergeRemoteAcademicWithLocal(uid, remoteAcademicJson)
    }
}
