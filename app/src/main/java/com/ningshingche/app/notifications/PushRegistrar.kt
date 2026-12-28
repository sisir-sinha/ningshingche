package com.ningshingche.app.notifications

import android.content.Context
import com.google.firebase.messaging.FirebaseMessaging
import com.ningshingche.app.data.remote.SupabaseClient
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Keeps this device's FCM registration token in step with the signed-in
 * account (065 device_tokens): registered on sign-in, removed on sign-out,
 * refreshed whenever FCM rotates it ([PushMessagingService.onNewToken]).
 * Until a real google-services.json replaces the shipped placeholder the
 * token fetch simply comes back blank and every call here is a no-op.
 */
object PushRegistrar {

    private const val PREFS_NAME = "nsc_push_tokens"
    private const val KEY_TOKEN = "token"

    fun storedToken(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TOKEN, "").orEmpty()

    fun storeToken(context: Context, token: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_TOKEN, token).apply()
    }

    suspend fun registerCurrent(context: Context, client: SupabaseClient) {
        val token = suspendCancellableCoroutine { cont ->
            // Task.result rethrows on a failed task, so a failed fetch (the
            // placeholder google-services.json, or no network) must read as
            // an empty token here — reading .result unguarded crashes the
            // process from inside the listener, outside any coroutine.
            runCatching {
                FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                    if (cont.isActive) {
                        cont.resume(if (task.isSuccessful) task.result.orEmpty() else "")
                    }
                }
            }.onFailure {
                if (cont.isActive) cont.resume("")
            }
        }
        if (token.isBlank()) return
        storeToken(context, token)
        client.registerDeviceToken(token)
    }

    suspend fun unregisterStored(context: Context, client: SupabaseClient) {
        val token = storedToken(context)
        if (token.isBlank()) return
        client.unregisterDeviceToken(token)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().remove(KEY_TOKEN).apply()
    }
}
