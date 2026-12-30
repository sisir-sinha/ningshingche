package com.ningshingche.app.ui.screens

import android.widget.Toast
import android.media.MediaPlayer
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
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
import com.ningshingche.app.data.music.MusicGenres
import com.ningshingche.app.data.remote.SatoruUploadClient
import com.ningshingche.app.ui.editorial.toBengaliNumeral
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.components.GenreCombobox
import com.ningshingche.app.ui.components.TermsConsentDialog
import com.ningshingche.app.ui.components.WaitingApprovalDialog
import com.ningshingche.app.ui.theme.LocalAppFont
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.theme.textSize
import com.ningshingche.app.ui.viewmodel.ReaderWorkspaceViewModel
import com.ningshingche.app.ui.viewmodel.TermsAcceptanceState
import kotlinx.coroutines.launch
import com.ningshingche.app.ui.i18n.tNow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewMusicScreen(
    viewModel: ReaderWorkspaceViewModel,
    onBackClick: () -> Unit,
    onCompleteProfile: () -> Unit,
    /** The dashboard's content tab, where a submitted song is listed. */
    onSubmitted: () -> Unit
) {
    val context = LocalContext.current
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    val saving by viewModel.isSaving.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val termsState by viewModel.termsAcceptance.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val currentConsentKey by rememberUpdatedState(user?.id)
    var showTerms by remember(user?.id) { mutableStateOf(false) }
    var waitingApprovalMessage by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var artist by remember { mutableStateOf("") }
    var album by remember { mutableStateOf("") }
    var genres by remember { mutableStateOf(listOf<String>()) }
    var audio by remember { mutableStateOf<Uri?>(null) }
    var audioName by remember { mutableStateOf("") }
    var audioSize by remember { mutableStateOf(0L) }
    var cover by remember { mutableStateOf<Uri?>(null) }
    var artistPic by remember { mutableStateOf<Uri?>(null) }
    var albumPic by remember { mutableStateOf<Uri?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(user?.id) {
        if (user != null) viewModel.refreshTermsAcceptance()
    }

    LaunchedEffect(message) {
        val text = message ?: return@LaunchedEffect
        if (text.isBlank()) return@LaunchedEffect
        if (text.startsWith(tNow("গান জমা হয়েছে"))) {
            title = ""
            artist = ""
            album = ""
            genres = emptyList()
            audio = null
            audioName = ""
            audioSize = 0L
            cover = null
            artistPic = null
            albumPic = null
            // The waiting-for-approval modal confirms first; dismissing
            // it moves on to the content tab, where the pending song waits.
            viewModel.clearMessage()
            waitingApprovalMessage = text
            return@LaunchedEffect
        }
        snackbarHostState.showSnackbar(text)
        viewModel.clearMessage()
    }

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        cover = uri
    }
    val artistPicPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        artistPic = uri
    }
    val albumPicPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        albumPic = uri
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        audio = uri
        audioName = uri?.lastPathSegment.orEmpty().substringAfterLast('/').ifBlank { "song.mp3" }
        audioSize = 0L
    }
    // Reads the chosen file's real name and size for the card below the picker.
    LaunchedEffect(audio) {
        val uri = audio ?: return@LaunchedEffect
        val file = SatoruUploadClient.describe(context, uri, audioName.ifBlank { "song.mp3" })
        audioName = file.displayName
        audioSize = file.sizeBytes
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(t("নতুন গান"), fontFamily = LocalAppFont.current, fontWeight = FontWeight.Bold)
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t("ফিরুন"))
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
                Text(t("নতুন গান জমা দিতে আগে প্রোফাইল সম্পূর্ণ করুন।"), fontFamily = LocalAppFont.current)
                Button(onClick = onCompleteProfile) {
                    Text(t("প্রোফাইলে যান"), fontFamily = LocalAppFont.current, fontWeight = FontWeight.Bold)
                }
                return@Column
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(t("শিরোনাম"), fontFamily = LocalAppFont.current) },
                modifier = Modifier.fillMaxWidth().testTag("music_title"),
                leadingIcon = { Icon(Icons.Default.LibraryMusic, contentDescription = null) }
            )
            OutlinedTextField(
                value = artist,
                onValueChange = { artist = it },
                label = { Text(t("শিল্পী"), fontFamily = LocalAppFont.current) },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = album,
                onValueChange = { album = it },
                label = { Text(t("অ্যালবাম"), fontFamily = LocalAppFont.current) },
                modifier = Modifier.fillMaxWidth()
            )
            GenreCombobox(
                selected = genres,
                onSelectedChange = { genres = it }
            )
            OutlinedButton(
                onClick = { audioPicker.launch("audio/*") },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth().testTag("music_audio_pick")
            ) {
                Text(
                    // Bishnupriya Manipuri, as used by the community for the
                    // song file itself; the language is the same for picking and
                    // re-picking, the card below shows what is chosen.
                    t("এলাহান বরিক"),
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.SemiBold
                )
            }
            audio?.let { uri ->
                SongPreview(
                    uri = uri,
                    name = audioName,
                    sizeBytes = audioSize,
                    onClear = {
                        audio = null
                        audioName = ""
                        audioSize = 0L
                    }
                )
            }
            SongImageField(
                pickLabel = t("কভার ছবি নির্বাচন (ঐচ্ছিক)"),
                changeLabel = t("কভার ছবি বদলান"),
                removeLabel = t("কভার ছবি সরান"),
                contentDescription = t("কভার ছবি"),
                uri = cover,
                height = 180.dp,
                onPickClick = { coverPicker.launch("image/*") },
                onClear = { cover = null }
            )
            SongImageField(
                pickLabel = t("শিল্পীর ছবি নির্বাচন (ঐচ্ছিক)"),
                changeLabel = t("শিল্পীর ছবি বদলান"),
                removeLabel = t("শিল্পীর ছবি সরান"),
                contentDescription = t("শিল্পীর ছবি"),
                uri = artistPic,
                onPickClick = { artistPicPicker.launch("image/*") },
                onClear = { artistPic = null }
            )
            SongImageField(
                pickLabel = t("অ্যালবামের ছবি নির্বাচন (ঐচ্ছিক)"),
                changeLabel = t("অ্যালবামের ছবি বদলান"),
                removeLabel = t("অ্যালবামের ছবি সরান"),
                contentDescription = t("অ্যালবামের ছবি"),
                uri = albumPic,
                onPickClick = { albumPicPicker.launch("image/*") },
                onClear = { albumPic = null }
            )
            Text(
                t("গান সম্পাদকীয় পর্যালোচনার পর যুক্ত হবে।"),
                fontFamily = LocalAppFont.current,
                fontSize = textSize(12),
                lineHeight = leading(12),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = {
                    if (title.isNotBlank() && audio != null && termsState != TermsAcceptanceState.ACCEPTED) {
                        showTerms = true
                    } else {
                        viewModel.submitMusic(title, artist, album, MusicGenres.join(genres), audio, cover, artistPic, albumPic, context)
                    }
                },
                enabled = !saving && termsState != TermsAcceptanceState.ACCEPTING && termsState != TermsAcceptanceState.CHECKING,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("music_submit")
            ) {
                if (saving) {
                    CircularProgressIndicator(modifier = Modifier.height(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(t("জমা দিন"), fontFamily = LocalAppFont.current, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (showTerms) {
        TermsConsentDialog(
            accepting = termsState == TermsAcceptanceState.ACCEPTING,
            onAccept = {
                val requestedFor = user?.id
                scope.launch {
                    val accepted = viewModel.acceptCurrentTerms()
                    if (currentConsentKey != requestedFor) return@launch
                    if (accepted) {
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

/** One optional picture on the Add Song form: pick/change button plus its preview. */
@Composable
private fun SongImageField(
    pickLabel: String,
    changeLabel: String,
    removeLabel: String,
    contentDescription: String,
    uri: Uri?,
    height: androidx.compose.ui.unit.Dp = 140.dp,
    onPickClick: () -> Unit,
    onClear: () -> Unit
) {
    OutlinedButton(onClick = onPickClick, modifier = Modifier.fillMaxWidth()) {
        Text(if (uri == null) pickLabel else changeLabel, fontFamily = LocalAppFont.current)
    }
    if (uri != null) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .clip(RoundedCornerShape(12.dp))
        ) {
            AsyncImage(
                model = uri,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            FilledTonalIconButton(
                onClick = onClear,
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
            ) {
                Icon(Icons.Default.Close, contentDescription = removeLabel)
            }
        }
    }
}

@Composable
private fun SongPreview(uri: Uri, name: String, sizeBytes: Long, onClear: () -> Unit) {
    val context = LocalContext.current
    var playing by remember(uri) { mutableStateOf(false) }
    var durationMs by remember(uri) { mutableStateOf(0) }
    val player = remember(uri) {
        runCatching {
            MediaPlayer().apply {
                setDataSource(context, uri)
                prepare()
                setOnCompletionListener { playing = false }
            }
        }.getOrNull()
    }
    LaunchedEffect(player) {
        durationMs = player?.duration ?: 0
    }
    DisposableEffect(player) {
        onDispose {
            playing = false
            player?.release()
        }
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FilledTonalIconButton(
                onClick = {
                    val media = player ?: return@FilledTonalIconButton
                    if (playing) {
                        media.pause()
                        playing = false
                    } else {
                        media.start()
                        playing = true
                    }
                },
                enabled = player != null
            ) {
                Icon(
                    if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (playing) t("থামান") else t("শুনুন")
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(name.ifBlank { t("গান") }, fontFamily = LocalAppFont.current, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(
                    listOf(
                        if (durationMs > 0) formatDuration(durationMs) else t("প্রিভিউ"),
                        if (sizeBytes > 0) fileSizeLabel(sizeBytes) else ""
                    ).filter { it.isNotBlank() }.joinToString(" • "),
                    fontFamily = LocalAppFont.current,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onClear, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.Close, contentDescription = t("সরান"))
            }
        }
    }
}

/**
 * `৩.৪ এমবি`. Built from two integers so the digits stay Bengali:
 * `toBengaliNumeral` takes a Number, and a `%.1f` string would bypass it.
 */
@Composable
private fun fileSizeLabel(bytes: Long): String {
    if (bytes <= 0) return ""
    return if (bytes >= 1_000_000) {
        val whole = bytes / 1_000_000
        val tenth = (bytes % 1_000_000) / 100_000
        "${toBengaliNumeral(whole)}.${toBengaliNumeral(tenth)} ${t("এমবি")}"
    } else {
        "${toBengaliNumeral(bytes / 1000)} ${t("কেবি")}"
    }
}

private fun formatDuration(ms: Int): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val m = total / 60
    val s = total % 60
    return "%d:%02d".format(m, s)
}
