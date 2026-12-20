# Firebase Setup & Admin Dashboard Deployment

Nexora X launches cleanly in **Local Mode** without any Firebase project configured.

## Optional Firebase Setup
1. Create a Firebase project at https://console.firebase.google.com/.
2. Register an Android app with package name `com.nexora.x`.
3. Download `google-services.json` and place it inside `app/google-services.json` (**never commit it to Git**).
4. Enable Authentication (Email/Password and Google Sign-In).
5. Enable Cloud Firestore and deploy rules & indexes:
   ```bash
   cd firebase
   firebase deploy --only firestore:rules,firestore:indexes
   ```
6. Optional Cloud Functions (`firebase/functions/`): requires **Blaze billing plan** for outbound network calls.
7. Optional Remote Config: import `firebase/remoteconfig.template.json`.

## Features Requiring Billing / Project Configuration
- Cloud Functions outbound requests → Firebase Blaze plan
- Google Sign-In / FCM push notifications → Firebase project + SHA-1 fingerprint
- Live multi-device Firestore sync → Firebase project + `google-services.json`

## Admin Dashboard
Open `admin-dashboard/index.html` directly or deploy it to Firebase Hosting / Netlify / Vercel. Point it to `backend/server.js` (set `ADMIN_API_TOKEN` env var) for live remote config management.
