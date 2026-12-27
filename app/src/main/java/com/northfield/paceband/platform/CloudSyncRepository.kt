package com.northfield.paceband.platform

import android.app.Activity
import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.northfield.paceband.BuildConfig
import com.northfield.paceband.data.RacePlanRepository
import com.northfield.paceband.data.local.PreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class CloudSyncState(
    val isFirebaseConfigured: Boolean = false,
    val signedInEmail: String? = null,
    val signedInUid: String? = null,
    val isBusy: Boolean = false,
    val lastSyncMillis: Long = 0L,
    val statusMessage: String? = null,
)

class CloudSyncRepository(
    private val context: Context,
    private val racePlanRepository: RacePlanRepository,
    private val prefs: PreferencesRepository,
) {
    private val _state = MutableStateFlow(CloudSyncState())
    val state: StateFlow<CloudSyncState> = _state.asStateFlow()

    fun refreshAuthState() {
        val firebaseAvailable = runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)
        if (!firebaseAvailable) {
            _state.update {
                it.copy(
                    isFirebaseConfigured = false,
                    signedInEmail = null,
                    signedInUid = null,
                )
            }
            return
        }
        val auth = getTenantAuth()
        val user = auth?.currentUser
        _state.update {
            it.copy(
                isFirebaseConfigured = true,
                signedInEmail = user?.email,
                signedInUid = user?.uid,
            )
        }
    }

    suspend fun signInWithGoogle(activity: Activity): Result<String> {
        val firebaseAvailable = runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)
        val webClientIdRes = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName,
        )
        val precheckError = when {
            !firebaseAvailable -> "Cloud sync uses local preview mode until google-services.json is configured."
            webClientIdRes == 0 -> "OAuth Web Client ID not bundled in this build."
            else -> null
        }
        if (precheckError != null) {
            _state.update { it.copy(statusMessage = precheckError) }
            return Result.failure(IllegalStateException(precheckError))
        }
        val webClientId = context.getString(webClientIdRes)

        _state.update { it.copy(isBusy = true, statusMessage = null) }
        return runCatching {
            val credentialManager = CredentialManager.create(activity)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val result = credentialManager.getCredential(activity, request)
            val googleIdCredential = GoogleIdTokenCredential.createFrom(result.credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleIdCredential.idToken, null)
            val auth = checkNotNull(getTenantAuth()) { "FirebaseAuth unavailable" }
            val authResult = auth.signInWithCredential(firebaseCred).await()
            val email = authResult.user?.email ?: "Signed in"
            _state.update {
                it.copy(
                    isBusy = false,
                    signedInEmail = authResult.user?.email,
                    signedInUid = authResult.user?.uid,
                    statusMessage = "Signed in as $email (Tenant ${BuildConfig.FIREBASE_TENANT_ID})",
                )
            }
            email
        }.onFailure { err ->
            _state.update {
                it.copy(
                    isBusy = false,
                    statusMessage = "Google Sign-In skipped: ${err.localizedMessage ?: "canceled"}",
                )
            }
        }
    }

    suspend fun syncNow(): Result<Long> = withContext(Dispatchers.IO) {
        val firebaseAvailable = runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)
        val auth = getTenantAuth()
        val uid = auth?.currentUser?.uid
        if (!firebaseAvailable || uid.isNullOrBlank()) {
            val msg = "Sign in with Google first to sync backups to ${BuildConfig.FIRESTORE_DATABASE_ID}."
            _state.update { it.copy(statusMessage = msg) }
            return@withContext Result.failure(IllegalStateException(msg))
        }

        _state.update { it.copy(isBusy = true, statusMessage = null) }
        return@withContext runCatching {
            val db = FirebaseFirestore.getInstance(FirebaseApp.getInstance(), BuildConfig.FIRESTORE_DATABASE_ID)
            val userDoc = db.collection("users").document(uid)
            val backupDoc = userDoc.collection("backups").document("latest")
            val remoteSnap = backupDoc.get().await()
            val remoteUpdated = remoteSnap.getLong("updatedAtMillis") ?: 0L
            val remotePayload = remoteSnap.getString("payload")
            val localLastSync = prefs.getSnapshot().lastCloudSyncMillis

            var statusNote = "Synced race plans & benchmarks to ${BuildConfig.FIRESTORE_DATABASE_ID}."
            if (remotePayload != null && remoteUpdated > localLastSync) {
                racePlanRepository.importBackupJson(remotePayload).onSuccess { count ->
                    statusNote = "Pulled $count cloud plan(s) & synced to ${BuildConfig.FIRESTORE_DATABASE_ID}."
                }
            }

            val backupJson = racePlanRepository.exportBackupJson()
            val now = System.currentTimeMillis()
            backupDoc.set(
                mapOf(
                    "payload" to backupJson,
                    "updatedAtMillis" to now,
                    "tenantId" to BuildConfig.FIREBASE_TENANT_ID,
                ),
            ).await()
            val snap = prefs.getSnapshot()
            userDoc.collection("preferences").document("settings")
                .set(
                    mapOf(
                        "useMetric" to snap.useMetric,
                        "themeMode" to snap.themeMode.name,
                        "lastVdot" to snap.lastVdot,
                        "updatedAtMillis" to now,
                    ),
                )
                .await()
            prefs.setLastCloudSyncMillis(now)
            _state.update {
                it.copy(
                    isBusy = false,
                    lastSyncMillis = now,
                    statusMessage = statusNote,
                )
            }
            now
        }.onFailure { err ->
            _state.update {
                it.copy(
                    isBusy = false,
                    statusMessage = "Sync failed: ${err.localizedMessage ?: "network error"}",
                )
            }
        }
    }

    fun signOut() {
        getTenantAuth()?.signOut()
        _state.update {
            it.copy(
                signedInEmail = null,
                signedInUid = null,
                statusMessage = "Signed out of cloud sync.",
            )
        }
    }

    private fun getTenantAuth(): FirebaseAuth? = runCatching {
        FirebaseAuth.getInstance().apply {
            setTenantId(BuildConfig.FIREBASE_TENANT_ID)
        }
    }.getOrNull()
}
