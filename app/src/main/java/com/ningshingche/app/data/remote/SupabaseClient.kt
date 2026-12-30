package com.ningshingche.app.data.remote

import android.content.Context
import com.ningshingche.app.ui.components.TERMS_VERSION
import com.ningshingche.app.data.auth.EmailAuthException
import com.ningshingche.app.data.auth.EmailAuthRules
import com.ningshingche.app.data.auth.GoogleAuthException
import com.ningshingche.app.data.portal.ViewDay
import com.ningshingche.app.data.portal.ViewTotals
import com.ningshingche.app.games.ManipuriQuestion
import com.ningshingche.app.games.WordEntry
import com.ningshingche.app.data.auth.GoogleAuthMapper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.text.Normalizer
import java.util.UUID
import java.util.concurrent.TimeUnit

class SupabaseClient(
    private val context: Context,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val _currentUser = MutableStateFlow<UserProfile?>(null)
    val currentUser: StateFlow<UserProfile?> = _currentUser.asStateFlow()

    private var authToken: String? = null
    private var refreshToken: String? = null
    private var expiresAtMillis: Long = 0L

    init {
        // Initialize default administrator session
        loadStoredSession()
    }

    private fun loadStoredSession() {
        val prefs = context.getSharedPreferences("supabase_auth_session", Context.MODE_PRIVATE)
        val token = prefs.getString("access_token", null)
        val userJsonStr = prefs.getString("user_profile", null)

        if (!token.isNullOrBlank() && !userJsonStr.isNullOrBlank()) {
            try {
                authToken = token
                refreshToken = prefs.getString("refresh_token", null)
                expiresAtMillis = prefs.getLong("expires_at", 0L)
                _currentUser.value = UserProfile.fromJson(JSONObject(userJsonStr))
            } catch (_: Exception) {
                _currentUser.value = null
            }
        } else {
            _currentUser.value = null
        }
    }

    fun saveSession(
        token: String,
        profile: UserProfile,
        newRefreshToken: String? = refreshToken,
        expiresAt: Long = expiresAtMillis
    ) {
        authToken = token
        refreshToken = newRefreshToken
        expiresAtMillis = expiresAt
        _currentUser.value = profile
        context.getSharedPreferences("supabase_auth_session", Context.MODE_PRIVATE)
            .edit()
            .putString("access_token", token)
            .putString("refresh_token", newRefreshToken)
            .putLong("expires_at", expiresAt)
            .putString("user_profile", profile.toJson().toString())
            .apply()
    }

    fun clearSession() {
        authToken = null
        refreshToken = null
        expiresAtMillis = 0L
        _currentUser.value = null
        context.getSharedPreferences("supabase_auth_session", Context.MODE_PRIVATE)
            .edit()
            .remove("access_token")
            .remove("refresh_token")
            .remove("expires_at")
            .remove("user_profile")
            .apply()
    }

    fun getAuthToken(): String? = authToken

    /**
     * The signed-in reader's access token for the **public** transport
     * (see `PortalProvider.installReaderSession`), refreshed when it is close to
     * expiry — or null for a guest.
     *
     * Never the publishable key: the point of the call is to tell a reader with
     * a session from one without, which is exactly what the auth-gated RPCs ask
     * the database to decide.
     */
    fun readerAuthToken(): String? = sessionUserJwt()

    @Synchronized
    private fun sessionBearer(): String {
        val key = SupabaseConfig.supabaseKey
        val token = authToken
        if (!GoogleAuthMapper.isSupabaseJwt(token) || token == null) return key
        val jwtExp = jwtExpiryMillis(token)
        val expiry = when {
            jwtExp > 0L -> jwtExp
            expiresAtMillis > 0L -> expiresAtMillis
            else -> 0L
        }
        // Refresh two minutes early so a slow request still has a valid exp.
        if (expiry <= 0L || System.currentTimeMillis() >= expiry - 120_000L) {
            refreshAccessTokenLocked()?.let { return it }
            if (expiry > 0L && System.currentTimeMillis() >= expiry) return key
        }
        return token
    }

    /** User JWT only — never the publishable/anon key, which Storage treats as unauthenticated. */
    private fun sessionUserJwt(): String? {
        val refreshed = sessionBearer()
        if (GoogleAuthMapper.isSupabaseJwt(refreshed)) return refreshed
        return authToken.takeIf { GoogleAuthMapper.isSupabaseJwt(it) }
    }

    private fun jwtSubject(token: String): String =
        GoogleAuthMapper.jwtPayload(token)?.optString("sub").orEmpty().trim()

    private fun jwtExpiryMillis(token: String): Long {
        return try {
            val payload = token.split('.').getOrNull(1) ?: return 0L
            val padded = payload + "=".repeat((4 - payload.length % 4) % 4)
            val decoded = android.util.Base64.decode(
                padded,
                android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP
            )
            JSONObject(String(decoded, Charsets.UTF_8)).optLong("exp", 0L) * 1000L
        } catch (_: Exception) {
            0L
        }
    }

    @Synchronized
    private fun refreshAccessTokenLocked(): String? {
        val refresh = refreshToken ?: return null
        val url = "${SupabaseConfig.authBaseUrl}/token?grant_type=refresh_token"
        val payload = JSONObject().put("refresh_token", refresh).toString()
        val bearers = listOfNotNull(SupabaseConfig.supabaseKey, authToken).distinct()
        for (bearer in bearers) {
            try {
                val request = createAuthRequestBuilder(url, bearer = bearer)
                    .post(payload.toRequestBody(jsonMediaType))
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful || body.isBlank()) return@use
                    val json = JSONObject(body)
                    val token = json.optString("access_token", "")
                    if (token.count { it == '.' } < 2) return@use
                    val nextRefresh = json.optString("refresh_token", refresh)
                    val expiresAt = System.currentTimeMillis() + json.optLong("expires_in", 3600L) * 1000L - 30_000L
                    val profile = _currentUser.value
                    if (profile != null) {
                        saveSession(token, profile, nextRefresh.ifBlank { refresh }, expiresAt)
                    } else {
                        authToken = token
                        refreshToken = nextRefresh.ifBlank { refresh }
                        expiresAtMillis = expiresAt
                    }
                    return token
                }
            } catch (_: Exception) {
                // Try the next Authorization value.
            }
        }
        return null
    }

    private fun createBaseRequestBuilder(url: String): Request.Builder {
        val key = SupabaseConfig.supabaseKey
        val bearer = sessionBearer()
        return Request.Builder()
            .url(url)
            .addHeader("apikey", key)
            .addHeader("Authorization", "Bearer $bearer")
            .addHeader("Content-Type", "application/json")
            .addHeader("Prefer", "return=representation")
    }

    fun signOut() {
        val token = authToken
        clearSession()
        if (GoogleAuthMapper.isSupabaseJwt(token) && token != null) {
            val request = createAuthRequestBuilder("${SupabaseConfig.authBaseUrl}/logout", bearer = token)
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(request).enqueue(object : Callback {
                override fun onFailure(call: okhttp3.Call, e: IOException) = Unit
                override fun onResponse(call: okhttp3.Call, response: Response) {
                    response.close()
                }
            })
        }
    }

    suspend fun signOutRemote() = withContext(Dispatchers.IO) {
        signOut()
    }

    /**
     * Native Google ID-token grant. The ID token is sent only to Supabase Auth
     * and is never logged or shown in the UI.
     */
    /**
     * Deletes the signed-in reader's account and its data (migration 039).
     *
     * Google Play's User Data policy requires an in-app path to delete an account,
     * and deactivating is explicitly not enough — the rows have to go. The database
     * decides whose account that is: the RPC acts on `auth.uid()`, so the only thing
     * this call can ever delete is the caller's own account.
     *
     * The session is cleared locally afterwards either way, because a failure here
     * usually means the token was already invalid and the reader is in a state where
     * signing out is the honest outcome.
     */
    suspend fun deleteMyAccount(): Result<Boolean> = withContext(Dispatchers.IO) {
        val token = authToken
        if (!GoogleAuthMapper.isSupabaseJwt(token) || token == null) {
            return@withContext Result.failure(
                IllegalStateException("Sign in first — an account can only be deleted by its owner.")
            )
        }
        try {
            val request = createUserAuthedRequestBuilder(
                "${SupabaseConfig.restBaseUrl}/rpc/delete_my_account",
                token
            )
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            val response = httpClient.newCall(request).execute()
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = when {
                    body.contains("Could not find the function", ignoreCase = true) ->
                        "Account deletion is not installed on the server yet. Please contact the editors."
                    response.code == 42501 ||
                        body.contains("Sign in to delete", ignoreCase = true) ->
                        "Your session has expired. Sign in again and retry."
                    else -> "The account could not be deleted (HTTP ${response.code})."
                }
                return@withContext Result.failure(IllegalStateException(message))
            }
            signOut()
            Result.success(true)
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    suspend fun signInWithGoogleIdToken(idToken: String, rawNonce: String): Result<UserProfile> =
        withContext(Dispatchers.IO) {
            try {
                val firstAttempt: Result<UserProfile>? = exchangeGoogleIdToken(idToken, rawNonce)
                val secondAttempt: Result<UserProfile>? = firstAttempt
                    ?: if (rawNonce.isNotBlank()) exchangeGoogleIdToken(idToken, "") else null
                secondAttempt
                    ?: Result.failure(GoogleAuthException.Failed("Supabase authentication failed."))
            } catch (error: Exception) {
                if (GoogleAuthMapper.isNetworkFailure(error)) {
                    Result.failure(GoogleAuthException.Network())
                } else {
                    Result.failure(GoogleAuthException.Failed("Supabase authentication failed."))
                }
            }
        }

    private fun exchangeGoogleIdToken(idToken: String, rawNonce: String): Result<UserProfile>? {
        val url = "${SupabaseConfig.authBaseUrl}/token?grant_type=id_token"
        val payload = JSONObject().apply {
            put("provider", "google")
            put("id_token", idToken)
            if (rawNonce.isNotBlank()) put("nonce", rawNonce)
        }.toString()
        val request = createAuthRequestBuilder(url)
            .post(payload.toRequestBody(jsonMediaType))
            .build()
        httpClient.newCall(request).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()
            if (response.isSuccessful && responseBody.isNotBlank()) {
                val json = JSONObject(responseBody)
                val token = json.optString("access_token", "")
                if (!GoogleAuthMapper.isSupabaseJwt(token)) return null
                val userObj = json.optJSONObject("user") ?: return null
                val profile = GoogleAuthMapper.profileFromAuthUser(userObj)
                val refresh = json.optString("refresh_token", "")
                val expiresAt = System.currentTimeMillis() +
                    json.optLong("expires_in", 3600L) * 1000L - 30_000L
                saveSession(token, profile, refresh.ifBlank { null }, expiresAt)
                return Result.success(profile)
            }
            if (response.code >= 500) {
                return Result.failure(GoogleAuthException.Network())
            }
            val authError = googleIdTokenAuthError(responseBody)
            if (rawNonce.isNotBlank() && GoogleAuthMapper.isNonceAuthError(authError)) {
                return null
            }
            return Result.failure(authError)
        }
    }

    private fun googleIdTokenAuthError(body: String): GoogleAuthException {
        val parsed = runCatching { JSONObject(body) }.getOrNull()
        val detail = listOf("error_description", "msg", "error", "message")
            .map { parsed?.optString(it).orEmpty().trim() }
            .firstOrNull { it.isNotBlank() && it != "null" }
            .orEmpty()
        val combined = "$detail $body"
        return when {
            GoogleAuthMapper.isNonceAuthError(Exception(combined)) ->
                GoogleAuthException.Failed("nonce_mismatch")
            combined.contains("audience", ignoreCase = true) ->
                GoogleAuthException.Failed(
                    "Google ও Supabase-এ Web Client ID মিলছে না। Dashboard → Authentication → Google-এ Web Client ID দিন।"
                )
            combined.contains("provider", ignoreCase = true) &&
                combined.contains("disabled", ignoreCase = true) ->
                GoogleAuthException.Failed(
                    "Supabase-এ Google সাইন-ইন চালু নেই। Authentication → Providers → Google চালু করুন।"
                )
            else -> GoogleAuthException.Failed("Supabase authentication failed.")
        }
    }

    // ------------------------------------------------------- email and password
    //
    // A second way in, sharing nothing with the Google grant except the session it
    // produces. Every call below validates locally first, then posts to `/auth/v1`
    // and maps Supabase's error envelope to an [EmailAuthException] the view model
    // can turn into Bengali.
    //
    // The password is never logged, never put in a URL, and never kept: it goes
    // into the request body and out of scope.

    /**
     * Saves the session carried by an `/auth/v1` response and returns the profile.
     *
     * Returns null when the response has no usable access token — which for
     * sign-up means the project is asking for email confirmation, not that
     * anything failed.
     */
    private fun saveSessionFromAuthJson(json: JSONObject): UserProfile? {
        val token = json.optString("access_token", "")
        if (!GoogleAuthMapper.isSupabaseJwt(token)) return null
        val userObj = json.optJSONObject("user") ?: return null
        val profile = GoogleAuthMapper.profileFromAuthUser(userObj).copy(authProvider = "email")
        val refresh = json.optString("refresh_token", "")
        val expiresAt = System.currentTimeMillis() +
            json.optLong("expires_in", 3600L) * 1000L - 30_000L
        saveSession(token, profile, refresh.ifBlank { null }, expiresAt)
        return profile
    }

    /** Turns Supabase's `{ "code": …, "msg": … }` envelope into a typed failure. */
    private fun emailAuthError(status: Int, body: String): EmailAuthException {
        val parsed = runCatching { JSONObject(body) }.getOrNull()
        val code = parsed?.optString("error_code").orEmpty()
            .ifBlank { parsed?.optString("code").orEmpty() }
        val detail = listOf(
            code,
            parsed?.optString("msg").orEmpty(),
            parsed?.optString("error_description").orEmpty(),
            parsed?.optString("message").orEmpty(),
            parsed?.optString("error").orEmpty(),
            body
        ).joinToString(" ")
        return when {
            status == 429 || detail.contains("rate limit", ignoreCase = true) ->
                EmailAuthException.RateLimited()
            detail.contains("user_already_exists", ignoreCase = true) ||
                detail.contains("already registered", ignoreCase = true) ->
                EmailAuthException.AlreadyRegistered()
            detail.contains("invalid_credentials", ignoreCase = true) ||
                detail.contains("invalid login credentials", ignoreCase = true) ->
                EmailAuthException.WrongCredentials()
            detail.contains("email_not_confirmed", ignoreCase = true) ->
                EmailAuthException.NotConfirmed()
            detail.contains("weak_password", ignoreCase = true) ->
                EmailAuthException.WeakPassword()
            detail.contains("otp_expired", ignoreCase = true) ||
                detail.contains("token has expired", ignoreCase = true) ||
                detail.contains("invalid otp", ignoreCase = true) ->
                EmailAuthException.InvalidCode()
            detail.contains("validation_failed", ignoreCase = true) ||
                detail.contains("invalid format", ignoreCase = true) ->
                EmailAuthException.InvalidEmail()
            status >= 500 -> EmailAuthException.Network()
            else -> EmailAuthException.Failed("auth_failed")
        }
    }

    /** A `POST` whose body is the point; success means "the code was accepted". */
    private fun postAuthNoSession(url: String, payload: String): Result<Unit> {
        val request = createAuthRequestBuilder(url)
            .post(payload.toRequestBody(jsonMediaType))
            .build()
        return try {
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    Result.success(Unit)
                } else {
                    Result.failure(emailAuthError(response.code, body))
                }
            }
        } catch (error: IOException) {
            Result.failure(EmailAuthException.Network())
        }
    }

    /** A `POST` that hands back a session. */
    private fun postAuthForSession(url: String, payload: String): Result<UserProfile> {
        val request = createAuthRequestBuilder(url)
            .post(payload.toRequestBody(jsonMediaType))
            .build()
        return try {
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    Result.failure(emailAuthError(response.code, body))
                } else {
                    val json = runCatching { JSONObject(body) }.getOrNull() ?: JSONObject()
                    val profile = saveSessionFromAuthJson(json)
                    if (profile != null) {
                        Result.success(profile)
                    } else {
                        Result.failure(EmailAuthException.NotConfirmed())
                    }
                }
            }
        } catch (error: IOException) {
            Result.failure(EmailAuthException.Network())
        }
    }

    /**
     * Creates an account. With email confirmation switched off on the project this
     * returns a session and the reader is straight in; with it on, the call
     * succeeds but carries no token, and [EmailAuthException.NotConfirmed] tells the
     * screen to say "check your email" rather than pretending nothing happened.
     */
    suspend fun signUpWithEmail(
        email: String,
        password: String,
        firstName: String = "",
        lastName: String = "",
        avatarUrl: String = ""
    ): Result<UserProfile> =
        withContext(Dispatchers.IO) {
            EmailAuthRules.emailProblem(email)?.let { return@withContext Result.failure(it) }
            EmailAuthRules.passwordProblem(password)?.let { return@withContext Result.failure(it) }
            EmailAuthRules.nameProblem(firstName, lastName)?.let { return@withContext Result.failure(it) }
            val payload = JSONObject().apply {
                put("email", EmailAuthRules.cleanEmail(email))
                put("password", password)
                // The profile the reader just typed. Supabase keeps it on the user
                // record as `user_metadata`, which is where profileFromAuthUser()
                // already reads given_name / family_name / avatar_url from, so a new
                // account arrives with a name and a picture instead of "পাঠক".
                if (firstName.isNotBlank() || lastName.isNotBlank()) {
                    put("data", JSONObject().apply {
                        put("full_name", listOf(firstName.trim(), lastName.trim())
                            .filter { it.isNotBlank() }.joinToString(" "))
                        put("given_name", firstName.trim())
                        put("family_name", lastName.trim())
                        if (avatarUrl.isNotBlank()) put("avatar_url", avatarUrl)
                    })
                }
            }.toString()
            postAuthForSession("${SupabaseConfig.authBaseUrl}/signup", payload)
        }

    /**
     * Signs in with an existing address. The password is checked for emptiness
     * only — a reader whose password predates the eight-character rule still has
     * to get in.
     */
    suspend fun signInWithEmail(email: String, password: String): Result<UserProfile> =
        withContext(Dispatchers.IO) {
            if (!EmailAuthRules.isEmail(email)) return@withContext Result.failure(EmailAuthException.InvalidEmail())
            if (password.isEmpty()) {
                return@withContext Result.failure(EmailAuthException.WrongCredentials())
            }
            val payload = JSONObject().apply {
                put("email", EmailAuthRules.cleanEmail(email))
                put("password", password)
            }.toString()
            postAuthForSession(
                "${SupabaseConfig.authBaseUrl}/token?grant_type=password",
                payload
            )
        }

    /**
     * Sends the six-digit recovery code. Supabase answers 200 whether or not the
     * address has an account, on purpose — so this cannot be used to find out
     * which addresses are registered, and the screen must not claim an account
     * exists.
     */
    suspend fun sendPasswordResetCode(email: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (!EmailAuthRules.isEmail(email)) return@withContext Result.failure(EmailAuthException.InvalidEmail())
            val payload = JSONObject().put("email", EmailAuthRules.cleanEmail(email)).toString()
            postAuthNoSession("${SupabaseConfig.authBaseUrl}/recover", payload)
        }

    /**
     * Exchanges the code for a session. The session is what proves ownership; the
     * old password is never needed and never asked for.
     */
    suspend fun verifyPasswordResetCode(email: String, code: String): Result<UserProfile> =
        withContext(Dispatchers.IO) {
            if (!EmailAuthRules.isEmail(email)) return@withContext Result.failure(EmailAuthException.InvalidEmail())
            EmailAuthRules.codeProblem(code)?.let { return@withContext Result.failure(it) }
            val payload = JSONObject().apply {
                put("type", "recovery")
                put("email", EmailAuthRules.cleanEmail(email))
                put("token", EmailAuthRules.cleanCode(code))
            }.toString()
            postAuthForSession("${SupabaseConfig.authBaseUrl}/verify", payload)
        }

    /** Sets a new password for the signed-in reader — the last step of recovery. */
    suspend fun updatePassword(newPassword: String): Result<Unit> = withContext(Dispatchers.IO) {
        val token = authToken
        if (!GoogleAuthMapper.isSupabaseJwt(token) || token == null) {
            return@withContext Result.failure(EmailAuthException.NoSession())
        }
        EmailAuthRules.passwordProblem(newPassword)?.let { return@withContext Result.failure(it) }
        val payload = JSONObject().put("password", newPassword).toString()
        val request = createAuthRequestBuilder("${SupabaseConfig.authBaseUrl}/user", token)
            .put(payload.toRequestBody(jsonMediaType))
            .build()
        try {
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    Result.success(Unit)
                } else {
                    Result.failure(emailAuthError(response.code, body))
                }
            }
        } catch (error: IOException) {
            Result.failure(EmailAuthException.Network())
        }
    }

    /**
     * Save the reader's profile without reporting HTTP/RLS failures as success.
     * Existing fields are merged before the write and never erased by defaults.
     */
    suspend fun upsertReaderProfile(profile: UserProfile): Result<UserProfile> = withContext(Dispatchers.IO) {
        val token = authToken
        if (!GoogleAuthMapper.isSupabaseJwt(token) || token == null) {
            return@withContext Result.failure(EmailAuthException.NoSession())
        }
        var localProfile = profile
        try {
            val existing = fetchReaderProfile(profile.id, token)
            val merged = mergeGoogleProfile(profile, existing)
            localProfile = merged
            val payload = readerProfilePayload(merged, includeEmail = existing == null)
            val request = if (existing != null) {
                createUserAuthedRequestBuilder("${SupabaseConfig.restBaseUrl}/profiles?id=eq.${profile.id}", token)
                    .addHeader("Prefer", "return=representation")
                    .patch(payload.toString().toRequestBody(jsonMediaType)).build()
            } else {
                createUserAuthedRequestBuilder("${SupabaseConfig.restBaseUrl}/profiles", token)
                    .addHeader("Prefer", "return=representation")
                    .post(payload.toString().toRequestBody(jsonMediaType)).build()
            }
            val row = httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) throw IOException("Profile save failed (HTTP ${response.code})")
                val rows = JSONArray(body)
                if (rows.length() == 0) throw IOException("Profile save returned no row")
                rows.getJSONObject(0)
            }
            if (row.optString("id") != profile.id) throw IOException("Unexpected profile returned")
            val saved = UserProfile.fromJson(row)
            val hydrated = saved.copy(
                role = profile.role,
                authProvider = profile.authProvider,
                email = profile.email.ifBlank { saved.email }
            )
            saveSession(token, hydrated, refreshToken, expiresAtMillis)
            Result.success(hydrated)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            // Keep the typed fields on this device for recovery, without claiming
            // that a failed server write succeeded.
            if (_currentUser.value?.id == profile.id) {
                saveSession(token, localProfile, refreshToken, expiresAtMillis)
            }
            Result.failure(error)
        }
    }

    suspend fun updateReaderProfile(profile: UserProfile): Result<UserProfile> = withContext(Dispatchers.IO) {
        val token = authToken
        if (!GoogleAuthMapper.isSupabaseJwt(token) || token == null) {
            return@withContext Result.failure(Exception("সাইন ইন করা নেই।"))
        }
        try {
            val completed = profile.copy(
                fullName = profile.composedFullName(),
                profileCompleted = profile.isProfileComplete
            )
            val payload = readerProfilePayload(completed, includeEmail = false)
            payload.put("profile_completed", completed.isProfileComplete)
            val url = "${SupabaseConfig.restBaseUrl}/profiles?id=eq.${profile.id}"
            val request = createUserAuthedRequestBuilder(url, token)
                .addHeader("Prefer", "return=representation")
                .patch(payload.toString().toRequestBody(jsonMediaType))
                .build()
            val savedRow = httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) throw IOException("প্রোফাইল সংরক্ষণ যায়নি (${response.code})।")
                val rows = JSONArray(body)
                if (rows.length() > 0) rows.getJSONObject(0) else null
            }
            if (savedRow == null) {
                // A failed initial insert can leave no row. Retry creation only
                // after confirming it is absent; never overwrite an existing row.
                return@withContext if (fetchReaderProfile(profile.id, token) == null) {
                    upsertReaderProfile(completed)
                } else {
                    Result.failure(IOException("প্রোফাইল সংরক্ষণ যায়নি।"))
                }
            }
            if (savedRow.optString("id") != profile.id) throw IOException("Unexpected profile returned")
            val saved = UserProfile.fromJson(savedRow)
            val hydrated = saved.copy(
                role = profile.role,
                authProvider = profile.authProvider,
                email = profile.email
            )
            saveSession(token, hydrated, refreshToken, expiresAtMillis)
            Result.success(hydrated)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    suspend fun syncNotificationsEnabled(enabled: Boolean): Result<Boolean> = withContext(Dispatchers.IO) {
        val token = authToken
        val userId = _currentUser.value?.id.orEmpty()
        if (!GoogleAuthMapper.isSupabaseJwt(token) || token == null || userId.isBlank()) {
            return@withContext Result.success(false)
        }
        try {
            val url = "${SupabaseConfig.restBaseUrl}/profiles?id=eq.$userId"
            val payload = JSONObject().put("notifications_enabled", enabled).toString()
            val request = createUserAuthedRequestBuilder(url, token)
                .patch(payload.toRequestBody(jsonMediaType))
                .build()
            val response = httpClient.newCall(request).execute()
            Result.success(response.isSuccessful)
        } catch (_: Exception) {
            Result.success(false)
        }
    }

    // PostgREST caps each response; a single request silently undercounts large accounts.
    private fun dashboardRows(url: String): JSONArray {
        val all = JSONArray()
        val pageSize = 500
        var offset = 0
        while (true) {
            val pageUrl = "$url&limit=$pageSize&offset=$offset"
            var response = httpClient.newCall(createBaseRequestBuilder(pageUrl).get().build()).execute()
            var body = response.body?.string().orEmpty()
            if (response.code == 401) {
                refreshAccessTokenLocked()
                response = httpClient.newCall(createBaseRequestBuilder(pageUrl).get().build()).execute()
                body = response.body?.string().orEmpty()
            }
            if (!response.isSuccessful) throw Exception("Dashboard request failed (${response.code})")
            val page = JSONArray(body.ifBlank { "[]" })
            for (i in 0 until page.length()) all.put(page.getJSONObject(i))
            if (page.length() < pageSize) return all
            offset += page.length()
        }
    }

    suspend fun getMySubmittedBlogs(userId: String, email: String): Result<List<SubmittedBlogRecord>> =
        withContext(Dispatchers.IO) {
            try {
                val filter = when {
                    userId.isNotBlank() -> "user_id=eq.$userId"
                    email.isNotBlank() -> "writer_email=eq.${java.net.URLEncoder.encode(email, "UTF-8")}"
                    else -> return@withContext Result.failure(Exception("Missing account"))
                }
                val rows = dashboardRows("${SupabaseConfig.restBaseUrl}/submitted_blogs?select=*&order=created_at.desc,id.desc&$filter")
                Result.success((0 until rows.length()).map { SubmittedBlogRecord.fromJson(rows.getJSONObject(it)) })
            } catch (e: Exception) { Result.failure(e) }
        }

    suspend fun getMyComments(userId: String, email: String): Result<List<CommentRecord>> =
        withContext(Dispatchers.IO) {
            try {
                val encoded = java.net.URLEncoder.encode(email, "UTF-8")
                val filter = when {
                    userId.isNotBlank() && email.isNotBlank() -> "or=(user_id.eq.$userId,email.eq.$encoded)"
                    userId.isNotBlank() -> "user_id=eq.$userId"
                    email.isNotBlank() -> "email=eq.$encoded"
                    else -> return@withContext Result.failure(Exception("Missing account"))
                }
                val rows = dashboardRows("${SupabaseConfig.restBaseUrl}/comments?select=*&order=created_at.desc,id.desc&$filter")
                Result.success((0 until rows.length()).map { CommentRecord.fromJson(rows.getJSONObject(it)) })
            } catch (e: Exception) { Result.failure(e) }
        }

    /**
     * Whether the signed-in account has accepted the database's current Terms.
     *
     * This is deliberately not inferred from DataStore. The local preference is a
     * UI cache; PostgreSQL is the compliance record shared by every device.
     */
    suspend fun hasAcceptedCurrentTerms(): Result<Boolean> = withContext(Dispatchers.IO) {
        val jwt = sessionUserJwt()
            ?: return@withContext Result.failure(ReaderSessionRequiredException())
        try {
            val request = createUserAuthedRequestBuilder(
                "${SupabaseConfig.restBaseUrl}/rpc/has_accepted_current_terms",
                jwt
            ).post("{}".toRequestBody(jsonMediaType)).build()
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        if (response.code == 401 || response.code == 403) {
                            ReaderSessionRequiredException()
                        } else {
                            IOException("terms_check_failed")
                        }
                    )
                }
                Result.success(body.trim().equals("true", ignoreCase = true))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Records explicit acceptance with server time, version and URL. */
    suspend fun acceptCurrentTerms(): Result<TermsAcceptanceRecord> = withContext(Dispatchers.IO) {
        val jwt = sessionUserJwt()
            ?: return@withContext Result.failure(ReaderSessionRequiredException())
        try {
            val request = createUserAuthedRequestBuilder(
                "${SupabaseConfig.restBaseUrl}/rpc/accept_terms_version",
                jwt
            ).post(JSONObject().put("p_terms_version", TERMS_VERSION).toString().toRequestBody(jsonMediaType)).build()
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        if (response.code == 401 || response.code == 403) {
                            ReaderSessionRequiredException()
                        } else {
                            IOException("terms_acceptance_failed")
                        }
                    )
                }
                val record = TermsAcceptanceRecord.fromJson(JSONObject(body))
                if (record.termsVersion != TERMS_VERSION || record.acceptedAt.isBlank()) {
                    Result.failure(IOException("terms_acceptance_invalid_response"))
                } else {
                    Result.success(record)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Submits through the Terms-gated RPC. Identity and Pending status are assigned
     * by PostgreSQL; Android sends only the article and its idempotency id.
     */
    suspend fun submitReaderArticle(sub: SubmittedBlogRecord): Result<SubmittedBlogRecord> =
        withContext(Dispatchers.IO) {
            val jwt = sessionUserJwt()
                ?: return@withContext Result.failure(ReaderSessionRequiredException())
            try {
                val url = "${SupabaseConfig.restBaseUrl}/rpc/submit_reader_article"
                val payload = JSONObject().apply {
                    put("p_id", sub.id)
                    put("p_title", sub.title)
                    put("p_content", sub.content)
                    put("p_thumbnail", sub.thumbnail)
                    put("p_imgbb_delete_url", sub.imgbbDeleteUrl)
                }
                val request = createUserAuthedRequestBuilder(url, jwt)
                    .addHeader("Prefer", "return=representation")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val failure = when {
                            body.contains("terms_acceptance_required", ignoreCase = true) ||
                                body.contains("Accept the current Terms", ignoreCase = true) ->
                                TermsAcceptanceRequiredException()
                            body.contains("profile_required", ignoreCase = true) ->
                                IllegalStateException("profile_required")
                            response.code == 401 -> ReaderSessionRequiredException()
                            response.code == 404 || body.contains("PGRST202", ignoreCase = true) ->
                                ArticleSubmissionUnavailableException()
                            else -> ArticleSubmissionRejectedException()
                        }
                        return@withContext Result.failure(failure)
                    }
                    if (body.startsWith("[")) {
                        val array = JSONArray(body)
                        if (array.length() > 0) {
                            return@withContext Result.success(
                                SubmittedBlogRecord.fromJson(array.getJSONObject(0))
                            )
                        }
                    }
                    Result.failure(ArticleSubmissionRejectedException())
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun getMyNotifications(): Result<List<UserNotificationRecord>> = withContext(Dispatchers.IO) {
        val token = authToken
        if (!GoogleAuthMapper.isSupabaseJwt(token) || token == null) {
            return@withContext Result.success(emptyList())
        }
        try {
            val url = "${SupabaseConfig.restBaseUrl}/user_notifications?select=*&order=created_at.desc"
            val request = createUserAuthedRequestBuilder(url, token).get().build()
            val response = httpClient.newCall(request).execute()
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                return@withContext Result.success(emptyList())
            }
            val array = JSONArray(body.ifBlank { "[]" })
            val list = mutableListOf<UserNotificationRecord>()
            for (i in 0 until array.length()) {
                list.add(UserNotificationRecord.fromJson(array.getJSONObject(i)))
            }
            Result.success(list)
        } catch (_: Exception) {
            Result.success(emptyList())
        }
    }

    /**
     * Only what the reader has not seen yet, newest first — the live
     * channel's small, frequent read (060). The full inbox stays
     * [getMyNotifications]'s job.
     */
    suspend fun getUnreadNotifications(limit: Int = 40): Result<List<UserNotificationRecord>> = withContext(Dispatchers.IO) {
        val token = authToken
        if (!GoogleAuthMapper.isSupabaseJwt(token) || token == null) {
            return@withContext Result.success(emptyList())
        }
        val capped = limit.coerceIn(1, 100)
        try {
            val url = "${SupabaseConfig.restBaseUrl}/user_notifications?select=*&is_read=eq.false&order=created_at.desc&limit=$capped"
            val request = createUserAuthedRequestBuilder(url, token).get().build()
            val response = httpClient.newCall(request).execute()
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                return@withContext Result.success(emptyList())
            }
            val array = JSONArray(body.ifBlank { "[]" })
            val list = mutableListOf<UserNotificationRecord>()
            for (i in 0 until array.length()) {
                list.add(UserNotificationRecord.fromJson(array.getJSONObject(i)))
            }
            Result.success(list)
        } catch (_: Exception) {
            Result.success(emptyList())
        }
    }

    suspend fun upsertNotification(notice: UserNotificationRecord): Result<UserNotificationRecord> =
        withContext(Dispatchers.IO) {
            val token = authToken
            if (!GoogleAuthMapper.isSupabaseJwt(token) || token == null) {
                return@withContext Result.success(notice)
            }
            try {
                val url = "${SupabaseConfig.restBaseUrl}/user_notifications"
                val request = createUserAuthedRequestBuilder(url, token)
                    .addHeader("Prefer", "return=representation")
                    .post(notice.toJson().toString().toRequestBody(jsonMediaType))
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (response.isSuccessful && body.startsWith("[")) {
                        val array = JSONArray(body)
                        if (array.length() > 0) {
                            return@withContext Result.success(UserNotificationRecord.fromJson(array.getJSONObject(0)))
                        }
                    }
                }
                Result.success(notice)
            } catch (_: Exception) {
                Result.success(notice)
            }
        }

    /** The reader's follows (063): who they follow, by kind. Fail-open empty. */
    suspend fun getMyFollows(): Result<List<UserFollowRecord>> = withContext(Dispatchers.IO) {
        val token = authToken
        val me = _currentUser.value?.id.orEmpty()
        if (!GoogleAuthMapper.isSupabaseJwt(token) || token == null || me.isBlank()) {
            return@withContext Result.success(emptyList())
        }
        try {
            val url = "${SupabaseConfig.restBaseUrl}/user_follows?select=target_type,target_id" +
                "&follower_id=eq.$me&order=created_at.desc&limit=500"
            val request = createUserAuthedRequestBuilder(url, token).get().build()
            val response = httpClient.newCall(request).execute()
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                return@withContext Result.success(emptyList())
            }
            val array = JSONArray(body.ifBlank { "[]" })
            val list = mutableListOf<UserFollowRecord>()
            for (i in 0 until array.length()) {
                UserFollowRecord.fromJson(array.getJSONObject(i))?.let { list.add(it) }
            }
            Result.success(list)
        } catch (_: Exception) {
            Result.success(emptyList())
        }
    }

    /** How many readers follow this target (063): the exact PostgREST count. */
    suspend fun getFollowerCount(targetType: String, targetId: String): Result<Int> =
        withContext(Dispatchers.IO) {
            val token = authToken
            if (!GoogleAuthMapper.isSupabaseJwt(token) || token == null || targetType.isBlank() || targetId.isBlank()) {
                return@withContext Result.failure(IllegalStateException("signed_out"))
            }
            try {
                val type = java.net.URLEncoder.encode(targetType, "UTF-8")
                val id = java.net.URLEncoder.encode(targetId, "UTF-8")
                val url = "${SupabaseConfig.restBaseUrl}/user_follows?select=follower_id" +
                    "&target_type=eq.$type&target_id=eq.$id&limit=1"
                val request = createUserAuthedRequestBuilder(url, token)
                    .addHeader("Prefer", "count=exact")
                    .get()
                    .build()
                val response = httpClient.newCall(request).execute()
                val successful = response.isSuccessful
                val range = response.header("Content-Range").orEmpty()
                response.close()
                val total = range.substringAfter('/').trim().toIntOrNull()
                if (successful && total != null) {
                    Result.success(total)
                } else {
                    Result.failure(IOException("follower count failed"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /**
     * Follower totals for a whole rail of targets in one read (063): every
     * follow row naming one of these targets, counted on the device. The
     * home writers rail paints a counter on each card, so it cannot afford
     * one exact-count request per writer. Fail-open empty like its siblings.
     */
    suspend fun getFollowerCounts(targetType: String, targetIds: List<String>): Result<Map<String, Int>> =
        withContext(Dispatchers.IO) {
            val token = authToken
            val ids = targetIds.filter { it.isNotBlank() }.distinct()
            if (!GoogleAuthMapper.isSupabaseJwt(token) || token == null || ids.isEmpty()) {
                return@withContext Result.success(emptyMap())
            }
            try {
                val type = java.net.URLEncoder.encode(targetType, "UTF-8")
                val inList = ids.joinToString(",") { java.net.URLEncoder.encode(it, "UTF-8") }
                val url = "${SupabaseConfig.restBaseUrl}/user_follows?select=target_id" +
                    "&target_type=eq.$type&target_id=in.($inList)&limit=5000"
                val request = createUserAuthedRequestBuilder(url, token).get().build()
                val response = httpClient.newCall(request).execute()
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.success(emptyMap())
                }
                val array = JSONArray(body.ifBlank { "[]" })
                val counts = mutableMapOf<String, Int>()
                for (i in 0 until array.length()) {
                    val id = array.getJSONObject(i).optString("target_id", "")
                    if (id.isNotBlank()) counts[id] = (counts[id] ?: 0) + 1
                }
                Result.success(counts)
            } catch (_: Exception) {
                Result.success(emptyMap())
            }
        }

    /**
     * Who follows the signed-in reader (077): the `my_followers` RPC joins
     * the follows to profiles, which a reader cannot read directly — the
     * database answers with only the caller's own followers. Fail-open
     * empty like its siblings.
     */
    suspend fun getMyFollowers(): Result<List<FollowerRecord>> = withContext(Dispatchers.IO) {
        val jwt = sessionUserJwt() ?: return@withContext Result.success(emptyList())
        try {
            val request = createUserAuthedRequestBuilder(
                "${SupabaseConfig.restBaseUrl}/rpc/my_followers", jwt
            ).post("{}".toRequestBody(jsonMediaType)).build()
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) return@withContext Result.success(emptyList())
                val rows = JSONArray(body.ifBlank { "[]" })
                Result.success(
                    (0 until rows.length()).mapNotNull { FollowerRecord.fromJson(rows.getJSONObject(it)) }
                )
            }
        } catch (e: Exception) {
            Result.success(emptyList())
        }
    }

    /**
     * The signed-in reader's saved articles (073): the account's own rows,
     * newest save first. Fail-open empty like [getMyFollows].
     */
    suspend fun getMySavedArticleIds(): Result<Set<String>> =
        withContext(Dispatchers.IO) {
            val token = authToken
            val me = _currentUser.value?.id.orEmpty()
            if (!GoogleAuthMapper.isSupabaseJwt(token) || token == null || me.isBlank()) {
                return@withContext Result.success(emptySet())
            }
            try {
                val url = "${SupabaseConfig.restBaseUrl}/user_saved_articles?select=article_id" +
                    "&user_id=eq.$me&order=created_at.desc&limit=1000"
                val request = createUserAuthedRequestBuilder(url, token).get().build()
                val response = httpClient.newCall(request).execute()
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.success(emptySet())
                }
                val array = JSONArray(body.ifBlank { "[]" })
                val ids = mutableSetOf<String>()
                for (i in 0 until array.length()) {
                    array.getJSONObject(i).optString("article_id", "")
                        .takeIf { it.isNotBlank() }
                        ?.let { ids.add(it) }
                }
                Result.success(ids)
            } catch (_: Exception) {
                Result.success(emptySet())
            }
        }

    /** Save an article to the signed-in reader's account (073). Already saved is success. */
    suspend fun saveArticleToAccount(articleId: String): Result<Boolean> =
        withContext(Dispatchers.IO) {
            val token = authToken
            val me = _currentUser.value?.id.orEmpty()
            if (!GoogleAuthMapper.isSupabaseJwt(token) || token == null || me.isBlank() || articleId.isBlank()) {
                return@withContext Result.success(false)
            }
            try {
                val payload = JSONObject()
                    .put("user_id", me)
                    .put("article_id", articleId)
                    .toString()
                val request = createUserAuthedRequestBuilder(
                    "${SupabaseConfig.restBaseUrl}/user_saved_articles", token
                )
                    .addHeader("Prefer", "resolution=ignore-duplicates,return=minimal")
                    .post(payload.toRequestBody(jsonMediaType))
                    .build()
                val response = httpClient.newCall(request).execute()
                response.close()
                Result.success(response.isSuccessful || response.code == 409)
            } catch (_: Exception) {
                Result.success(false)
            }
        }

    /** Remove an article from the signed-in reader's account saves (073). */
    suspend fun unsaveArticleFromAccount(articleId: String): Result<Boolean> =
        withContext(Dispatchers.IO) {
            val token = authToken
            val me = _currentUser.value?.id.orEmpty()
            if (!GoogleAuthMapper.isSupabaseJwt(token) || token == null || me.isBlank() || articleId.isBlank()) {
                return@withContext Result.success(false)
            }
            try {
                val url = "${SupabaseConfig.restBaseUrl}/user_saved_articles" +
                    "?user_id=eq.$me&article_id=eq.$articleId"
                val request = createUserAuthedRequestBuilder(url, token).delete().build()
                val response = httpClient.newCall(request).execute()
                response.close()
                Result.success(response.isSuccessful)
            } catch (_: Exception) {
                Result.success(false)
            }
        }

    /** One public REST read as a JSON array; the shared spine of the small reads below. */
    private suspend fun fetchPublicArray(url: String): Result<JSONArray> =
        withContext(Dispatchers.IO) {
            try {
                val request = createBaseRequestBuilder(url).get().build()
                val response = httpClient.newCall(request).execute()
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(Exception("HTTP ${response.code}"))
                }
                Result.success(JSONArray(body.ifBlank { "[]" }))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /**
     * Every book category the backend knows (the distinct `category`
     * values on pdf_books), for the Add Book dropdown. Bengali spellings
     * written two ways (য় as one code point or য + nukta) read as one
     * category, so values are NFC-normalised before de-duplication.
     */
    suspend fun getPdfBookCategories(): Result<List<String>> {
        val array = fetchPublicArray(
            "${SupabaseConfig.restBaseUrl}/pdf_books?select=category&order=category.asc&limit=1000"
        ).getOrElse { return Result.failure(it) }
        val seen = LinkedHashSet<String>()
        for (i in 0 until array.length()) {
            val raw = array.getJSONObject(i).optString("category", "").trim()
            if (raw.isEmpty()) continue
            seen += Normalizer.normalize(raw, Normalizer.Form.NFC)
        }
        return Result.success(seen.sorted())
    }

    /**
     * The live Word Tangle bank (075): active rows only, validated with
     * exactly the rules the shipped CSV parser applies, so a row the
     * dashboard saved badly is skipped rather than dealt.
     */
    suspend fun getWordTangleWords(): Result<List<WordEntry>> {
        val array = fetchPublicArray(
            "${SupabaseConfig.restBaseUrl}/word_tangle_words" +
                "?select=id,word,hint,category,level&is_active=eq.true&order=id.asc&limit=2000"
        ).getOrElse { return Result.failure(it) }
        val out = ArrayList<WordEntry>()
        val usedIds = HashSet<Int>()
        for (i in 0 until array.length()) {
            val row = array.getJSONObject(i)
            val id = row.optInt("id", Int.MIN_VALUE)
            val level = row.optInt("level", 0)
            val word = row.optString("word", "").trim()
            val hint = row.optString("hint", "").trim()
            val category = row.optString("category", "").trim()
            if (level !in 1..3 || word.isEmpty() || hint.isEmpty() || category.isEmpty()) continue
            if (' ' in word || !usedIds.add(id)) continue
            out += WordEntry(id = id, word = word, hint = hint, category = category, level = level)
        }
        return Result.success(out)
    }

    /** The live Manipuri Quiz bank (075); same contract as [getWordTangleWords]. */
    suspend fun getManipuriQuizQuestions(): Result<List<ManipuriQuestion>> {
        val array = fetchPublicArray(
            "${SupabaseConfig.restBaseUrl}/manipuri_quiz_questions" +
                "?select=id,category,question,options,answer_index,source,difficulty" +
                "&is_active=eq.true&order=id.asc&limit=2000"
        ).getOrElse { return Result.failure(it) }
        val out = ArrayList<ManipuriQuestion>()
        val usedIds = HashSet<Int>()
        for (i in 0 until array.length()) {
            val row = array.getJSONObject(i)
            val id = row.optInt("id", Int.MIN_VALUE)
            val answer = row.optInt("answer_index", -1)
            val difficulty = row.optInt("difficulty", 0)
            val category = row.optString("category", "").trim()
            val question = row.optString("question", "").trim()
            val rawOptions = row.optJSONArray("options") ?: continue
            if (rawOptions.length() != 4) continue
            val options = (0 until 4).map { rawOptions.optString(it, "").trim() }
            if (difficulty !in 1..3 || answer !in 0..3) continue
            if (category.isEmpty() || question.isEmpty()) continue
            if (options.any { it.isEmpty() } || options.distinct().size != options.size) continue
            if (!usedIds.add(id)) continue
            out += ManipuriQuestion(
                id = id,
                category = category,
                question = question,
                options = options,
                answerIndex = answer,
                difficulty = difficulty
            )
        }
        return Result.success(out)
    }

    /** Follow a reader or an editorial author (063). Already-following is success. */
    suspend fun followTarget(targetType: String, targetId: String): Result<Boolean> =
        withContext(Dispatchers.IO) {
            val token = authToken
            val me = _currentUser.value?.id.orEmpty()
            if (!GoogleAuthMapper.isSupabaseJwt(token) || token == null || me.isBlank() || targetId.isBlank()) {
                return@withContext Result.success(false)
            }
            try {
                val payload = JSONObject()
                    .put("follower_id", me)
                    .put("target_type", targetType)
                    .put("target_id", targetId)
                    .toString()
                val request = createUserAuthedRequestBuilder(
                    "${SupabaseConfig.restBaseUrl}/user_follows", token
                )
                    .addHeader("Prefer", "resolution=ignore-duplicates,return=minimal")
                    .post(payload.toRequestBody(jsonMediaType))
                    .build()
                val response = httpClient.newCall(request).execute()
                response.close()
                Result.success(response.isSuccessful || response.code == 409)
            } catch (_: Exception) {
                Result.success(false)
            }
        }

    /** Unfollow a reader or an editorial author (063). */
    suspend fun unfollowTarget(targetType: String, targetId: String): Result<Boolean> =
        withContext(Dispatchers.IO) {
            val token = authToken
            val me = _currentUser.value?.id.orEmpty()
            if (!GoogleAuthMapper.isSupabaseJwt(token) || token == null || me.isBlank() || targetId.isBlank()) {
                return@withContext Result.success(false)
            }
            try {
                val type = java.net.URLEncoder.encode(targetType, "UTF-8")
                val url = "${SupabaseConfig.restBaseUrl}/user_follows" +
                    "?follower_id=eq.$me&target_type=eq.$type&target_id=eq.$targetId"
                val request = createUserAuthedRequestBuilder(url, token).delete().build()
                val response = httpClient.newCall(request).execute()
                response.close()
                Result.success(response.isSuccessful)
            } catch (_: Exception) {
                Result.success(false)
            }
        }

    /** Register this device's FCM token for the signed-in reader (065). */
    suspend fun registerDeviceToken(token: String): Result<Boolean> =
        withContext(Dispatchers.IO) {
            val jwt = authToken
            val me = _currentUser.value?.id.orEmpty()
            if (!GoogleAuthMapper.isSupabaseJwt(jwt) || jwt == null || me.isBlank() || token.isBlank()) {
                return@withContext Result.success(false)
            }
            try {
                val payload = JSONObject()
                    .put("user_id", me)
                    .put("token", token)
                    .put("platform", "android")
                    .toString()
                val request = createUserAuthedRequestBuilder(
                    "${SupabaseConfig.restBaseUrl}/device_tokens", jwt
                )
                    .addHeader("Prefer", "resolution=ignore-duplicates,return=minimal")
                    .post(payload.toRequestBody(jsonMediaType))
                    .build()
                val response = httpClient.newCall(request).execute()
                response.close()
                Result.success(response.isSuccessful || response.code == 409)
            } catch (_: Exception) {
                Result.success(false)
            }
        }

    /** Remove this device's FCM token (sign-out): pushes stop following it. */
    suspend fun unregisterDeviceToken(token: String): Result<Boolean> =
        withContext(Dispatchers.IO) {
            val jwt = authToken
            if (!GoogleAuthMapper.isSupabaseJwt(jwt) || jwt == null || token.isBlank()) {
                return@withContext Result.success(false)
            }
            try {
                val encoded = java.net.URLEncoder.encode(token, "UTF-8")
                val url = "${SupabaseConfig.restBaseUrl}/device_tokens?token=eq.$encoded"
                val request = createUserAuthedRequestBuilder(url, jwt).delete().build()
                val response = httpClient.newCall(request).execute()
                response.close()
                Result.success(response.isSuccessful)
            } catch (_: Exception) {
                Result.success(false)
            }
        }

    suspend fun markNotificationRead(id: String): Result<Boolean> = withContext(Dispatchers.IO) {
        val token = authToken
        if (!GoogleAuthMapper.isSupabaseJwt(token) || token == null || id.isBlank()) {
            return@withContext Result.success(false)
        }
        try {
            val url = "${SupabaseConfig.restBaseUrl}/user_notifications?id=eq.$id"
            val payload = JSONObject().put("is_read", true).toString()
            val request = createUserAuthedRequestBuilder(url, token)
                .patch(payload.toRequestBody(jsonMediaType))
                .build()
            val response = httpClient.newCall(request).execute()
            Result.success(response.isSuccessful)
        } catch (_: Exception) {
            Result.success(false)
        }
    }

    suspend fun markAllNotificationsRead(): Result<Boolean> = withContext(Dispatchers.IO) {
        val token = authToken
        val userId = _currentUser.value?.id.orEmpty()
        if (!GoogleAuthMapper.isSupabaseJwt(token) || token == null || userId.isBlank()) {
            return@withContext Result.success(false)
        }
        try {
            val url = "${SupabaseConfig.restBaseUrl}/user_notifications?user_id=eq.$userId&is_read=eq.false"
            val payload = JSONObject().put("is_read", true).toString()
            val request = createUserAuthedRequestBuilder(url, token)
                .patch(payload.toRequestBody(jsonMediaType))
                .build()
            val response = httpClient.newCall(request).execute()
            Result.success(response.isSuccessful)
        } catch (_: Exception) {
            Result.success(false)
        }
    }

    suspend fun getAdminMessages(): Result<List<AdminMessageRecord>> = withContext(Dispatchers.IO) {
        val token = authToken
        if (!GoogleAuthMapper.isSupabaseJwt(token) || token == null) {
            return@withContext Result.success(emptyList())
        }
        try {
            val url = "${SupabaseConfig.restBaseUrl}/admin_messages?select=*&order=created_at.asc"
            val request = createUserAuthedRequestBuilder(url, token).get().build()
            val response = httpClient.newCall(request).execute()
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                return@withContext Result.success(emptyList())
            }
            val array = JSONArray(body.ifBlank { "[]" })
            val list = mutableListOf<AdminMessageRecord>()
            for (i in 0 until array.length()) {
                list.add(AdminMessageRecord.fromJson(array.getJSONObject(i)))
            }
            Result.success(list)
        } catch (_: Exception) {
            Result.success(emptyList())
        }
    }

    suspend fun sendAdminMessage(body: String): Result<AdminMessageRecord> =
        withContext(Dispatchers.IO) {
            val token = authToken
            val userId = _currentUser.value?.id.orEmpty()
            if (!GoogleAuthMapper.isSupabaseJwt(token) || token == null) {
                return@withContext Result.failure(Exception("সাইন ইন করা নেই।"))
            }
            if (userId.isBlank() || body.isBlank()) {
                return@withContext Result.failure(Exception("বার্তা লিখুন।"))
            }
            try {
                val record = AdminMessageRecord(
                    userId = userId,
                    sender = "user",
                    subject = "",
                    body = body.trim()
                )
                val url = "${SupabaseConfig.restBaseUrl}/admin_messages"
                val request = createUserAuthedRequestBuilder(url, token)
                    .addHeader("Prefer", "return=representation")
                    .post(record.toJson().toString().toRequestBody(jsonMediaType))
                    .build()
                val response = httpClient.newCall(request).execute()
                val responseBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        Exception("বার্তা পাঠানো যায়নি (${response.code})। SQL মাইগ্রেশন 007 চালান।")
                    )
                }
                if (responseBody.startsWith("[")) {
                    val array = JSONArray(responseBody)
                    if (array.length() > 0) {
                        return@withContext Result.success(AdminMessageRecord.fromJson(array.getJSONObject(0)))
                    }
                }
                Result.success(record)
            } catch (error: Exception) {
                Result.failure(error)
            }
        }

    suspend fun markAdminMessagesRead(): Result<Boolean> = withContext(Dispatchers.IO) {
        val token = authToken
        val userId = _currentUser.value?.id.orEmpty()
        if (!GoogleAuthMapper.isSupabaseJwt(token) || token == null || userId.isBlank()) {
            return@withContext Result.success(false)
        }
        try {
            val url = "${SupabaseConfig.restBaseUrl}/admin_messages?user_id=eq.$userId&sender=eq.admin&is_read=eq.false"
            val payload = JSONObject().put("is_read", true).toString()
            val request = createUserAuthedRequestBuilder(url, token)
                .patch(payload.toRequestBody(jsonMediaType))
                .build()
            val response = httpClient.newCall(request).execute()
            Result.success(response.isSuccessful)
        } catch (_: Exception) {
            Result.success(false)
        }
    }

    private fun mergeGoogleProfile(google: UserProfile, existing: JSONObject?): UserProfile {
        if (existing == null) return google
        val stored = UserProfile.fromJson(existing)
        val first = stored.firstName.ifBlank { google.firstName }
        val last = stored.lastName.ifBlank { google.lastName }
        val avatar = stored.avatarUrl.ifBlank { google.avatarUrl }
        val name = listOf(first, last).filter { it.isNotBlank() }.joinToString(" ")
            .ifBlank { stored.fullName.ifBlank { google.fullName } }
        return google.copy(
            fullName = name,
            firstName = first,
            lastName = last,
            avatarUrl = avatar,
            about = stored.about.ifBlank { google.about },
            phone = stored.phone.ifBlank { google.phone },
            address = stored.address.ifBlank { google.address },
            facebookId = stored.facebookId.ifBlank { google.facebookId },
            designation = stored.designation.ifBlank { google.designation },
            location = stored.location.ifBlank { google.location },
            website = stored.website.ifBlank { google.website },
            imgbbDeleteUrl = stored.imgbbDeleteUrl.ifBlank { google.imgbbDeleteUrl },
            profileCompleted = stored.profileCompleted || stored.isProfileComplete,
            email = google.email.ifBlank { stored.email }
        )
    }

    private fun readerProfilePayload(profile: UserProfile, includeEmail: Boolean): JSONObject {
        return JSONObject().apply {
            put("id", profile.id)
            put("name", profile.composedFullName())
            put("first_name", profile.displayFirstName)
            put("last_name", profile.displayLastName)
            put("avatar_url", profile.avatarUrl)
            put("about", profile.about)
            put("phone", profile.phone)
            put("address", profile.address)
            put("facebook_id", profile.facebookId)
            put("designation", profile.designation)
            put("location", profile.location)
            put("website", profile.website)
            put("imgbb_delete_url", profile.imgbbDeleteUrl)
            if (includeEmail && profile.email.isNotBlank()) put("email", profile.email)
        }
    }

    private fun fetchReaderProfile(userId: String, token: String): JSONObject? {
        val url = "${SupabaseConfig.restBaseUrl}/profiles?id=eq.$userId&select=*&limit=1"
        val request = createUserAuthedRequestBuilder(url, token).get().build()
        return httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful || body.isBlank()) throw IOException("Profile lookup failed (HTTP ${response.code})")
            val array = JSONArray(body)
            if (array.length() > 0) array.getJSONObject(0) else null
        }
    }

    private fun createAuthRequestBuilder(url: String, bearer: String? = null): Request.Builder {
        val key = SupabaseConfig.supabaseKey
        val access = bearer ?: key
        return Request.Builder()
            .url(url)
            .addHeader("apikey", key)
            .addHeader("Authorization", "Bearer $access")
            .addHeader("Content-Type", "application/json")
    }

    private fun createUserAuthedRequestBuilder(url: String, userJwt: String): Request.Builder {
        val key = SupabaseConfig.supabaseKey
        val refreshed = sessionBearer()
        val bearer = when {
            GoogleAuthMapper.isSupabaseJwt(refreshed) -> refreshed
            GoogleAuthMapper.isSupabaseJwt(userJwt) -> userJwt
            else -> key
        }
        return Request.Builder()
            .url(url)
            .addHeader("apikey", key)
            .addHeader("Authorization", "Bearer $bearer")
            .addHeader("Content-Type", "application/json")
    }

    // ==========================================
    // AUTHORS CRUD
    // ==========================================

    suspend fun getAuthors(): Result<List<AuthorRecord>> = withContext(Dispatchers.IO) {
        try {
            val url = "${SupabaseConfig.restBaseUrl}/authors?select=*&order=created_at.desc"
            val request = createBaseRequestBuilder(url).get().build()
            val response = httpClient.newCall(request).execute()
            val body = response.body?.string().orEmpty()

            if (response.isSuccessful && body.isNotBlank()) {
                val array = JSONArray(body)
                val list = mutableListOf<AuthorRecord>()
                for (i in 0 until array.length()) {
                    list.add(AuthorRecord.fromJson(array.getJSONObject(i)))
                }
                Result.success(list)
            } else {
                Result.failure(Exception("Supabase response: ${response.code} $body"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ==========================================
    // CATEGORIES CRUD
    // ==========================================

    suspend fun getCategories(): Result<List<CategoryRecord>> = withContext(Dispatchers.IO) {
        try {
            val url = "${SupabaseConfig.restBaseUrl}/categories?select=*&order=created_at.asc"
            val request = createBaseRequestBuilder(url).get().build()
            val response = httpClient.newCall(request).execute()
            val body = response.body?.string().orEmpty()

            if (response.isSuccessful && body.isNotBlank()) {
                val array = JSONArray(body)
                val list = mutableListOf<CategoryRecord>()
                for (i in 0 until array.length()) {
                    list.add(CategoryRecord.fromJson(array.getJSONObject(i)))
                }
                Result.success(list)
            } else {
                Result.failure(Exception("Supabase response: ${response.code} $body"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ==========================================
    // STARTUP ANNOUNCEMENTS
    // ==========================================

    /**
     * The dashboard-controlled modal shown once a day when the app starts
     * (migration 055). Highest priority first; the starts_at/ends_at window
     * is re-checked here against the device clock so an expired row never
     * reaches the screen. Any failure (table not deployed yet, offline)
     * yields failure and the caller simply shows nothing.
     */
    suspend fun getStartupAnnouncement(): Result<StartupAnnouncement?> =
        withContext(Dispatchers.IO) {
            try {
                val url = "${SupabaseConfig.restBaseUrl}/app_announcements?select=*&is_active=eq.true&auto_popup=eq.true&order=priority.desc,created_at.desc&limit=5"
                val request = createBaseRequestBuilder(url).get().build()
                val response = httpClient.newCall(request).execute()
                val body = response.body?.string().orEmpty()
                if (response.isSuccessful && body.isNotBlank()) {
                    val now = java.time.Instant.now()
                    val rows = JSONArray(body)
                    val list = mutableListOf<StartupAnnouncement>()
                    for (i in 0 until rows.length()) {
                        list.add(StartupAnnouncement.fromJson(rows.getJSONObject(i)))
                    }
                    Result.success(list.firstOrNull { announcement ->
                        announcement.isLiveAt(now)
                    })
                } else {
                    Result.failure(Exception("Supabase response: ${response.code} $body"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /**
     * One live announcement by id, auto-popup switch aside — the push-tap
     * path (076): the reader tapped the Android notification, so the
     * announcement opens even when the dashboard set it to push-only.
     * Same active-window rule as the startup fetch.
     */
    suspend fun getLiveAnnouncement(id: String): Result<StartupAnnouncement?> =
        withContext(Dispatchers.IO) {
            try {
                val encoded = java.net.URLEncoder.encode(id.trim(), "UTF-8")
                val url = "${SupabaseConfig.restBaseUrl}/app_announcements" +
                    "?select=*&id=eq.$encoded&is_active=eq.true&limit=1"
                val request = createBaseRequestBuilder(url).get().build()
                val response = httpClient.newCall(request).execute()
                val body = response.body?.string().orEmpty()
                if (response.isSuccessful && body.isNotBlank()) {
                    val rows = JSONArray(body)
                    val now = java.time.Instant.now()
                    var found: StartupAnnouncement? = null
                    for (i in 0 until rows.length()) {
                        val candidate = StartupAnnouncement.fromJson(rows.getJSONObject(i))
                        if (candidate.isLiveAt(now)) {
                            found = candidate
                            break
                        }
                    }
                    Result.success(found)
                } else {
                    Result.failure(Exception("Supabase response: ${response.code} $body"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /** The starts_at/ends_at window check both announcement reads share. */
    private fun StartupAnnouncement.isLiveAt(now: java.time.Instant): Boolean {
        val starts = startsAt.takeIf { it.isNotBlank() }?.let {
            runCatching { java.time.Instant.parse(it) }.getOrNull()
        }
        val ends = endsAt.takeIf { it.isNotBlank() }?.let {
            runCatching { java.time.Instant.parse(it) }.getOrNull()
        }
        return (starts == null || !now.isBefore(starts)) &&
            (ends == null || !now.isAfter(ends))
    }

    // ==========================================
    // BLOGS CRUD
    // ==========================================

    suspend fun getBlogs(
        query: String? = null,
        categoryId: String? = null,
        authorId: String? = null,
        status: String? = null,
        limit: Int = 100,
        offset: Int = 0
    ): Result<List<BlogRecord>> = withContext(Dispatchers.IO) {
        try {
            val params = mutableListOf<String>()
            params.add("select=*")
            params.add("order=created_at.desc")
            params.add("limit=$limit")
            params.add("offset=$offset")

            if (!categoryId.isNullOrBlank()) params.add("category_id=eq.$categoryId")
            if (!authorId.isNullOrBlank()) params.add("author_id=eq.$authorId")
            if (!status.isNullOrBlank()) params.add("status=eq.$status")
            if (!query.isNullOrBlank()) params.add("title=ilike.*${query.trim()}*")

            val url = "${SupabaseConfig.restBaseUrl}/blogs?${params.joinToString("&")}"
            val request = createBaseRequestBuilder(url).get().build()
            val response = httpClient.newCall(request).execute()
            val body = response.body?.string().orEmpty()

            if (response.isSuccessful && body.isNotBlank()) {
                val array = JSONArray(body)
                val list = mutableListOf<BlogRecord>()
                for (i in 0 until array.length()) {
                    list.add(BlogRecord.fromJson(array.getJSONObject(i)))
                }
                Result.success(list)
            } else {
                Result.failure(Exception("Supabase response: ${response.code} $body"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getBlogById(idOrSlug: String): Result<BlogRecord?> = withContext(Dispatchers.IO) {
        try {
            val url = "${SupabaseConfig.restBaseUrl}/blogs?or=(id.eq.$idOrSlug,slug.eq.$idOrSlug)&limit=1"
            val request = createBaseRequestBuilder(url).get().build()
            val response = httpClient.newCall(request).execute()
            val body = response.body?.string().orEmpty()

            if (response.isSuccessful && body.isNotBlank()) {
                val array = JSONArray(body)
                if (array.length() > 0) {
                    Result.success(BlogRecord.fromJson(array.getJSONObject(0)))
                } else {
                    Result.success(null)
                }
            } else {
                Result.failure(Exception("Supabase error: ${response.code}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ==========================================
    // COMMENTS CRUD
    // ==========================================

    suspend fun getComments(blogId: String? = null, status: String? = null): Result<List<CommentRecord>> = withContext(Dispatchers.IO) {
        try {
            val params = mutableListOf<String>()
            params.add("select=*")
            params.add("order=created_at.desc")
            if (!blogId.isNullOrBlank()) params.add("blog_id=eq.$blogId")
            if (!status.isNullOrBlank()) params.add("status=eq.$status")

            val url = "${SupabaseConfig.restBaseUrl}/comments?${params.joinToString("&")}"
            val request = createBaseRequestBuilder(url).get().build()
            val response = httpClient.newCall(request).execute()
            val body = response.body?.string().orEmpty()

            if (response.isSuccessful && body.isNotBlank()) {
                val array = JSONArray(body)
                val list = mutableListOf<CommentRecord>()
                for (i in 0 until array.length()) {
                    list.add(CommentRecord.fromJson(array.getJSONObject(i)))
                }
                Result.success(list)
            } else {
                Result.failure(Exception("Supabase response: ${response.code} $body"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun upsertComment(comment: CommentRecord): Result<CommentRecord> = withContext(Dispatchers.IO) {
        try {
            val url = "${SupabaseConfig.restBaseUrl}/comments"
            val payload = comment.toJson().toString()
            val request = createBaseRequestBuilder(url)
                .addHeader("Prefer", "return=representation")
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            val response = httpClient.newCall(request).execute()
            Result.success(comment)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Book submission preflight happens before any third-party upload. */
    suspend fun bookSubmissionReady(): Result<Unit> = bookRpc("reader_book_submission_ready", JSONObject()).map { Unit }

    suspend fun submitReaderBook(payload: JSONObject): Result<Unit> = bookRpc("submit_reader_book", payload).map { Unit }

    private suspend fun bookRpc(name: String, payload: JSONObject): Result<String> = withContext(Dispatchers.IO) {
        val jwt = sessionUserJwt() ?: return@withContext Result.failure(ReaderSessionRequiredException())
        try {
            val request = createUserAuthedRequestBuilder("${SupabaseConfig.restBaseUrl}/rpc/$name", jwt)
                .post(payload.toString().toRequestBody(jsonMediaType)).build()
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) return@withContext Result.failure(
                    when {
                        body.contains("terms_acceptance_required", true) -> TermsAcceptanceRequiredException()
                        body.contains("profile_required", true) -> IllegalStateException("profile_required")
                        response.code == 404 -> IOException("বই জমার ব্যবস্থা এখনো চালু হয়নি।")
                        else -> IOException("বই জমা যায়নি (${response.code})")
                    }
                )
                Result.success(body)
            }
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { Result.failure(e) }
    }

    data class ReaderBookSummary(val id: String, val title: String, val status: String, val createdAt: String)
    suspend fun myReaderBooks(): Result<List<ReaderBookSummary>> = bookRpc("my_reader_books", JSONObject()).mapCatching { body ->
        val rows = JSONArray(body)
        (0 until rows.length()).map { i -> rows.getJSONObject(i).let {
            ReaderBookSummary(it.getString("id"), it.getString("title"), it.getString("status"), it.optString("created_at"))
        } }
    }

    // ==========================================
    // PDF BOOKS CRUD
    // ==========================================

    suspend fun getPdfBooks(): Result<List<PdfBookRecord>> = withContext(Dispatchers.IO) {
        try {
            val url = "${SupabaseConfig.restBaseUrl}/pdf_books?select=*&order=created_at.desc"
            val request = createBaseRequestBuilder(url).get().build()
            val response = httpClient.newCall(request).execute()
            val body = response.body?.string().orEmpty()

            if (response.isSuccessful && body.isNotBlank()) {
                val array = JSONArray(body)
                val list = mutableListOf<PdfBookRecord>()
                for (i in 0 until array.length()) {
                    list.add(PdfBookRecord.fromJson(array.getJSONObject(i)))
                }
                Result.success(list)
            } else {
                Result.failure(Exception("Supabase error: ${response.code} $body"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseContentRangeTotal(response: okhttp3.Response): Int {
        val range = response.header("Content-Range").orEmpty()
        val total = range.substringAfterLast("/", "").trim()
        if (total.isBlank() || total == "*") return 0
        return total.toIntOrNull() ?: 0
    }

    suspend fun getMyMusicTracks(userId: String): Result<List<SubmittedMusicRecord>> =
        withContext(Dispatchers.IO) {
            val clean = userId.trim()
            if (clean.isBlank()) return@withContext Result.failure(Exception("Missing account"))
            try {
                val jwt = sessionUserJwt()
                    ?: return@withContext Result.failure(Exception("সাইন ইন করা নেই। আবার প্রবেশ করুন।"))
                val request = createUserAuthedRequestBuilder(
                    "${SupabaseConfig.restBaseUrl}/rpc/my_music_tracks", jwt
                ).post("{}".toRequestBody(jsonMediaType)).build()
                val response = httpClient.newCall(request).execute()
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(Exception("আপনার গানের তালিকা লোড হয়নি (${response.code})."))
                }
                val rows = JSONArray(body.ifBlank { "[]" })
                Result.success((0 until rows.length()).map { SubmittedMusicRecord.fromJson(rows.getJSONObject(it)) })
            } catch (e: Exception) { Result.failure(e) }
        }

    data class MusicUpload(
        val publicUrl: String,
        val storagePath: String,
        val sizeBytes: Long
    )

    suspend fun uploadUserMusicFile(context: Context, userId: String, uri: android.net.Uri): Result<MusicUpload> =
        withContext(Dispatchers.IO) {
            val jwt = sessionUserJwt()
                ?: return@withContext Result.failure(Exception("সাইন ইন করা নেই। আবার প্রবেশ করুন।"))
            val uid = jwtSubject(jwt).ifBlank { userId.trim() }
            if (uid.isBlank()) {
                return@withContext Result.failure(Exception("সাইন ইন করা নেই। আবার প্রবেশ করুন।"))
            }
            val resolver = context.contentResolver
            val reported = resolver.getType(uri).orEmpty()
            val ext = when {
                reported.contains("wav", true) -> "wav"
                reported.contains("ogg", true) -> "ogg"
                reported.contains("aac", true) || reported.contains("m4a", true) || reported.contains("mp4", true) -> "m4a"
                reported.contains("flac", true) -> "flac"
                else -> "mp3"
            }
            val mime = when (ext) {
                "wav" -> "audio/wav"
                "ogg" -> "audio/ogg"
                "m4a" -> "audio/mp4"
                "flac" -> "audio/flac"
                else -> "audio/mpeg"
            }
            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(Exception("অডিও ফাইল পড়া যায়নি।"))
            if (bytes.isEmpty()) {
                return@withContext Result.failure(Exception("অডিও ফাইল খালি।"))
            }
            if (bytes.size > 32 * 1024 * 1024) {
                return@withContext Result.failure(Exception("ফাইল ৩২ এমবি-র বেশি হতে পারবে না।"))
            }
            val path = "user/$uid/${UUID.randomUUID()}.$ext"
            val encodedPath = path.split('/').joinToString("/") {
                java.net.URLEncoder.encode(it, Charsets.UTF_8.name()).replace("+", "%20")
            }
            val url = "${SupabaseConfig.storageBaseUrl}/object/music/$encodedPath"
            val client = httpClient.newBuilder()
                .writeTimeout(180, TimeUnit.SECONDS)
                .readTimeout(180, TimeUnit.SECONDS)
                .build()
            val request = Request.Builder()
                .url(url)
                .addHeader("apikey", SupabaseConfig.supabaseKey)
                .addHeader("Authorization", "Bearer $jwt")
                .addHeader("x-upsert", "false")
                .post(bytes.toRequestBody(mime.toMediaType()))
                .build()
            val response = client.newCall(request).execute()
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                return@withContext Result.failure(Exception(storageUploadError(response.code, body)))
            }
            Result.success(
                MusicUpload(
                    publicUrl = SupabaseConfig.musicPublicUrl(path),
                    storagePath = path,
                    sizeBytes = bytes.size.toLong()
                )
            )
        }

    private fun storageUploadError(code: Int, body: String): String {
        val lower = body.lowercase()
        return when {
            code == 401 || lower.contains("unauthorized") || lower.contains("accessdenied") ||
                lower.contains("row-level security") ->
                "অডিও আপলোডের অনুমতি নেই। আবার সাইন ইন করে চেষ্টা করুন।"
            lower.contains("mime") || lower.contains("invalidrequest") ->
                "এই অডিও ফর্ম্যাট সাপোর্টেড নয়। এমপি৩ নির্বাচন করুন।"
            code == 413 || lower.contains("payload") || lower.contains("size") ->
                "ফাইল ৩২ এমবি-র বেশি হতে পারবে না।"
            else -> "অডিও আপলোড যায়নি ($code)।"
        }
    }

    suspend fun submitReaderMusic(
        title: String,
        artist: String,
        album: String,
        genre: String,
        audioUrl: String,
        thumbnailUrl: String,
        artistImageUrl: String = "",
        albumImageUrl: String = "",
        userId: String,
        storagePath: String = "",
        durationSeconds: Int = 0,
        fileSizeMb: Double = 0.0
    ): Result<SubmittedMusicRecord> = withContext(Dispatchers.IO) {
        val jwt = sessionUserJwt()
            ?: return@withContext Result.failure(Exception("সাইন ইন করা নেই। আবার প্রবেশ করুন।"))
        val ownerId = jwtSubject(jwt).ifBlank { userId.trim() }
        try {
            val record = SubmittedMusicRecord(
                id = UUID.randomUUID().toString(),
                title = title.trim(),
                artist = artist.trim(),
                album = album.trim(),
                genre = genre.trim(),
                thumbnailUrl = thumbnailUrl,
                artistImage = artistImageUrl.trim(),
                albumImage = albumImageUrl.trim(),
                audioUrl = audioUrl.trim(),
                status = "Pending"
            )
            val sizeMb = kotlin.math.round(fileSizeMb.coerceAtLeast(0.0) * 100.0) / 100.0
            val payload = JSONObject().apply {
                put("id", record.id)
                put("title", record.title)
                put("artist", record.artist)
                put("album", record.album)
                put("genre", record.genre)
                put("thumbnail_url", record.thumbnailUrl)
                put("artist_image", record.artistImage)
                put("album_image", record.albumImage)
                put("audio_url", record.audioUrl)
                put("user_id", ownerId)
                put("file_provider", if (storagePath.isNotBlank()) "supabase-storage" else "url")
                put("file_storage_path", storagePath)
                put("duration_seconds", durationSeconds.coerceAtLeast(0))
                put("file_size_mb", sizeMb)
                put("status", "Pending")
            }
            val url = "${SupabaseConfig.restBaseUrl}/music_tracks"
            val request = createUserAuthedRequestBuilder(url, jwt)
                .addHeader("Prefer", "return=representation")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            val response = httpClient.newCall(request).execute()
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val denied = response.code == 401 || response.code == 403 ||
                    body.contains("row-level security", ignoreCase = true)
                val message = if (denied) {
                    "গান জমা যায়নি। আবার সাইন ইন করে চেষ্টা করুন।"
                } else {
                    "গান জমা যায়নি (${response.code})। প্রোফাইল সম্পূর্ণ করে আবার চেষ্টা করুন।"
                }
                return@withContext Result.failure(Exception(message))
            }
            if (body.startsWith("[")) {
                val array = JSONArray(body)
                if (array.length() > 0) {
                    return@withContext Result.success(SubmittedMusicRecord.fromJson(array.getJSONObject(0)))
                }
            }
            Result.success(record)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun countMyMusicTracks(userId: String): Int =
        getMyMusicTracks(userId).getOrNull()?.size ?: 0

    /**
     * The reader's own view totals, as the database counts them (migration 025).
     *
     * Article views are the counts on the blogs their submissions were converted
     * into, music views are the plays of the tracks they uploaded — so the
     * number under "ভিউ" is the site's number, not the app's guess at it.
     * Returns null when the function is not deployed yet.
     */
    suspend fun userViewTotals(userId: String): ViewTotals? = withContext(Dispatchers.IO) {
        val id = userId.trim()
        if (id.isBlank()) return@withContext null
        try {
            val payload = JSONObject().put("p_user_id", id).toString()
            val request = createBaseRequestBuilder("${SupabaseConfig.restBaseUrl}/rpc/user_view_totals")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            var response = httpClient.newCall(request).execute()
            var body = response.body?.string().orEmpty()
            if (response.code == 401) {
                refreshAccessTokenLocked()
                val retry = createBaseRequestBuilder(request.url.toString())
                    .post(payload.toRequestBody(jsonMediaType)).build()
                response = httpClient.newCall(retry).execute()
                body = response.body?.string().orEmpty()
            }
            if (!response.isSuccessful || body.isBlank() || body == "null") return@withContext null
            val json = if (body.trimStart().startsWith("[")) {
                JSONArray(body).optJSONObject(0)
            } else {
                JSONObject(body)
            } ?: return@withContext null
            parseViewTotals(json)
        } catch (_: Exception) {
            null
        }
    }

    /** One row per day for the reader's views-over-time chart (migration 025). */
    suspend fun userViewSeries(userId: String, days: Int = 30): Result<List<ViewDay>> =
        withContext(Dispatchers.IO) {
            val id = userId.trim()
            if (id.isBlank()) return@withContext Result.success(emptyList())
            try {
                val payload = JSONObject()
                    .put("p_user_id", id)
                    .put("p_days", days.coerceIn(1, 365))
                    .toString()
                val request = createBaseRequestBuilder("${SupabaseConfig.restBaseUrl}/rpc/user_view_series")
                    .post(payload.toRequestBody(jsonMediaType))
                    .build()
                var response = httpClient.newCall(request).execute()
                var body = response.body?.string().orEmpty()
                if (response.code == 401) {
                    refreshAccessTokenLocked()
                    val retry = createBaseRequestBuilder(request.url.toString())
                        .post(payload.toRequestBody(jsonMediaType)).build()
                    response = httpClient.newCall(retry).execute()
                    body = response.body?.string().orEmpty()
                }
                if (!response.isSuccessful) return@withContext Result.failure(Exception("View history failed (${response.code})"))
                val array = JSONArray(body.ifBlank { "[]" })
                val rows = mutableListOf<ViewDay>()
                for (i in 0 until array.length()) {
                    rows.add(parseViewDay(array.getJSONObject(i)))
                }
                Result.success(rows)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun updateSettings(settings: SiteSettingsRecord): Result<SiteSettingsRecord> = withContext(Dispatchers.IO) {
        try {
            val url = "${SupabaseConfig.restBaseUrl}/settings"
            val payload = settings.toJson().toString()
            val request = createBaseRequestBuilder(url)
                .addHeader("Prefer", "return=representation")
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            val response = httpClient.newCall(request).execute()
            Result.success(settings)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
