package de.bananiboii.studienplaner.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.ThemeMode
import de.bananiboii.studienplaner.data.ThemePreferenceStore
import de.bananiboii.studienplaner.ui.theme.StudienplanerTheme

@Composable
fun StudienplanerApp(appViewModel: StudienplanerViewModel = viewModel()) {
    val context = LocalContext.current
    val themeStore = remember { ThemePreferenceStore(context) }
    var themeMode by remember { mutableStateOf(themeStore.load()) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val uiState by appViewModel.uiState.collectAsState()

    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    // Status- und Navigationsleiste passend zum gewählten Theme einfärben (helle/dunkle Symbole).
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    StudienplanerTheme(darkTheme = darkTheme) {
        val state = uiState
        val session = state.session
        when {
            !state.restored -> LoadingScreen()

            showSettings -> SettingsScreen(
                themeMode = themeMode,
                onThemeModeChange = { mode ->
                    themeMode = mode
                    themeStore.save(mode)
                },
                session = session,
                onBack = { showSettings = false },
                onSignOut = {
                    appViewModel.signOut()
                    showSettings = false
                },
            )

            session == null -> LoginScreen(
                isSigningIn = state.isSigningIn,
                authMessage = state.authMessage,
                onSignIn = appViewModel::signIn,
                onOpenSettings = { showSettings = true },
            )

            else -> AccountScreen(
                session = session,
                dataState = state.data,
                onLoadDocument = appViewModel::loadDocument,
                onLocalChange = appViewModel::setLocalTestTodoChange,
                onUpload = appViewModel::uploadDocument,
                onReload = appViewModel::reloadDocument,
                onSignOut = appViewModel::signOut,
                onOpenSettings = { showSettings = true },
            )
        }
    }
}

@Composable
private fun LoadingScreen() {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.start_kicker),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                CircularProgressIndicator()
            }
        }
    }
}
