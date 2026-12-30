package com.ningshingche.app.ui.components

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.ningshingche.app.notifications.AppNotificationManager
import com.ningshingche.app.ui.i18n.tNow
import com.ningshingche.app.ui.theme.LocalAppFont
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** Which door a gate modal is asking the reader to walk through. */
enum class GateKind {
    /** Not signed in: comment, reply, react or follow asks for an account. */
    GUEST,

    /** Signed in but this device's notifications are off. */
    NOTIFICATIONS
}

/**
 * The one modal every "you cannot do that yet" moment raises: a guest who
 * reaches for a database deed (follow, comment, reply, reaction) is asked
 * to sign in, and a signed-in reader whose device notifications are off is
 * asked to switch them on — from the device itself. Callers only say which
 * gate; the host in the navigation root owns the wording and the buttons,
 * so every surface asks the same way.
 */
object GatePrompts {
    private val _events = MutableSharedFlow<GateKind>(extraBufferCapacity = 4)
    val events = _events.asSharedFlow()

    /** A guest tried to do something that needs an account. */
    fun guest() {
        _events.tryEmit(GateKind.GUEST)
    }

    /** This device's notifications are off; the reader should hear about
     *  their own published work, replies and new arrivals. */
    fun notifications() {
        _events.tryEmit(GateKind.NOTIFICATIONS)
    }
}

/**
 * Shows the gate modal whenever [GatePrompts] raises one. The guest door's
 * button goes to sign-in; the notifications door's button opens this app's
 * own notification settings, where the switch actually lives.
 */
@Composable
fun GatePromptHost(onLoginClick: () -> Unit) {
    val context = LocalContext.current
    var kind by remember { mutableStateOf<GateKind?>(null) }

    LaunchedEffect(Unit) {
        GatePrompts.events.collect { gate ->
            // A notifications nudge that someone has since switched on has
            // nothing left to ask.
            val stale = gate == GateKind.NOTIFICATIONS &&
                AppNotificationManager(context).areNotificationsEnabled()
            if (!stale) kind = gate
        }
    }

    val gate = kind ?: return
    val dismiss = { kind = null }
    when (gate) {
        GateKind.GUEST -> AlertDialog(
            onDismissRequest = dismiss,
            icon = { Icon(Icons.Default.Person, contentDescription = null) },
            title = {
                Text(
                    text = tNow("সাইন ইন করুন"),
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = tNow("মন্তব্য করতে, আলোচনায় অংশ নিতে, প্রতিক্রিয়া দিতে বা অনুসরণ করতে অ্যাকাউন্ট লাগবে। সাইন ইন করলে বিজ্ঞপ্তিও পাবেন — আপনার লেখা প্রকাশিত হলে খবরটি সরাসরি পৌঁছে যাবে।"),
                    fontFamily = LocalAppFont.current
                )
            },
            confirmButton = {
                Button(onClick = {
                    dismiss()
                    onLoginClick()
                }) {
                    Text(text = tNow("সাইন ইন"), fontFamily = LocalAppFont.current, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = dismiss) {
                    Text(text = tNow("পরে"), fontFamily = LocalAppFont.current)
                }
            }
        )

        GateKind.NOTIFICATIONS -> AlertDialog(
            onDismissRequest = dismiss,
            icon = { Icon(Icons.Default.NotificationsActive, contentDescription = null) },
            title = {
                Text(
                    text = tNow("বিজ্ঞপ্তি চালু করুন"),
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = tNow("এই ডিভাইসে বিজ্ঞপ্তি বন্ধ থাকায় আপনার লেখা প্রকাশিত হলে, উত্তরে জবাব এলে বা নতুন কিছু প্রকাশিত হলে খবর পাবেন না। এখনই চালু করুন।"),
                    fontFamily = LocalAppFont.current
                )
            },
            confirmButton = {
                Button(onClick = {
                    dismiss()
                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(intent) }.onFailure {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                    .setData(Uri.parse("package:${context.packageName}"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                }) {
                    Text(text = tNow("বিজ্ঞপ্তি চালু করুন"), fontFamily = LocalAppFont.current, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = dismiss) {
                    Text(text = tNow("পরে"), fontFamily = LocalAppFont.current)
                }
            }
        )
    }
}
