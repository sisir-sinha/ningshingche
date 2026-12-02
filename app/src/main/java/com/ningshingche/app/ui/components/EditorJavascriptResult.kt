package com.ningshingche.app.ui.components

/** WebView evaluateJavascript returns JSON, not a raw JavaScript string. */
internal fun unescapeJsString(raw: String): String? = try {
    org.json.JSONTokener(raw).nextValue() as? String
} catch (_: org.json.JSONException) {
    null
}
