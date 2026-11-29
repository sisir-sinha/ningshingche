package com.ningshingche.app.data.preferences

import java.security.MessageDigest

/** Key for a device-local account record; never store a raw account ID in settings. */
internal fun localTermsAccountKey(accountId: String): String {
    require(accountId.isNotBlank())
    val digest = MessageDigest.getInstance("SHA-256")
        .digest(accountId.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it.toInt() and 0xff) }
    return "terms_account_$digest"
}

internal fun localTermsVersionAccepted(storedVersion: String?, currentVersion: String): Boolean =
    currentVersion.isNotBlank() && storedVersion == currentVersion
