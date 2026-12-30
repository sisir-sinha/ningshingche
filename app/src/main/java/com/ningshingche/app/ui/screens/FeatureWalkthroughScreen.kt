package com.ningshingche.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.theme.BrandGold
import com.ningshingche.app.ui.theme.BrandGoldLight
import com.ningshingche.app.ui.theme.BrandIndigo
import com.ningshingche.app.ui.theme.BrandIndigoLight
import com.ningshingche.app.ui.theme.LocalAppFont
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.theme.textSize
import kotlinx.coroutines.launch
import kotlin.math.abs

private data class WalkthroughPage(
    val icon: ImageVector,
    val gradient: List<Color>,
    val title: String,
    val body: String,
    val chips: List<String>,
    val iconDescription: String
)

/**
 * The feature tour asked about on a first install, after the language step:
 * what this app actually is — literature, music, community, culture —
 * before any account question. A swipeable pager of four illustrated cards;
 * every control the reader needs (skip, next, back) is a real button, and
 * skipping lands on exactly the same next step as finishing.
 */
@Composable
fun FeatureWalkthroughScreen(
    onFinishedWalkthrough: () -> Unit
) {
    val pages = remember {
        listOf(
            WalkthroughPage(
                icon = Icons.Default.MenuBook,
                gradient = listOf(BrandIndigo, BrandIndigoLight),
                title = t("সাহিত্যের ভান্ডার"),
                body = t("প্রবন্ধ, গল্প, কবিতা আর বই — বিষ্ণুপ্রিয়া মণিপুরি সাহিত্যের বিশাল সংগ্রহ পড়ুন, বুকমার্ক করুন, শুনুনও।"),
                chips = listOf(t("প্রবন্ধ"), t("বই"), t("লেখক পরিচিতি")),
                iconDescription = t("সাহিত্য")
            ),
            WalkthroughPage(
                icon = Icons.Default.MusicNote,
                gradient = listOf(BrandGold, BrandGoldLight),
                title = t("সঙ্গীতের জগৎ"),
                body = t("গান শুনুন, প্লেলিস্ট বানান, লিরিক্স দেখুন — আর পছন্দের গান অফলাইনে সংরক্ষণ করুন।"),
                chips = listOf(t("গান"), t("প্লেলিস্ট"), t("লিরিক্স")),
                iconDescription = t("সঙ্গীত")
            ),
            WalkthroughPage(
                icon = Icons.Default.Forum,
                gradient = listOf(BrandIndigoLight, BrandIndigo),
                title = t("সম্প্রদায়ের আড্ডা"),
                body = t("ফোরামে আলোচনা করুন, লেখকদের অনুসরণ করুন, নিজের লেখা প্রকাশ করুন।"),
                chips = listOf(t("ফোরাম"), t("আলোচনা"), t("অবদানকারী")),
                iconDescription = t("সম্প্রদায়")
            ),
            WalkthroughPage(
                icon = Icons.Default.AccountBalance,
                gradient = listOf(BrandGoldLight, BrandGold),
                title = t("সংস্কৃতি ও ঐতিহ্য"),
                body = t("আমাদের ভাষা, ইতিহাস আর ঐতিহ্যের আর্কাইভ — প্রজন্ম থেকে প্রজন্মে ছড়িয়ে দিন।"),
                chips = listOf(t("আর্কাইভ"), t("ঐতিহ্য"), t("ইতিহাস")),
                iconDescription = t("সংস্কৃতি")
            )
        )
    }

    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val currentPage = pagerState.currentPage
    val isLastPage = currentPage == pages.lastIndex

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("feature_walkthrough_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(
                    onClick = onFinishedWalkthrough,
                    modifier = Modifier.testTag("walkthrough_skip_button")
                ) {
                    Text(
                        text = t("এড়িয়ে যান"),
                        fontFamily = LocalAppFont.current,
                        fontSize = textSize(14),
                        lineHeight = leading(14)
                    )
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { page ->
                val item = pages[page]
                val pageOffset = abs((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha((1f - pageOffset * 0.45f).coerceIn(0.35f, 1f))
                        .graphicsLayer {
                            scaleX = 1f - pageOffset * 0.06f
                            scaleY = 1f - pageOffset * 0.06f
                        }
                        .padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(232.dp)
                            .clip(RoundedCornerShape(36.dp))
                            .background(Brush.linearGradient(item.gradient)),
                        contentAlignment = Alignment.Center
                    ) {
                        // Decorative glass circles floating over the gradient.
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset(x = 22.dp, y = 26.dp)
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .offset(x = (-26).dp, y = (-30).dp)
                                .size(74.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.12f))
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = (-34).dp, y = 20.dp)
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.28f))
                        )
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.iconDescription,
                            tint = Color.White,
                            modifier = Modifier.size(104.dp)
                        )
                    }

                    Spacer(Modifier.height(30.dp))
                    Text(
                        text = item.title,
                        fontFamily = LocalAppFont.current,
                        fontWeight = FontWeight.Bold,
                        fontSize = textSize(26),
                        lineHeight = leading(26),
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = item.body,
                        fontFamily = LocalAppFont.current,
                        fontSize = textSize(15),
                        lineHeight = leading(23),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item.chips.forEach { chip ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .border(
                                        width = 1.dp,
                                        color = MaterialTheme.colorScheme.outline,
                                        shape = RoundedCornerShape(99.dp)
                                    )
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = chip,
                                    fontFamily = LocalAppFont.current,
                                    fontSize = textSize(12),
                                    lineHeight = leading(12),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Segmented progress: filled up to the page in hand.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                repeat(pages.size) { index ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(
                                if (index <= currentPage) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (currentPage > 0) {
                    TextButton(
                        onClick = {
                            scope.launch { pagerState.animateScrollToPage(currentPage - 1) }
                        },
                        modifier = Modifier.testTag("walkthrough_back_button")
                    ) {
                        Text(
                            text = t("পেছনে"),
                            fontFamily = LocalAppFont.current,
                            fontSize = textSize(14),
                            lineHeight = leading(14)
                        )
                    }
                } else {
                    Spacer(Modifier.width(64.dp))
                }
                Button(
                    onClick = {
                        if (isLastPage) {
                            onFinishedWalkthrough()
                        } else {
                            scope.launch { pagerState.animateScrollToPage(currentPage + 1) }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("walkthrough_next_button")
                ) {
                    Text(
                        text = if (isLastPage) t("শুরু করুন") else t("পরবর্তী"),
                        fontFamily = LocalAppFont.current,
                        fontWeight = FontWeight.Bold,
                        fontSize = textSize(15),
                        lineHeight = leading(15)
                    )
                }
            }
        }
    }
}
