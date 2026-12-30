package com.ningshingche.app.ui.components

import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ningshingche.app.data.remote.StartupAnnouncement
import com.ningshingche.app.ui.editorial.EditorialImage
import com.ningshingche.app.ui.editorial.SocialEmbedPlayer
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.theme.BrandGold
import com.ningshingche.app.ui.theme.BrandGoldLight
import com.ningshingche.app.ui.theme.LocalAppFont
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.theme.textSize

/** Relative links/images inside a pushed announcement resolve against the site. */
private const val STARTUP_ANNOUNCEMENT_BASE_URL = "https://ningshingche.com/"

/**
 * The once-a-day greeting/notice modal shown when the app starts
 * ([StartupAnnouncement], migration 055).
 *
 * When the dashboard pushed `html`, it is rendered **exactly as pushed** —
 * same HTML, CSS and JavaScript, in the language it was pushed in — inside
 * a scrollable WebView; the app never translates or restructures it. Only
 * the brackets (a card, a close button) belong to the app. Without `html`,
 * the plain title/body/image dressing is used — an image, or an embedded
 * YouTube/Vimeo video from `video_url` — and its text scrolls when the
 * message is long.
 */
@Composable
fun StartupAnnouncementModal(
    announcement: StartupAnnouncement,
    onAction: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val html = announcement.html

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = html.isNotBlank())
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(if (html.isNotBlank()) 0.94f else 1f)
                .testTag("startup_announcement_modal"),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            if (html.isNotBlank()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // The pushed page itself: it sizes to its content up to
                    // the cap, then scrolls inside the modal.
                    Box(Modifier.fillMaxWidth()) {
                    AndroidView(
                        factory = { context ->
                            WebView(context).apply {
                                webViewClient = WebViewClient()
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.loadWithOverviewMode = true
                                settings.useWideViewPort = true
                                settings.mixedContentMode =
                                    WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                                settings.mediaPlaybackRequiresUserGesture = false
                                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                                loadDataWithBaseURL(
                                    STARTUP_ANNOUNCEMENT_BASE_URL,
                                    html,
                                    "text/html",
                                    "UTF-8",
                                    null
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 520.dp)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .size(34.dp)
                            .background(
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                CircleShape
                            )
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = t("বন্ধ করুন"),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(
                                text = t("বন্ধ করুন"),
                                fontFamily = LocalAppFont.current,
                                fontSize = textSize(14),
                                lineHeight = leading(14)
                            )
                        }
                    }
                }
            } else {
                val (emoji, kindLabel) = when (announcement.kind) {
                    "festival" -> "🎉" to t("উৎসবের শুভেচ্ছা")
                    "notice" -> "📢" to t("বিজ্ঞপ্তি")
                    "greeting" -> "🙏" to t("শুভেচ্ছা")
                    else -> "✨" to t("ঘোষণা")
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    if (announcement.videoUrl.isNotBlank()) {
                        // Embedded iframe video (YouTube/Vimeo page or embed
                        // URL alike), 16:9 like the article embeds.
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .background(Color.Black)
                        ) {
                            SocialEmbedPlayer(
                                url = announcement.videoUrl,
                                autoplay = false,
                                modifier = Modifier.fillMaxSize()
                            )
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                                    .size(34.dp)
                                    .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = t("বন্ধ করুন"),
                                    tint = Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    } else if (announcement.imageUrl.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                        ) {
                            EditorialImage(
                                url = announcement.imageUrl,
                                contentDescription = announcement.title,
                                modifier = Modifier.fillMaxSize(),
                                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                            )
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.Transparent,
                                                Color.Black.copy(alpha = 0.32f)
                                            )
                                        )
                                    )
                            )
                            Box(
                                Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(14.dp)
                                    .background(
                                        Color.Black.copy(alpha = 0.38f),
                                        RoundedCornerShape(50)
                                    )
                                    .padding(horizontal = 11.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = kindLabel,
                                    fontFamily = LocalAppFont.current,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = textSize(11.5),
                                    lineHeight = leading(11.5),
                                    color = Color.White
                                )
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                                    .size(34.dp)
                                    .background(Color.Black.copy(alpha = 0.35f), CircleShape)
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = t("বন্ধ করুন"),
                                    tint = Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(112.dp)
                                .background(
                                    Brush.linearGradient(
                                        listOf(BrandGold, BrandGoldLight)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            // Decorative translucent circles, clipped by the header.
                            Box(
                                Modifier
                                    .align(Alignment.TopStart)
                                    .offset((-30).dp, (-34).dp)
                                    .size(118.dp)
                                    .background(Color.White.copy(alpha = 0.14f), CircleShape)
                            )
                            Box(
                                Modifier
                                    .align(Alignment.BottomEnd)
                                    .offset(26.dp, 34.dp)
                                    .size(126.dp)
                                    .background(Color.White.copy(alpha = 0.10f), CircleShape)
                            )
                            Box(
                                Modifier
                                    .align(Alignment.BottomStart)
                                    .offset(56.dp, 36.dp)
                                    .size(54.dp)
                                    .background(Color.White.copy(alpha = 0.12f), CircleShape)
                            )
                            Box(
                                Modifier
                                    .size(64.dp)
                                    .background(Color.White.copy(alpha = 0.24f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = emoji,
                                    fontSize = textSize(30),
                                    lineHeight = leading(30)
                                )
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                                    .size(34.dp)
                                    .background(Color.White.copy(alpha = 0.28f), CircleShape)
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = t("বন্ধ করুন"),
                                    tint = Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }

                    // Long plain messages scroll instead of overflowing the
                    // modal; the buttons stay pinned below the text.
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            Modifier
                                .background(
                                    BrandGold.copy(alpha = 0.16f),
                                    RoundedCornerShape(50)
                                )
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = kindLabel,
                                fontFamily = LocalAppFont.current,
                                fontWeight = FontWeight.Bold,
                                fontSize = textSize(11.5),
                                lineHeight = leading(11.5),
                                color = BrandGold
                            )
                        }
                        Text(
                            text = announcement.title,
                            fontFamily = LocalAppFont.current,
                            fontWeight = FontWeight.Bold,
                            fontSize = textSize(19),
                            lineHeight = leading(26),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                Modifier
                                    .height(1.dp)
                                    .width(26.dp)
                                    .background(BrandGold.copy(alpha = 0.45f))
                            )
                            Box(
                                Modifier
                                    .size(5.dp)
                                    .background(BrandGold, CircleShape)
                            )
                            Box(
                                Modifier
                                    .height(1.dp)
                                    .width(26.dp)
                                    .background(BrandGold.copy(alpha = 0.45f))
                            )
                        }
                        if (announcement.body.isNotBlank()) {
                            Text(
                                text = announcement.body,
                                fontFamily = LocalAppFont.current,
                                fontSize = textSize(14),
                                lineHeight = leading(21),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (announcement.actionLabel.isNotBlank() &&
                            announcement.actionUrl.isNotBlank()
                        ) {
                            TextButton(onClick = onDismiss) {
                                Text(
                                    text = t("বন্ধ করুন"),
                                    fontFamily = LocalAppFont.current,
                                    fontSize = textSize(14),
                                    lineHeight = leading(14)
                                )
                            }
                            Button(
                                onClick = { onAction(announcement.actionUrl) },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BrandGold,
                                    contentColor = Color.White
                                )
                            ) {
                                Text(
                                    text = announcement.actionLabel,
                                    fontFamily = LocalAppFont.current,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = textSize(14),
                                    lineHeight = leading(14)
                                )
                            }
                        } else {
                            Button(
                                onClick = onDismiss,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BrandGold,
                                    contentColor = Color.White
                                )
                            ) {
                                Text(
                                    text = t("বন্ধ করুন"),
                                    fontFamily = LocalAppFont.current,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = textSize(14),
                                    lineHeight = leading(14)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
