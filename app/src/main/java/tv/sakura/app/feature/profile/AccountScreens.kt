package tv.sakura.app.feature.profile

import tv.sakura.app.ui.theme.Radius
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import tv.sakura.app.core.LocalAppContainer
import tv.sakura.app.core.network.apiCall
import tv.sakura.app.core.network.userMessage
import tv.sakura.app.feature.auth.AuthField
import tv.sakura.app.feature.auth.FormBanner
import tv.sakura.app.feature.auth.passwordProblem
import tv.sakura.app.navigation.HomeRoute
import tv.sakura.app.navigation.LocalNavigator
import tv.sakura.app.navigation.LocalSnackbar
import tv.sakura.app.ui.components.Avatar
import tv.sakura.app.ui.components.BackTopBar
import tv.sakura.app.ui.components.PosterImage
import tv.sakura.app.ui.components.PrimaryButton
import tv.sakura.app.ui.components.SkeletonBox
import tv.sakura.app.ui.components.pressable
import tv.sakura.app.ui.theme.SakuraColors

@Composable
fun EditProfileScreen() {
    val app = LocalAppContainer.current
    val navigator = LocalNavigator.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val session by app.session.state.collectAsStateWithLifecycle()
    val user = session.user
    var username by rememberSaveable { mutableStateOf(user?.username.orEmpty()) }
    var avatar by rememberSaveable { mutableStateOf(user?.profileImage) }
    var images by remember { mutableStateOf<List<String>?>(null) }
    var saving by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        apiCall { app.api.profileImages().images }.onSuccess { images = it }.onFailure { error = it.userMessage; images = emptyList() }
    }

    Scaffold(containerColor = SakuraColors.Background, topBar = { BackTopBar("Edit profile") }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Avatar(avatar, username.ifBlank { "?" }, 104.dp, ring = true)
            }
            FormBanner(error)
            AuthField(username, { username = it.trim().take(30) }, "Username", Icons.Outlined.Person)
            Text("Choose an avatar", style = MaterialTheme.typography.titleMedium)
            val list = images
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (list == null) repeat(8) { SkeletonBox(Modifier.size(64.dp), CircleShape) }
                else list.forEach { url ->
                    val selected = url == avatar
                    Box(
                        Modifier
                            .size(64.dp)
                            .pressable(pressedScale = 0.9f) { avatar = url }
                            .clip(CircleShape)
                            .border(if (selected) 3.dp else 1.dp, if (selected) SakuraColors.Red else SakuraColors.Outline, CircleShape),
                    ) {
                        PosterImage(url, Modifier.fillMaxSize(), shape = CircleShape)
                        if (selected) {
                            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Check, null, tint = Color.White)
                            }
                        }
                    }
                }
            }
            PrimaryButton(
                "Save changes",
                loading = saving,
                enabled = username.length >= 3,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    saving = true; error = null
                    scope.launch {
                        apiCall {
                            app.api.updateProfile(buildJsonObject {
                                if (username != user?.username) put("username", username)
                                if (avatar != null && avatar != user?.profileImage) put("profileImage", avatar)
                            })
                        }.onSuccess {
                            app.session.updateUser { u -> u.copy(username = username, profileImage = avatar) }
                            snackbar.showSnackbar("Profile updated")
                            navigator.back()
                        }.onFailure {
                            // "No update data provided" just means nothing changed.
                            if (username == user?.username && avatar == user.profileImage) navigator.back() else error = it.userMessage
                        }
                        saving = false
                    }
                },
            )
        }
    }
}

@Composable
fun SecurityScreen() {
    val app = LocalAppContainer.current
    val navigator = LocalNavigator.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val session by app.session.state.collectAsStateWithLifecycle()
    var current by rememberSaveable { mutableStateOf("") }
    var next by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }
    var changing by rememberSaveable { mutableStateOf(false) }
    var resultMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var verifyMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmEverywhere by rememberSaveable { mutableStateOf(false) }

    // Refresh the verified flag (the user may have just clicked the email link).
    LaunchedEffect(Unit) {
        apiCall { app.api.me() }.onSuccess { r -> r.user?.let { u -> app.session.updateUser { it.copy(emailVerified = u.emailVerified) } } }
    }

    Scaffold(containerColor = SakuraColors.Background, topBar = { BackTopBar("Account & security") }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Email verification
            val verified = session.user?.emailVerified == true
            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (verified) Icons.Rounded.CheckCircle else Icons.Rounded.MarkEmailUnread, null,
                        tint = if (verified) SakuraColors.Green else SakuraColors.Gold,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (verified) "Email verified" else "Email not verified", style = MaterialTheme.typography.titleSmall)
                        Text(session.user?.email.orEmpty(), style = MaterialTheme.typography.bodySmall, color = SakuraColors.TextSecondary)
                    }
                }
                if (!verified) {
                    Spacer(Modifier.height(10.dp))
                    FormBanner(verifyMessage, success = true)
                    TextButton(onClick = {
                        scope.launch {
                            apiCall { app.api.resendVerification() }
                                .onSuccess { verifyMessage = it.message ?: "Verification link sent." }
                                .onFailure { verifyMessage = null; snackbar.showSnackbar(it.userMessage) }
                        }
                    }) { Text("Resend verification link", color = SakuraColors.Red, fontWeight = FontWeight.Bold) }
                }
            }

            // Change password
            Card {
                Text("Change password", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                FormBanner(resultMessage, success = true)
                FormBanner(error)
                Spacer(Modifier.height(4.dp))
                AuthField(current, { current = it }, "Current password", Icons.Outlined.Lock, password = true)
                Spacer(Modifier.height(8.dp))
                AuthField(next, { next = it }, "New password", Icons.Outlined.Lock, password = true)
                Spacer(Modifier.height(8.dp))
                AuthField(confirm, { confirm = it }, "Confirm new password", Icons.Outlined.Lock, password = true)
                Spacer(Modifier.height(12.dp))
                PrimaryButton("Update password", loading = changing, modifier = Modifier.fillMaxWidth(), onClick = {
                    val problem = passwordProblem(next) ?: if (next != confirm) "Passwords don't match" else null
                    if (problem != null) { error = problem; return@PrimaryButton }
                    changing = true; error = null; resultMessage = null
                    scope.launch {
                        apiCall {
                            app.api.changePassword(buildJsonObject {
                                put("currentPassword", current); put("newPassword", next); put("confirmPassword", confirm)
                            })
                        }.onSuccess {
                            resultMessage = it.message ?: "Password changed."
                            current = ""; next = ""; confirm = ""
                        }.onFailure { error = it.userMessage }
                        changing = false
                    }
                })
            }

            // Sessions
            Card {
                Text("Sessions", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                ActionRow("Log out", Icons.AutoMirrored.Outlined.Logout) {
                    scope.launch { app.session.logout(); navigator.tab(HomeRoute); snackbar.showSnackbar("Logged out") }
                }
                ActionRow("Log out on all devices", Icons.Outlined.Devices, danger = true) { confirmEverywhere = true }
            }
        }
    }

    if (confirmEverywhere) {
        AlertDialog(
            onDismissRequest = { confirmEverywhere = false },
            title = { Text("Log out everywhere?") },
            text = { Text("This ends your session on every device, including this one.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmEverywhere = false
                    scope.launch {
                        app.session.logoutEverywhere()
                            .onSuccess { navigator.tab(HomeRoute); snackbar.showSnackbar("Logged out on all devices") }
                            .onFailure { snackbar.showSnackbar(it.userMessage) }
                    }
                }) { Text("Log out everywhere", color = SakuraColors.Red) }
            },
            dismissButton = { TextButton(onClick = { confirmEverywhere = false }) { Text("Cancel") } },
            containerColor = SakuraColors.SurfaceHigh,
        )
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(Radius.Card)
            .background(SakuraColors.Surface1)
            .padding(16.dp),
    ) { content() }
}

@Composable
private fun ActionRow(label: String, icon: ImageVector, danger: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().pressable(pressedScale = 0.98f, onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (danger) SakuraColors.Red else SakuraColors.TextSecondary)
        Spacer(Modifier.width(12.dp))
        Text(label, color = if (danger) SakuraColors.Red else Color.White)
    }
}

