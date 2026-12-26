package com.ningshingche.app.data.auth

import android.app.Activity
import android.content.Context
import androidx.credentials.CreatePasswordRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetPasswordOption
import androidx.credentials.PasswordCredential
import java.lang.ref.WeakReference

/**
 * Saves and retrieves the email + password pair through Android Credential
 * Manager, which hands it to the device's credential provider — Google
 * Password Manager on most devices, so the pair is offered for saving into
 * the reader's Google account after a proven sign-in and offered back on
 * the sign-in screen next time. Without this, email/password sign-in is
 * invisible to the password manager: nothing is prompted, nothing is saved.
 *
 * The save prompt needs a live Activity to present from. Screens bind
 * theirs via [bindActivity] (a weak reference, replaced on every bind);
 * a save with no live activity simply does nothing.
 */
object PasswordCredentialStore {

    private var activityRef: WeakReference<Activity>? = null

    fun bindActivity(context: Context) {
        context.findActivity()?.let { activityRef = WeakReference(it) }
    }

    private fun boundActivity(): Activity? =
        activityRef?.get()?.takeIf { !it.isFinishing && !it.isDestroyed }

    /**
     * Offers a just-proven email/password pair to the credential provider.
     * The system save dialog (with the Google account) is the provider's UI;
     * declining or cancelling it is a normal outcome and is swallowed.
     */
    suspend fun save(email: String, password: String) {
        val activity = boundActivity() ?: return
        if (email.isBlank() || password.isEmpty()) return
        runCatching {
            CredentialManager.create(activity).createCredential(
                context = activity,
                request = CreatePasswordRequest(id = email.trim(), password = password)
            )
        }
    }

    /**
     * The saved password credential for this app, if the provider has one.
     * Shows the system account picker when called; returns null when the
     * reader has nothing saved or dismisses the picker.
     */
    suspend fun getSaved(context: Context): PasswordCredential? {
        val activity = context.findActivity() ?: return null
        if (activity.isFinishing || activity.isDestroyed) return null
        return runCatching {
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(GetPasswordOption())
                .build()
            CredentialManager.create(activity)
                .getCredential(context = activity, request = request)
                .credential as? PasswordCredential
        }.getOrNull()
    }
}
