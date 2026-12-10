package com.example.data.repository

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import java.security.MessageDigest
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.PrivateUserSettings
import com.example.data.model.UserProfile
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class AuthRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    fun authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    fun currentUser(): FirebaseUser? = auth.currentUser

    fun isSuperAdmin(): Boolean =
        auth.currentUser?.email.equals(SUPER_ADMIN_EMAIL, ignoreCase = true)

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    suspend fun ensureSuperAdminVerified() {
        val uid = auth.currentUser?.uid ?: return
        if (!isSuperAdmin()) return
        try {
            val userDocRef = db.collection("users").document(uid)
            val snap = userDocRef.get().await()
            if (snap.exists() && snap.getBoolean("verified") != true) {
                userDocRef.update(
                    mapOf(
                        "verified" to true,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Auto-verify super admin skipped: ${e.message}")
        }
    }

    suspend fun setUserVerified(targetUid: String, verified: Boolean): Result<Unit> {
        if (!isSuperAdmin()) {
            return Result.failure(SecurityException("Only the app admin can manage verification badges."))
        }
        return try {
            db.collection("users").document(targetUid).update(
                mapOf(
                    "verified" to verified,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$targetUid")
            Result.failure(e)
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.GET, "users/$uid")
                throw error
            }

    fun observePrivateSettings(uid: String): Flow<PrivateUserSettings?> =
        db.collection("users").document(uid).collection("private").document("settings")
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(PrivateUserSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.GET, "users/$uid/private/settings")
                throw error
            }

    suspend fun isUsernameAvailable(rawUsername: String, currentUid: String): Result<Boolean> {
        val normalized = normalizeUsername(rawUsername)
        if (!USERNAME_REGEX.matches(normalized)) {
            return Result.failure(IllegalArgumentException("Username must be 3-24 lowercase letters, numbers, or underscores."))
        }
        return try {
            val snap = db.collection("usernames").document(normalized).get().await()
            val available = !snap.exists() || snap.getString("uid") == currentUid
            Result.success(available)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "usernames/$normalized")
            Result.failure(e)
        }
    }

    suspend fun saveUserProfile(
        usernameInput: String,
        displayNameInput: String,
        bioInput: String,
        photoUrl: String?,
        cityInput: String? = null,
        ageInput: Int? = null,
        interestsInput: List<String>? = null,
        galleryPhotosInput: List<String>? = null,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("User must be signed in."))
        val normalized = normalizeUsername(usernameInput)
        val trimmedName = displayNameInput.trim()
        val trimmedBio = bioInput.trim()
        val trimmedCity = cityInput?.trim()?.take(60)
        val validAge = ageInput?.takeIf { it in 18..120 }
        val cleanInterests = interestsInput?.map { it.trim().take(30) }?.filter { it.isNotEmpty() }?.distinct()?.take(12)
        val cleanGallery = galleryPhotosInput?.filter { it.isNotBlank() }?.take(6)

        if (!USERNAME_REGEX.matches(normalized)) {
            return Result.failure(IllegalArgumentException("Username must be 3-24 characters using letters, numbers, or underscores."))
        }
        if (trimmedName.isEmpty() || trimmedName.length > 60) {
            return Result.failure(IllegalArgumentException("Display name must be between 1 and 60 characters."))
        }
        if (trimmedBio.length > 200) {
            return Result.failure(IllegalArgumentException("Bio cannot exceed 200 characters."))
        }

        val userDocRef = db.collection("users").document(uid)
        val privateDocRef = userDocRef.collection("private").document("settings")
        val newUsernameRef = db.collection("usernames").document(normalized)

        return try {
            val existingUserSnap = userDocRef.get().await()
            val oldUsernameLower = existingUserSnap.getString("usernameLower")
            val usernameSnap = newUsernameRef.get().await()
            if (usernameSnap.exists() && usernameSnap.getString("uid") != uid) {
                return Result.failure(IllegalStateException("That @username is already taken."))
            }

            if (oldUsernameLower != normalized) {
                if (!usernameSnap.exists()) {
                    newUsernameRef.set(
                        mapOf(
                            "uid" to uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                if (!oldUsernameLower.isNullOrBlank()) {
                    try {
                        db.collection("usernames").document(oldUsernameLower).delete().await()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Old username cleanup skipped: ${e.message}")
                    }
                }
            }

            if (!existingUserSnap.exists()) {
                val createPayload = mutableMapOf<String, Any>(
                    "uid" to uid,
                    "username" to normalized,
                    "usernameLower" to normalized,
                    "displayName" to trimmedName,
                    "bio" to trimmedBio,
                    "online" to true,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (!photoUrl.isNullOrBlank()) createPayload["photoUrl"] = photoUrl
                if (!trimmedCity.isNullOrBlank()) createPayload["city"] = trimmedCity
                if (validAge != null) createPayload["age"] = validAge
                if (cleanInterests != null) createPayload["interests"] = cleanInterests
                if (cleanGallery != null) createPayload["galleryPhotos"] = cleanGallery
                if (isSuperAdmin()) createPayload["verified"] = true
                userDocRef.set(createPayload).await()
            } else {
                val updatePayload = mutableMapOf<String, Any>(
                    "username" to normalized,
                    "usernameLower" to normalized,
                    "displayName" to trimmedName,
                    "bio" to trimmedBio,
                    "online" to true,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (!photoUrl.isNullOrBlank()) updatePayload["photoUrl"] = photoUrl
                if (trimmedCity != null) updatePayload["city"] = trimmedCity
                if (validAge != null) updatePayload["age"] = validAge
                if (cleanInterests != null) updatePayload["interests"] = cleanInterests
                if (cleanGallery != null) updatePayload["galleryPhotos"] = cleanGallery
                if (isSuperAdmin()) updatePayload["verified"] = true
                userDocRef.update(updatePayload).await()
            }

            val privateSnap = privateDocRef.get().await()
            val email = auth.currentUser?.email ?: ""
            if (!privateSnap.exists()) {
                val privatePayload = mutableMapOf<String, Any>(
                    "notifyDirect" to true,
                    "notifyGroup" to true,
                    "blockedUids" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (email.isNotBlank()) {
                    privatePayload["email"] = email
                }
                privateDocRef.set(privatePayload).await()
            } else if (email.isNotBlank() && privateSnap.getString("email").isNullOrBlank()) {
                privateDocRef.update(
                    mapOf(
                        "email" to email,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun setOnlinePresence(online: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val userDocRef = db.collection("users").document(uid)
        return try {
            val snap = userDocRef.get().await()
            if (!snap.exists()) return Result.success(Unit)
            userDocRef.update(
                mapOf(
                    "online" to online,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateNotificationPreferences(notifyDirect: Boolean, notifyGroup: Boolean): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid/private/settings"
        return try {
            db.document(path).update(
                mapOf(
                    "notifyDirect" to notifyDirect,
                    "notifyGroup" to notifyGroup,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateFcmToken(token: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (token.isBlank() || token.length > 512) return Result.success(Unit)
        val path = "users/$uid/private/settings"
        return try {
            val docRef = db.document(path)
            if (docRef.get().await().exists()) {
                docRef.update(
                    mapOf(
                        "fcmToken" to token,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun blockUser(targetUid: String): Result<Unit> {
        val uid = requireUserId()
        if (targetUid.isBlank() || targetUid == uid) {
            return Result.failure(IllegalArgumentException("Invalid target user."))
        }
        val path = "users/$uid/private/settings"
        return try {
            db.document(path).update(
                mapOf(
                    "blockedUids" to FieldValue.arrayUnion(targetUid),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun unblockUser(targetUid: String): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid/private/settings"
        return try {
            db.document(path).update(
                mapOf(
                    "blockedUids" to FieldValue.arrayRemove(targetUid),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitReport(
        reportedUserId: String,
        conversationId: String?,
        messageId: String?,
        reason: String,
        details: String,
    ): Result<Unit> {
        val uid = requireUserId()
        val trimmedReason = reason.trim()
        val trimmedDetails = details.trim()
        if (trimmedReason.length < 2 || trimmedReason.length > 100) {
            return Result.failure(IllegalArgumentException("Please select or enter a valid reason."))
        }
        if (trimmedDetails.length > 1000) {
            return Result.failure(IllegalArgumentException("Report details cannot exceed 1000 characters."))
        }
        val docRef = db.collection("reports").document()
        return try {
            val payload = mutableMapOf<String, Any>(
                "reporterId" to uid,
                "reportedUserId" to reportedUserId,
                "reason" to trimmedReason,
                "details" to trimmedDetails,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            if (!conversationId.isNullOrBlank()) payload["conversationId"] = conversationId
            if (!messageId.isNullOrBlank()) payload["messageId"] = messageId
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    companion object {
        private const val TAG = "AuthRepository"
        const val SUPER_ADMIN_EMAIL = "qr.siamsikder@gmail.com"
        val USERNAME_REGEX = Regex("^[a-z0-9_]{3,24}$")

        fun normalizeUsername(raw: String): String =
            raw.trim().removePrefix("@").lowercase()

        private fun getDefaultWebClientId(context: Context): String? {
            val resId = context.resources.getIdentifier(
                "default_web_client_id",
                "string",
                context.packageName,
            )
            if (resId == 0) return null
            return runCatching { context.getString(resId) }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
        }

        private fun Context.findActivity(): Activity? {
            var current: Context? = this
            while (current is ContextWrapper) {
                if (current is Activity) return current
                current = current.baseContext
            }
            return current as? Activity
        }

        fun attemptAutoSignIn(
            context: Context,
            credentialManager: CredentialManager,
            onAuthSuccess: () -> Unit,
            onUnauthenticated: () -> Unit,
            scope: CoroutineScope,
        ) {
            if (FirebaseApp.getApps(context).isEmpty()) {
                onUnauthenticated()
                return
            }
            if (Firebase.auth.currentUser != null) {
                onAuthSuccess()
                return
            }
            val clientId = getDefaultWebClientId(context)
                ?: run {
                    onUnauthenticated()
                    return
                }
            val activity = context.findActivity() ?: run {
                onUnauthenticated()
                return
            }
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            scope.launch {
                try {
                    val cred = credentialManager.getCredential(activity, request).credential
                    if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                        val result = Firebase.auth
                            .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                            .await()
                        withContext(Dispatchers.Main.immediate) {
                            if (result.user != null || Firebase.auth.currentUser != null) {
                                onAuthSuccess()
                            } else {
                                onUnauthenticated()
                            }
                        }
                    } else {
                        withContext(Dispatchers.Main.immediate) { onUnauthenticated() }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    withContext(Dispatchers.Main.immediate) { onUnauthenticated() }
                }
            }
        }

        @Suppress("DEPRECATION")
        private fun getAppSigningSha1(context: Context): String? = runCatching {
            val pm = context.packageManager
            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                info.signingInfo?.apkContentsSigners
            } else {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
                info.signatures
            }
            val cert = signatures?.firstOrNull() ?: return null
            val digest = MessageDigest.getInstance("SHA-1").digest(cert.toByteArray())
            digest.joinToString(":") { "%02X".format(it) }
        }.getOrNull()

        private fun isReauthOrConfigMessage(message: String): Boolean =
            message.contains("Developer console", ignoreCase = true) ||
                message.contains("28444") ||
                message.contains("[16]") ||
                message.contains("16:") ||
                message.contains("reauth", ignoreCase = true)

        fun onGoogleSignInClicked(
            context: Context,
            credentialManager: CredentialManager,
            onAuthSuccess: () -> Unit,
            onAuthError: (String) -> Unit,
            scope: CoroutineScope,
            onAuthCancelled: () -> Unit = {},
        ) {
            if (FirebaseApp.getApps(context).isEmpty()) {
                onAuthError("Firebase is not initialized in this build. Add app/google-services.json and rebuild.")
                return
            }
            val clientId = getDefaultWebClientId(context)
                ?: run {
                    onAuthError("Google Sign-In configuration missing: default_web_client_id not found. Ensure app/google-services.json is included in the build.")
                    return
                }
            val activity = context.findActivity()
                ?: run {
                    onAuthError("Activity context is required for Google Sign-In.")
                    return
                }

            val primaryRequest = GetCredentialRequest.Builder()
                .addCredentialOption(
                    GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
                )
                .build()

            scope.launch {
                try {
                    val credential = try {
                        credentialManager.getCredential(activity, primaryRequest).credential
                    } catch (primaryError: GetCredentialException) {
                        val shouldFallbackToGoogleIdOption = primaryError is NoCredentialException ||
                            primaryError is GetCredentialProviderConfigurationException ||
                            primaryError is GetCredentialUnsupportedException ||
                            primaryError is GetCredentialInterruptedException ||
                            (primaryError is GetCredentialCancellationException &&
                                isReauthOrConfigMessage(primaryError.message.orEmpty()))
                        if (!shouldFallbackToGoogleIdOption) {
                            throw primaryError
                        }
                        Log.w("Auth", "Primary GetSignInWithGoogleOption failed (${primaryError.message}), trying GetGoogleIdOption fallback", primaryError)
                        val fallbackRequest = GetCredentialRequest.Builder()
                            .addCredentialOption(
                                GetGoogleIdOption.Builder()
                                    .setFilterByAuthorizedAccounts(false)
                                    .setServerClientId(clientId)
                                    .setAutoSelectEnabled(false)
                                    .build()
                            )
                            .build()
                        try {
                            credentialManager.getCredential(activity, fallbackRequest).credential
                        } catch (fallbackError: Exception) {
                            if (primaryError is GetCredentialCancellationException &&
                                isReauthOrConfigMessage(primaryError.message.orEmpty())
                            ) {
                                throw primaryError
                            }
                            throw fallbackError
                        }
                    }

                    if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                        val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
                        val result = Firebase.auth
                            .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                            .await()
                        withContext(Dispatchers.Main.immediate) {
                            if (result.user != null || Firebase.auth.currentUser != null) {
                                onAuthSuccess()
                            } else {
                                onAuthError("Google sign-in completed, but Firebase user session was not created.")
                            }
                        }
                    } else {
                        withContext(Dispatchers.Main.immediate) {
                            onAuthError("Unexpected credential type returned (${credential.type}).")
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: GetCredentialCancellationException) {
                    Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
                    val msg = e.message.orEmpty()
                    withContext(Dispatchers.Main.immediate) {
                        if (isReauthOrConfigMessage(msg)) {
                            val sha1 = getAppSigningSha1(context) ?: "unknown"
                            onAuthError(
                                "Google Sign-In failed: $msg\nApp SHA-1: $sha1\nExpected SHA-1: EA:51:F0:37:CD:FA:C1:40:9B:22:D7:6B:2B:78:FD:E2:B3:2A:CB:36"
                            )
                        } else {
                            onAuthCancelled()
                        }
                    }
                } catch (e: Exception) {
                    Log.e("Auth", "Google Sign-In failed", e)
                    val sha1 = getAppSigningSha1(context) ?: "unknown"
                    withContext(Dispatchers.Main.immediate) {
                        onAuthError(
                            "${e.localizedMessage ?: "Sign in failed."}\nApp SHA-1: $sha1"
                        )
                    }
                }
            }
        }

        fun signOut(
            credentialManager: CredentialManager,
            scope: CoroutineScope,
            onBeforeSignOut: suspend () -> Unit = {},
            onSignOutComplete: () -> Unit = {},
        ) {
            scope.launch {
                withContext(NonCancellable) {
                    try {
                        onBeforeSignOut()
                    } catch (e: Exception) {
                        Log.w("Auth", "Pre-signout cleanup warning: ${e.message}")
                    }
                    try {
                        credentialManager.clearCredentialState(ClearCredentialStateRequest())
                    } catch (e: Exception) {
                        Log.w("Auth", "Failed to clear credential state: ${e.message}")
                    } finally {
                        Firebase.auth.signOut()
                        onSignOutComplete()
                    }
                }
            }
        }
    }
}
