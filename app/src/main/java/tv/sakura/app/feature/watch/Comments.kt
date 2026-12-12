package tv.sakura.app.feature.watch

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import tv.sakura.app.ui.theme.SakuraMotion
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tv.sakura.app.core.data.Comment
import tv.sakura.app.core.data.CommentUser
import tv.sakura.app.core.data.Reply
import tv.sakura.app.core.data.VotesResponse
import tv.sakura.app.ui.components.Avatar
import tv.sakura.app.ui.components.Pill
import tv.sakura.app.ui.components.pressable
import tv.sakura.app.ui.components.timeAgo
import tv.sakura.app.ui.theme.SakuraColors

@Composable
private fun inputColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = SakuraColors.Red,
    unfocusedBorderColor = SakuraColors.Outline,
    focusedContainerColor = SakuraColors.Surface,
    unfocusedContainerColor = SakuraColors.Surface,
    cursorColor = SakuraColors.Red,
)

@Composable
fun CommentInput(posting: Boolean, onPost: (String, Boolean, () -> Unit) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var spoiler by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.padding(horizontal = 16.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it.take(1000) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Share your thoughts…") },
            shape = RoundedCornerShape(14.dp),
            minLines = 2,
            maxLines = 6,
            colors = inputColors(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(spoiler, { spoiler = it }, colors = CheckboxDefaults.colors(checkedColor = SakuraColors.Red))
            Text("Contains spoilers", style = MaterialTheme.typography.bodySmall, color = SakuraColors.TextSecondary)
            Spacer(Modifier.weight(1f))
            Text("${text.length}/1000", style = MaterialTheme.typography.labelSmall, color = SakuraColors.TextMuted)
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (text.isBlank()) SakuraColors.SurfaceHigh else SakuraColors.Red)
                    .pressable(enabled = text.isNotBlank() && !posting) {
                        onPost(text, spoiler) { text = ""; spoiler = false }
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (posting) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                else Icon(Icons.AutoMirrored.Rounded.Send, "Post", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
fun CommentItem(
    comment: Comment,
    myId: String?,
    canInteract: Boolean,
    onLike: () -> Unit,
    onLikeReply: (String) -> Unit,
    onReply: (String, () -> Unit) -> Unit,
    onUser: (String) -> Unit,
    onLogin: () -> Unit,
) {
    var replying by rememberSaveable(comment.id) { mutableStateOf(false) }
    var showReplies by rememberSaveable(comment.id) { mutableStateOf(comment.replies.size <= 2) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).animateContentSize()) {
        CommentBody(
            user = comment.userId,
            content = comment.content,
            spoiler = comment.isSpoiler,
            createdAt = comment.createdAt,
            liked = myId != null && myId in comment.likes,
            likes = comment.likes.size,
            avatarSize = 38,
            onLike = { if (canInteract) onLike() else onLogin() },
            onUser = onUser,
            extra = {
                Row(
                    Modifier.pressable { if (canInteract) replying = !replying else onLogin() }.padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Reply, null, Modifier.size(16.dp), tint = SakuraColors.TextSecondary)
                    Spacer(Modifier.width(4.dp))
                    Text("Reply", style = MaterialTheme.typography.labelMedium, color = SakuraColors.TextSecondary)
                }
            },
        )
        AnimatedVisibility(replying, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            ReplyInput(onSend = { text -> onReply(text) { replying = false; showReplies = true } })
        }
        if (comment.replies.isNotEmpty()) {
            if (!showReplies) {
                Text(
                    "View ${comment.replies.size} replies",
                    color = SakuraColors.Red,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(start = 48.dp, top = 6.dp).pressable { showReplies = true },
                )
            } else {
                Row(Modifier.padding(start = 18.dp, top = 8.dp).height(IntrinsicSize.Min)) {
                    Box(Modifier.width(2.dp).fillMaxHeight().background(SakuraColors.Outline))
                    Column(Modifier.padding(start = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        comment.replies.forEach { reply: Reply ->
                            CommentBody(
                                user = reply.userId,
                                content = reply.content,
                                spoiler = reply.isSpoiler,
                                createdAt = reply.createdAt,
                                liked = myId != null && myId in reply.likes,
                                likes = reply.likes.size,
                                avatarSize = 28,
                                onLike = { if (canInteract) onLikeReply(reply.id) else onLogin() },
                                onUser = onUser,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReplyInput(onSend: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    Row(Modifier.padding(start = 48.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it.take(500) },
            modifier = Modifier.weight(1f),
            placeholder = { Text("Write a reply…") },
            shape = RoundedCornerShape(12.dp),
            maxLines = 4,
            colors = inputColors(),
        )
        IconButton(onClick = { onSend(text); text = "" }, enabled = text.isNotBlank()) {
            Icon(Icons.AutoMirrored.Rounded.Send, "Send reply", tint = if (text.isBlank()) SakuraColors.TextMuted else SakuraColors.Red)
        }
    }
}

@Composable
private fun CommentBody(
    user: CommentUser?,
    content: String,
    spoiler: Boolean,
    createdAt: String?,
    liked: Boolean,
    likes: Int,
    avatarSize: Int,
    onLike: () -> Unit,
    onUser: (String) -> Unit,
    extra: (@Composable () -> Unit)? = null,
) {
    var revealed by rememberSaveable(content, createdAt) { mutableStateOf(!spoiler) }
    val name = user?.username ?: "Deleted user"
    Row {
        Avatar(
            user?.profileImage, name, avatarSize.dp,
            Modifier.pressable { user?.username?.let(onUser) },
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    name,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.pressable { user?.username?.let(onUser) },
                )
                if (user?.role == "admin") {
                    Spacer(Modifier.width(6.dp))
                    Pill("Admin", color = SakuraColors.Red, textColor = Color.White)
                } else user?.nameTag?.takeIf { it.isNotBlank() }?.let {
                    Spacer(Modifier.width(6.dp))
                    Text(it, fontSize = 10.sp, color = SakuraColors.Gold, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.width(8.dp))
                Text(timeAgo(createdAt), style = MaterialTheme.typography.labelSmall, color = SakuraColors.TextMuted)
            }
            Spacer(Modifier.height(4.dp))
            Box(Modifier.pressable(pressedScale = 1f, enabled = !revealed) { revealed = true }) {
                // Hidden spoilers are covered by a tonal veil (cheap, unlike a blur) that fades away.
                val veil by animateFloatAsState(if (revealed) 0f else 1f, SakuraMotion.effectsSlow(), label = "spoiler")
                Text(
                    content,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.drawWithContent {
                        drawContent()
                        if (veil > 0f) drawRoundRect(SakuraColors.Surface3.copy(alpha = veil), cornerRadius = CornerRadius(8.dp.toPx()))
                    },
                )
                if (!revealed) {
                    Text(
                        "Spoiler · tap to reveal",
                        modifier = Modifier.align(Alignment.Center).padding(8.dp, 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = SakuraColors.TextSecondary,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val scale by animateFloatAsState(if (liked) 1.15f else 1f, label = "like")
                Row(Modifier.pressable(pressedScale = 0.85f, onClick = onLike).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        "Like",
                        tint = if (liked) SakuraColors.Red else SakuraColors.TextSecondary,
                        modifier = Modifier.size(16.dp).graphicsLayer { scaleX = scale; scaleY = scale },
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("$likes", style = MaterialTheme.typography.labelMedium, color = SakuraColors.TextSecondary)
                }
                extra?.invoke()
            }
        }
    }
}

private data class VoteOption(val key: String, val label: String, val emoji: String)
private val VOTE_OPTIONS = listOf(
    VoteOption("bad", "Boring", "😩"),
    VoteOption("good", "Great", "😃"),
    VoteOption("excellent", "Amazing", "🤩"),
)

@Composable
fun VotingCard(votes: VotesResponse?, isLoggedIn: Boolean, onVote: (String) -> Unit) {
    val counts = votes?.voteCounts
    Column(
        Modifier
            .padding(16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SakuraColors.Surface)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Star, null, tint = SakuraColors.Gold, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text("What do you think?", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text("${counts?.total ?: 0} votes", style = MaterialTheme.typography.labelMedium, color = SakuraColors.TextSecondary)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            VOTE_OPTIONS.forEach { option ->
                val n = when (option.key) { "bad" -> counts?.bad; "good" -> counts?.good; else -> counts?.excellent } ?: 0
                val total = counts?.total ?: 0
                val pct = if (total > 0) n * 100 / total else 0
                val selected = votes?.userVote == option.key
                Column(
                    Modifier
                        .weight(1f)
                        .pressable(pressedScale = 0.92f, haptic = true) { onVote(option.key) }
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) SakuraColors.Red.copy(alpha = 0.16f) else SakuraColors.SurfaceHigh)
                        .border(1.dp, if (selected) SakuraColors.Red else Color.Transparent, RoundedCornerShape(12.dp))
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(option.emoji, fontSize = 24.sp)
                    Text(option.label, style = MaterialTheme.typography.labelLarge)
                    Text("$pct%", style = MaterialTheme.typography.labelSmall, color = SakuraColors.TextSecondary)
                }
            }
        }
        if (!isLoggedIn) {
            Spacer(Modifier.height(8.dp))
            Text("Log in to vote", style = MaterialTheme.typography.labelSmall, color = SakuraColors.TextMuted)
        }
    }
}
