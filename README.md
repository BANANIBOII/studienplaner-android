# Studienplaner (Android)

Native Android-App für den Studienplaner. Kotlin, Jetpack Compose, Material 3 (Material You).

- App-Name: Studienplaner
- Paket-ID: `de.bananiboii.studienplaner`
- Version: `version.properties` (`versionCode`, `versionName`)

## Stand

Schritt 1: Grundgerüst. Leere Startseite mit Theme-Auswahl (System, Hell, Dunkel), eigenes App-Icon und Debug-Build in GitHub Actions. Noch keine Anmeldung, keine Datenanbindung, kein Supabase.

## Build

Der Workflow `.github/workflows/build-apk.yml` läuft bei jedem Push auf `main` und baut ohne Secrets nur die Debug-APK. Der Build braucht kein lokales Android SDK.

## Struktur

- `app/src/main/java/de/bananiboii/studienplaner/` – `MainActivity`
- `app/src/main/java/de/bananiboii/studienplaner/data/ThemeMode.kt` – Theme-Auswahl und Speicherung
- `app/src/main/java/de/bananiboii/studienplaner/ui/` – Startseite und Theme
- `gradle/libs.versions.toml` – Versionen der Abhängigkeiten
