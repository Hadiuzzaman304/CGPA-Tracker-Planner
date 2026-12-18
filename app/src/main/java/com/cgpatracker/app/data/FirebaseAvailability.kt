package com.cgpatracker.app.data

import android.content.Context
import com.cgpatracker.app.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import java.security.MessageDigest

object FirebaseAvailability {

    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    @Volatile
    private var persistenceEnabled = false

    fun ensureInitialized(context: Context): Boolean {
        return try {
            if (FirebaseApp.getApps(context).isEmpty()) {
                val appIdRes = context.resources.getIdentifier(
                    "google_app_id",
                    "string",
                    context.packageName
                )
                if (appIdRes != 0) {
                    FirebaseApp.initializeApp(context)
                } else {
                    if (
                        BuildConfig.FIREBASE_API_KEY.isBlank() ||
                        BuildConfig.FIREBASE_APP_ID.isBlank() ||
                        BuildConfig.FIREBASE_PROJECT_ID.isBlank() ||
                        BuildConfig.FIREBASE_DATABASE_URL.isBlank()
                    ) {
                        return false
                    }
                    val options = FirebaseOptions.Builder()
                        .setApiKey(BuildConfig.FIREBASE_API_KEY)
                        .setApplicationId(BuildConfig.FIREBASE_APP_ID)
                        .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
                        .setDatabaseUrl(BuildConfig.FIREBASE_DATABASE_URL)
                        .setStorageBucket(BuildConfig.FIREBASE_STORAGE_BUCKET)
                        .setGcmSenderId(BuildConfig.FIREBASE_SENDER_ID)
                        .build()
                    FirebaseApp.initializeApp(context, options)
                }
            }
            val dbUrl = BuildConfig.FIREBASE_DATABASE_URL
            val db = if (dbUrl.isNotBlank()) {
                FirebaseDatabase.getInstance(dbUrl)
            } else {
                FirebaseDatabase.getInstance()
            }
            if (!persistenceEnabled) {
                runCatching { db.setPersistenceEnabled(true) }
                persistenceEnabled = true
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun database(context: Context): FirebaseDatabase? {
        if (!ensureInitialized(context)) return null
        val dbUrl = BuildConfig.FIREBASE_DATABASE_URL
        return if (dbUrl.isNotBlank()) {
            FirebaseDatabase.getInstance(dbUrl)
        } else {
            FirebaseDatabase.getInstance()
        }
    }

    fun auth(context: Context): FirebaseAuth? {
        return if (ensureInitialized(context)) {
            FirebaseAuth.getInstance()
        } else {
            null
        }
    }

    fun isValidEmail(raw: String): Boolean {
        return EMAIL_REGEX.matches(raw.trim())
    }

    /**
     * Converts a Student ID into a safe, deterministic Firebase Realtime Database node key
     * (RTDB keys cannot contain '.', '#', '$', '[', ']', or '/').
     */
    fun studentIdToKey(studentId: String): String {
        val cleaned = studentId.trim()
            .lowercase()
            .replace(Regex("[.#$\\[\\]/\\s]+"), "_")
            .trim('_')
        return if (cleaned.isNotEmpty()) {
            cleaned
        } else {
            "stu_${sha256Hex(studentId.trim()).take(16)}"
        }
    }

    fun emailToKey(email: String): String {
        return "eml_${sha256Hex(email.trim().lowercase()).take(28)}"
    }

    fun sha256Hex(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
