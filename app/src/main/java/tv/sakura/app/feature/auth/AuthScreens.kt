package tv.sakura.app.feature.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import tv.sakura.app.core.LocalAppContainer
import tv.sakura.app.core.network.apiCall
import tv.sakura.app.core.network.userMessage
import tv.sakura.app.navigation.LocalNavigator
import tv.sakura.app.navigation.LocalSnackbar
import tv.sakura.app.navigation.ResetPasswordRoute
import tv.sakura.app.navigation.VerifyEmailRoute
import tv.sakura.app.ui.components.PrimaryButton
import tv.sakura.app.ui.theme.SakuraColors

private val EMAIL = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
private val USERNAME = Regex("^[A-Za-z0-9_.-]{3,30}$")

@Composable
fun LoginScreen() {
    val app = LocalAppContainer.current
    val navigator = LocalNavigator.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var loading by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    val submit: () -> Unit = {
        if (!loading && email.isNotBlank() && password.isNotEmpty()) {
            focus.clearFocus()
            loading = true; error = null
            scope.launch {
                app.session.login(email, password)
                    .onSuccess { user ->
                        navigator.finishAuth()
                        snackbar.showSnackbar("Welcome back, ${user.username}!")
                    }
                    .onFailure { error = it.userMessage }
                loading = false
            }
        }
    }

    AuthScaffold("Welcome back", "Log in to keep your watchlist, favorites and progress in sync.") {
        FormBanner(error)
        AuthField(email, { email = it.trim() }, "Email", Icons.Outlined.Mail, keyboardType = KeyboardType.Email)
        AuthField(password, { password = it }, "Password", Icons.Outlined.Lock, keyboardType = KeyboardType.Password, imeAction = ImeAction.Go, onDone = submit, password = true)
        TextButton(onClick = navigator::forgotPassword, modifier = Modifier.align(Alignment.End)) {
            Text("Forgot password?", color = SakuraColors.TextSecondary)
        }
        PrimaryButton("Log in", onClick = submit, modifier = Modifier.fillMaxWidth(), loading = loading, enabled = email.isNotBlank() && password.isNotEmpty())
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text("New to SakuraTV?", color = SakuraColors.TextSecondary)
            TextButton(onClick = navigator::register) { Text("Create an account", color = SakuraColors.Red, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
fun RegisterScreen() {
    val app = LocalAppContainer.current
    val navigator = LocalNavigator.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var username by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }
    var loading by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var touched by rememberSaveable { mutableStateOf(false) }

    val usernameError = if (touched && !USERNAME.matches(username)) "3–30 letters, numbers, dots, dashes or underscores" else null
    val emailError = if (touched && !EMAIL.matches(email)) "Enter a valid email" else null
    val passwordError = if (touched) passwordProblem(password) else null
    val confirmError = if (touched && confirm != password) "Passwords don't match" else null

    val submit: () -> Unit = {
        touched = true
        val valid = USERNAME.matches(username) && EMAIL.matches(email) && passwordProblem(password) == null && confirm == password
        if (valid && !loading) {
            focus.clearFocus()
            loading = true; error = null
            scope.launch {
                app.session.register(username, email, password, confirm)
                    .onSuccess { user ->
                        navigator.finishAuth()
                        snackbar.showSnackbar("Welcome, ${user.username}! Check your email to verify your account.")
                    }
                    .onFailure { error = it.userMessage }
                loading = false
            }
        }
    }

    AuthScaffold("Create account", "Join the community: comment, vote, earn XP and badges.") {
        FormBanner(error)
        AuthField(username, { username = it.trim() }, "Username", Icons.Outlined.Person, error = usernameError)
        AuthField(email, { email = it.trim() }, "Email", Icons.Outlined.AlternateEmail, keyboardType = KeyboardType.Email, error = emailError)
        AuthField(password, { password = it }, "Password", Icons.Outlined.Lock, keyboardType = KeyboardType.Password, password = true, error = passwordError)
        AuthField(confirm, { confirm = it }, "Confirm password", Icons.Outlined.Lock, keyboardType = KeyboardType.Password, imeAction = ImeAction.Go, onDone = submit, password = true, error = confirmError)
        PrimaryButton("Create account", onClick = submit, modifier = Modifier.fillMaxWidth(), loading = loading)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text("Already have an account?", color = SakuraColors.TextSecondary)
            TextButton(onClick = navigator::loginFromRegister) { Text("Log in", color = SakuraColors.Red, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
fun ForgotPasswordScreen() {
    val app = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    var email by rememberSaveable { mutableStateOf("") }
    var loading by rememberSaveable { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    val submit: () -> Unit = {
        if (EMAIL.matches(email) && !loading) {
            loading = true; error = null; message = null
            scope.launch {
                apiCall { app.api.forgotPassword(buildJsonObject { put("email", email) }) }
                    .onSuccess { message = it.message ?: "If an account exists for that email, a reset link is on its way." }
                    .onFailure { error = it.userMessage }
                loading = false
            }
        } else if (!EMAIL.matches(email)) error = "Enter a valid email"
    }

    AuthScaffold("Reset password", "Enter your email and we'll send you a link to choose a new password.") {
        FormBanner(message, success = true)
        FormBanner(error)
        AuthField(email, { email = it.trim() }, "Email", Icons.Outlined.Mail, keyboardType = KeyboardType.Email, imeAction = ImeAction.Go, onDone = submit)
        PrimaryButton("Send reset link", onClick = submit, modifier = Modifier.fillMaxWidth(), loading = loading)
    }
}

/** Opened from the link in the reset email (https://…/reset-password?token=…). */
@Composable
fun ResetPasswordScreen(route: ResetPasswordRoute) {
    val app = LocalAppContainer.current
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    var password by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }
    var loading by rememberSaveable { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    var error by rememberSaveable { mutableStateOf(if (route.token.isBlank()) "This reset link is incomplete. Request a new one." else null) }

    val submit: () -> Unit = {
        val problem = passwordProblem(password) ?: if (confirm != password) "Passwords don't match" else null
        if (problem != null) error = problem
        else if (!loading && route.token.isNotBlank()) {
            loading = true; error = null
            scope.launch {
                apiCall {
                    app.api.resetPassword(buildJsonObject {
                        put("token", route.token); put("password", password); put("confirmPassword", confirm)
                    })
                }.onSuccess { message = it.message ?: "Password updated. Please log in." }
                    .onFailure { error = it.userMessage }
                loading = false
            }
        }
    }

    AuthScaffold("Choose a new password", "Use at least 8 characters with letters and numbers.") {
        FormBanner(message, success = true)
        FormBanner(error)
        if (message == null) {
            AuthField(password, { password = it }, "New password", Icons.Outlined.Lock, password = true)
            AuthField(confirm, { confirm = it }, "Confirm new password", Icons.Outlined.Lock, password = true, imeAction = ImeAction.Go, onDone = submit)
            PrimaryButton("Update password", onClick = submit, modifier = Modifier.fillMaxWidth(), loading = loading)
        } else {
            PrimaryButton("Go to login", onClick = navigator::login, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Opened from the link in the verification email. Verifies on arrival. */
@Composable
fun VerifyEmailScreen(route: VerifyEmailRoute) {
    val app = LocalAppContainer.current
    val navigator = LocalNavigator.current
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var done by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(route.token) {
        if (done) return@LaunchedEffect
        if (route.token.isBlank()) {
            error = "This verification link is incomplete."
        } else {
            apiCall { app.api.verifyEmail(buildJsonObject { put("token", route.token) }) }
                .onSuccess {
                    message = it.message ?: "Email verified. You can now comment and review."
                    app.session.updateUser { u -> u.copy(emailVerified = true) }
                }
                .onFailure { error = it.userMessage }
        }
        done = true
    }

    AuthScaffold("Verify email", if (done) "" else "Checking your link…") {
        FormBanner(message, success = true)
        FormBanner(error)
        if (done) {
            PrimaryButton("Continue", onClick = navigator::profile, modifier = Modifier.fillMaxWidth())
        } else {
            Text("Please wait…", style = MaterialTheme.typography.bodyMedium, color = SakuraColors.TextSecondary)
        }
    }
}
