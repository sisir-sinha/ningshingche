package com.ningshingche.app.ui.screens

import android.widget.Toast
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.ningshingche.app.data.preferences.ArticleDraftStore
import com.ningshingche.app.ui.components.HtmlContentEditor
import com.ningshingche.app.ui.components.TermsConsentDialog
import com.ningshingche.app.ui.components.WaitingApprovalDialog
import com.ningshingche.app.ui.theme.LocalAppFont
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.theme.textSize
import com.ningshingche.app.ui.viewmodel.ReaderWorkspaceViewModel
import com.ningshingche.app.ui.viewmodel.TermsAcceptanceState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.ningshingche.app.ui.i18n.tNow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewArticleScreen(
    viewModel: ReaderWorkspaceViewModel,
    onBackClick: () -> Unit,
    onCompleteProfile: () -> Unit,
    /**
     * Where a successful submit goes next: the dashboard's content tab, with
     * the row that was just written waiting there. The screen has nothing to do
     * with the decision — it says "done" and the host routes it.
     */
    onSubmitted: () -> Unit
) {
    val context = LocalContext.current
    val draftStore = remember { ArticleDraftStore(context) }
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    val saving by viewModel.isSaving.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val termsState by viewModel.termsAcceptance.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var showTerms by remember { mutableStateOf(false) }
    var waitingApprovalMessage by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf(draftStore.title()) }
    var content by remember { mutableStateOf(draftStore.content()) }
    var editorHeight by remember { mutableIntStateOf(draftStore.editorHeight()) }
    var thumbnail by remember { mutableStateOf<Uri?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(user?.id) {
        if (user != null) viewModel.refreshTermsAcceptance()
    }

    LaunchedEffect(title, content, editorHeight) {
        delay(350)
        draftStore.save(title, content, editorHeight)
    }

    LaunchedEffect(message) {
        val text = message ?: return@LaunchedEffect
        if (text.isBlank()) return@LaunchedEffect
        if (text.startsWith(tNow("লেখা জমা হয়েছে"))) {
            title = ""
            content = ""
            thumbnail = null
            editorHeight = 280
            draftStore.clear()
            // The waiting-for-approval modal confirms first; dismissing
            // it moves on to the dashboard content tab, where the pending
            // article waits.
            viewModel.clearMessage()
            waitingApprovalMessage = text
            return@LaunchedEffect
        }
        snackbarHostState.showSnackbar(text)
        viewModel.clearMessage()
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        thumbnail = uri
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(tNow("নতুন প্রবন্ধ"), fontFamily = LocalAppFont.current, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tNow("ফিরুন"))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (user?.isProfileComplete != true) {
                Text(tNow("নতুন প্রবন্ধ জমা দিতে আগে প্রোফাইল সম্পূর্ণ করুন।"), fontFamily = LocalAppFont.current)
                Button(onClick = onCompleteProfile) {
                    Text(tNow("প্রোফাইলে যান"), fontFamily = LocalAppFont.current, fontWeight = FontWeight.Bold)
                }
                return@Column
            }

            Text(
                tNow("লেখা সম্পাদকীয় পর্যালোচনার পর প্রকাশিত হবে। শিরোনাম ও মূল লেখা জমা দেওয়া পর্যন্ত সংরক্ষিত থাকবে।"),
                fontFamily = LocalAppFont.current,
                fontSize = textSize(12),
                lineHeight = leading(12),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(tNow("শিরোনাম"), fontFamily = LocalAppFont.current) },
                modifier = Modifier.fillMaxWidth().testTag("article_title")
            )
            Text(tNow("মূল লেখা"), fontFamily = LocalAppFont.current, fontWeight = FontWeight.SemiBold)
            HtmlContentEditor(
                value = content,
                onValueChange = { content = it },
                editorHeight = editorHeight,
                onEditorHeightChange = { editorHeight = it },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedButton(onClick = { picker.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (thumbnail == null) tNow("কভার ছবি নির্বাচন (ঐচ্ছিক)") else tNow("কভার ছবি বদলান"),
                    fontFamily = LocalAppFont.current
                )
            }
            if (thumbnail != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(12.dp))
                ) {
                    AsyncImage(
                        model = thumbnail,
                        contentDescription = tNow("কভার ছবি"),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    FilledTonalIconButton(
                        onClick = { thumbnail = null },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = tNow("কভার ছবি সরান"))
                    }
                }
            }
            Button(
                onClick = {
                    val plain = content.replace(Regex("<[^>]*>"), " ")
                        .replace("&nbsp;", " ", ignoreCase = true)
                        .trim()
                    when {
                        title.isBlank() || plain.isBlank() ->
                            viewModel.submitArticle(title, content, thumbnail, context)
                        termsState == TermsAcceptanceState.ACCEPTED ->
                            viewModel.submitArticle(title, content, thumbnail, context)
                        else -> showTerms = true
                    }
                },
                enabled = !saving && termsState != TermsAcceptanceState.ACCEPTING && termsState != TermsAcceptanceState.CHECKING,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("article_submit")
            ) {
                if (saving) {
                    CircularProgressIndicator(modifier = Modifier.height(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(tNow("জমা দিন"), fontFamily = LocalAppFont.current, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showTerms) {
        TermsConsentDialog(
            accepting = termsState == TermsAcceptanceState.ACCEPTING,
            onAccept = {
                scope.launch {
                    if (viewModel.acceptCurrentTerms()) {
                        showTerms = false
                        Toast.makeText(context, tNow("সম্মতি সংরক্ষিত। জমা দিতে আবার চাপুন।"), Toast.LENGTH_LONG).show()
                    }
                }
            },
            onDismiss = { showTerms = false }
        )
    }

    waitingApprovalMessage?.let { message ->
        WaitingApprovalDialog(
            message = message,
            onDismiss = {
                waitingApprovalMessage = null
                onSubmitted()
            }
        )
    }
}
