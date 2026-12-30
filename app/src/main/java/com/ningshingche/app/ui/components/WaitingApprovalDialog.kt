package com.ningshingche.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.theme.BrandGold
import com.ningshingche.app.ui.theme.BrandGoldLight
import com.ningshingche.app.ui.theme.LocalAppFont
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.theme.textSize

/**
 * The "submitted, waiting for an admin" modal shown after a successful
 * submit on every form whose content needs editorial approval first:
 * song, book, article and forum discussion. [message] is the caller's
 * own already-localized success wording (each form's pending-review
 * sentence); dismissing hands control back so the form can move on —
 * to the reader's dashboard content tab, or back to the forum list.
 */
@Composable
fun WaitingApprovalDialog(
    message: String,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("waiting_approval_modal"),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(96.dp)
                        .background(
                            Brush.linearGradient(listOf(BrandGold, BrandGoldLight))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .align(Alignment.TopStart)
                            .offset((-28).dp, (-32).dp)
                            .size(108.dp)
                            .background(Color.White.copy(alpha = 0.14f), CircleShape)
                    )
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .offset(24.dp, 32.dp)
                            .size(116.dp)
                            .background(Color.White.copy(alpha = 0.10f), CircleShape)
                    )
                    Box(
                        Modifier
                            .size(60.dp)
                            .background(Color.White.copy(alpha = 0.24f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Schedule,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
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
                        text = t("অ্যাডমিন অনুমোদনের অপেক্ষায়"),
                        fontFamily = LocalAppFont.current,
                        fontWeight = FontWeight.Bold,
                        fontSize = textSize(19),
                        lineHeight = leading(26),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = message,
                        fontFamily = LocalAppFont.current,
                        fontSize = textSize(14),
                        lineHeight = leading(21),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BrandGold,
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            text = t("ঠিক আছে"),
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
