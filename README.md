# Studienplaner (Android)

Native Android-App für den Studienplaner. Kotlin, Jetpack Compose, Material 3 (Material You).

- App-Name: Studienplaner
- Paket-ID: `de.bananiboii.studienplaner`
- Version: `version.properties` (`versionCode`, `versionName`)

## Stand

Schritt 2: Anmeldung. Anmeldung über Supabase Auth mit demselben Konto wie die Web-App. Die Sitzung wird verschlüsselt gespeichert (Android Keystore, AES-GCM); nach einem Neustart ist man direkt angemeldet. Die Einstellungen enthalten Theme-Auswahl und Abmelden. Nach der Anmeldung gibt es eine Platzhalterseite mit Konto-E-Mail, Abmelden und einem Lesetest für `user_data` (nur lesen). Noch keine Stundenplan-Bildschirme, kein Schreiben in die Datenbank.

Die App nutzt nur die öffentlichen Werte aus `config.js` der Web-App: Supabase-URL und Anon-Key. Keine geheimen Schlüssel.

## Anmeldung

- `data/SupabaseConfig.kt` – öffentliche URL und Anon-Key aus `config.js`
- `data/SupabaseAuthApi.kt` – Supabase Auth (REST) und Lesen von `user_data` (PostgREST)
- `data/AuthRepository.kt` – Sitzung, Auffrischen, Abmelden
- `data/SessionStore.kt` – verschlüsselte Sitzung (Android Keystore, AES-GCM)
- `ui/LoginScreen.kt`, `ui/AccountScreen.kt`, `ui/SettingsScreen.kt` – Bildschirme
- `ui/StudienplanerViewModel.kt` – Zustand und Abläufe

## Build

Der Workflow `.github/workflows/build-apk.yml` läuft bei jedem Push auf `main` und baut ohne Secrets nur die Debug-APK. Der Build braucht kein lokales Android SDK.
