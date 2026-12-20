package com.nexora.x.firebase

import android.content.Context
import com.nexora.x.BuildConfig

data class FirebaseStatus(
    val configured: Boolean,
    val modeLabel: String,
    val details: String,
    val maintenanceMode: Boolean = false,
    val minimumVersion: String = "1.0.0",
    val announcement: String = ""
)

/**
 * Optional Firebase bridge.
 * Runs cleanly in Local Mode when google-services.json is absent, so the APK never crashes
 * and users can attach their own Firebase project later without changing app logic.
 */
object FirebaseBridge {
    fun detect(context: Context): FirebaseStatus {
        val hasBuildFlag = BuildConfig.FIREBASE_CONFIG_PRESENT
        val hasRuntimeResource = context.resources.getIdentifier(
            "google_app_id",
            "string",
            context.packageName
        ) != 0

        val configured = hasBuildFlag || hasRuntimeResource
        return if (configured) {
            FirebaseStatus(
                configured = true,
                modeLabel = "Firebase Configured",
                details = "google-services.json detected. Connect Firebase SDK plugins in app/build.gradle.kts to enable live Auth, Firestore sync, FCM & Remote Config."
            )
        } else {
            FirebaseStatus(
                configured = false,
                modeLabel = "Local Mode (No google-services.json)",
                details = "All profiles, proxies, automation schedules, and encrypted backups run 100% locally on device with Android Keystore security."
            )
        }
    }
}
