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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.ningshingche.app.ui.theme.Kalpurush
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
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            if (html.isNotBlank()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // The pushed page itself: it sizes to its content up to
                    // the cap, then scrolls inside the modal.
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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(
                                text = t("বন্ধ করুন"),
                                fontFamily = Kalpurush,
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
                        }
                    } else if (announcement.imageUrl.isNotBlank()) {
                        EditorialImage(
                            url = announcement.imageUrl,
                            contentDescription = announcement.title,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp),
                            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(96.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(BrandGold, BrandGoldLight)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = emoji,
                                fontSize = textSize(38),
                                lineHeight = leading(38)
                            )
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
                        Text(
                            text = kindLabel,
                            fontFamily = Kalpurush,
                            fontWeight = FontWeight.Bold,
                            fontSize = textSize(11.5),
                            lineHeight = leading(11.5),
                            color = BrandGold
                        )
                        Text(
                            text = announcement.title,
                            fontFamily = Kalpurush,
                            fontWeight = FontWeight.Bold,
                            fontSize = textSize(19),
                            lineHeight = leading(26),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        if (announcement.body.isNotBlank()) {
                            Text(
                                text = announcement.body,
                                fontFamily = Kalpurush,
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
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(
                                text = t("বন্ধ করুন"),
                                fontFamily = Kalpurush,
                                fontSize = textSize(14),
                                lineHeight = leading(14)
                            )
                        }
                        if (announcement.actionLabel.isNotBlank() &&
                            announcement.actionUrl.isNotBlank()
                        ) {
                            Button(
                                onClick = { onAction(announcement.actionUrl) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BrandGold,
                                    contentColor = Color.White
                                )
                            ) {
                                Text(
                                    text = announcement.actionLabel,
                                    fontFamily = Kalpurush,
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
