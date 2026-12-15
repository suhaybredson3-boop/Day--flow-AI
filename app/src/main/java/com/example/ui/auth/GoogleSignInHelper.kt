package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val SIGN_IN_TIMEOUT_MS = 45_000L
private const val AUTH_TAG = "DayFlowGoogleAuth"

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) onAuthSuccess() else onUnauthenticated()
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val activity = context.findActivity() ?: run {
        onAuthError("App-ka dib u fur kadibna mar kale isku day.")
        return
    }
    val webClientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (e: Exception) {
        Log.e(AUTH_TAG, "Missing default_web_client_id resource.", e)
        onAuthError("Google Sign-In setup ayaa dhiman. Firebase web client ID lama helin.")
        return
    }

    scope.launch {
        try {
            val idToken = withTimeout(SIGN_IN_TIMEOUT_MS) {
                val accountOption = GetGoogleIdOption.Builder()
                    .setServerClientId(webClientId)
                    .setFilterByAuthorizedAccounts(false)
                    .setAutoSelectEnabled(false)
                    .build()
                val accountRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(accountOption)
                    .build()

                val credential = try {
                    credentialManager.getCredential(activity, accountRequest).credential
                } catch (e: NoCredentialException) {
                    Log.i(AUTH_TAG, "No saved Google credential; launching sign-in fallback.")
                    val signInOption = GetSignInWithGoogleOption.Builder(
                        serverClientId = webClientId
                    ).build()
                    val signInRequest = GetCredentialRequest.Builder()
                        .addCredentialOption(signInOption)
                        .build()
                    credentialManager.getCredential(activity, signInRequest).credential
                }

                if (credential !is CustomCredential ||
                    credential.type != TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    throw IllegalStateException("Google did not return a valid ID token credential.")
                }
                GoogleIdTokenCredential.createFrom(credential.data).idToken
            }

            Firebase.auth.signInWithCredential(
                GoogleAuthProvider.getCredential(idToken, null)
            ).await()
            onAuthSuccess()
        } catch (e: GetCredentialCancellationException) {
            Log.i(AUTH_TAG, "User cancelled Google sign-in.")
            onAuthCancelled()
        } catch (e: TimeoutCancellationException) {
            Log.e(AUTH_TAG, "Google sign-in timed out.", e)
            onAuthError("Google login waqtigiisu dhammaaday. Hubi internet-ka kadibna isku day.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google sign-in failed.", e)
            val message = when (e) {
                is NoCredentialException ->
                    "Google account lama helin. Hubi in telefoonka Google account ku jiro."
                is GetCredentialException ->
                    "Google Sign-In ma furmin. Cusboonaysii Google Play services kadib isku day."
                else -> {
                    val detail = e.localizedMessage?.takeIf { it.isNotBlank() }
                    "Google login wuu fashilmay\${detail?.let { ": $it" } ?: ". Hubi Firebase Google provider iyo SHA-1."}"
                }
            }
            onAuthError(message)
        }
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: \${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
