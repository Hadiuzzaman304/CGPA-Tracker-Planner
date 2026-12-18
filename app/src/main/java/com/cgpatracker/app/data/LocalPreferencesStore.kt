package com.cgpatracker.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.cgpatracker.app.domain.model.AcademicData
import com.cgpatracker.app.domain.model.ThemeMode
import com.cgpatracker.app.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "cgpa_tracker_prefs")

@Serializable
data class LocalAccountRecord(
    val profile: UserProfile,
    val passwordHash: String,
    val createdAt: Long = System.currentTimeMillis()
)

interface PreferencesStorage {
    val themeModeFlow: Flow<ThemeMode>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun getActiveUser(): UserProfile?
    suspend fun setActiveUser(profile: UserProfile?)
    suspend fun getLocalAccounts(): Map<String, LocalAccountRecord>
    suspend fun saveLocalAccount(studentIdKey: String, record: LocalAccountRecord)
    suspend fun getAcademicData(uid: String): AcademicData
    suspend fun saveAcademicData(uid: String, data: AcademicData)
    suspend fun getLastUpdateCheckMillis(): Long
    suspend fun setLastUpdateCheckMillis(timestampMillis: Long)
}

class LocalPreferencesStore(private val context: Context) : PreferencesStorage {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACTIVE_USER = stringPreferencesKey("active_user")
        val LOCAL_ACCOUNTS = stringPreferencesKey("local_accounts")
        val LAST_UPDATE_CHECK_MILLIS = longPreferencesKey("last_update_check_millis")
        fun academicDataKey(uid: String) = stringPreferencesKey("academic_data_$uid")
    }

    override val themeModeFlow: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.SYSTEM)
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    override suspend fun getActiveUser(): UserProfile? {
        val raw = context.dataStore.data.first()[Keys.ACTIVE_USER] ?: return null
        return runCatching { json.decodeFromString<UserProfile>(raw) }.getOrNull()
    }

    override suspend fun setActiveUser(profile: UserProfile?) {
        context.dataStore.edit { prefs ->
            if (profile == null) {
                prefs.remove(Keys.ACTIVE_USER)
            } else {
                prefs[Keys.ACTIVE_USER] = json.encodeToString(profile)
            }
        }
    }

    override suspend fun getLocalAccounts(): Map<String, LocalAccountRecord> {
        val raw = context.dataStore.data.first()[Keys.LOCAL_ACCOUNTS] ?: return emptyMap()
        return runCatching {
            json.decodeFromString<Map<String, LocalAccountRecord>>(raw)
        }.getOrDefault(emptyMap())
    }

    override suspend fun saveLocalAccount(studentIdKey: String, record: LocalAccountRecord) {
        val existing = getLocalAccounts().toMutableMap()
        existing[studentIdKey] = record
        context.dataStore.edit { prefs ->
            prefs[Keys.LOCAL_ACCOUNTS] = json.encodeToString(existing)
        }
    }

    override suspend fun getAcademicData(uid: String): AcademicData {
        val raw = context.dataStore.data.first()[Keys.academicDataKey(uid)] ?: return AcademicData()
        return runCatching { json.decodeFromString<AcademicData>(raw) }.getOrDefault(AcademicData())
    }

    override suspend fun saveAcademicData(uid: String, data: AcademicData) {
        context.dataStore.edit { prefs ->
            prefs[Keys.academicDataKey(uid)] = json.encodeToString(data)
        }
    }

    override suspend fun getLastUpdateCheckMillis(): Long {
        return context.dataStore.data.first()[Keys.LAST_UPDATE_CHECK_MILLIS] ?: 0L
    }

    override suspend fun setLastUpdateCheckMillis(timestampMillis: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_UPDATE_CHECK_MILLIS] = timestampMillis
        }
    }
}
