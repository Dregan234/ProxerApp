@file:Suppress("FunctionNaming")

package me.proxer.tv.ui.screens

import androidx.appcompat.app.AppCompatDelegate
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import me.proxer.app.BuildConfig
import me.proxer.app.R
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

    val activeLanguage = AppCompatDelegate.getApplicationLocales()[0]?.language

    fun applyLanguage(language: String?) {
        val locales = if (language == null) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(language)
        }
        AppCompatDelegate.setApplicationLocales(locales)
    }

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
        Text(stringResource(R.string.tv_nav_account), style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.tv_account_subtitle),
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
                            text = if (username.isBlank()) {
                                stringResource(R.string.tv_logged_in)
                            } else {
                                username
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.tv_account_connected),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.tv_account_sync_description),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TvOutlinedButton(
                    text = stringResource(R.string.tv_sign_out),
                    onClick = viewModel::logout,
                    modifier = Modifier.focusRequester(logoutRequester)
                )
            } else {
                Text(
                    text = stringResource(R.string.tv_guest_mode),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.tv_account_guest_description),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (focusedField != null) {
                    Text(
                        text = stringResource(R.string.tv_keyboard_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(stringResource(R.string.tv_username), style = MaterialTheme.typography.labelLarge)
                TvTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = stringResource(R.string.tv_username_placeholder),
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

                Text(stringResource(R.string.tv_password), style = MaterialTheme.typography.labelLarge)
                TvTextField(
                    value = password,
                    onValueChange = { password = it },
                    placeholder = stringResource(R.string.tv_password),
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
                    Text(stringResource(R.string.tv_2fa_key), style = MaterialTheme.typography.labelLarge)
                    TvTextField(
                        value = secretKey,
                        onValueChange = { secretKey = it },
                        placeholder = stringResource(R.string.tv_2fa_key_placeholder),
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
                        text = stringResource(R.string.tv_2fa_hint),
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
                    text = stringResource(
                        if (loading) R.string.tv_sign_in_loading else R.string.tv_sign_in
                    ),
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
            TvSectionHeader(stringResource(R.string.tv_app_updates))
            Text(
                text = stringResource(R.string.tv_update_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (updateViewModel.isUpdateCheckEnabled) {
                TvOutlinedButton(
                    text = stringResource(
                        if (isCheckingUpdates) R.string.tv_checking_updates else R.string.tv_check_for_updates
                    ),
                    onClick = { if (!isCheckingUpdates) updateViewModel.checkManually() }
                )
            } else {
                Text(
                    text = stringResource(R.string.tv_updates_disabled_debug),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
            TvSectionHeader(stringResource(R.string.tv_language_title))
            listOf(
                null to R.string.tv_language_system,
                "de" to R.string.tv_language_german,
                "en" to R.string.tv_language_english
            ).forEach { (language, labelRes) ->
                val label = stringResource(labelRes)
                if (activeLanguage == language) {
                    TvPrimaryButton(
                        text = label,
                        onClick = { applyLanguage(language) },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    TvOutlinedButton(
                        text = label,
                        onClick = { applyLanguage(language) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}
