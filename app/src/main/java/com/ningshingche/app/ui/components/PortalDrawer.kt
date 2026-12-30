package com.ningshingche.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ningshingche.app.data.model.AppThemeMode
import com.ningshingche.app.ui.navigation.ExploreTab
import com.ningshingche.app.ui.navigation.Screen
import com.ningshingche.app.ui.theme.textSize
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.theme.LocalAppFont
import com.ningshingche.app.ui.theme.BrandGold
import com.ningshingche.app.ui.theme.BrandGoldLight
import com.ningshingche.app.ui.editorial.LocalEditorialTokens
import com.ningshingche.app.ui.editorial.toBengaliNumeral
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.i18n.tNow

/**
 * Navigation drawer for the portal.
 *
 * Flat by design — no collapsible groups. Items are grouped only by thin
 * dividers:
 *
 * 1. Home, Featured, Explore, PDF archive, Search, Saved
 * 2. Annual issues, Categories  (both open Explore on the matching tab)
 * 3. About, Authors, Social activities
 * 4. Settings, Share the app
 *
 * The header carries the brand and a theme button that cycles
 * System → Light → Dark. The default mode is *System*, which is why the
 * button exposes all three states instead of a plain light/dark switch.
 */

/**
 * The sheet's width.
 *
 * Exposed because the navigation host draws an empty placeholder of the same size
 * while the splash is on screen: Material3 measures this sheet to learn where
 * "closed" sits, and a placeholder of a different width would move that anchor.
 */
val PortalDrawerWidth = 304.dp

@Composable
fun PortalDrawerContent(
    currentRoute: String,
    isDark: Boolean,
    themeMode: AppThemeMode,
    onNavigate: (String) -> Unit,
    onExploreTab: (ExploreTab) -> Unit,
    onCycleTheme: () -> Unit,
    onCloseDrawer: () -> Unit,
    isSignedIn: Boolean = false,
    dashboardUnreadCount: Int = 0,
    /** How many articles this reader has saved — painted on the Saved row. */
    savedCount: Int = 0
) {
    val exploreRoute = Screen.Explore.route
    val onExploreRoute = currentRoute.startsWith(exploreRoute)

    // The games row wears the animated gamepad: one welcoming pulse each
    // time the drawer is composed, on top of the spring the row itself
    // plays while pressed. Both are finite — nothing loops in the drawer.
    val gameIconPulse = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        gameIconPulse.animateTo(1.3f, tween(durationMillis = 150, delayMillis = 80))
        gameIconPulse.animateTo(1f, tween(durationMillis = 280))
    }

    ModalDrawerSheet(
        drawerContainerColor = MaterialTheme.colorScheme.surface,
        drawerContentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .fillMaxHeight()
            .width(PortalDrawerWidth)
            .testTag("portal_drawer")
    ) {
        DrawerHeader(
            isDark = isDark,
            themeMode = themeMode,
            onCycleTheme = onCycleTheme,
            showDashboard = isSignedIn,
            dashboardSelected = currentRoute == Screen.UserDashboard.route,
            dashboardUnreadCount = dashboardUnreadCount,
            onOpenDashboard = { onCloseDrawer(); onNavigate(Screen.UserDashboard.route) }
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp)
        ) {
            DrawerRow("ঘর", Icons.Default.Home, currentRoute == Screen.Home.route) {
                onCloseDrawer(); onNavigate(Screen.Home.route)
            }
            DrawerRow(tNow("ফিচার্ড"), Icons.Default.Star, currentRoute == Screen.Featured.route) {
                onCloseDrawer(); onNavigate(Screen.Featured.route)
            }
            DrawerRow(tNow("অন্বেষণ"), Icons.Default.Explore, onExploreRoute) {
                onCloseDrawer(); onNavigate(exploreRoute)
            }
            DrawerRow(tNow("PDF আর্কাইভ"), Icons.Default.PictureAsPdf, currentRoute == Screen.PdfArchive.route) {
                onCloseDrawer(); onNavigate(Screen.PdfArchive.route)
            }
            DrawerRow(tNow("সঙ্গীত"), Icons.Default.LibraryMusic, currentRoute == Screen.Music.route) {
                onCloseDrawer(); onNavigate(Screen.Music.route)
            }
            DrawerRow(tNow("ভিডিও"), Icons.Default.Videocam, currentRoute == Screen.Videos.route) {
                onCloseDrawer(); onNavigate(Screen.Videos.route)
            }
            DrawerRow(tNow("অনুসন্ধান"), Icons.Default.Search, currentRoute == Screen.Search.route) {
                onCloseDrawer(); onNavigate(Screen.Search.route)
            }
            // The Saved row carries how many saves the reader holds, so the
            // count is visible before the page is even opened.
            DrawerRow(
                if (savedCount > 0) {
                    tNow("সংরক্ষিত ({1})", toBengaliNumeral(savedCount))
                } else {
                    tNow("সংরক্ষিত")
                },
                Icons.Default.Bookmark,
                currentRoute == Screen.Bookmarks.route
            ) {
                onCloseDrawer(); onNavigate(Screen.Bookmarks.route)
            }

            DrawerDivider()

            DrawerRow(tNow("বার্ষিক সংখ্যা"), Icons.Default.CalendarMonth, false) {
                onCloseDrawer(); onExploreTab(ExploreTab.Issues)
            }
            DrawerRow(tNow("বিভাগসমূহ"), Icons.Default.ViewModule, false) {
                onCloseDrawer(); onExploreTab(ExploreTab.Categories)
            }

            DrawerDivider()

            DrawerRow(tNow("আমার সম্পর্কে"), Icons.Default.Info, currentRoute == Screen.About.route) {
                onCloseDrawer(); onNavigate(Screen.About.route)
            }
            DrawerRow(tNow("লেখক"), Icons.Default.People, currentRoute == Screen.AuthorsDirectory.route) {
                onCloseDrawer(); onNavigate(Screen.AuthorsDirectory.route)
            }
            // Registered readers only, as the owner asked. The row stays visible
            // to everyone so the page can be found; the page itself explains and
            // offers the sign-in when there is no session, and the database
            // refuses the read besides.
            DrawerRow(
                tNow("সেরা অবদানকারী"),
                Icons.Default.EmojiEvents,
                currentRoute == Screen.Contributors.route,
                // The trophy stays gold in both themes, selected or not.
                iconTint = if (isDark) BrandGoldLight else BrandGold
            ) {
                onCloseDrawer(); onNavigate(Screen.Contributors.route)
            }
            DrawerRow(tNow("ফোরাম"), Icons.Default.Forum, currentRoute == Screen.Forum.route) {
                onCloseDrawer(); onNavigate(Screen.Forum.route)
            }
            DrawerRow(
                tNow("খেলা"),
                Icons.Default.SportsEsports,
                currentRoute.startsWith(Screen.Games.route),
                iconScale = gameIconPulse.value,
                animateIconOnPress = true
            ) {
                onCloseDrawer(); onNavigate(Screen.Games.route)
            }

            DrawerDivider()

            DrawerRow(tNow("সেটিংস"), Icons.Default.Settings, currentRoute == Screen.Settings.route) {
                onCloseDrawer(); onNavigate(Screen.Settings.route)
            }

            Spacer(Modifier.navigationBarsPadding().height(8.dp))
        }
    }
}

@Composable
private fun DrawerHeader(
    isDark: Boolean,
    themeMode: AppThemeMode,
    onCycleTheme: () -> Unit,
    showDashboard: Boolean = false,
    dashboardSelected: Boolean = false,
    dashboardUnreadCount: Int = 0,
    onOpenDashboard: () -> Unit = {}
) {
    // The drawer is the app's own face, so its header is the palette's: the accent on
    // paper, the deep paper behind a rail at night.
    val tokens = LocalEditorialTokens.current
    val headerColor by animateColorAsState(
        targetValue = if (isDark) tokens.paper else tokens.accent,
        animationSpec = tween(320),
        label = "drawer_header"
    )
    val (themeIcon, themeLabel) = when (themeMode) {
        AppThemeMode.SYSTEM -> Icons.Default.BrightnessAuto to t("থিম: সিস্টেম (স্বয়ংক্রিয়)")
        AppThemeMode.LIGHT -> Icons.Default.LightMode to t("থিম: লাইট")
        AppThemeMode.DARK -> Icons.Default.DarkMode to t("থিম: ডার্ক")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(headerColor)
            .statusBarsPadding()
            .padding(start = 18.dp, end = 8.dp, top = 18.dp, bottom = 18.dp)
            .testTag("drawer_header"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NingshingCheBrandLogo(size = 44.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = t("নিংশিং চে"),
                fontFamily = LocalAppFont.current,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                fontSize = textSize(20),
                lineHeight = textSize(24),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = t("বিষ্ণুপ্রিয়া মণিপুরি তথ্যকোষ"),
                fontFamily = LocalAppFont.current,
                color = tokens.second,
                fontSize = textSize(12),
                lineHeight = textSize(16),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        // Signed-in readers get a shortcut to their dashboard, left of the theme button.
        if (showDashboard) {
            Surface(
                shape = CircleShape,
                color = if (dashboardSelected) tokens.second.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.14f)
            ) {
                Box {
                    IconButton(
                        onClick = onOpenDashboard,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("drawer_dashboard_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Dashboard,
                            contentDescription = t("ড্যাশবোর্ড"),
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    if (dashboardUnreadCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 6.dp, end = 6.dp)
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(tokens.second)
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
        }
        Surface(
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.14f)
        ) {
            IconButton(
                onClick = onCycleTheme,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("drawer_theme_toggle")
            ) {
                Icon(
                    imageVector = themeIcon,
                    contentDescription = themeLabel,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun DrawerDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant
    )
}

@Composable
private fun DrawerRow(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    /** Overrides the row tint for this icon alone (the trophy is gold). */
    iconTint: Color? = null,
    /** Caller-driven icon scale (the games row's welcoming pulse). */
    iconScale: Float = 1f,
    /** Spring the icon up for as long as the row is pressed (games row). */
    animateIconOnPress: Boolean = false,
    onClick: () -> Unit
) {
    val background = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent
    val tint = iconTint ?: if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    val textColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (animateIconOnPress && pressed) 1.35f else 1f,
        animationSpec = spring(dampingRatio = 0.4f, stiffness = 320f),
        label = "drawerIconPress"
    )
    val indication = LocalIndication.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .clickable(interactionSource = interactionSource, indication = indication, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp)
            .testTag("drawer_$label"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp).scale(iconScale * pressScale)
            )
        }
        Text(
            text = label,
            fontFamily = LocalAppFont.current,
            fontSize = textSize(16),
            lineHeight = leading(16),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
