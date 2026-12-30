package com.ningshingche.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.ningshingche.app.ui.editorial.SiteContact
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.theme.LocalAppFont
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.theme.textSize

/**
 * The public privacy policy. Displayed exactly as published; the canonical
 * address is the owner's, so this screen does not follow the GitHub Pages
 * mirror the footer still uses.
 */
const val PRIVACY_POLICY_URL = "https://ningshingche.com/privacy-policy"

/**
 * The last step of the first-install flow: explicit policy consent.
 *
 * Nothing here is pre-checked and there is no skip: the reader must tick
 * all four boxes — Terms of Service, Privacy Policy, Community Guidelines
 * and the Account Deletion Policy — before the start button enables. Each
 * policy name is a real link to the published page, so consent is informed,
 * not a dark pattern. The prohibitions are stated plainly first, because
 * consent to rules nobody showed the reader would be worthless (and the
 * store reviews this app as user-generated content).
 *
 * Acceptance itself is recorded by the caller (see
 * `SettingsViewModel.acceptOnboardingPolicies`): locally per account and,
 * when signed in, on the server.
 */
@Composable
fun ConsentPoliciesScreen(
    onAcceptAll: () -> Unit
) {
    val uriHandler = LocalUriHandler.current

    var termsChecked by rememberSaveable { mutableStateOf(false) }
    var privacyChecked by rememberSaveable { mutableStateOf(false) }
    var guidelinesChecked by rememberSaveable { mutableStateOf(false) }
    var deletionChecked by rememberSaveable { mutableStateOf(false) }
    val allChecked = termsChecked && privacyChecked && guidelinesChecked && deletionChecked

    val prohibited = listOf(
        t("নগ্ন বা অশ্লীল ছবি ও কনটেন্ট আপলোড করা"),
        t("ভুল তথ্য বা গুজব ছড়ানো"),
        t("অশালীন ভাষা, গালিগালাজ ও কুরুচিপূর্ণ মন্তব্য"),
        t("কাউকে হয়রানি, অপমান বা হেয় করা"),
        t("স্প্যাম ও অযাচিত বিজ্ঞাপন পোস্ট করা")
    )

    // label, link label, url — the community guidelines currently live in
    // the terms document, so the two links share the page by design.
    data class ConsentItem(
        val label: String,
        val linkLabel: String,
        val url: String,
        val checked: Boolean,
        val onCheckedChange: (Boolean) -> Unit
    )

    val items = listOf(
        ConsentItem(
            label = t("আমি Terms of Service মেনে চলতে সম্মত আছি"),
            linkLabel = t("Terms of Service"),
            url = SiteContact.TERMS_URL,
            checked = termsChecked,
            onCheckedChange = { termsChecked = it }
        ),
        ConsentItem(
            label = t("আমি Privacy Policy পড়েছি ও সম্মত আছি"),
            linkLabel = t("Privacy Policy"),
            url = PRIVACY_POLICY_URL,
            checked = privacyChecked,
            onCheckedChange = { privacyChecked = it }
        ),
        ConsentItem(
            label = t("আমি Community Guidelines মেনে চলব"),
            linkLabel = t("Community Guidelines"),
            url = SiteContact.TERMS_URL,
            checked = guidelinesChecked,
            onCheckedChange = { guidelinesChecked = it }
        ),
        ConsentItem(
            label = t("আমি Account Deletion Policy বুঝেছি — চাইলে অ্যাকাউন্ট যেকোনো সময় মুছে ফেলা যাবে"),
            linkLabel = t("Account Deletion Policy"),
            url = SiteContact.ACCOUNT_DELETION_URL,
            checked = deletionChecked,
            onCheckedChange = { deletionChecked = it }
        )
    )

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("consent_policies_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp)
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = t("শর্তাবলি ও নীতিমালা"),
                fontFamily = LocalAppFont.current,
                fontWeight = FontWeight.Bold,
                fontSize = textSize(24),
                lineHeight = leading(24),
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = t("অ্যাপটি ব্যবহার করতে হলে নিচের নীতিগুলো পড়ে সম্মত হতে হবে।"),
                fontFamily = LocalAppFont.current,
                fontSize = textSize(14),
                lineHeight = leading(21),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            Spacer(Modifier.height(22.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = t("যা সম্পূর্ণ নিষিদ্ধ"),
                        fontFamily = LocalAppFont.current,
                        fontWeight = FontWeight.Bold,
                        fontSize = textSize(15),
                        lineHeight = leading(15),
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    prohibited.forEach { rule ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Block,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = rule,
                                fontFamily = LocalAppFont.current,
                                fontSize = textSize(13),
                                lineHeight = leading(18),
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = item.checked,
                                role = Role.Checkbox,
                                onValueChange = item.onCheckedChange
                            )
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Checkbox(
                            checked = item.checked,
                            onCheckedChange = null
                        )
                        Text(
                            text = item.label,
                            fontFamily = LocalAppFont.current,
                            fontSize = textSize(13.5),
                            lineHeight = leading(19),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { runCatching { uriHandler.openUri(item.url) } }) {
                            Text(
                                text = item.linkLabel,
                                fontFamily = LocalAppFont.current,
                                fontSize = textSize(12.5),
                                lineHeight = leading(12.5),
                                color = MaterialTheme.colorScheme.primary,
                                textDecoration = TextDecoration.Underline
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onAcceptAll,
                enabled = allChecked,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("consent_accept_button")
            ) {
                Text(
                    text = t("সম্মত হয়ে শুরু করুন"),
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.Bold,
                    fontSize = textSize(15),
                    lineHeight = leading(15)
                )
            }
            if (!allChecked) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = t("চালিয়ে যেতে সবগুলো নীতিতে সম্মত হতে হবে।"),
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(12),
                    lineHeight = leading(12),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
