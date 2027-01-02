package io.github.monkeyddavid09.trackit.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.monkeyddavid09.trackit.data.CommentsApi
import io.github.monkeyddavid09.trackit.data.MediaItem
import io.github.monkeyddavid09.trackit.data.Store
import io.github.monkeyddavid09.trackit.data.TraktComment
import kotlinx.coroutines.launch

/**
 * Live Trakt comments (alpha13). Real comments with users, avatars,
 * dates, likes, replies and spoiler flags; sort newest / most liked;
 * post, reply, like, edit and delete your own — all written to Trakt.
 * The composer is reachable even when the count is zero; no empty
 * comments section sits in the detail scroll.
 */
@Composable
fun CommentsScreen(
    store: Store,
    item: MediaItem,
    onBack: () -> Unit,
    seeded: List<TraktComment>? = null, // QA screenshots only
    seededTotal: Int? = null,
) {
    val scope = rememberCoroutineScope()
    val comments = remember { mutableStateListOf<TraktComment>() }
    var total by remember { mutableStateOf(seededTotal ?: item.commentCount) }
    var sort by remember { mutableStateOf(CommentsApi.SORT_NEWEST) }
    var page by remember { mutableStateOf(1) }
    var pageCount by remember { mutableStateOf(1) }
    var loading by remember { mutableStateOf(seeded == null) }
    var error by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf("") }
    var draftSpoiler by remember { mutableStateOf(false) }
    var posting by remember { mutableStateOf(false) }
    var confirmSpoiler by remember { mutableStateOf<(() -> Unit)?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    val myUsername = store.profile?.username ?: ""

    fun load(reset: Boolean) {
        if (seeded != null) {
            comments.clear(); comments.addAll(seeded); loading = false; return
        }
        scope.launch {
            loading = true; error = null
            val nextPage = if (reset) 1 else page + 1
            val result = CommentsApi.fetch(store, item, sort, nextPage)
            loading = false
            if (!result.ok) {
                error = "Could not load comments from Trakt. Pull refresh to retry."
                return@launch
            }
            if (reset) comments.clear()
            comments.addAll(result.comments.filter { c -> comments.none { it.id == c.id } })
            total = result.total
            page = result.page
            pageCount = result.pageCount
        }
    }

    LaunchedEffect(sort) { load(reset = true) }

    fun submitDraft() {
        val text = draft.trim()
        if (text.isBlank() || posting) return
        val send: () -> Unit = {
            posting = true
            scope.launch {
                val created = CommentsApi.post(store, item, text, draftSpoiler)
                posting = false
                if (created != null) {
                    draft = ""; draftSpoiler = false
                    status = "Comment posted to Trakt"
                    load(reset = true)
                } else {
                    status = "Could not post — check your Trakt login and retry"
                }
            }
        }
        if (draftSpoiler) confirmSpoiler = send else send()
    }

    LazyColumn(
        Modifier.fillMaxSize().background(C.Bg),
        contentPadding = PaddingValues(bottom = 48.dp),
    ) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(top = 48.dp, start = 16.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(C.Card)
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.ArrowBack, "Back", tint = C.Text) }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "Comments", color = C.Text, fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "${item.title}${item.year?.let { " ($it)" } ?: ""} · $total on Trakt",
                        color = C.Muted, fontSize = 13.sp,
                    )
                }
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(C.Card)
                        .clickable { load(reset = true) },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Refresh, "Refresh", tint = C.Text) }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CommentPill("Newest", sort == CommentsApi.SORT_NEWEST) {
                    sort = CommentsApi.SORT_NEWEST
                }
                CommentPill("Most liked", sort == CommentsApi.SORT_LIKES) {
                    sort = CommentsApi.SORT_LIKES
                }
            }
            Spacer(Modifier.height(16.dp))
            // Composer — always here, even at zero comments.
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(18.dp)).background(C.Card)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Text(
                    if (store.loggedIn) "Add your comment"
                    else "Log in to Trakt to comment",
                    color = C.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = draft, onValueChange = { draft = it },
                    placeholder = { Text("Share your thoughts…", color = C.Muted) },
                    enabled = store.loggedIn && !posting,
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2, maxLines = 5,
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Contains spoilers", color = C.Muted, fontSize = 13.sp,
                        modifier = Modifier.weight(1f))
                    Switch(
                        checked = draftSpoiler,
                        onCheckedChange = { draftSpoiler = it },
                        enabled = store.loggedIn,
                    )
                    Spacer(Modifier.width(12.dp))
                    Box(
                        Modifier.clip(RoundedCornerShape(999.dp))
                            .background(
                                if (draft.isBlank() || !store.loggedIn) C.Card2 else C.Accent
                            )
                            .clickable { submitDraft() }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                    ) {
                        Text(
                            if (posting) "Posting…" else "Post",
                            color = if (draft.isBlank() || !store.loggedIn) C.Muted
                            else Color.Black,
                            fontSize = 14.sp, fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (status != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(status!!, color = C.Accent, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(18.dp))
            if (loading && comments.isEmpty()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        color = C.Accent, modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text("Loading comments from Trakt…", color = C.Muted, fontSize = 14.sp)
                }
                Spacer(Modifier.height(18.dp))
            }
            if (error != null) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(16.dp)).background(C.Card)
                        .padding(16.dp),
                ) {
                    Text(error!!, color = C.Text, fontSize = 14.sp)
                    Spacer(Modifier.height(10.dp))
                    CommentPill("Retry", true) { load(reset = true) }
                }
                Spacer(Modifier.height(18.dp))
            }
            if (!loading && error == null && comments.isEmpty()) {
                Text(
                    "No comments yet on Trakt — yours can be the first.",
                    color = C.Muted, fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Spacer(Modifier.height(18.dp))
            }
        }
        items(comments, key = { it.id }) { comment ->
            CommentCard(
                store = store,
                comment = comment,
                mine = myUsername.isNotBlank() &&
                    comment.username.equals(myUsername, ignoreCase = true),
                onChanged = { load(reset = true) },
                onStatus = { status = it },
                confirmSpoiler = { confirmSpoiler = it },
            )
        }
        if (page < pageCount) {
            item {
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(999.dp)).background(C.Card)
                        .clickable { if (!loading) load(reset = false) }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (loading) "Loading…" else "Load more comments",
                        color = C.Text, fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }

    if (confirmSpoiler != null) {
        AlertDialog(
            onDismissRequest = { confirmSpoiler = null },
            title = { Text("Post with spoilers?") },
            text = {
                Text(
                    "This comment is marked as containing spoilers. " +
                        "It will be hidden behind a spoiler warning on Trakt."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val action = confirmSpoiler; confirmSpoiler = null; action?.invoke()
                }) { Text("Post spoiler") }
            },
            dismissButton = {
                TextButton(onClick = { confirmSpoiler = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun CommentPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(999.dp))
            .background(if (selected) C.Accent else C.Card)
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 9.dp),
    ) {
        Text(
            label, color = if (selected) Color.Black else C.Text,
            fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun CommentCard(
    store: Store,
    comment: TraktComment,
    mine: Boolean,
    onChanged: () -> Unit,
    onStatus: (String) -> Unit,
    confirmSpoiler: (() -> Unit) -> Unit,
    depth: Int = 0,
) {
    val scope = rememberCoroutineScope()
    var revealed by remember(comment.id) { mutableStateOf(!comment.spoiler) }
    var liked by remember(comment.id) { mutableStateOf(false) }
    var likeCount by remember(comment.id) { mutableStateOf(comment.likes) }
    var showReplies by remember(comment.id) { mutableStateOf(false) }
    var replies by remember(comment.id) { mutableStateOf<List<TraktComment>?>(null) }
    var replyDraft by remember(comment.id) { mutableStateOf<String?>(null) }
    var replySpoiler by remember(comment.id) { mutableStateOf(false) }
    var editing by remember(comment.id) { mutableStateOf<String?>(null) }
    var editSpoiler by remember(comment.id) { mutableStateOf(comment.spoiler) }
    var confirmDelete by remember(comment.id) { mutableStateOf(false) }

    Column(
        Modifier.fillMaxWidth()
            .padding(start = if (depth > 0) 40.dp else 16.dp, end = 16.dp, top = 4.dp, bottom = 4.dp)
            .clip(RoundedCornerShape(16.dp)).background(C.Card)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (comment.avatar != null) {
                CircleImage(comment.avatar, Modifier.size(38.dp))
            } else {
                Box(
                    Modifier.size(38.dp).clip(CircleShape).background(C.Card2),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        (comment.name.ifBlank { comment.username })
                            .firstOrNull()?.uppercase() ?: "?",
                        color = C.Muted, fontSize = 16.sp,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    comment.name.ifBlank { comment.username },
                    color = C.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
                Text(
                    "@${comment.username}" +
                        (comment.createdAt?.let { " · ${fmtDate(it)}" } ?: "") +
                        if (comment.review) " · Review" else "",
                    color = C.Muted, fontSize = 12.sp, maxLines = 1,
                )
            }
            if (comment.userRating > 0) {
                Text(
                    "★ ${comment.userRating}", color = C.Pink,
                    fontSize = 13.sp, fontWeight = FontWeight.Bold,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        if (editing != null) {
            OutlinedTextField(
                value = editing!!, onValueChange = { editing = it },
                modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 6,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Spoilers", color = C.Muted, fontSize = 13.sp,
                    modifier = Modifier.weight(1f))
                Switch(checked = editSpoiler, onCheckedChange = { editSpoiler = it })
                TextButton(onClick = { editing = null }) { Text("Cancel") }
                TextButton(onClick = {
                    val text = editing!!.trim()
                    if (text.isBlank()) return@TextButton
                    val save: () -> Unit = {
                        scope.launch {
                            val ok = CommentsApi.edit(store, comment.id, text, editSpoiler)
                            editing = null
                            onStatus(if (ok) "Comment updated" else "Could not update comment")
                            if (ok) onChanged()
                        }
                    }
                    if (editSpoiler && !comment.spoiler) confirmSpoiler(save) else save()
                }) { Text("Save") }
            }
        } else if (!revealed) {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(C.Card2).clickable { revealed = true }
                    .padding(horizontal = 14.dp, vertical = 14.dp),
            ) {
                Text(
                    "Spoiler — tap to reveal", color = C.Orange,
                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                )
            }
        } else {
            Text(
                comment.comment, color = C.Text.copy(alpha = 0.92f),
                fontSize = 14.sp, lineHeight = 19.sp,
            )
            if (comment.spoiler) {
                Text(
                    "Contains spoilers", color = C.Orange, fontSize = 11.sp,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.clip(RoundedCornerShape(999.dp)).clickable {
                    if (!store.loggedIn) {
                        onStatus("Log in to Trakt to like comments")
                        return@clickable
                    }
                    val next = !liked
                    liked = next
                    likeCount += if (next) 1 else -1
                    scope.launch {
                        if (!CommentsApi.setLike(store, comment.id, next)) {
                            liked = !next
                            likeCount += if (next) -1 else 1
                            onStatus("Could not update like on Trakt")
                        }
                    }
                }.padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    "Like", tint = if (liked) C.Pink else C.Muted,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text("$likeCount", color = C.Muted, fontSize = 13.sp)
            }
            Spacer(Modifier.width(6.dp))
            Row(
                Modifier.clip(RoundedCornerShape(999.dp)).clickable {
                    if (comment.replies > 0 && depth == 0) {
                        showReplies = !showReplies
                        if (showReplies && replies == null) {
                            scope.launch {
                                val page = CommentsApi.fetchReplies(store, comment.id)
                                replies = if (page.ok) page.comments else emptyList()
                                if (!page.ok) onStatus("Could not load replies")
                            }
                        }
                    } else {
                        replyDraft = if (replyDraft == null) "" else null
                    }
                }.padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Outlined.ChatBubbleOutline, "Replies",
                    tint = C.Muted, modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    if (comment.replies > 0) "${comment.replies} replies" else "Reply",
                    color = C.Muted, fontSize = 13.sp,
                )
            }
            if (comment.replies > 0 && depth == 0) {
                TextButton(onClick = { replyDraft = if (replyDraft == null) "" else null }) {
                    Text("Reply", fontSize = 13.sp)
                }
            }
            Spacer(Modifier.weight(1f))
            if (mine) {
                TextButton(onClick = { editing = comment.comment; editSpoiler = comment.spoiler }) {
                    Text("Edit", fontSize = 13.sp)
                }
                TextButton(onClick = { confirmDelete = true }) {
                    Text("Delete", fontSize = 13.sp, color = C.Red)
                }
            }
        }
        if (replyDraft != null) {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = replyDraft!!, onValueChange = { replyDraft = it },
                placeholder = { Text("Write a reply…", color = C.Muted) },
                enabled = store.loggedIn,
                modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Spoilers", color = C.Muted, fontSize = 13.sp,
                    modifier = Modifier.weight(1f))
                Switch(checked = replySpoiler, onCheckedChange = { replySpoiler = it })
                TextButton(onClick = { replyDraft = null }) { Text("Cancel") }
                TextButton(onClick = {
                    val text = replyDraft!!.trim()
                    if (text.isBlank()) return@TextButton
                    val send: () -> Unit = {
                        scope.launch {
                            val created = CommentsApi.reply(
                                store, comment.id, text, replySpoiler,
                            )
                            if (created != null) {
                                replyDraft = null; replySpoiler = false
                                onStatus("Reply posted to Trakt")
                                onChanged()
                            } else onStatus("Could not post reply")
                        }
                    }
                    if (replySpoiler) confirmSpoiler(send) else send()
                }) { Text("Post reply") }
            }
        }
        if (showReplies) {
            Spacer(Modifier.height(8.dp))
            when {
                replies == null -> Text(
                    "Loading replies…", color = C.Muted, fontSize = 13.sp,
                )
                replies!!.isEmpty() -> Text(
                    "No replies loaded.", color = C.Muted, fontSize = 13.sp,
                )
                else -> replies!!.forEach { reply ->
                    CommentCard(
                        store = store, comment = reply,
                        mine = store.profile?.username?.equals(
                            reply.username, ignoreCase = true,
                        ) == true,
                        onChanged = onChanged, onStatus = onStatus,
                        confirmSpoiler = confirmSpoiler, depth = depth + 1,
                    )
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete your comment?") },
            text = { Text("This deletes it from Trakt for everyone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        val ok = CommentsApi.delete(store, comment.id)
                        onStatus(if (ok) "Comment deleted" else "Could not delete comment")
                        if (ok) onChanged()
                    }
                }) { Text("Delete", color = C.Red) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            },
        )
    }
}
