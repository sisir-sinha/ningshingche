package com.ningshingche.app.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.ningshingche.app.data.remote.UserFollowRecord
import com.ningshingche.app.ui.i18n.tNow
import com.ningshingche.app.ui.theme.Kalpurush
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.theme.textSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The signed-in reader's follows (063), held in one place so every screen
 * agrees: the contributors board, the home writers rail, a writer's page
 * and a reader's profile all read the same two sets and flip the same way.
 * A flip is optimistic — the button answers at once — and is put back if
 * the database refuses it.
 */
class FollowController(
    private val fetchMine: suspend () -> List<UserFollowRecord>,
    private val follow: suspend (targetType: String, targetId: String) -> Boolean,
    private val unfollow: suspend (targetType: String, targetId: String) -> Boolean,
    private val scope: CoroutineScope
) {
    var followingUsers by mutableStateOf<Set<String>>(emptySet())
        private set
    var followingAuthors by mutableStateOf<Set<String>>(emptySet())
        private set

    private var accountId: String = ""
    private var loaded = false

    /** Signed in, out, or a different account: only that reader's follows apply. */
    fun setAccount(id: String?) {
        val uid = id.orEmpty()
        if (uid == accountId) return
        accountId = uid
        loaded = false
        followingUsers = emptySet()
        followingAuthors = emptySet()
        if (uid.isNotBlank()) refresh()
    }

    fun refresh() {
        if (accountId.isBlank() || loaded) return
        loaded = true
        val forAccount = accountId
        scope.launch {
            val rows = runCatching { fetchMine() }.getOrDefault(emptyList())
            if (accountId != forAccount) return@launch
            followingUsers = rows
                .filter { it.targetType == UserFollowRecord.TYPE_USER }
                .map { it.targetId }
                .toSet()
            followingAuthors = rows
                .filter { it.targetType == UserFollowRecord.TYPE_AUTHOR }
                .map { it.targetId }
                .toSet()
        }
    }

    fun toggleUser(id: String) = toggle(UserFollowRecord.TYPE_USER, id)

    fun toggleAuthor(id: String) = toggle(UserFollowRecord.TYPE_AUTHOR, id)

    private fun toggle(type: String, id: String) {
        if (id.isBlank() || accountId.isBlank() || id == accountId) return
        val isUser = type == UserFollowRecord.TYPE_USER
        val current = if (isUser) followingUsers else followingAuthors
        val nowFollowing = id !in current
        if (isUser) {
            followingUsers = if (nowFollowing) current + id else current - id
        } else {
            followingAuthors = if (nowFollowing) current + id else current - id
        }
        scope.launch {
            val ok = runCatching {
                if (nowFollowing) follow(type, id) else unfollow(type, id)
            }.getOrDefault(false)
            if (!ok) {
                if (isUser) {
                    followingUsers = if (nowFollowing) followingUsers - id else followingUsers + id
                } else {
                    followingAuthors = if (nowFollowing) followingAuthors - id else followingAuthors + id
                }
            }
        }
    }
}

/**
 * Follow / Following, in the two sizes the app needs: a compact pill for
 * rails and board rows, a full button for profile and writer headers.
 * Tapping "Following" unfollows.
 */
@Composable
fun FollowButton(
    following: Boolean,
    onToggle: () -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val label = if (following) tNow("অনুসরণ করছেন") else tNow("অনুসরণ করুন")
    val padding = if (compact) {
        PaddingValues(horizontal = 12.dp, vertical = 4.dp)
    } else {
        PaddingValues(horizontal = 18.dp, vertical = 8.dp)
    }
    val size = if (compact) 12 else 13.5
    val styled = modifier.testTag("follow_button")
    if (!following) {
        Button(onClick = onToggle, contentPadding = padding, modifier = styled) {
            Text(
                text = label,
                fontFamily = Kalpurush,
                fontSize = textSize(size),
                lineHeight = leading(size)
            )
        }
    } else {
        OutlinedButton(onClick = onToggle, contentPadding = padding, modifier = styled) {
            Text(
                text = label,
                fontFamily = Kalpurush,
                fontSize = textSize(size),
                lineHeight = leading(size)
            )
        }
    }
}
