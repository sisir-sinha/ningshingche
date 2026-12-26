package com.ningshingche.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.window.Dialog
import com.ningshingche.app.data.remote.StartupAnnouncement
import com.ningshingche.app.ui.editorial.EditorialImage
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.theme.BrandGold
import com.ningshingche.app.ui.theme.BrandGoldLight
import com.ningshingche.app.ui.theme.Kalpurush
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.theme.textSize

/**
 * The once-a-day greeting/notice modal shown when the app starts
 * ([StartupAnnouncement], migration 055). The dashboard supplies the title,
 * body, optional image and optional action button; this component only
 * dresses them — a gold occasion band when there is no image, the image
 * itself when there is one.
 */
@Composable
fun StartupAnnouncementModal(
    announcement: StartupAnnouncement,
    onAction: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val (emoji, kindLabel) = when (announcement.kind) {
        "festival" -> "🎉" to t("উৎসবের শুভেচ্ছা")
        "notice" -> "📢" to t("বিজ্ঞপ্তি")
        "greeting" -> "🙏" to t("শুভেচ্ছা")
        else -> "✨" to t("ঘোষণা")
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("startup_announcement_modal"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (announcement.imageUrl.isNotBlank()) {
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

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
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
