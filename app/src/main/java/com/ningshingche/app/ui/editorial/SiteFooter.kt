package com.ningshingche.app.ui.editorial

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ningshingche.app.R
import com.ningshingche.app.data.portal.SiteSettings
import com.ningshingche.app.ui.theme.BrandGoldLight
import com.ningshingche.app.ui.theme.BrandIndigo
import com.ningshingche.app.ui.theme.textSize
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.theme.LocalAppFont
import com.ningshingche.app.ui.theme.PanelDeep
import com.ningshingche.app.ui.theme.PanelInk
import com.ningshingche.app.ui.theme.PanelInkMuted
import com.ningshingche.app.ui.theme.PanelRule
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.i18n.tNow

/**
 * Footer details, mirroring the footer of https://ningshingche.com.
 *
 * The `settings` row in Supabase currently stores empty contact and social columns, so
 * every value here falls back to what the live site publishes. [resolve] prefers the API
 * the moment an editor fills those columns in, without needing a code change.
 */
object SiteContact {
    val TAGLINE: String get() = tNow("বিষ্ণুপ্রিয়া মণিপুরি তথ্যকোষ")
    val ADDRESS: String get() = tNow("তিলকপুর, কমলগঞ্জ, মৌলভীবাজার, সিলেট")
    const val MAPS_URL = "https://maps.app.goo.gl/1SmaUj5kGPYgP7gJA"
    const val PHONE = "+880 9638-781890"
    const val PHONE_URI = "tel:+8809638781890"
    const val EMAIL = "ningshingche@gmail.com"
    const val SUBMIT_URL = "https://ningshingche.com/blog_submission"
    // Real pages, not the homepage. Play requires a privacy policy that loads
    // without the app and states what this app actually does; a bare homepage is a
    // standard rejection. These live in backend/ and are published with the
    // dashboard on GitHub Pages; mirror them to ningshingche.com/privacy and
    // ningshingche.com/terms when the site is edited, and switch the host here.
    const val PRIVACY_URL = "https://sisir-sinha.github.io/ningshingche/privacy.html"
    const val TERMS_URL = "https://sisir-sinha.github.io/ningshingche/terms.html"
    const val ACCOUNT_DELETION_URL = "https://sisir-sinha.github.io/ningshingche/account-deletion.html"
    const val SITEMAP_URL = "https://ningshingche.com/"
    const val FACEBOOK_URL = "https://www.facebook.com/ningshingche/"
    const val WHATSAPP_URL = "https://whatsapp.com/channel/0029Vab82QgKwqSLmgh9Ma2N"
    const val YOUTUBE_URL = "https://www.youtube.com/@ningshingche"
    /**
     * The app's own Play listing. It must stay pointed at this applicationId: the
     * previous value (`com.shakilsoftltd.ningshingche`) belonged to a different
     * package and answered 404, which is both a broken button and a listing that
     * would send readers to someone else's app.
     *
     * Until the listing is live the footer hides the button (see [isPlayListingLive]);
     * publish first, then flip this to true.
     */
    const val PLAY_STORE_URL =
        "https://play.google.com/store/apps/details?id=com.ningshingche.app"
    const val PLAY_LISTING_LIVE = false
    const val DEVELOPER_URL = "https://kehem.com/"
    val DEVELOPER_NAME: String get() = tNow("কেহেম আইটি")

    /** API value first, published site value second. */
    fun resolve(settings: SiteSettings) = Resolved(
        email = settings.contactEmail.ifBlank { EMAIL },
        emailUri = "mailto:${settings.contactEmail.ifBlank { EMAIL }}",
        facebook = settings.facebookUrl.ifBlank { FACEBOOK_URL },
        youtube = settings.youtubeUrl.ifBlank { YOUTUBE_URL },
        instagram = settings.instagramUrl
    )

    data class Resolved(
        val email: String,
        val emailUri: String,
        val facebook: String,
        val youtube: String,
        val instagram: String
    )
}

// The footer is a band rather than a page: it stays dark in both app themes, the
// way the website's does. Its colour is the app's own dark family, not the old
// warm brown — the band keeps the site footer's *shape*, and the reader never
// meets a colour the rest of the app does not speak.
private val FooterBg = PanelDeep
private val FooterText = PanelInk
private val FooterMuted = PanelInkMuted
private val FooterAccent = BrandGoldLight

/**
 * The app footer: brand block, contact details, quick links, social channels, the
 * Play Store download and the development credit.
 *
 * @param onNavigate handles destinations that exist inside the app (About).
 * @param onOpenLink handles everything external — `http`, `tel:` and `mailto:` alike.
 */
@Composable
fun EditorialFooter(
    settings: SiteSettings,
    onNavigate: (String) -> Unit,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val info = SiteContact.resolve(settings)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(FooterBg)
            .padding(horizontal = EditorialSpace.gutter, vertical = 28.dp)
    ) {
        // --- Brand --------------------------------------------------------
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(R.drawable.ic_ningshingche_logo),
                contentDescription = settings.title,
                modifier = Modifier.height(44.dp)
            )
            Spacer(Modifier.width(EditorialSpace.md))
            Column {
                Text(
                    text = settings.title,
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(20),
                    lineHeight = leading(20),
                    fontWeight = FontWeight.Bold,
                    color = FooterText
                )
                Text(
                    text = SiteContact.TAGLINE,
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(13),
                    lineHeight = textSize(18),
                    color = FooterAccent
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        // --- Contact ------------------------------------------------------
        ContactRow(
            text = SiteContact.ADDRESS,
            onClick = { onOpenLink(SiteContact.MAPS_URL) }
        )
        ContactRow(
            text = SiteContact.PHONE,
            onClick = { onOpenLink(SiteContact.PHONE_URI) }
        )
        ContactRow(
            text = info.email,
            onClick = { onOpenLink(info.emailUri) }
        )

        Spacer(Modifier.height(18.dp))
        FooterDivider()

        // --- Quick links --------------------------------------------------
        FooterHeading(t("দ্রুত লিংকসমূহ"))
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                FooterLink(t("আমাদের সম্পর্কে")) { onNavigate("about") }
                FooterLink(t("লেখা জমাদান")) { onOpenLink(SiteContact.SUBMIT_URL) }
                FooterLink(t("গোপনীয়তা নীতি")) { onOpenLink(SiteContact.PRIVACY_URL) }
            }
            Spacer(Modifier.width(EditorialSpace.md))
            Column(modifier = Modifier.weight(1f)) {
                FooterLink(t("শর্তাবলী")) { onOpenLink(SiteContact.TERMS_URL) }
                FooterLink(t("যোগাযোগ করুন")) { onOpenLink(info.emailUri) }
                FooterLink(t("সাইটম্যাপ")) { onOpenLink(SiteContact.SITEMAP_URL) }
            }
        }

        Spacer(Modifier.height(18.dp))
        FooterDivider()

        // --- Social -------------------------------------------------------
        FooterHeading(t("আমাদের অনুসরণ করুন"))
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(EditorialSpace.md)) {
            SocialButton(R.drawable.ic_social_facebook, "Facebook") {
                onOpenLink(info.facebook)
            }
            SocialButton(R.drawable.ic_social_whatsapp, "WhatsApp") {
                onOpenLink(SiteContact.WHATSAPP_URL)
            }
            SocialButton(R.drawable.ic_social_youtube, "YouTube") {
                onOpenLink(info.youtube)
            }
        }

        Spacer(Modifier.height(18.dp))
        FooterDivider()

        // --- Download -----------------------------------------------------
        // Hidden until the Play listing exists: a button that opens a 404 reads as a
        // broken app to a reviewer and as a dead end to a reader.
        if (SiteContact.PLAY_LISTING_LIVE) {
        FooterHeading(t("সর্বশেষ আপডেট পেতে আমাদের অ্যাপটি ডাউনলোড করুন"))
        Spacer(Modifier.height(12.dp))
        Surface(
            onClick = { onOpenLink(SiteContact.PLAY_STORE_URL) },
            shape = RoundedCornerShape(8.dp),
            color = BrandIndigo
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_store_play),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Play Store",
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(14),
                    lineHeight = leading(14),
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
        }

        Spacer(Modifier.height(18.dp))
        FooterDivider()

        // --- Credit -------------------------------------------------------
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = t("© ২০২৬ {1} | সাইট উন্নয়ন", settings.title),
                fontFamily = LocalAppFont.current,
                fontSize = textSize(12),
                lineHeight = leading(12),
                color = FooterMuted,
                textAlign = TextAlign.Center
            )
            Text(
                text = SiteContact.DEVELOPER_NAME,
                fontFamily = LocalAppFont.current,
                fontSize = textSize(12),
                lineHeight = leading(12),
                fontWeight = FontWeight.SemiBold,
                color = FooterAccent,
                modifier = Modifier.clickable { onOpenLink(SiteContact.DEVELOPER_URL) }
            )
        }
    }
}

@Composable
private fun ContactRow(
    text: String,
    onClick: (() -> Unit)?,
    icon: Int? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = FooterAccent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            fontFamily = LocalAppFont.current,
            fontSize = textSize(14),
            lineHeight = leading(14),
            color = FooterMuted
        )
    }
}

@Composable
private fun FooterHeading(text: String) {
    Text(
        text = text,
        fontFamily = LocalAppFont.current,
        fontSize = textSize(15),
        lineHeight = leading(15),
        fontWeight = FontWeight.Bold,
        color = FooterText
    )
}

@Composable
private fun FooterLink(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = FooterAccent,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            fontFamily = LocalAppFont.current,
            fontSize = textSize(14),
            lineHeight = leading(14),
            color = FooterMuted
        )
    }
}

@Composable
private fun SocialButton(icon: Int, label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = BrandIndigo,
        modifier = Modifier.size(44.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Image(
                painter = painterResource(icon),
                contentDescription = label,
                colorFilter = ColorFilter.tint(Color.White),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun FooterDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(PanelRule)
    )
    Spacer(Modifier.height(EditorialSpace.lg))
}
