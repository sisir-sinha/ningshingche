package com.ningshingche.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.ningshingche.app.R
import com.ningshingche.app.data.repository.NinghsingCheContentData

/**
 * Artwork for a song that has no thumbnail of its own: the orange note.
 *
 * Loaded **locally** from the bundled asset
 * `app/src/main/assets/music_placeholder.svg` (downloaded from
 * https://upload.satoru.click/files/5b02b1.svg) — no network request, works
 * offline. The vector drawable `ic_music_placeholder` (the same artwork) is
 * the error/fallback painter if the asset somehow cannot be decoded.
 */
const val MUSIC_PLACEHOLDER_URL = "file:///android_asset/music_placeholder.svg"

/** The orange-note placeholder at an exact size, centred by the caller.
 *  Drawn from the bundled vector (the same artwork as the local SVG asset):
 *  Coil's asset pipeline did not honour the intended bounds size, so the
 *  note blew up and cropped inside its tile/cover. */
@Composable
fun MusicPlaceholderArt(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.ic_music_placeholder),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier
    )
}

@Composable
fun PortalAsyncImage(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    errorRes: Int = R.drawable.ic_ningshingche_logo,
    fallbackRes: Int = R.drawable.ic_ningshingche_logo
) {
    val context = LocalContext.current
    val cleaned = remember(url) { normalizePortalImageUrl(url) }
    val request = remember(cleaned, errorRes, fallbackRes) {
        ImageRequest.Builder(context)
            .data(cleaned.ifBlank { NinghsingCheContentData.APP_LOGO_URL })
            .crossfade(true)
            .addHeader("User-Agent", PORTAL_IMAGE_UA)
            .addHeader("Accept", "image/webp,image/png,image/jpeg,image/*,*/*;q=0.8")
            .error(errorRes)
            .fallback(fallbackRes)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier
    )
}

fun normalizePortalImageUrl(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    var url = raw.trim()
        .replace(" ", "%20")
        .replace("hyphenhyphen", "-")
    if (url.startsWith("//")) {
        url = "https:$url"
    } else if (url.startsWith("http://", ignoreCase = true)) {
        url = "https://" + url.substring(7)
    }
    return url
}

internal const val PORTAL_IMAGE_UA =
    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
