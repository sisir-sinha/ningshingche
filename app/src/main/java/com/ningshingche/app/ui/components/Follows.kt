package com.ningshingche.app.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.ningshingche.app.data.remote.UserFollowRecord
import com.ningshingche.app.ui.i18n.tNow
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

    private fun toggle(type: String, id: String, announce: Boolean = true) {
        if (id.isBlank() || accountId.isBlank() || id == accountId) return
        val isUser = type == UserFollowRecord.TYPE_USER
        val current = if (isUser) followingUsers else followingAuthors
        val nowFollowing = id !in current
        if (isUser) {
            followingUsers = if (nowFollowing) current + id else current - id
        } else {
            followingAuthors = if (nowFollowing) current + id else current - id
        }
        if (announce) {
            // The shared bottom toast every database deed raises: the flip
            // is done, and Undo simply toggles back — silently, so one undo
            // does not raise a fresh toast of its own.
            AppToasts.undo(
                if (nowFollowing) tNow("অনুসরণ করা হয়েছে") else tNow("অনুসরণ বাতিল করা হয়েছে")
            ) { toggle(type, id, announce = false) }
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
                AppToasts.show(tNow("কাজটি হয়নি — আবার চেষ্টা করুন"))
            }
        }
    }
}

/**
 * Follow / Following as a small icon button: a person-plus while the
 * writer or reader is unfollowed, a person-minus while followed — tap
 * either way to flip. The words stay on as the button's description for
 * screen readers, and the flip answers with the shared bottom toast
 * (with Undo) out of [FollowController]. `compact` is the rail/card
 * size; the full size heads profile and writer pages.
 */
@Composable
fun FollowButton(
    following: Boolean,
    onToggle: () -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val label = if (following) tNow("অনুসরণ করছেন") else tNow("অনুসরণ করুন")
    val buttonSize = if (compact) 32.dp else 40.dp
    val iconSize = if (compact) 18.dp else 22.dp
    val styled = modifier.testTag("follow_button").size(buttonSize)
    if (!following) {
        FilledIconButton(onClick = onToggle, modifier = styled) {
            Icon(
                imageVector = Icons.Default.PersonAdd,
                contentDescription = label,
                modifier = Modifier.size(iconSize)
            )
        }
    } else {
        FilledTonalIconButton(onClick = onToggle, modifier = styled) {
            Icon(
                imageVector = Icons.Default.PersonRemove,
                contentDescription = label,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}
