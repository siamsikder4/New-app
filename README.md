# SiamChat — Native Android Messaging Application

SiamChat is a native Kotlin + Jetpack Compose real-time messaging application built with MVVM architecture and backed by Firebase.

## Architecture & Tech Stack
- **Language:** Kotlin
- **UI:** Jetpack Compose + Material Design 3 (Light & Dark themes, adaptive `NavigationBar` / `NavigationRail`, custom bundled `Plus Jakarta Sans` and `Inter` typography)
- **Architecture:** MVVM (`MainViewModel`, `ChatDetailViewModel`) + Repository layer (`AuthRepository`, `ChatRepository`, `StorageRepository`, `ThemePreferencesRepository`)
- **Navigation:** Type-safe `@Serializable` Navigation Compose (`SiamChatRoutes.kt`)
- **Backend:** Firebase Authentication, Cloud Firestore, Firebase Storage, Firebase Cloud Messaging (FCM)

## Implemented Features
1. **Authentication & Profile Management**
   - Google Sign-In via Jetpack `CredentialManager` (`GetSignInWithGoogleOption` + silent `GetGoogleIdOption` auto sign-in)
   - Secure sign-out with `CredentialManager.clearCredentialState`
   - Unique `@username` reservation (`/usernames/{username}`)
   - Profile creation and editing (display name, bio, avatar upload via Android Photo Picker)
2. **Real-Time Messaging (Cloud Firestore)**
   - 1:1 Direct Messaging and Group Chats
   - Real-time snapshot listeners (`Query.snapshots()`) with server timestamps
   - Read receipts (`readBy` + checkmarks) and per-user unread counters
   - Message editing, soft deletion, reply quoting, and in-chat message search
   - History pagination (`Load earlier messages`)
3. **Media Sharing (Firebase Storage)**
   - Photo & Video picking via zero-permission Android Photo Picker
   - Document picking via Storage Access Framework (`OpenDocument`)
   - Voice message recording (`MediaRecorder`) & playback (`MediaPlayer`)
   - File size validation, live upload progress, full-screen image preview, and `DownloadManager` downloads
4. **User Discovery & Safety**
   - Search registered users by `@username`
   - Optional local-only Contacts discovery with explicit consent dialog (`READ_CONTACTS`)
   - Real-time online/offline presence & `lastSeen`
   - Block/unblock users and submit immutable abuse reports
5. **Group Chats**
   - Create groups with custom name, avatar, and initial members
   - Group info screen, admin role toggling, add/remove members, and leave group
6. **Push Notifications (FCM)**
   - `SiamChatMessagingService` with notification channels (`Direct Messages`, `Group Messages`), token sync, per-type preferences, and deep-link tap navigation to the target conversation
   - Server-side Cloud Function template in `functions/index.js`

## Firebase Setup Instructions
- **Package ID:** `com.aistudio.siamchat.qkrmzv`
- **Provisioned Project:** `gen-lang-client-0932761246`
- **Named Firestore Database:** `ai-studio-android-siamchat-ddd6d15a-3a8a-4fc7-9fa5-66ead181bd44` (`app/src/main/res/values/firebase_applet_config.xml`)

If connecting your own Firebase project:
1. Register Android app `com.aistudio.siamchat.qkrmzv` (with your debug/release SHA-1 & SHA-256) in the Firebase Console and download `google-services.json` to `app/google-services.json`.
2. Enable **Authentication -> Google Sign-In** (and optionally Email/Password if deploying independently).
3. Enable **Cloud Firestore** and deploy `firestore.rules`.
4. Enable **Firebase Storage** in the Firebase Console and deploy `storage.rules`:
   ```bash
   firebase deploy --only storage
   ```
5. Deploy the trusted server-side notification trigger in `functions/`:
   ```bash
   cd functions && npm install && firebase deploy --only functions
   ```

## APK Build & Installation Instructions

### Debug APK
```bash
./gradlew :app:assembleDebug
```
Output: `app/build/outputs/apk/debug/app-debug.apk`

### Signed Release APK
Set your release signing credentials via environment variables (never commit keystores or passwords to git):
```bash
export KEYSTORE_PATH=/path/to/your-release-key.jks
export STORE_PASSWORD=your_store_password
export KEY_PASSWORD=your_key_password
./gradlew :app:assembleRelease
```
Output: `app/build/outputs/apk/release/app-release.apk`

### Install via ADB
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
