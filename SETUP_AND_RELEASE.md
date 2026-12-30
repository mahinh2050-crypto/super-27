# SUPER 27 — Setup, Testing & Release Guide

## 1. Architecture Summary
- **App Name:** SUPER 27 (`com.aistudio.super27.sscmkr`)
- **UI Framework:** Native Android — Kotlin + Jetpack Compose + Material Design 3
- **Bilingual Support:** Full English & Bangla (`বাংলা`) switching with DataStore persistence
- **Single Community:** Fixed document `/community/main` (no 1-to-1 chat, no secondary groups)
- **Database:** Cloud Firestore Enterprise (`ai-studio-android-super27-9a9958ed-e7a6-4b9b-9f51-320c0d0c5b16`)
- **Authentication:** Google Sign-In via Jetpack Credential Manager (first verified Gmail account atomically claims Super Admin via immutable `/system/superAdminClaim`)

## 2. External Firebase Console Setup (Required for Full Backend)
The Android client and Firestore database/rules are provisioned automatically. Complete these steps in the Firebase Console (`com-aistudio-super27-ssc-4c354`) to enable the remaining services:

1. **Firebase Storage (Binary Media/PDF Uploads):**
   - Enable **Storage** in the Firebase Console.
   - Deploy `storage.rules`: `firebase deploy --only storage`
2. **Firebase Cloud Messaging (Closed-App Push Notifications):**
   - Enable **Cloud Messaging (FCM)** in Firebase Console.
   - Subscribe approved Android clients to topic `super27_all` and `user_{uid}` when adding `firebase-messaging` to `app/build.gradle.kts`.
3. **Firebase Cloud Functions (LiveKit Tokens, Server Scoring, Scheduled Reminders):**
   ```bash
   cd functions && npm install
   firebase functions:secrets:set LIVEKIT_API_KEY
   firebase functions:secrets:set LIVEKIT_API_SECRET
   firebase functions:secrets:set LIVEKIT_URL
   firebase deploy --only functions
   ```
4. **LiveKit WebRTC Server:**
   - Create a LiveKit Cloud or self-hosted LiveKit project.
   - Store API key/secret strictly in Cloud Functions secrets (`functions/index.js`). Never embed secrets in Android code.
5. **Email/Password Auth (Optional):**
   - If you also want email/password registration alongside Google Sign-In, enable the **Email/Password** provider in Firebase Auth.

## 3. Running Firestore Security Rules Tests
```bash
firebase emulators:exec --only firestore --project demo-no-project "node --test firestore.test.js"
```

## 4. Building a Signed Private Release APK
1. Generate a release keystore (store safely outside Git):
   ```bash
   keytool -genkey -v -keystore my-upload-key.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000
   ```
2. Set environment variables and assemble release APK:
   ```bash
   export KEYSTORE_PATH=/path/to/my-upload-key.jks
   export STORE_PASSWORD=your_store_password
   export KEY_PASSWORD=your_key_password
   ./gradlew :app:assembleRelease
   ```
3. Distribute `app/build/outputs/apk/release/app-release.apk` privately to approved SUPER 27 batch members.
4. Register the release keystore's SHA-1 & SHA-256 fingerprints in Firebase Console → Project Settings → Android App so Google Sign-In works on release APKs.
