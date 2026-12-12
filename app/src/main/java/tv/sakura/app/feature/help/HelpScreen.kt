package tv.sakura.app.feature.help

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.automirrored.outlined.Subject
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import tv.sakura.app.core.LocalAppContainer
import tv.sakura.app.core.data.Ticket
import tv.sakura.app.core.network.apiCall
import tv.sakura.app.core.network.userMessage
import tv.sakura.app.feature.auth.AuthField
import tv.sakura.app.feature.auth.FormBanner
import tv.sakura.app.ui.components.BackTopBar
import tv.sakura.app.ui.components.Pill
import tv.sakura.app.ui.components.PrimaryButton
import tv.sakura.app.ui.components.SectionHeader
import tv.sakura.app.ui.components.formatDate
import tv.sakura.app.ui.components.pressable
import tv.sakura.app.ui.theme.SakuraColors

// Same questions as the website's help page (app/help/page.js).
private val FAQ = listOf(
    "Account Management" to listOf(
        "How do I create an account?" to "To create an account, click the 'Sign Up' button on the homepage. You can register using your email address or by connecting your Google or Twitter account for a faster experience.",
        "How can I reset my password?" to "If you've forgotten your password, click on the 'Login' button and then select the 'Forgot Password?' link. Enter your registered email address, and we'll send you instructions to reset it.",
        "How do I manage my watchlist?" to "You can add any anime to your watchlist by clicking the 'Add to Watchlist' button on its page. To view or remove titles, navigate to the 'My Watchlist' section in your profile.",
    ),
    "Streaming & Playback" to listOf(
        "What video quality can I stream in?" to "We offer multiple streaming qualities, from 480p up to 1080p Full HD. You can manually select the quality in the video player settings or set it to 'Auto' to let it adjust based on your internet speed.",
        "Why is the video buffering?" to "Buffering can be caused by a slow or unstable internet connection. Try lowering the video quality, closing other tabs or applications using bandwidth, or restarting your router. If the problem persists, please check your internet speed.",
        "Are subtitles and dubs available?" to "Yes! The majority of our library comes with multiple subtitle language options and English dubs where available. You can switch between audio and subtitle tracks directly in the video player.",
    ),
    "Billing & Subscription" to listOf(
        "What payment methods do you accept?" to "We accept all major credit and debit cards, including Visa, MasterCard, and American Express. We also support payments via PayPal for your convenience.",
        "How do I cancel my premium subscription?" to "You can cancel your subscription at any time. Go to your 'Account Settings', navigate to the 'Subscription' tab, and click the 'Cancel Subscription' button. Your premium benefits will continue until the end of the current billing cycle.",
        "Can I get a refund?" to "We do not typically offer refunds for subscription fees. However, if you believe there has been a billing error, please contact our support team within 7 days of the charge.",
    ),
)

@Composable
fun HelpScreen() {
    val app = LocalAppContainer.current
    val session by app.session.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var subject by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var sending by rememberSaveable { mutableStateOf(false) }
    var success by rememberSaveable { mutableStateOf<String?>(null) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var tickets by remember { mutableStateOf<List<Ticket>>(emptyList()) }
    var reloadTickets by remember { mutableStateOf(0) }

    LaunchedEffect(session.isLoggedIn, reloadTickets) {
        tickets = if (session.isLoggedIn) apiCall { app.api.myTickets().tickets }.getOrDefault(tickets) else emptyList()
    }

    Scaffold(containerColor = SakuraColors.Background, topBar = { BackTopBar("Help & support") }) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().imePadding(),
            contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 32.dp),
        ) {
            item(key = "intro") {
                Text(
                    "Answers to common questions, or send us a ticket.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SakuraColors.TextSecondary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            FAQ.forEach { (category, questions) ->
                item(key = "cat-$category") { SectionHeader(category, Modifier.padding(top = 16.dp, bottom = 8.dp)) }
                items(questions, key = { it.first }) { (q, a) -> FaqItem(q, a) }
            }
            item(key = "ticket") {
                Column(
                    Modifier.padding(16.dp).padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(SakuraColors.Surface).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Still need help?", style = MaterialTheme.typography.titleLarge)
                    Text("Send a ticket and our team will get back to you.", style = MaterialTheme.typography.bodySmall, color = SakuraColors.TextSecondary)
                    FormBanner(success, success = true)
                    FormBanner(error)
                    AuthField(subject, { subject = it.take(100) }, "Subject", Icons.Outlined.ConfirmationNumber)
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it.take(2000) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Describe the problem") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Subject, null) },
                        minLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SakuraColors.Red, focusedLabelColor = SakuraColors.Red, cursorColor = SakuraColors.Red),
                    )
                    PrimaryButton("Submit ticket", loading = sending, modifier = Modifier.fillMaxWidth(), onClick = {
                        when {
                            subject.trim().length < 3 -> error = "Subject needs at least 3 characters"
                            description.trim().length < 10 -> error = "Please describe the problem in at least 10 characters"
                            else -> {
                                sending = true; error = null; success = null
                                scope.launch {
                                    apiCall { app.api.createTicket(buildJsonObject { put("subject", subject.trim()); put("description", description.trim()) }) }
                                        .onSuccess { success = "Ticket created. We'll be in touch soon."; subject = ""; description = ""; reloadTickets++ }
                                        .onFailure { error = it.userMessage }
                                    sending = false
                                }
                            }
                        }
                    })
                }
            }
            if (tickets.isNotEmpty()) {
                item(key = "ticketsHeader") { SectionHeader("Your tickets", Modifier.padding(top = 8.dp, bottom = 8.dp)) }
                items(tickets, key = { it.id }) { t ->
                    Row(
                        Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SakuraColors.Surface).padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("${t.ticketId.orEmpty()} • ${t.subject}", style = MaterialTheme.typography.titleSmall)
                            Text(formatDate(t.createdAt), style = MaterialTheme.typography.labelSmall, color = SakuraColors.TextMuted)
                        }
                        val color = when (t.status) { "Closed" -> SakuraColors.TextSecondary; "In Progress" -> SakuraColors.Blue; else -> SakuraColors.Green }
                        Pill(t.status, color = color.copy(alpha = 0.15f), textColor = color)
                    }
                }
            }
        }
    }
}

@Composable
private fun FaqItem(question: String, answer: String) {
    var open by rememberSaveable { mutableStateOf(false) }
    val rotation by animateFloatAsState(if (open) 180f else 0f, label = "chevron")
    Column(
        Modifier
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SakuraColors.Surface)
            .pressable(pressedScale = 0.99f) { open = !open }
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(question, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Rounded.ExpandMore, null, modifier = Modifier.graphicsLayer { rotationZ = rotation })
        }
        AnimatedVisibility(open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Text(answer, style = MaterialTheme.typography.bodyMedium, color = SakuraColors.TextSecondary, modifier = Modifier.padding(top = 10.dp))
        }
    }
}

