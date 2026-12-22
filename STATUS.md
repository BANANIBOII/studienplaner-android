# Status

## Schritt 1 – Grundgerüst (erledigt)
- [x] Privates Repo `BANANIBOII/studienplaner-android`
- [x] Gradle 9.8.2, AGP 9.5.1, Kotlin 2.4.21 (Built-in Kotlin), Compose BOM 2026.09.00, Material 3
- [x] App-ID `de.bananiboii.studienplaner`, App-Name "Studienplaner", `version.properties`
- [x] Startseite, Theme hell/dunkel/System mit Speicherung, dynamische Farben ab Android 12
- [x] Eigenes adaptives App-Icon plus Legacy-Icons
- [x] CI-Workflow: Unit-Tests, Debug-APK, Artefakt; baut ohne Secrets
- [x] Grüner CI-Lauf auf `main` (Build APK: Unit-Tests, Debug-APK, Artefakte)

## Schritt 2 – Anmeldung (aktuell)
- [x] Supabase-Anbindung mit öffentlicher URL und Anon-Key aus `config.js` (keine geheimen Schlüssel)
- [x] Anmeldebildschirm mit E-Mail, Passwort, Ladezustand und klaren Fehlermeldungen (falsche Daten, kein Netz, Server)
- [x] Sitzung verschlüsselt gespeichert (Android Keystore, AES-GCM), automatische Auffrischung, direkt angemeldet nach Neustart
- [x] Einstellungen mit Theme-Auswahl und Abmelden
- [x] Platzhalterseite mit E-Mail, Abmelden und Lesetest für `user_data` (nur lesen, mit `updated_at`)
- [x] `versionCode` auf 2 erhöht
- [x] Unit-Tests für Anmeldung, Sitzung, Auffrischen und Abmelden
- [ ] Gerätetest: Anmeldung mit eigenem Konto, falsche Daten, Flugmodus, Neustart, Abmelden, Dokument prüfen

## Später
- Stundenplan-Bildschirme, Fächer, Daten und Synchronisation
- Signatur-Secrets und Update-Repo in eigenem Schritt
