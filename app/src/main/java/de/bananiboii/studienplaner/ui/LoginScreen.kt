package de.bananiboii.studienplaner.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.BuildConfig
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.AuthFailure
import de.bananiboii.studienplaner.ui.components.AppCard
import de.bananiboii.studienplaner.ui.components.AppSpacing
import de.bananiboii.studienplaner.ui.components.ErrorBanner
import de.bananiboii.studienplaner.ui.components.TopLevelHeader
import de.bananiboii.studienplaner.ui.theme.StudienplanerTheme

@Composable
fun LoginScreen(
    isSigningIn: Boolean,
    authMessage: AuthFailure?,
    onSignIn: (String, String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    val submit: () -> Unit = {
        if (!isSigningIn) {
            focusManager.clearFocus()
            onSignIn(email, password)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            TopLevelHeader(
                kicker = stringResource(R.string.start_kicker),
                title = stringResource(R.string.login_headline),
                actions = {
                    TextButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.height(AppSpacing.buttonHeight),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text(stringResource(R.string.settings_title))
                    }
                },
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = AppSpacing.narrowContent)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = AppSpacing.screenHorizontal)
                    .padding(top = AppSpacing.contentTop, bottom = AppSpacing.contentBottom),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.section),
            ) {
                Text(
                    text = stringResource(R.string.login_text),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                AppCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(AppSpacing.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isSigningIn,
                            label = { Text(stringResource(R.string.login_email_label)) },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next,
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.moveFocus(FocusDirection.Down) },
                            ),
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isSigningIn,
                            label = { Text(stringResource(R.string.login_password_label)) },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            visualTransformation = if (showPassword) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                TextButton(
                                    onClick = { showPassword = !showPassword },
                                    enabled = !isSigningIn,
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                ) {
                                    Text(
                                        stringResource(
                                            if (showPassword) {
                                                R.string.login_password_hide
                                            } else {
                                                R.string.login_password_show
                                            },
                                        ),
                                    )
                                }
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(onDone = { submit() }),
                        )

                        if (authMessage != null) {
                            ErrorBanner(message = stringResource(authMessage.messageRes()))
                        }

                        Button(
                            onClick = submit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(AppSpacing.buttonHeight),
                            enabled = !isSigningIn,
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            if (isSigningIn) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = LocalContentColor.current,
                                )
                            } else {
                                Text(stringResource(R.string.login_submit))
                            }
                        }
                    }
                }
            }

            Text(
                text = stringResource(R.string.start_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(
                    start = AppSpacing.screenHorizontal,
                    end = AppSpacing.screenHorizontal,
                    bottom = 20.dp,
                ),
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 720)
@Composable
private fun LoginScreenPreview() {
    StudienplanerTheme(darkTheme = false, dynamicColor = false) {
        LoginScreen(
            isSigningIn = false,
            authMessage = null,
            onSignIn = { _, _ -> },
            onOpenSettings = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 720)
@Composable
private fun LoginScreenErrorPreview() {
    StudienplanerTheme(darkTheme = true, dynamicColor = false) {
        LoginScreen(
            isSigningIn = false,
            authMessage = AuthFailure.INVALID_CREDENTIALS,
            onSignIn = { _, _ -> },
            onOpenSettings = {},
        )
    }
}
