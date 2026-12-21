@file:Suppress("FunctionNaming")

package me.proxer.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import me.proxer.app.BuildConfig
import me.proxer.tv.TvViewModel
import me.proxer.tv.ui.components.TvOutlinedButton
import me.proxer.tv.ui.components.TvPrimaryButton
import me.proxer.tv.ui.components.TvSectionHeader
import me.proxer.tv.ui.components.TvTextField
import me.proxer.tv.ui.theme.TvDimens
import me.proxer.tv.update.TvUpdateViewModel

@Composable
fun AccountScreen(
    viewModel: TvViewModel,
    updateViewModel: TvUpdateViewModel
) {
    val loggedIn by viewModel.isLoggedIn.collectAsState()
    val username by viewModel.username.collectAsState()
    val loading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    val twoFactorEnabled by viewModel.twoFactorEnabled.collectAsState()
    val isCheckingUpdates by updateViewModel.isCheckingManually.collectAsState()

    var name by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var secretKey by rememberSaveable { mutableStateOf("") }
    var loginAttempted by remember { mutableStateOf(false) }
    var focusedField by remember { mutableStateOf<String?>(null) }

    val nameRequester = remember { FocusRequester() }
    val passwordRequester = remember { FocusRequester() }
    val loginButtonRequester = remember { FocusRequester() }
    val logoutRequester = remember { FocusRequester() }

    fun submit() {
        loginAttempted = true
        viewModel.login(name, password, secretKey) {}
    }

    fun focusFirstMissingFieldOrSubmit() {
        when {
            name.isBlank() -> runCatching { nameRequester.requestFocus() }
            password.isBlank() -> runCatching { passwordRequester.requestFocus() }
            else -> submit()
        }
    }

    LaunchedEffect(loggedIn) {
        delay(120)
        if (loggedIn) {
            runCatching { logoutRequester.requestFocus() }
        } else {
            runCatching { loginButtonRequester.requestFocus() }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = TvDimens.ScreenHorizontal, vertical = TvDimens.ScreenVertical)
    ) {
        Text("Konto", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Proxer-Konto, Synchronisierung und App-Updates",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))

        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (loggedIn) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = username.firstOrNull()?.uppercase() ?: "?",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(
                            text = if (username.isBlank()) "Angemeldet" else username,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Mit deinem Proxer-Konto verbunden",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = "Deine Merkliste, dein Verlauf und neue Folgen werden live mit deinem Proxer-Konto " +
                        "synchronisiert.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TvOutlinedButton(
                    text = "Abmelden",
                    onClick = viewModel::logout,
                    modifier = Modifier.focusRequester(logoutRequester)
                )
            } else {
                Text(
                    text = "Gastmodus",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Suche, Anime-Details und Airing sind ohne Anmeldung verfügbar. Melde dich an, um " +
                        "deine Merkliste und deinen Verlauf zu synchronisieren.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (focusedField != null) {
                    Text(
                        text = "OK drücken, um die Bildschirmtastatur zu öffnen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text("Benutzername", style = MaterialTheme.typography.labelLarge)
                TvTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = "Proxer-Benutzername",
                    modifier = Modifier.fillMaxWidth(),
                    focusRequester = nameRequester,
                    onFocusedChange = { focused ->
                        if (focused) {
                            focusedField = "name"
                        } else if (focusedField == "name") {
                            focusedField = null
                        }
                    },
                    imeAction = ImeAction.Next
                )

                Text("Passwort", style = MaterialTheme.typography.labelLarge)
                TvTextField(
                    value = password,
                    onValueChange = { password = it },
                    placeholder = "Passwort",
                    modifier = Modifier.fillMaxWidth(),
                    isPassword = true,
                    focusRequester = passwordRequester,
                    keyboardType = KeyboardType.Password,
                    onFocusedChange = { focused ->
                        if (focused) {
                            focusedField = "password"
                        } else if (focusedField == "password") {
                            focusedField = null
                        }
                    },
                    imeAction = if (twoFactorEnabled) ImeAction.Next else ImeAction.Done,
                    onSubmit = { if (!twoFactorEnabled) submit() }
                )

                if (twoFactorEnabled) {
                    Text("2FA Secret Key", style = MaterialTheme.typography.labelLarge)
                    TvTextField(
                        value = secretKey,
                        onValueChange = { secretKey = it },
                        placeholder = "Secret Key",
                        modifier = Modifier.fillMaxWidth(),
                        keyboardType = KeyboardType.Number,
                        onFocusedChange = { focused ->
                            if (focused) {
                                focusedField = "secret"
                            } else if (focusedField == "secret") {
                                focusedField = null
                            }
                        },
                        imeAction = ImeAction.Done,
                        onSubmit = { submit() }
                    )
                    Text(
                        text = "Bitte gib deinen 2FA Secret Key ein, um die Anmeldung abzuschließen.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (loginAttempted && error != null) {
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }

                TvPrimaryButton(
                    text = if (loading) "Anmelden …" else "Anmelden",
                    onClick = { focusFirstMissingFieldOrSubmit() },
                    modifier = Modifier.focusRequester(loginButtonRequester),
                    enabled = !loading
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TvSectionHeader("App & Updates")
            Text(
                text = "Version ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (updateViewModel.isUpdateCheckEnabled) {
                TvOutlinedButton(
                    text = if (isCheckingUpdates) "Wird geprüft …" else "Nach Updates suchen",
                    onClick = { if (!isCheckingUpdates) updateViewModel.checkManually() }
                )
            } else {
                Text(
                    text = "Die Updateprüfung ist in Debug-Builds deaktiviert.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}
