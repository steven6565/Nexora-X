package com.nexora.x.firebase

import com.nexora.x.BuildConfig

data class FirebaseStatus(
    val configured: Boolean,
    val modeLabel: String,
    val details: String,
    val maintenanceMode: Boolean = false,
    val minimumVersion: String = "1.1.0",
    val announcement: String = ""
)

/**
 * Optional Firebase bridge.
 * Runs safely in Local Mode when google-services.json is absent — zero reflection, zero startup crash.
 */
object FirebaseBridge {
    fun detect(): FirebaseStatus {
        val configured = BuildConfig.FIREBASE_CONFIG_PRESENT
        return if (configured) {
            FirebaseStatus(
                configured = true,
                modeLabel = "Firebase Configured",
                details = "google-services.json detected. Enable Firebase SDK plugins in app/build.gradle.kts to connect Auth, Firestore, FCM & Remote Config."
            )
        } else {
            FirebaseStatus(
                configured = false,
                modeLabel = "Local Mode (Offline Ready)",
                details = "No google-services.json present. Profiles, proxies, QA tests, automation & encrypted backups run 100% locally."
            )
        }
    }
}
