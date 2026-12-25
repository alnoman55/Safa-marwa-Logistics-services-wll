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
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "GoogleAuthHelper"

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

suspend fun attemptAutoSignIn(context: Context): Result<Unit> {
    val activity = context.findActivity() ?: return Result.failure(IllegalStateException("No activity"))
    val webClientId = context.getString(R.string.default_web_client_id)
    val credentialManager = CredentialManager.create(activity)
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setAutoSelectEnabled(true)
        .setServerClientId(webClientId)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    return try {
        val result = credentialManager.getCredential(activity, request)
        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
            Firebase.auth.signInWithCredential(
                GoogleAuthProvider.getCredential(idToken, null)
            ).await()
            Result.success(Unit)
        } else {
            Result.failure(IllegalStateException("Unexpected credential type."))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: NoCredentialException) {
        Result.failure(e)
    } catch (e: GetCredentialCancellationException) {
        Result.failure(e)
    } catch (e: Exception) {
        Log.d(TAG, "Silent auto sign-in skipped: ${e.message}")
        Result.failure(e)
    }
}

suspend fun signInWithGoogle(context: Context): Result<Unit> {
    val activity = context.findActivity()
        ?: return Result.failure(IllegalStateException("Unable to open Google Sign-In."))
    val webClientId = context.getString(R.string.default_web_client_id)
    val credentialManager = CredentialManager.create(activity)
    val signInOption = GetSignInWithGoogleOption.Builder(webClientId)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    return try {
        val result = credentialManager.getCredential(activity, request)
        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
            Firebase.auth.signInWithCredential(
                GoogleAuthProvider.getCredential(idToken, null)
            ).await()
            Result.success(Unit)
        } else {
            Result.failure(IllegalStateException("Unsupported Google credential returned."))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: GetCredentialCancellationException) {
        Result.failure(IllegalStateException("Google Sign-In was cancelled."))
    } catch (e: GetCredentialException) {
        Log.e(TAG, "Google Sign-In failed: ${e.message}", e)
        Result.failure(IllegalStateException(e.localizedMessage ?: "Google Sign-In failed."))
    } catch (e: Exception) {
        Log.e(TAG, "Firebase credential sign-in failed: ${e.message}", e)
        Result.failure(IllegalStateException(e.localizedMessage ?: "Unable to connect Cloud Sync."))
    }
}

suspend fun signOutCompletely(context: Context) {
    withContext(NonCancellable) {
        try {
            Firebase.auth.signOut()
        } catch (e: Exception) {
            Log.e(TAG, "Firebase signOut failed: ${e.message}", e)
        }
        try {
            withContext(Dispatchers.Main) {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            }
        } catch (e: Exception) {
            Log.w(TAG, "clearCredentialState skipped: ${e.message}")
        }
    }
}
