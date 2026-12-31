package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class GoogleUserInfo(
    val uid: String,
    val email: String,
    val displayName: String,
)

fun Context?.findActivity(): Activity? {
    var current = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

fun currentFirebaseGoogleUser(): GoogleUserInfo? {
    val user = Firebase.auth.currentUser ?: return null
    return GoogleUserInfo(
        uid = user.uid,
        email = user.email.orEmpty(),
        displayName = user.displayName?.ifBlank { null } ?: user.email.orEmpty().substringBefore("@"),
    )
}

private fun resolveWebClientId(context: Context): String? {
    val resId = context.resources.getIdentifier(
        "default_web_client_id",
        "string",
        context.packageName,
    )
    return if (resId != 0) runCatching { context.getString(resId) }.getOrNull() else null
}

object GoogleAuthHelper {
    suspend fun attemptAutoSignIn(context: Context): GoogleUserInfo? {
        val existing = currentFirebaseGoogleUser()
        if (existing != null) return existing
        val activity = context.findActivity() ?: return null
        val clientId = resolveWebClientId(context)
        if (clientId.isNullOrBlank()) return null

        val option = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()
        return try {
            val result = CredentialManager.create(activity).getCredential(activity, request)
            val cred = result.credential
            if (cred is CustomCredential &&
                cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
                Firebase.auth.signInWithCredential(firebaseCred).await()
                currentFirebaseGoogleUser()
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: NoCredentialException) {
            null
        } catch (_: GetCredentialCancellationException) {
            null
        } catch (_: GetCredentialException) {
            null
        } catch (_: GoogleIdTokenParsingException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun signInInteractive(context: Context): Result<GoogleUserInfo> {
        val activity = context.findActivity()
            ?: return Result.failure(IllegalStateException("Open Courtroll on screen to sign in with Google."))
        val clientId = resolveWebClientId(context)
        if (clientId.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Google Sign-In client ID is missing from this build."))
        }

        val option = GetSignInWithGoogleOption.Builder(clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()
        return try {
            val result = CredentialManager.create(activity).getCredential(activity, request)
            val cred = result.credential
            if (cred !is CustomCredential ||
                cred.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                return Result.failure(IllegalStateException("Unexpected credential returned by Google Sign-In."))
            }
            val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
            Firebase.auth.signInWithCredential(firebaseCred).await()
            val user = currentFirebaseGoogleUser()
                ?: return Result.failure(IllegalStateException("Signed in, but user profile was empty."))
            Result.success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (_: GetCredentialCancellationException) {
            Result.failure(IllegalStateException("Google sign-in cancelled."))
        } catch (e: GetCredentialException) {
            Result.failure(IllegalStateException(e.message ?: "Google sign-in failed."))
        } catch (e: GoogleIdTokenParsingException) {
            Result.failure(IllegalStateException("Could not verify Google account token."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            runCatching { Firebase.auth.signOut() }
            runCatching {
                CredentialManager.create(context.applicationContext)
                    .clearCredentialState(ClearCredentialStateRequest())
            }
        }
    }
}
