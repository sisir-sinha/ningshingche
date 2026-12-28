package com.ningshingche.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.ningshingche.app.data.model.ContentLanguage
import com.ningshingche.app.ui.viewmodel.SettingsViewModel
import com.ningshingche.app.ui.i18n.tNow

/** Steps in [FirstRunFlow]: language, feature tour, sign-in, notifications, consent. */
const val FIRST_RUN_STEPS = 5

/**
 * The first-install experience, as one flow with five steps.
 *
 * The questions a new reader has to answer — which language to read in,
 * what this app is, whether to sign in, whether to allow notifications, and
 * finally the policies they are entering under — are steps here: one screen
 * at a time, a single Next at the bottom of each step that has one, and the
 * last step is the consent screen, which cannot be skipped: every policy
 * box must be ticked before the start button enables (see
 * [ConsentPoliciesScreen]). Accepting there records the consent (locally
 * per account and, when signed in, on the server) and completes onboarding.
 *
 * A row of segments at the top says how many steps are left, and the steps
 * keep their own layouts and wording (see [LanguageSetupScreen],
 * [FeatureWalkthroughScreen], [WelcomeLoginScreen],
 * [WelcomeNotificationsScreen] and [ConsentPoliciesScreen]).
 *
 * The reader is never stuck before the last step — every earlier step can
 * be skipped — and every choice stays editable in Settings afterwards:
 * language, notifications, and a replay of both this flow and the music
 * player tutorial live there.
 */
@Composable
fun FirstRunFlow(
    selected: ContentLanguage,
    onSelectLanguage: (ContentLanguage) -> Unit,
    viewModel: SettingsViewModel,
    onFinished: () -> Unit,
    onOpenLogin: () -> Unit = {}
) {
    // Survives the rotation that the Google sign-in dialog can cause, so the
    // reader does not land back on step one.
    var step by rememberSaveable { mutableStateOf(0) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("first_run_flow")
    ) {
        when (step) {
            0 -> LanguageSetupScreen(
                selected = selected,
                onSelect = onSelectLanguage,
                onContinue = { step = 1 },
                continueLabel = tNow("পরবর্তী")
            )

            1 -> FeatureWalkthroughScreen(
                onFinishedWalkthrough = { step = 2 }
            )

            2 -> WelcomeLoginScreen(
                viewModel = viewModel,
                onSignedIn = { step = 3 },
                onOpenLogin = onOpenLogin,
                onSkip = { step = 3 },
                skipLabel = tNow("সাইন-ইন ছাড়া পরবর্তী")
            )

            3 -> WelcomeNotificationsScreen(
                viewModel = viewModel,
                // Consent is the final step now: finishing here only advances
                // to it; completing onboarding is the consent screen's job.
                onFinished = { step = 4 },
                finishLabel = tNow("পরবর্তী"),
                completeOnFinish = false
            )

            else -> ConsentPoliciesScreen(
                onAcceptAll = {
                    viewModel.acceptOnboardingPolicies {
                        viewModel.completeOnboarding(onFinished)
                    }
                }
            )
        }

        FirstRunStepDots(
            current = step,
            total = FIRST_RUN_STEPS,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .systemBarsPadding()
                .padding(top = 18.dp)
        )
    }
}

/** The step segments: filled up to the current step, wider for the step in hand. */
@Composable
private fun FirstRunStepDots(current: Int, total: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(total) { index ->
            val active = index <= current
            Box(
                modifier = Modifier
                    .size(width = if (index == current) 22.dp else 8.dp, height = 8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        if (active) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant
                    )
            )
        }
    }
}
