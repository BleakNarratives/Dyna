package com.example.system

import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class GoogleCredentialResult(
    val email: String,
    val displayName: String,
    val idToken: String,
    val profilePictureUri: String?
)

/**
 * Native Android Credential Manager & Google Sign-In Bridge.
 * Bypasses manual typing by querying saved Google accounts and passkeys via system CredentialManager.
 */
class CredentialManagerAuthBridge(private val context: Context) {
    private val credentialManager = CredentialManager.create(context)

    suspend fun requestGoogleSignIn(): Result<GoogleCredentialResult> = withContext(Dispatchers.IO) {
        try {
            // Configure Google ID Option (replace with valid web client ID or default system sign-in)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId("217066137710-placeholder.apps.googleusercontent.com")
                .setAutoSelectEnabled(true)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result: GetCredentialResponse = credentialManager.getCredential(context, request)
            val credential = result.credential

            if (credential is androidx.credentials.CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                Result.success(
                    GoogleCredentialResult(
                        email = googleIdTokenCredential.id,
                        displayName = googleIdTokenCredential.displayName ?: "MEBOARD Operator",
                        idToken = googleIdTokenCredential.idToken,
                        profilePictureUri = googleIdTokenCredential.profilePictureUri?.toString()
                    )
                )
            } else {
                Result.failure(IllegalStateException("Unsupported credential type returned by CredentialManager."))
            }
        } catch (e: GetCredentialException) {
            Log.w("CredentialAuth", "CredentialManager retrieval failed: ${e.message}")
            Result.failure(e)
        } catch (e: Exception) {
            Log.w("CredentialAuth", "Unexpected credential error: ${e.message}")
            Result.failure(e)
        }
    }
}
