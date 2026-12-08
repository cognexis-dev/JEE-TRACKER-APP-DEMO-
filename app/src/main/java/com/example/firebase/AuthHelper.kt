package com.example.firebase

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.Credential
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
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    trySend(currentUser)
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

private suspend fun signInFirebaseWithGoogleCredential(credential: Credential): FirebaseUser {
    if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
        val idToken = googleCred.idToken
        require(idToken.isNotBlank()) { "Google Sign-In returned an empty ID token." }
        val result = Firebase.auth
            .signInWithCredential(GoogleAuthProvider.getCredential(idToken, null))
            .await()
        return result.user
            ?: Firebase.auth.currentUser
            ?: throw IllegalStateException("Firebase authentication completed without an active user session.")
    }
    throw IllegalStateException("Unexpected credential type returned by Google Sign-In.")
}

private fun mapAuthExceptionMessage(error: Exception): String = when (error) {
    is FirebaseAuthException -> {
        Log.e("Auth", "FirebaseAuthException [${error.errorCode}]: ${error.message}", error)
        when (error.errorCode) {
            "ERROR_INVALID_CREDENTIAL" ->
                "Google Sign-In credential could not be verified by Firebase. Please try signing in again."
            "ERROR_OPERATION_NOT_ALLOWED" ->
                "Google Sign-In is not enabled for this Firebase project. Enable Google in Firebase Authentication settings."
            "ERROR_USER_DISABLED" ->
                "This account has been disabled. Please contact support or try another Google account."
            "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" ->
                "An account already exists with the same email under a different sign-in provider."
            "ERROR_NETWORK_REQUEST_FAILED" ->
                "Network error while signing in. Please check your internet connection and try again."
            else -> error.localizedMessage ?: "Authentication failed (${error.errorCode})."
        }
    }
    is FirebaseNetworkException ->
        "Network error while contacting Firebase Authentication. Please check your internet connection and try again."
    else -> error.localizedMessage ?: "Sign in failed. Please try again."
}

fun checkPendingOAuthSignIn(
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit
) {
    val pendingTask = Firebase.auth.pendingAuthResult ?: return
    scope.launch {
        try {
            val result = pendingTask.await()
            if (result.user != null || Firebase.auth.currentUser != null) {
                onAuthSuccess()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Pending OAuth sign-in failed", e)
            onAuthError(mapAuthExceptionMessage(e))
        }
    }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
): Job = scope.launch {
    val existingUser = Firebase.auth.currentUser
    if (existingUser != null) {
        try {
            // Verify cached session hasn't been revoked or disabled while tolerating offline usage
            withTimeoutOrNull(2_500L) {
                existingUser.getIdToken(false).await()
            }
            onAuthSuccess()
            return@launch
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthInvalidUserException) {
            Log.w("Auth", "Cached user session is no longer valid (${e.errorCode}); signing out.", e)
            Firebase.auth.signOut()
            onUnauthenticated()
            return@launch
        } catch (e: Exception) {
            Log.d("Auth", "Keeping existing Firebase session while offline/retrying: ${e.message}")
            onAuthSuccess()
            return@launch
        }
    }

    val clientId = try {
        context.getString(R.string.default_web_client_id).trim()
    } catch (_: Exception) {
        onUnauthenticated()
        return@launch
    }
    if (clientId.isBlank()) {
        onUnauthenticated()
        return@launch
    }

    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    try {
        val activityContext = context.findActivity() ?: context
        val response = withTimeoutOrNull(2_500L) {
            credentialManager.getCredential(activityContext, request)
        }
        val cred = response?.credential
        if (cred != null) {
            signInFirebaseWithGoogleCredential(cred)
            onAuthSuccess()
        } else {
            onUnauthenticated()
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.d("Auth", "Silent auto sign-in skipped: ${e.message}")
        onUnauthenticated()
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: (String?) -> Unit = {}
): Job {
    val clientId = try {
        context.getString(R.string.default_web_client_id).trim()
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found.")
        return Job().apply { complete() }
    }
    if (clientId.isBlank()) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id is empty.")
        return Job().apply { complete() }
    }

    val activity = context.findActivity()
    if (activity == null) {
        onAuthError("Unable to launch Google Sign-In without an Activity context.")
        return Job().apply { complete() }
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val primaryRequest = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    return scope.launch {
        try {
            val cred = try {
                credentialManager.getCredential(activity, primaryRequest).credential
            } catch (primaryError: Exception) {
                if (primaryError is NoCredentialException ||
                    primaryError is GetCredentialProviderConfigurationException ||
                    primaryError is GetCredentialUnsupportedException
                ) {
                    Log.w("Auth", "Primary Google Sign-In option unavailable (${primaryError.javaClass.simpleName}); trying GetGoogleIdOption fallback.", primaryError)
                    val fallbackOption = GetGoogleIdOption.Builder()
                        .setFilterByAuthorizedAccounts(false)
                        .setServerClientId(clientId)
                        .setAutoSelectEnabled(false)
                        .build()
                    val fallbackRequest = GetCredentialRequest.Builder()
                        .addCredentialOption(fallbackOption)
                        .build()
                    credentialManager.getCredential(activity, fallbackRequest).credential
                } else {
                    throw primaryError
                }
            }

            signInFirebaseWithGoogleCredential(cred)
            onAuthSuccess()
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            val detail = e.errorMessage?.toString()?.takeIf { it.isNotBlank() }
                ?: e.message?.takeIf { it.isNotBlank() }
            val hint = if (detail != null) {
                "Sign-in was cancelled ($detail). You can retry below or use Browser Google Sign-In."
            } else {
                "Sign-in was cancelled. Select a Google account or use Browser Google Sign-In below."
            }
            onAuthCancelled(hint)
        } catch (e: NoCredentialException) {
            Log.w("Auth", "No Google credentials available: ${e.message}", e)
            onAuthError("No Google account credentials available on this device. Add a Google account in Settings or use Browser Google Sign-In below.")
        } catch (e: GetCredentialInterruptedException) {
            Log.w("Auth", "Google Sign-In interrupted: ${e.message}", e)
            onAuthError("Google Sign-In was interrupted. Please try again.")
        } catch (e: GetCredentialException) {
            Log.e("Auth", "Credential Manager error [${e.type}]: ${e.message}", e)
            val detail = e.errorMessage?.toString()?.takeIf { it.isNotBlank() }
                ?: e.localizedMessage
                ?: e.type.substringAfterLast('.')
            onAuthError("Google Sign-In failed: $detail")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(mapAuthExceptionMessage(e))
        }
    }
}

fun onGoogleBrowserSignInClicked(
    context: Context,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope
): Job {
    val activity = context.findActivity()
    if (activity == null) {
        onAuthError("Unable to launch Google Sign-In without an Activity context.")
        return Job().apply { complete() }
    }

    return scope.launch {
        try {
            val provider = OAuthProvider.newBuilder("google.com")
                .addCustomParameter("prompt", "select_account")
                .build()
            val result = Firebase.auth
                .startActivityForSignInWithProvider(activity, provider)
                .await()
            if (result.user != null || Firebase.auth.currentUser != null) {
                onAuthSuccess()
            } else {
                onAuthError("Google sign-in completed without an active user session.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Browser Google Sign-In failed", e)
            onAuthError(mapAuthExceptionMessage(e))
        }
    }
}

fun signOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                withContext(Dispatchers.Main) {
                    onSignOutComplete()
                }
            }
        }
    }
}
