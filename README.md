# Studienplaner (Android)

Native Android-App für den Studienplaner. Kotlin, Jetpack Compose, Material 3 (Material You).

- App-Name: Studienplaner
- Paket-ID: `de.bananiboii.studienplaner`
- Version: `version.properties` (`versionCode`, `versionName`)

## Stand

Schritt 2: Anmeldung über Supabase Auth mit demselben Konto wie die Web-App. Die Sitzung wird verschlüsselt gespeichert (Android Keystore, AES-GCM); die Einstellungen enthalten Theme-Auswahl und Abmelden. Nach der Anmeldung gibt es eine Platzhalterseite mit Konto-E-Mail, Abmelden und einem Lesetest für `user_data` (nur lesen). Die App nutzt nur die öffentlichen Werte aus `config.js` der Web-App: Supabase-URL und Anon-Key.

Schritt 3: Signierte APK. Die CI baut bei jedem Push auf `main` eine signierte Release-APK, zählt `versionCode` in `version.properties` hoch, prüft Signatur und SHA-256 und veröffentlicht `studienplaner.apk` und `version.json` im öffentlichen Repo `BANANIBOII/studienplaner-updates`. Die App prüft Updates noch nicht selbst; das kommt in einem späteren Schritt.

Download: https://github.com/BANANIBOII/studienplaner-updates/raw/main/studienplaner.apk

## Anmeldung

- `data/SupabaseConfig.kt` – öffentliche URL und Anon-Key aus `config.js`
- `data/SupabaseAuthApi.kt` – Supabase Auth (REST) und Lesen von `user_data` (PostgREST)
- `data/AuthRepository.kt` – Sitzung, Auffrischen, Abmelden
- `data/SessionStore.kt` – verschlüsselte Sitzung (Android Keystore, AES-GCM)
- `ui/LoginScreen.kt`, `ui/AccountScreen.kt`, `ui/SettingsScreen.kt` – Bildschirme
- `ui/StudienplanerViewModel.kt` – Zustand und Abläufe

## Signierung und Veröffentlichung

- Der Signierschlüssel (PKCS12) liegt nur als GitHub-Secret im privaten App-Repo, nie im Repository.
- Secrets im App-Repo: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`, `UPDATE_REPO_SSH_KEY` (Deploy-Key mit Schreibrecht nur für das Update-Repo).
- Die CI prüft die Signatur mit `apksigner`, den `versionCode` mit `aapt2` und Größe sowie SHA-256 der APK gegen `version.json`, bevor sie ins Update-Repo pusht.
- Nach dem Veröffentlichen schreibt die CI den neuen `versionCode` mit `[skip ci]` in `version.properties` zurück.

## Build

Der Workflow `.github/workflows/build-apk.yml` läuft bei jedem Push auf `main`: Unit-Tests, signierte Release-APK, Prüfung und Veröffentlichung im Update-Repo. Das Update-Repo enthält nur `README.md`, `studienplaner.apk` und `version.json`. Der Build braucht kein lokales Android SDK.
