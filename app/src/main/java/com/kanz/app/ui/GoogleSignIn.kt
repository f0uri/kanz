package com.kanz.app.ui

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential

/**
 * Google sign-in through Credential Manager. Returns the ID token, which the Worker
 * verifies. The token is identity only: it never unlocks a photo, the passphrase does.
 */
suspend fun signInWithGoogle(context: Context, serverClientId: String): Result<String> = try {
    val option = GetGoogleIdOption.Builder()
        .setServerClientId(serverClientId)
        .setFilterByAuthorizedAccounts(false)
        .setAutoSelectEnabled(false)
        .build()
    val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
    val response = CredentialManager.create(context).getCredential(context, request)
    val credential = GoogleIdTokenCredential.createFrom(response.credential.data)
    Result.success(credential.idToken)
} catch (error: GetCredentialException) {
    Result.failure(error)
} catch (error: IllegalArgumentException) {
    Result.failure(error)
}
