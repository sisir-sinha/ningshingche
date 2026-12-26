package com.ningshingche.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.ningshingche.app.data.auth.PasswordCredentialStore
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ningshingche.app.ui.components.GoogleSignInButton
import com.ningshingche.app.ui.components.RegisterForm
import com.ningshingche.app.ui.components.RegistrationProfileWarning
import com.ningshingche.app.ui.components.NingshingCheBrandLogo
import com.ningshingche.app.ui.theme.textSize
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.theme.Kalpurush
import com.ningshingche.app.ui.viewmodel.SettingsViewModel
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.i18n.tNow

@Composable
fun WelcomeLoginScreen(
    viewModel: SettingsViewModel,
    onSignedIn: () -> Unit,
    onSkip: () -> Unit = onSignedIn,
    skipLabel: String = tNow("সাইন-ইন ছাড়া এগিয়ে যান")
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { PasswordCredentialStore.bindActivity(context) }
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val inProgress by viewModel.googleAuthInProgress.collectAsStateWithLifecycle()
    val message by viewModel.googleAuthMessage.collectAsStateWithLifecycle()
    val emailInProgress by viewModel.emailAuthInProgress.collectAsStateWithLifecycle()
    val emailMessage by viewModel.emailAuthMessage.collectAsStateWithLifecycle()
    val registrationWarning by viewModel.registrationProfileWarning.collectAsStateWithLifecycle()
    BackHandler(enabled = emailInProgress) { /* Let the auth operation finish. */ }
    val passwordResetActive by viewModel.passwordResetActive.collectAsStateWithLifecycle()

    // false = the Google-or-skip step this screen has always been; true = the
    // registration form. Signing in with an existing email lives on the login
    // screen, reached from Settings, because a new install is far more likely to
    // be a new reader than a returning one.
    var registering by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(currentUser?.id, passwordResetActive, emailInProgress, inProgress, registrationWarning) {
        if (currentUser != null && !passwordResetActive && !emailInProgress && !inProgress && registrationWarning == null) {
            onSignedIn()
        }
    }
    registrationWarning?.let { warning ->
        RegistrationProfileWarning(warning, viewModel::acknowledgeRegistrationProfileWarning)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 32.dp)
            .testTag("welcome_login_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        NingshingCheBrandLogo(size = 88.dp)
        Spacer(Modifier.height(20.dp))
        Text(
            text = t("নিংশিং চে"),
            fontFamily = Kalpurush,
            fontWeight = FontWeight.Bold,
            fontSize = textSize(30),
            lineHeight = leading(30),
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = t("স্বাগতম। অ্যাকাউন্ট খুলুন অথবা Google দিয়ে প্রবেশ করুন।"),
            fontFamily = Kalpurush,
            fontSize = textSize(15),
            lineHeight = leading(15),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp, bottom = 8.dp)
        )
        Text(
            text = t("প্রথমবার খুললে সাইন-ইন প্রয়োজন। তারপর বিজ্ঞপ্তি চালু করতে পারবেন।"),
            fontFamily = Kalpurush,
            fontSize = textSize(13),
            lineHeight = leading(13),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 28.dp)
        )

        if (!message.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Text(
                    text = message.orEmpty(),
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontWeight = FontWeight.Medium
                    ),
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (registering) {
            RegisterForm(
                inProgress = emailInProgress || inProgress,
                message = emailMessage,
                onRegister = { firstName, lastName, email, password, avatarUrl, avatarDeleteUrl, phone, address ->
                    viewModel.signUpWithEmail(
                        firstName = firstName,
                        lastName = lastName,
                        email = email,
                        password = password,
                        avatarUrl = avatarUrl,
                        avatarDeleteUrl = avatarDeleteUrl,
                        phone = phone,
                        address = address
                    )
                },
                onSwitchToSignIn = { registering = false }
            )

            Spacer(Modifier.height(10.dp))

            TextButton(
                onClick = onSkip,
                enabled = !emailInProgress && !inProgress,
                modifier = Modifier.testTag("welcome_login_skip_button")
            ) {
                Text(
                    text = skipLabel,
                    fontFamily = Kalpurush,
                    fontSize = textSize(14),
                    lineHeight = leading(14),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        } else {
            Button(
                onClick = { registering = true },
                enabled = !emailInProgress && !inProgress,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("welcome_register_button")
            ) {
                Text(
                    text = t("নতুন অ্যাকাউন্ট খুলুন"),
                    fontFamily = Kalpurush,
                    fontWeight = FontWeight.Bold,
                    fontSize = textSize(15),
                    lineHeight = leading(15)
                )
            }

            Spacer(Modifier.height(10.dp))

            GoogleSignInButton(
                isLoading = inProgress,
                enabled = !inProgress && !emailInProgress,
                onClick = { viewModel.signInWithGoogle(context) }
            )

            Spacer(Modifier.height(14.dp))

            TextButton(
                onClick = onSkip,
                enabled = !emailInProgress && !inProgress,
                modifier = Modifier.testTag("welcome_login_skip_button")
            ) {
                Text(
                    text = skipLabel,
                    fontFamily = Kalpurush,
                    fontSize = textSize(14),
                    lineHeight = leading(14),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun WelcomeNotificationsScreen(
    viewModel: SettingsViewModel,
    onFinished: () -> Unit,
    finishLabel: String = tNow("বিজ্ঞপ্তি চালু করুন"),
    /**
     * False inside the first-run flow now that consent is the final step:
     * finishing here only advances to it, and the consent screen is what
     * completes onboarding. Standalone callers keep the old behaviour.
     */
    completeOnFinish: Boolean = true
) {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        viewModel.toggleNotificationsEnabled(true)
        if (completeOnFinish) viewModel.completeOnboarding(onFinished) else onFinished()
    }

    fun finishOnboarding(enable: Boolean) {
        viewModel.toggleNotificationsEnabled(enable)
        if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        if (completeOnFinish) viewModel.completeOnboarding(onFinished) else onFinished()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 32.dp)
            .testTag("welcome_notifications_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(88.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(
                    imageVector = Icons.Default.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp)
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = t("বিজ্ঞপ্তি চালু করুন"),
            fontFamily = Kalpurush,
            fontWeight = FontWeight.Bold,
            fontSize = textSize(26),
            lineHeight = leading(26),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Text(
            text = t("নতুন কিছু প্রকাশিত হলে অ্যান্ড্রয়েড নোটিফিকেশনে জানানো হবে।"),
            fontFamily = Kalpurush,
            fontSize = textSize(14),
            lineHeight = leading(14),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp, bottom = 24.dp)
        )

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                NoticeRow(Icons.Default.Article, t("নতুন প্রবন্ধ"))
                NoticeRow(Icons.Default.Videocam, t("নতুন ভিডিও"))
                NoticeRow(Icons.Default.MenuBook, t("নতুন PDF বই"))
                NoticeRow(Icons.Default.SystemUpdate, t("সিস্টেম আপডেট"))
            }
        }

        Spacer(Modifier.height(28.dp))

        Button(
            onClick = { finishOnboarding(enable = true) },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("welcome_enable_notifications_button")
        ) {
            Text(
                text = finishLabel,
                fontFamily = Kalpurush,
                fontWeight = FontWeight.Bold,
                fontSize = textSize(16),
                lineHeight = leading(16)
            )
        }

        Spacer(Modifier.height(10.dp))

        TextButton(
            onClick = { finishOnboarding(enable = false) },
            modifier = Modifier.testTag("welcome_skip_notifications_button")
        ) {
            Text(
                text = t("এখন নয়"),
                fontFamily = Kalpurush,
                fontSize = textSize(14),
                lineHeight = leading(14),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun NoticeRow(icon: ImageVector, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            fontFamily = Kalpurush,
            fontSize = textSize(15),
            lineHeight = leading(15),
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
